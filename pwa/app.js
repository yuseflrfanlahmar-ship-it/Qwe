// =========================================================================
// الميزان المحاسبي — PWA متكامل (عربي RTL)
// يعمل أوفلاين عبر localStorage وService Worker مع دعم اختياري للربط بـ Supabase
// لا يحتوي هذا الملف على أي مفاتيح سرية (service_role).
// =========================================================================

const STORAGE_KEY = "almizan_pwa_state_v1";
const THEME_KEY = "almizan_pwa_theme";
const AUTH_KEY = "almizan_pwa_session";
const SUPABASE_CFG_KEY = "almizan_pwa_supabase_cfg";

const DEFAULT_STATE = {
  company: {
    name: "شركة الميزان للتجارة",
    currency: "SAR",
    taxRate: 15,
    usdRate: 530,
    sarRate: 140,
    role: "MANAGER"
  },
  products: [
    { id: "p1", name: "لابتوب ديل لاتيتود 5440", barcode: "6281001001", category: "إلكترونيات", unit: "جهاز", warehouse: "المستودع الرئيسي", cost: 2800, sale: 3450, qty: 14, minStock: 5, currency: "SAR" },
    { id: "p2", name: "طابعة ليزر HP M404", barcode: "6281001002", category: "مكتبيات", unit: "قطعة", warehouse: "المستودع الرئيسي", cost: 950, sale: 1280, qty: 3, minStock: 5, currency: "SAR" },
    { id: "p3", name: "شاشة عرض 27 بوصة IPS", barcode: "6281001003", category: "إلكترونيات", unit: "قطعة", warehouse: "مستودع الفرع", cost: 620, sale: 890, qty: 18, minStock: 6, currency: "SAR" },
    { id: "p4", name: "جهاز كاشير نقطة بيع POS", barcode: "6281001004", category: "نقاط البيع", unit: "طقم", warehouse: "المستودع الرئيسي", cost: 1450, sale: 2100, qty: 2, minStock: 4, currency: "SAR" }
  ],
  contacts: [
    { id: "c1", type: "CUSTOMER", name: "شركة النور للاتصالات", phone: "+967 77 111 2233", balance: 6500, currency: "SAR", dueDate: "2027-01-15" },
    { id: "c2", type: "CUSTOMER", name: "مؤسسة السعد التجارية", phone: "+966 55 987 6543", balance: 0, currency: "SAR", dueDate: "" },
    { id: "s1", type: "SUPPLIER", name: "مجموعة الخليج للتقنية", phone: "+971 50 444 9988", balance: 12400, currency: "SAR", dueDate: "2027-01-20" }
  ],
  invoices: [
    { id: "i1", number: "SL-1001", kind: "SALE", contactId: "c1", contactName: "شركة النور للاتصالات", payment: "CREDIT", currency: "SAR", rate: 140, subtotal: 10350, discount: 350, tax: 1500, total: 11500, paid: 5000, status: "POSTED", date: "2026-12-24", items: [{ productId: "p1", name: "لابتوب ديل لاتيتود 5440", qty: 3, price: 3450, total: 10350 }] },
    { id: "i2", number: "PR-2001", kind: "PURCHASE", contactId: "s1", contactName: "مجموعة الخليج للتقنية", payment: "BANK", currency: "SAR", rate: 140, subtotal: 14000, discount: 500, tax: 0, total: 13500, paid: 13500, status: "POSTED", date: "2026-12-20", items: [{ productId: "p1", name: "لابتوب ديل لاتيتود 5440", qty: 5, price: 2800, total: 14000 }] }
  ],
  accounts: [
    { code: "1010", name: "الصندوق الرئيسي", type: "ASSET", balance: 48500 },
    { code: "1020", name: "الحساب البنكي", type: "ASSET", balance: 162400 },
    { code: "1100", name: "العملاء (الذمم المدينة)", type: "ASSET", balance: 24800 },
    { code: "1200", name: "المخزون السلعي", type: "ASSET", balance: 93500 },
    { code: "2010", name: "الموردون (الذمم الدائنة)", type: "LIABILITY", balance: 18600 },
    { code: "3010", name: "رأس المال", type: "EQUITY", balance: 250000 },
    { code: "4010", name: "إيرادات المبيعات", type: "REVENUE", balance: 128900 },
    { code: "5100", name: "مصروفات تشغيلية وإيجارات", type: "EXPENSE", balance: 14250 }
  ],
  journals: [
    { id: "j1", number: "JE-1001", date: "2026-12-24", desc: "إثبات فاتورة مبيعات شركة النور", debit: 11500, credit: 11500, lines: [{ code: "1100", name: "العملاء", d: 11500, c: 0 }, { code: "4010", name: "المبيعات", d: 0, c: 11500 }] }
  ],
  vouchers: [
    { id: "v1", number: "RCV-301", kind: "RECEIPT", contactName: "شركة النور للاتصالات", amount: 5000, currency: "SAR", method: "CASH", desc: "دفعة تحت الحساب", date: "2026-12-24" }
  ],
  auditLogs: [
    { id: "l1", actor: "مدير", action: "تهيئة النظام", summary: "تشغيل نسخة الويب PWA المهيأة للعمل على Android", date: "2026-12-25" }
  ]
};

