-- =====================================================================
-- الميزان المحاسبي (Al-Mizan Accounting) — Supabase PostgreSQL Schema
-- يحتوي على الجداول والعلاقات وصلاحيات Row Level Security (RLS) و Storage
-- ملاحظة: لا تضع مفتاح service_role السري داخل تطبيق الواجهة أبدًا.
-- =====================================================================

create extension if not exists "pgcrypto";

-- 1. جدول الشركات / الملفات الشخصية
create table if not exists public.companies (
  id uuid primary key default gen_random_uuid(),
  owner_id uuid not null references auth.users(id) on delete cascade,
  company_name text not null,
  default_currency text not null default 'SAR' check (default_currency in ('YER','SAR','USD')),
  tax_rate numeric(5,2) not null default 15.00,
  usd_rate numeric(12,4) not null default 530.0000,
  sar_rate numeric(12,4) not null default 140.0000,
  dark_mode_enabled boolean not null default false,
  phone text,
  address text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

-- 2. جدول المستخدمين والصلاحيات (RBAC)
create table if not exists public.staff_members (
  id uuid primary key default gen_random_uuid(),
  company_id uuid not null references public.companies(id) on delete cascade,
  user_id uuid references auth.users(id) on delete set null,
  full_name text not null,
  email text not null,
  role text not null check (role in ('MANAGER','ACCOUNTANT','SALESPERSON','WAREHOUSE')),
  permissions text[] not null default '{}',
  active boolean not null default true,
  created_at timestamptz not null default now()
);

-- 3. جدول المنتجات والمستودعات
create table if not exists public.products (
  id uuid primary key default gen_random_uuid(),
  company_id uuid not null references public.companies(id) on delete cascade,
  name text not null,
  barcode text default '',
  category text default 'عام',
  unit text default 'قطعة',
  warehouse text default 'المستودع الرئيسي',
  cost_price numeric(14,2) not null default 0,
  sale_price numeric(14,2) not null default 0,
  stock_qty numeric(14,3) not null default 0,
  min_stock numeric(14,3) not null default 5,
  currency text not null default 'SAR' check (currency in ('YER','SAR','USD')),
  expiry_date date,
  image_url text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

-- 4. جدول العملاء والموردين
create table if not exists public.contacts (
  id uuid primary key default gen_random_uuid(),
  company_id uuid not null references public.companies(id) on delete cascade,
  type text not null check (type in ('CUSTOMER','SUPPLIER')),
  name text not null,
  phone text,
  email text,
  address text,
  balance numeric(14,2) not null default 0,
  credit_limit numeric(14,2) not null default 0,
  currency text not null default 'SAR' check (currency in ('YER','SAR','USD')),
  due_date date,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

-- 5. جدول الفواتير (مبيعات / مشتريات / مرتجعات)
create table if not exists public.invoices (
  id uuid primary key default gen_random_uuid(),
  company_id uuid not null references public.companies(id) on delete cascade,
  invoice_number text not null,
  kind text not null check (kind in ('SALE','SALE_RETURN','PURCHASE','PURCHASE_RETURN')),
  contact_id uuid references public.contacts(id) on delete set null,
  contact_name text not null,
  payment_method text not null check (payment_method in ('CASH','CREDIT','BANK')),
  currency text not null check (currency in ('YER','SAR','USD')),
  exchange_rate numeric(12,4) not null default 1,
  subtotal numeric(14,2) not null default 0,
  discount numeric(14,2) not null default 0,
  tax numeric(14,2) not null default 0,
  total numeric(14,2) not null default 0,
  amount_paid numeric(14,2) not null default 0,
  status text not null default 'POSTED' check (status in ('POSTED','CANCELLED')),
  notes text,
  attachment_path text,
  created_by text not null,
  created_at timestamptz not null default now(),
  unique (company_id, invoice_number)
);

create table if not exists public.invoice_items (
  id uuid primary key default gen_random_uuid(),
  invoice_id uuid not null references public.invoices(id) on delete cascade,
  product_id uuid references public.products(id) on delete set null,
  product_name text not null,
  qty numeric(14,3) not null,
  unit_price numeric(14,2) not null,
  line_total numeric(14,2) not null
);

-- 6. دليل الحسابات والقيود المزدوجة
create table if not exists public.ledger_accounts (
  id uuid primary key default gen_random_uuid(),
  company_id uuid not null references public.companies(id) on delete cascade,
  code text not null,
  name text not null,
  type text not null check (type in ('ASSET','LIABILITY','EQUITY','REVENUE','EXPENSE')),
  balance numeric(14,2) not null default 0,
  currency text not null default 'SAR',
  unique (company_id, code)
);

create table if not exists public.journal_entries (
  id uuid primary key default gen_random_uuid(),
  company_id uuid not null references public.companies(id) on delete cascade,
  entry_number text not null,
  reference text,
  description text not null,
  currency text not null default 'SAR',
  exchange_rate numeric(12,4) not null default 1,
  total_debit numeric(14,2) not null,
  total_credit numeric(14,2) not null,
  entry_date date not null default current_date,
  status text not null default 'POSTED' check (status in ('POSTED','REVERSED')),
  created_by text not null,
  created_at timestamptz not null default now(),
  constraint chk_balanced_entry check (abs(total_debit - total_credit) <= 0.01)
);

create table if not exists public.journal_lines (
  id uuid primary key default gen_random_uuid(),
  entry_id uuid not null references public.journal_entries(id) on delete cascade,
  account_code text not null,
  account_name text not null,
  debit numeric(14,2) not null default 0,
  credit numeric(14,2) not null default 0
);

-- 7. سندات القبض والصرف
create table if not exists public.vouchers (
  id uuid primary key default gen_random_uuid(),
  company_id uuid not null references public.companies(id) on delete cascade,
  voucher_number text not null,
  kind text not null check (kind in ('RECEIPT','PAYMENT')),
  contact_id uuid references public.contacts(id) on delete set null,
  contact_name text not null,
  account_code text not null,
  amount numeric(14,2) not null check (amount > 0),
  currency text not null check (currency in ('YER','SAR','USD')),
  exchange_rate numeric(12,4) not null default 1,
  payment_method text not null check (payment_method in ('CASH','BANK')),
  description text,
  created_by text not null,
  created_at timestamptz not null default now()
);

-- 8. سجل العمليات غير قابل للتعديل
create table if not exists public.audit_logs (
  id uuid primary key default gen_random_uuid(),
  company_id uuid not null references public.companies(id) on delete cascade,
  actor_name text not null,
  actor_role text not null,
  action text not null,
  entity_type text not null,
  summary text not null,
  created_at timestamptz not null default now()
);

-- =====================================================================
-- تفعيل Row Level Security (RLS)
-- =====================================================================
alter table public.companies enable row level security;
alter table public.staff_members enable row level security;
alter table public.products enable row level security;
alter table public.contacts enable row level security;
alter table public.invoices enable row level security;
alter table public.invoice_items enable row level security;
alter table public.ledger_accounts enable row level security;
alter table public.journal_entries enable row level security;
alter table public.journal_lines enable row level security;
alter table public.vouchers enable row level security;
alter table public.audit_logs enable row level security;

create or replace function public.is_company_owner(cid uuid)
returns boolean language sql stable as $$
  select exists (
    select 1 from public.companies c where c.id = cid and c.owner_id = auth.uid()
  );
$$;

create policy "Owner manages companies" on public.companies
  for all using (owner_id = auth.uid()) with check (owner_id = auth.uid());

create policy "Owner manages products" on public.products
  for all using (public.is_company_owner(company_id)) with check (public.is_company_owner(company_id));

create policy "Owner manages contacts" on public.contacts
  for all using (public.is_company_owner(company_id)) with check (public.is_company_owner(company_id));

create policy "Owner manages invoices" on public.invoices
  for all using (public.is_company_owner(company_id)) with check (public.is_company_owner(company_id));

create policy "Owner manages accounts" on public.ledger_accounts
  for all using (public.is_company_owner(company_id)) with check (public.is_company_owner(company_id));

create policy "Owner manages journals" on public.journal_entries
  for all using (public.is_company_owner(company_id)) with check (public.is_company_owner(company_id));

create policy "Owner manages vouchers" on public.vouchers
  for all using (public.is_company_owner(company_id)) with check (public.is_company_owner(company_id));

create policy "Owner reads/inserts audit logs" on public.audit_logs
  for select using (public.is_company_owner(company_id));
create policy "Owner inserts audit logs" on public.audit_logs
  for insert with check (public.is_company_owner(company_id));

-- إنشاء مساحة تخزين للفواتير والمستندات (Storage Bucket)
insert into storage.buckets (id, name, public)
values ('documents', 'documents', false)
on conflict (id) do nothing;