const SYMBOLS = { YER: "ر.ي", SAR: "ر.س", USD: "$" };
const TITLES = {
  dashboard: "لوحة التحكم",
  sales: "المبيعات والمرتجعات",
  purchases: "المشتريات",
  inventory: "المخزون والمستودعات",
  accounting: "المحاسبة والقيود",
  contacts: "العملاء والموردون",
  reports: "التقارير والتصدير",
  settings: "الإعدادات وقاعدة البيانات"
};

let state = loadState();
let currentTab = "dashboard";
let deferredInstallPrompt = null;

function loadState() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    return raw ? JSON.parse(raw) : structuredClone(DEFAULT_STATE);
  } catch {
    return structuredClone(DEFAULT_STATE);
  }
}

function saveState() {
  localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
}

function toast(msg) {
  const el = document.getElementById("toast");
  el.textContent = msg;
  el.classList.remove("hidden");
  clearTimeout(window.__toastTimer);
  window.__toastTimer = setTimeout(() => el.classList.add("hidden"), 2800);
}

function fmt(n, cur = state.company.currency) {
  const v = Number(n || 0).toLocaleString("en-US", { maximumFractionDigits: 2 });
  return `${v} ${SYMBOLS[cur] || cur}`;
}

function toBase(amount, cur, rateOverride) {
  const rate = cur === "YER" ? 1 : (rateOverride || (cur === "USD" ? state.company.usdRate : state.company.sarRate));
  const yer = Number(amount || 0) * Number(rate || 1);
  const baseRate = state.company.currency === "YER" ? 1 : (state.company.currency === "USD" ? state.company.usdRate : state.company.sarRate);
  return yer / Number(baseRate || 1);
}

function esc(s) {
  return String(s ?? "").replace(/[&<>"']/g, (m) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[m]));
}

// Theme
function applyTheme(dark) {
  document.documentElement.setAttribute("data-theme", dark ? "dark" : "light");
  localStorage.setItem(THEME_KEY, dark ? "dark" : "light");
}
applyTheme(localStorage.getItem(THEME_KEY) === "dark");

function toggleTheme() {
  const isDark = document.documentElement.getAttribute("data-theme") === "dark";
  applyTheme(!isDark);
}

// Service Worker & Install Prompt
if ("serviceWorker" in navigator) {
  window.addEventListener("load", () => {
    navigator.serviceWorker.register("./sw.js").catch(() => {});
  });
}

window.addEventListener("beforeinstallprompt", (e) => {
  e.preventDefault();
  deferredInstallPrompt = e;
  document.getElementById("installBtnAuth")?.classList.remove("hidden");
  document.getElementById("installBtnTop")?.classList.remove("hidden");
});

async function triggerInstall() {
  if (!deferredInstallPrompt) {
    toast("افتح قائمة المتصفح واختر (إضافة إلى الشاشة الرئيسية)");
    return;
  }
  deferredInstallPrompt.prompt();
  await deferredInstallPrompt.userChoice;
  deferredInstallPrompt = null;
  document.getElementById("installBtnAuth")?.classList.add("hidden");
  document.getElementById("installBtnTop")?.classList.add("hidden");
}

// Auth
function syncAuthUI() {
  const logged = localStorage.getItem(AUTH_KEY) === "1";
  document.getElementById("authView").classList.toggle("hidden", logged);
  document.getElementById("appView").classList.toggle("hidden", !logged);
  const cfg = JSON.parse(localStorage.getItem(SUPABASE_CFG_KEY) || "{}");
  document.getElementById("modeBadge").textContent = cfg.url && cfg.anonKey ? "متصل بـ Supabase" : "وضع محلي أوفلاين";
  if (logged) renderTab(currentTab);
}

document.getElementById("loginBtn").onclick = () => {
  const u = document.getElementById("loginUser").value.trim();
  const p = document.getElementById("loginPass").value.trim();
  const err = document.getElementById("loginError");
  if (u === "مدير" && p === "123") {
    err.classList.add("hidden");
    localStorage.setItem(AUTH_KEY, "1");
    syncAuthUI();
    toast("مرحبًا بك في الميزان المحاسبي");
  } else {
    err.textContent = "بيانات الدخول غير صحيحة. الافتراضي: مدير / 123";
    err.classList.remove("hidden");
  }
};

document.getElementById("logoutBtn").onclick = () => {
  localStorage.removeItem(AUTH_KEY);
  syncAuthUI();
};

document.getElementById("themeBtnAuth").onclick = toggleTheme;
document.getElementById("themeBtnTop").onclick = toggleTheme;
document.getElementById("installBtnAuth").onclick = triggerInstall;
document.getElementById("installBtnTop").onclick = triggerInstall;

document.querySelectorAll("[data-tab]").forEach((btn) => {
  btn.onclick = () => {
    currentTab = btn.dataset.tab;
    document.querySelectorAll("[data-tab]").forEach((b) => b.classList.toggle("active", b.dataset.tab === currentTab));
    document.getElementById("pageTitle").textContent = TITLES[currentTab] || "الميزان";
    renderTab(currentTab);
  };
});

// Modal helpers
function openModal(html) {
  const root = document.getElementById("modalRoot");
  const card = document.getElementById("modalCard");
  card.innerHTML = html;
  root.classList.remove("hidden");
}
function closeModal() {
  document.getElementById("modalRoot").classList.add("hidden");
}
document.getElementById("modalRoot").onclick = (e) => {
  if (e.target.id === "modalRoot") closeModal();
};

// Optional Supabase REST Sync Helper (uses public anon key only!)
async function syncInvoiceToSupabase(inv) {
  const cfg = JSON.parse(localStorage.getItem(SUPABASE_CFG_KEY) || "{}");
  if (!cfg.url || !cfg.anonKey || !cfg.companyId) return;
  if (!/^https:\/\//i.test(cfg.url)) return;
  try {
    await fetch(`${cfg.url.replace(/\/$/, "")}/rest/v1/invoices`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        apikey: cfg.anonKey,
        Authorization: `Bearer ${cfg.anonKey}`
      },
      body: JSON.stringify({
        company_id: cfg.companyId,
        invoice_number: inv.number,
        kind: inv.kind,
        contact_name: inv.contactName,
        payment_method: inv.payment,
        currency: inv.currency,
        exchange_rate: inv.rate,
        subtotal: inv.subtotal,
        discount: inv.discount,
        tax: inv.tax,
        total: inv.total,
        amount_paid: inv.paid,
        status: inv.status,
        created_by: "مدير"
      })
    });
  } catch {}
}

// Rendering
function renderTab(tab) {
  const el = document.getElementById("content");
  if (tab === "dashboard") return renderDashboard(el);
  if (tab === "sales") return renderInvoices(el, true);
  if (tab === "purchases") return renderInvoices(el, false);
  if (tab === "inventory") return renderInventory(el);
  if (tab === "accounting") return renderAccounting(el);
  if (tab === "contacts") return renderContacts(el);
  if (tab === "reports") return renderReports(el);
  if (tab === "settings") return renderSettings(el);
}

function renderDashboard(el) {
  const activeInv = state.invoices.filter((i) => i.status !== "CANCELLED");
  const sales = activeInv.filter((i) => i.kind === "SALE").reduce((s, i) => s + toBase(i.total, i.currency, i.rate), 0);
  const purchases = activeInv.filter((i) => i.kind === "PURCHASE").reduce((s, i) => s + toBase(i.total, i.currency, i.rate), 0);
  const expenses = state.accounts.filter((a) => a.type === "EXPENSE").reduce((s, a) => s + a.balance, 0);
  const cash = state.accounts.find((a) => a.code === "1010")?.balance || 0;
  const bank = state.accounts.find((a) => a.code === "1020")?.balance || 0;
  const debts = state.contacts.filter((c) => c.type === "CUSTOMER").reduce((s, c) => s + toBase(c.balance, c.currency), 0);
  const lowStock = state.products.filter((p) => p.qty <= p.minStock);

  el.innerHTML = `
    <div class="hero">
      <div>
        <small>${esc(state.company.name)} • صافي الربح التقديري</small>
        <div class="kpi-val">${fmt(sales - purchases - expenses)}</div>
      </div>
      <div class="chips">
        <button class="btn btn-gold btn-sm" onclick="openInvoiceModal('SALE')">+ فاتورة بيع</button>
        <button class="btn btn-outline btn-sm" style="color:#fff;border-color:rgba(255,255,255,0.4);" onclick="openInvoiceModal('PURCHASE')">+ مشتريات</button>
      </div>
    </div>
    <div class="grid-4">
      <div class="card"><div class="kpi-title">إجمالي المبيعات</div><div class="kpi-val" style="color:var(--profit);">${fmt(sales)}</div></div>
      <div class="card"><div class="kpi-title">إجمالي المشتريات</div><div class="kpi-val" style="color:var(--gold);">${fmt(purchases)}</div></div>
      <div class="card"><div class="kpi-title">رصيد الصندوق</div><div class="kpi-val">${fmt(cash)}</div></div>
      <div class="card"><div class="kpi-title">رصيد البنك</div><div class="kpi-val">${fmt(bank)}</div></div>
    </div>
    <div class="grid-2">
      <div class="card"><div class="kpi-title">ديون العملاء</div><div class="kpi-val" style="color:var(--warn);">${fmt(debts)}</div></div>
      <div class="card"><div class="kpi-title">المصروفات التشغيلية</div><div class="kpi-val" style="color:var(--loss);">${fmt(expenses)}</div></div>
    </div>
    <div class="card">
      <h3 style="margin-bottom:10px;">ملخص المبيعات والمشتريات</h3>
      <canvas id="salesChart" width="600" height="190"></canvas>
    </div>
    ${lowStock.length ? `
    <div class="card">
      <h3 style="margin-bottom:10px;color:var(--warn);">تنبيهات نقص المخزون (${lowStock.length})</h3>
      <div class="list">
        ${lowStock.map((p) => `<div class="item-card"><div><strong>${esc(p.name)}</strong><div style="font-size:12px;color:var(--ink-muted);">${esc(p.warehouse)} • الحد الأدنى ${p.minStock}</div></div><span class="badge badge-err">المتبقي ${p.qty}</span></div>`).join("")}
      </div>
    </div>` : ""}
  `;
  drawChart(sales, purchases, expenses);
}

function drawChart(sales, purchases, expenses) {
  const c = document.getElementById("salesChart");
  if (!c) return;
  const ctx = c.getContext("2d");
  const w = c.width, h = c.height;
  ctx.clearRect(0, 0, w, h);
  const vals = [
    { label: "المبيعات", val: sales, color: "#145240" },
    { label: "المشتريات", val: purchases, color: "#b38d3d" },
    { label: "المصروفات", val: expenses, color: "#a83a3a" }
  ];
  const max = Math.max(1, ...vals.map((v) => v.val));
  vals.forEach((v, idx) => {
    const bw = 90;
    const x = 90 + idx * 170;
    const bh = Math.max(8, (v.val / max) * 125);
    ctx.fillStyle = v.color;
    ctx.beginPath();
    ctx.roundRect(x, h - 35 - bh, bw, bh, 10);
    ctx.fill();
    ctx.fillStyle = getComputedStyle(document.documentElement).getPropertyValue("--ink") || "#1b2a24";
    ctx.font = "bold 14px Cairo, sans-serif";
    ctx.textAlign = "center";
    ctx.fillText(v.label, x + bw / 2, h - 12);
  });
}

function renderInvoices(el, isSale) {
  const list = state.invoices.filter((i) => isSale ? i.kind.startsWith("SALE") : i.kind.startsWith("PURCHASE"));
  el.innerHTML = `
    <div class="row-between">
      <h3 style="margin:0;">${isSale ? "فواتير المبيعات والمرتجعات" : "فواتير المشتريات"}</h3>
      <button class="btn btn-primary btn-sm" style="width:auto;" onclick="openInvoiceModal('${isSale ? "SALE" : "PURCHASE"}')">+ فاتورة جديدة</button>
    </div>
    <div class="list">
      ${list.map((inv) => `
        <div class="item-card">
          <div>
            <strong>${esc(inv.number)} — ${esc(inv.contactName)}</strong>
            <div style="font-size:12px;color:var(--ink-muted);">${esc(inv.date)} • ${esc(inv.payment)} • ${esc(inv.currency)} (صرف ${inv.rate})</div>
          </div>
          <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
            <strong>${fmt(inv.total, inv.currency)}</strong>
            <span class="badge ${inv.status === "CANCELLED" ? "badge-err" : "badge-ok"}">${inv.status === "CANCELLED" ? "ملغاة" : "مرّحلة"}</span>
            <button class="btn btn-outline btn-sm" onclick="printInvoice('${inv.id}')">طباعة</button>
            ${inv.status !== "CANCELLED" ? `<button class="btn btn-danger btn-sm" onclick="cancelInvoice('${inv.id}')">إلغاء</button>` : ""}
          </div>
        </div>
      `).join("")}
    </div>
  `;
}

function openInvoiceModal(kind) {
  const isSale = kind === "SALE";
  openModal(`
    <h3 style="margin-bottom:12px;">${isSale ? "فاتورة مبيعات جديدة" : "فاتورة مشتريات جديدة"}</h3>
    <div class="field"><label>${isSale ? "العميل" : "المورد"}</label><input id="invContact" value="${isSale ? "عميل نقدي" : "مورد عام"}" /></div>
    <div class="field"><label>المنتج</label>
      <select id="invProduct">${state.products.map((p) => `<option value="${p.id}">${esc(p.name)} (${isSale ? p.sale : p.cost} ${SYMBOLS[p.currency]})</option>`).join("")}</select>
    </div>
    <div class="grid-2">
      <div class="field"><label>الكمية</label><input id="invQty" type="number" value="1" min="1" /></div>
      <div class="field"><label>طريقة الدفع</label><select id="invPay"><option value="CASH">نقدًا</option><option value="BANK">تحويل بنكي</option><option value="CREDIT">آجل</option></select></div>
    </div>
    <div class="grid-2">
      <div class="field"><label>العملة</label><select id="invCur"><option value="SAR">ريال سعودي</option><option value="YER">ريال يمني</option><option value="USD">دولار</option></select></div>
      <div class="field"><label>الخصم</label><input id="invDisc" type="number" value="0" /></div>
    </div>
    <button class="btn btn-primary" onclick="submitInvoice('${kind}')">ترحيل الفاتورة وتحديث المخزون</button>
  `);
}

function submitInvoice(kind) {
  const pid = document.getElementById("invProduct").value;
  const prod = state.products.find((p) => p.id === pid);
  if (!prod) return;
  const qty = Math.max(1, Number(document.getElementById("invQty").value || 1));
  const pay = document.getElementById("invPay").value;
  const cur = document.getElementById("invCur").value;
  const disc = Math.max(0, Number(document.getElementById("invDisc").value || 0));
  const unit = kind === "SALE" ? prod.sale : prod.cost;
  const sub = unit * qty;
  const tax = kind === "SALE" ? Math.max(0, (sub - disc) * (state.company.taxRate / 100)) : 0;
  const total = Math.max(0, sub - disc + tax);
  const inv = {
    id: "i" + Date.now(),
    number: (kind === "SALE" ? "SL-" : "PR-") + Math.floor(1000 + Math.random() * 9000),
    kind,
    contactId: "",
    contactName: document.getElementById("invContact").value.trim() || "عميل عام",
    payment: pay,
    currency: cur,
    rate: cur === "YER" ? 1 : (cur === "USD" ? state.company.usdRate : state.company.sarRate),
    subtotal: sub,
    discount: disc,
    tax,
    total,
    paid: pay === "CREDIT" ? 0 : total,
    status: "POSTED",
    date: new Date().toISOString().slice(0, 10),
    items: [{ productId: prod.id, name: prod.name, qty, price: unit, total: sub }]
  };
  prod.qty += (kind === "SALE" ? -qty : qty);
  state.invoices.unshift(inv);
  state.auditLogs.unshift({ id: "l" + Date.now(), actor: "مدير", action: "ترحيل فاتورة", summary: inv.number, date: inv.date });
  saveState();
  syncInvoiceToSupabase(inv);
  closeModal();
  toast("تم ترحيل الفاتورة وتحديث المخزون تلقائيًا");
  renderTab(currentTab);
}

function cancelInvoice(id) {
  const inv = state.invoices.find((i) => i.id === id);
  if (!inv || inv.status === "CANCELLED") return;
  inv.status = "CANCELLED";
  inv.items.forEach((line) => {
    const p = state.products.find((x) => x.id === line.productId);
    if (p) p.qty += (inv.kind === "SALE" ? line.qty : -line.qty);
  });
  state.auditLogs.unshift({ id: "l" + Date.now(), actor: "مدير", action: "إلغاء فاتورة", summary: inv.number, date: new Date().toISOString().slice(0, 10) });
  saveState();
  toast("تم إلغاء الفاتورة وإعادة الكميات للمخزون");
  renderTab(currentTab);
}

function printInvoice(id) {
  const inv = state.invoices.find((i) => i.id === id);
  if (!inv) return;
  const w = window.open("", "_blank", "width=420,height=600");
  if (!w) {
    toast("يرجى السماح بالنوافذ المنبثقة لطباعة الفاتورة");
    return;
  }
  w.document.write(`<html dir="rtl" lang="ar"><head><title>${esc(inv.number)}</title></head><body style="font-family:sans-serif;padding:20px;"><h2>${esc(state.company.name)}</h2><p>فاتورة: ${esc(inv.number)} — ${esc(inv.contactName)}</p><hr/>${inv.items.map((l) => `<p>${esc(l.name)} × ${l.qty} = ${fmt(l.total, inv.currency)}</p>`).join("")}<hr/><h3>الإجمالي: ${fmt(inv.total, inv.currency)}</h3><script>window.print()<\/script></body></html>`);
  w.document.close();
}

function renderInventory(el) {
  el.innerHTML = `
    <div class="row-between">
      <h3 style="margin:0;">المنتجات والمستودعات (${state.products.length})</h3>
      <button class="btn btn-primary btn-sm" style="width:auto;" onclick="openProductModal()">+ إضافة منتج</button>
    </div>
    <div class="list">
      ${state.products.map((p) => `
        <div class="item-card">
          <div>
            <strong>${esc(p.name)}</strong>
            <div style="font-size:12px;color:var(--ink-muted);">${esc(p.warehouse)} • باركود: ${esc(p.barcode)} • تكلفة ${fmt(p.cost, p.currency)} / بيع ${fmt(p.sale, p.currency)}</div>
          </div>
          <span class="badge ${p.qty <= p.minStock ? "badge-err" : "badge-ok"}">${p.qty} ${esc(p.unit)}</span>
        </div>
      `).join("")}
    </div>
  `;
}

function openProductModal() {
  openModal(`
    <h3 style="margin-bottom:12px;">إضافة منتج جديد</h3>
    <div class="field"><label>اسم المنتج</label><input id="pName" /></div>
    <div class="grid-2">
      <div class="field"><label>الباركود</label><input id="pBarcode" /></div>
      <div class="field"><label>المستودع</label><input id="pWarehouse" value="المستودع الرئيسي" /></div>
    </div>
    <div class="grid-2">
      <div class="field"><label>تكلفة الشراء</label><input id="pCost" type="number" value="100" /></div>
      <div class="field"><label>سعر البيع</label><input id="pSale" type="number" value="150" /></div>
    </div>
    <div class="grid-2">
      <div class="field"><label>الكمية</label><input id="pQty" type="number" value="10" /></div>
      <div class="field"><label>حد التنبيه</label><input id="pMin" type="number" value="5" /></div>
    </div>
    <button class="btn btn-primary" onclick="submitProduct()">حفظ الصنف</button>
  `);
}

function submitProduct() {
  const name = document.getElementById("pName").value.trim();
  if (!name) return toast("أدخل اسم المنتج");
  state.products.push({
    id: "p" + Date.now(),
    name,
    barcode: document.getElementById("pBarcode").value.trim(),
    category: "عام",
    unit: "قطعة",
    warehouse: document.getElementById("pWarehouse").value.trim() || "المستودع الرئيسي",
    cost: Number(document.getElementById("pCost").value || 0),
    sale: Number(document.getElementById("pSale").value || 0),
    qty: Number(document.getElementById("pQty").value || 0),
    minStock: Number(document.getElementById("pMin").value || 5),
    currency: state.company.currency
  });
  saveState();
  closeModal();
  toast("تم حفظ المنتج");
  renderInventory(document.getElementById("content"));
}

function renderAccounting(el) {
  el.innerHTML = `
    <div class="card">
      <h3 style="margin-bottom:10px;">دليل الحسابات</h3>
      <div class="list">
        ${state.accounts.map((a) => `<div class="item-card"><div><strong>${a.code} — ${esc(a.name)}</strong><div style="font-size:12px;color:var(--ink-muted);">${esc(a.type)}</div></div><strong>${fmt(a.balance)}</strong></div>`).join("")}
      </div>
    </div>
    <div class="card">
      <h3 style="margin-bottom:10px;">القيود اليومية المزدوجة (${state.journals.length})</h3>
      <div class="list">
        ${state.journals.map((j) => `<div class="item-card"><div><strong>${esc(j.number)} — ${esc(j.desc)}</strong><div style="font-size:12px;color:var(--ink-muted);">${esc(j.date)} • مدين ${fmt(j.debit)} = دائن ${fmt(j.credit)}</div></div><span class="badge badge-ok">متوازن</span></div>`).join("")}
      </div>
    </div>
  `;
}

function renderContacts(el) {
  el.innerHTML = `
    <div class="card">
      <h3 style="margin-bottom:10px;">العملاء والموردون (${state.contacts.length})</h3>
      <div class="list">
        ${state.contacts.map((c) => `<div class="item-card"><div><strong>${esc(c.name)}</strong><div style="font-size:12px;color:var(--ink-muted);">${c.type === "CUSTOMER" ? "عميل" : "مورد"} • ${esc(c.phone || "")} ${c.dueDate ? "• استحقاق: " + c.dueDate : ""}</div></div><span class="badge ${c.balance > 0 ? "badge-warn" : "badge-ok"}">${fmt(c.balance, c.currency)}</span></div>`).join("")}
      </div>
    </div>
  `;
}

function renderReports(el) {
  el.innerHTML = `
    <div class="card">
      <h3 style="margin-bottom:10px;">تصدير التقارير (Excel CSV)</h3>
      <p style="color:var(--ink-muted);font-size:13px;">تصدير الملفات بصيغة UTF-8 BOM لظهور اللغة العربية بشكل صحيح في Microsoft Excel.</p>
      <div class="chips" style="margin-top:12px;">
        <button class="btn btn-primary btn-sm" style="width:auto;" onclick="exportInvoicesCsv()">تصدير تقرير الفواتير</button>
        <button class="btn btn-gold btn-sm" onclick="exportInventoryCsv()">تصدير جرد المخزون</button>
      </div>
    </div>
    <div class="card">
      <h3 style="margin-bottom:10px;">سجل العمليات</h3>
      <div class="list">
        ${state.auditLogs.map((l) => `<div class="item-card"><div><strong>${esc(l.action)}</strong><div style="font-size:12px;color:var(--ink-muted);">${esc(l.summary)} • ${esc(l.actor)}</div></div><span style="font-size:12px;color:var(--ink-muted);">${esc(l.date)}</span></div>`).join("")}
      </div>
    </div>
  `;
}

function downloadCsv(name, headers, rows) {
  const escCsv = (v) => `"${String(v ?? "").replace(/"/g, '""')}"`;
  const csv = "\uFEFF" + [headers, ...rows].map((r) => r.map(escCsv).join(",")).join("\n");
  const blob = new Blob([csv], { type: "text/csv;charset=utf-8;" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = name;
  a.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

function exportInvoicesCsv() {
  downloadCsv("almizan_invoices.csv", ["رقم", "النوع", "الطرف", "الدفع", "العملة", "الإجمالي", "الحالة"],
    state.invoices.map((i) => [i.number, i.kind, i.contactName, i.payment, i.currency, i.total, i.status]));
}
function exportInventoryCsv() {
  downloadCsv("almizan_inventory.csv", ["الاسم", "الباركود", "المستودع", "الكمية", "التكلفة", "البيع"],
    state.products.map((p) => [p.name, p.barcode, p.warehouse, p.qty, p.cost, p.sale]));
}

function renderSettings(el) {
  const cfg = JSON.parse(localStorage.getItem(SUPABASE_CFG_KEY) || "{}");
  el.innerHTML = `
    <div class="card">
      <h3 style="margin-bottom:12px;">إعدادات الشركة والعملات</h3>
      <div class="field"><label>اسم الشركة / المحل</label><input id="setCompany" value="${esc(state.company.name)}" /></div>
      <div class="grid-2">
        <div class="field"><label>العملة الافتراضية</label>
          <select id="setCur">
            <option value="SAR" ${state.company.currency === "SAR" ? "selected" : ""}>ريال سعودي</option>
            <option value="YER" ${state.company.currency === "YER" ? "selected" : ""}>ريال يمني</option>
            <option value="USD" ${state.company.currency === "USD" ? "selected" : ""}>دولار أمريكي</option>
          </select>
        </div>
        <div class="field"><label>نسبة الضريبة %</label><input id="setTax" type="number" value="${state.company.taxRate}" /></div>
      </div>
      <div class="grid-2">
        <div class="field"><label>سعر الدولار (USD → YER)</label><input id="setUsd" type="number" value="${state.company.usdRate}" /></div>
        <div class="field"><label>سعر السعودي (SAR → YER)</label><input id="setSar" type="number" value="${state.company.sarRate}" /></div>
      </div>
      <button class="btn btn-primary" onclick="saveCompanySettings()">حفظ الإعدادات</button>
    </div>
    <div class="card">
      <h3 style="margin-bottom:8px;">ربط قاعدة بيانات Supabase (اختياري)</h3>
      <p style="font-size:12.5px;color:var(--ink-muted);margin-top:0;">أدخل رابط المشروع والمفتاح العام <strong>anon key فقط</strong> (لا تستخدم مفتاح service_role السري أبدًا).</p>
      <div class="field"><label>Supabase URL</label><input id="sbUrl" value="${esc(cfg.url || "")}" placeholder="https://xxxx.supabase.co" /></div>
      <div class="field"><label>Supabase Public Anon Key</label><input id="sbKey" value="${esc(cfg.anonKey || "")}" /></div>
      <div class="field"><label>Company ID (UUID)</label><input id="sbCompany" value="${esc(cfg.companyId || "")}" /></div>
      <button class="btn btn-gold" onclick="saveSupabaseCfg()">حفظ إعدادات الربط</button>
    </div>
  `;
}

function saveCompanySettings() {
  state.company.name = document.getElementById("setCompany").value.trim() || state.company.name;
  state.company.currency = document.getElementById("setCur").value;
  state.company.taxRate = Number(document.getElementById("setTax").value || 0);
  state.company.usdRate = Number(document.getElementById("setUsd").value || 530);
  state.company.sarRate = Number(document.getElementById("setSar").value || 140);
  saveState();
  toast("تم حفظ الإعدادات وأسعار الصرف");
}

function saveSupabaseCfg() {
  const url = document.getElementById("sbUrl").value.trim();
  if (url && !/^https:\/\//i.test(url)) {
    toast("يجب أن يبدأ رابط Supabase بـ https://");
    return;
  }
  const cfg = {
    url,
    anonKey: document.getElementById("sbKey").value.trim(),
    companyId: document.getElementById("sbCompany").value.trim()
  };
  localStorage.setItem(SUPABASE_CFG_KEY, JSON.stringify(cfg));
  syncAuthUI();
  toast("تم حفظ إعدادات Supabase");
}

syncAuthUI();
