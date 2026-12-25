package com.example.data

import com.google.firebase.Timestamp
import java.util.Calendar

object DemoSeedData {
    private fun tsDaysAgo(days: Int): Timestamp {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -days)
        return Timestamp(cal.time)
    }

    val defaultChartOfAccounts: List<LedgerAccount> = listOf(
        LedgerAccount(id = "acc_1010", code = "1010", name = "الصندوق الرئيسي", type = "ASSET", balance = 48500.0, currency = "SAR"),
        LedgerAccount(id = "acc_1020", code = "1020", name = "الحساب البنكي", type = "ASSET", balance = 162400.0, currency = "SAR"),
        LedgerAccount(id = "acc_1100", code = "1100", name = "العملاء (الذمم المدينة)", type = "ASSET", balance = 24800.0, currency = "SAR"),
        LedgerAccount(id = "acc_1200", code = "1200", name = "المخزون السلعي", type = "ASSET", balance = 93500.0, currency = "SAR"),
        LedgerAccount(id = "acc_2010", code = "2010", name = "الموردون (الذمم الدائنة)", type = "LIABILITY", balance = 18600.0, currency = "SAR"),
        LedgerAccount(id = "acc_2100", code = "2100", name = "ضريبة القيمة المضافة", type = "LIABILITY", balance = 7450.0, currency = "SAR"),
        LedgerAccount(id = "acc_3010", code = "3010", name = "رأس المال", type = "EQUITY", balance = 250000.0, currency = "SAR"),
        LedgerAccount(id = "acc_4010", code = "4010", name = "إيرادات المبيعات", type = "REVENUE", balance = 128900.0, currency = "SAR"),
        LedgerAccount(id = "acc_5010", code = "5010", name = "تكلفة البضاعة المباعة", type = "EXPENSE", balance = 76300.0, currency = "SAR"),
        LedgerAccount(id = "acc_5100", code = "5100", name = "مصروفات تشغيلية وإيجارات", type = "EXPENSE", balance = 14250.0, currency = "SAR"),
    )

    val demoProfile = UserProfile(
        id = "demo",
        userId = "demo",
        companyName = "مؤسسة الأفق التجارية (بيانات تجريبية)",
        defaultCurrency = "SAR",
        taxRate = 15.0,
        usdRate = 530.0,
        sarRate = 140.0,
        darkModeEnabled = false,
        activeRole = "MANAGER",
        email = "demo@almizan.app",
        displayName = "حساب العرض التجريبي",
        phone = "+966 50 123 4567",
        address = "صنعاء / الرياض — المركز الرئيسي",
        createdAt = tsDaysAgo(90),
        updatedAt = tsDaysAgo(0),
    )

    val demoProducts = listOf(
        Product("demo_p1", "لابتوب ديل لاتيتود 5440", "6281001001", "إلكترونيات", "جهاز", "المستودع الرئيسي", 2800.0, 3450.0, 14.0, 5.0, "SAR", "2028-12-31", tsDaysAgo(40), tsDaysAgo(1)),
        Product("demo_p2", "طابعة ليزر HP M404", "6281001002", "مكتبيات", "قطعة", "المستودع الرئيسي", 950.0, 1280.0, 3.0, 5.0, "SAR", "", tsDaysAgo(35), tsDaysAgo(2)),
        Product("demo_p3", "شاشة عرض 27 بوصة IPS", "6281001003", "إلكترونيات", "قطعة", "مستودع الفرع", 620.0, 890.0, 18.0, 6.0, "SAR", "", tsDaysAgo(30), tsDaysAgo(3)),
        Product("demo_p4", "جهاز كاشير نقطة بيع POS", "6281001004", "أنظمة نقاط البيع", "طقم", "المستودع الرئيسي", 1450.0, 2100.0, 2.0, 4.0, "SAR", "", tsDaysAgo(25), tsDaysAgo(1)),
        Product("demo_p5", "قارئ باركود لاسلكي 2D", "6281001005", "أنظمة نقاط البيع", "قطعة", "المستودع الرئيسي", 180.0, 295.0, 26.0, 8.0, "SAR", "", tsDaysAgo(20), tsDaysAgo(1)),
        Product("demo_p6", "ورق طباعة حراري 80مم", "6281001006", "مستهلكات", "كرتون", "مستودع الفرع", 95.0, 145.0, 4.0, 10.0, "SAR", "2027-06-30", tsDaysAgo(15), tsDaysAgo(0)),
    )

    val demoContacts = listOf(
        Contact("demo_c1", "شركة النور للاتصالات", "CUSTOMER", "+967 77 111 2233", "info@alnoor.co", "شارع حدة", 14500.0, 40000.0, "SAR", "2027-01-15", tsDaysAgo(60), tsDaysAgo(2)),
        Contact("demo_c2", "مؤسسة السعد التجارية", "CUSTOMER", "+966 55 987 6543", "sales@alsaad.sa", "جدة - حي النسيم", 10300.0, 30000.0, "SAR", "2027-01-05", tsDaysAgo(50), tsDaysAgo(4)),
        Contact("demo_c3", "عميل نقدي عام", "CUSTOMER", "", "", "مبيعات المعرض", 0.0, 0.0, "SAR", "", tsDaysAgo(90), tsDaysAgo(0)),
        Contact("demo_s1", "مجموعة الخليج للتقنية", "SUPPLIER", "+971 50 444 9988", "supply@gulf-tech.ae", "دبي", 12400.0, 80000.0, "SAR", "2027-01-20", tsDaysAgo(70), tsDaysAgo(3)),
        Contact("demo_s2", "دار الإمداد المكتبي", "SUPPLIER", "+967 73 555 8811", "orders@imdad.ye", "صنعاء - الزبيري", 6200.0, 25000.0, "SAR", "2027-01-10", tsDaysAgo(45), tsDaysAgo(5)),
    )

    val demoInvoices = listOf(
        Invoice(
            id = "demo_inv1", invoiceNumber = "SL-2026-101", kind = "SALE",
            contactId = "demo_c1", contactName = "شركة النور للاتصالات",
            paymentMethod = "CREDIT", currency = "SAR", exchangeRate = 140.0,
            subtotal = 10350.0, discount = 350.0, tax = 1500.0, total = 11500.0, amountPaid = 5000.0,
            status = "POSTED",
            items = listOf(InvoiceLineItem("demo_p1", "لابتوب ديل لاتيتود 5440", 3.0, 3450.0, 10350.0).toMap()),
            notes = "دفعة أولى نقدية والباقي آجل 30 يوم", createdBy = "المدير العام",
            createdAt = tsDaysAgo(1), updatedAt = tsDaysAgo(1),
        ),
        Invoice(
            id = "demo_inv2", invoiceNumber = "SL-2026-102", kind = "SALE",
            contactId = "demo_c3", contactName = "عميل نقدي عام",
            paymentMethod = "CASH", currency = "USD", exchangeRate = 530.0,
            subtotal = 1200.0, discount = 0.0, tax = 180.0, total = 1380.0, amountPaid = 1380.0,
            status = "POSTED",
            items = listOf(InvoiceLineItem("demo_p4", "جهاز كاشير نقطة بيع POS", 2.0, 600.0, 1200.0).toMap()),
            notes = "تسليم فوري من المعرض", createdBy = "موظف المبيعات",
            createdAt = tsDaysAgo(3), updatedAt = tsDaysAgo(3),
        ),
        Invoice(
            id = "demo_inv3", invoiceNumber = "PR-2026-201", kind = "PURCHASE",
            contactId = "demo_s1", contactName = "مجموعة الخليج للتقنية",
            paymentMethod = "BANK", currency = "SAR", exchangeRate = 140.0,
            subtotal = 14000.0, discount = 500.0, tax = 0.0, total = 13500.0, amountPaid = 13500.0,
            status = "POSTED",
            items = listOf(InvoiceLineItem("demo_p1", "لابتوب ديل لاتيتود 5440", 5.0, 2800.0, 14000.0).toMap()),
            notes = "توريد دفعة ديسمبر", createdBy = "محاسب مالي",
            createdAt = tsDaysAgo(5), updatedAt = tsDaysAgo(5),
        ),
        Invoice(
            id = "demo_inv4", invoiceNumber = "SL-2026-103", kind = "SALE",
            contactId = "demo_c2", contactName = "مؤسسة السعد التجارية",
            paymentMethod = "BANK", currency = "SAR", exchangeRate = 140.0,
            subtotal = 5340.0, discount = 140.0, tax = 780.0, total = 5980.0, amountPaid = 5980.0,
            status = "POSTED",
            items = listOf(InvoiceLineItem("demo_p3", "شاشة عرض 27 بوصة IPS", 6.0, 890.0, 5340.0).toMap()),
            notes = "تحويل بنكي مؤكد", createdBy = "موظف المبيعات",
            createdAt = tsDaysAgo(10), updatedAt = tsDaysAgo(10),
        ),
    )

    val demoJournals = listOf(
        JournalEntry(
            id = "demo_je1", entryNumber = "JE-1001", reference = "SL-2026-101",
            description = "إثبات مبيعات فاتورة شركة النور للاتصالات", currency = "SAR", exchangeRate = 140.0,
            totalDebit = 11500.0, totalCredit = 11500.0, entryDate = "2026-12-24", status = "POSTED",
            lines = listOf(
                JournalLine("1010", "الصندوق الرئيسي", 5000.0, 0.0).toMap(),
                JournalLine("1100", "العملاء (الذمم المدينة)", 6500.0, 0.0).toMap(),
                JournalLine("4010", "إيرادات المبيعات", 0.0, 10000.0).toMap(),
                JournalLine("2100", "ضريبة القيمة المضافة", 0.0, 1500.0).toMap(),
            ),
            createdBy = "المدير العام", createdAt = tsDaysAgo(1), updatedAt = tsDaysAgo(1),
        ),
        JournalEntry(
            id = "demo_je2", entryNumber = "JE-1002", reference = "EXP-04",
            description = "سداد إيجار المعرض والمستودع الرئيسي", currency = "SAR", exchangeRate = 140.0,
            totalDebit = 8500.0, totalCredit = 8500.0, entryDate = "2026-12-20", status = "POSTED",
            lines = listOf(
                JournalLine("5100", "مصروفات تشغيلية وإيجارات", 8500.0, 0.0).toMap(),
                JournalLine("1020", "الحساب البنكي", 0.0, 8500.0).toMap(),
            ),
            createdBy = "محاسب مالي", createdAt = tsDaysAgo(5), updatedAt = tsDaysAgo(5),
        ),
    )

    val demoVouchers = listOf(
        Voucher("demo_v1", "RCV-301", "RECEIPT", "demo_c1", "شركة النور للاتصالات", "1100", 5000.0, "SAR", 140.0, "CASH", "دفعة تحت الحساب لفاتورة SL-2026-101", "محاسب مالي", tsDaysAgo(1), tsDaysAgo(1)),
        Voucher("demo_v2", "PAY-204", "PAYMENT", "demo_s2", "دار الإمداد المكتبي", "2010", 3200.0, "SAR", 140.0, "BANK", "سداد جزء من مستحقات توريد الورق", "محاسب مالي", tsDaysAgo(4), tsDaysAgo(4)),
    )

    val demoStaff = listOf(
        StaffMember("demo_st1", "أحمد المنصور", "ahmed@almizan.app", "MANAGER", true, RolePermissions.defaultPermissions(StaffRole.MANAGER), tsDaysAgo(90), tsDaysAgo(10)),
        StaffMember("demo_st2", "سارة العلي", "sara@almizan.app", "ACCOUNTANT", true, RolePermissions.defaultPermissions(StaffRole.ACCOUNTANT), tsDaysAgo(80), tsDaysAgo(8)),
        StaffMember("demo_st3", "محمد الحمادي", "mohammed@almizan.app", "SALESPERSON", true, RolePermissions.defaultPermissions(StaffRole.SALESPERSON), tsDaysAgo(60), tsDaysAgo(5)),
        StaffMember("demo_st4", "خالد اليافعي", "khaled@almizan.app", "WAREHOUSE", true, RolePermissions.defaultPermissions(StaffRole.WAREHOUSE), tsDaysAgo(45), tsDaysAgo(2)),
    )

    val demoLogs = listOf(
        AuditLog("demo_l1", "المدير العام", "MANAGER", "إصدار فاتورة", "INVOICE", "إنشاء فاتورة بيع SL-2026-101 بمبلغ 11,500 ر.س", tsDaysAgo(1)),
        AuditLog("demo_l2", "محاسب مالي", "ACCOUNTANT", "سند قبض", "VOUCHER", "تسجيل سند قبض RCV-301 من شركة النور للاتصالات", tsDaysAgo(1)),
        AuditLog("demo_l3", "أمين مستودع", "WAREHOUSE", "تنبيه مخزون", "PRODUCT", "طابعة ليزر HP M404 وصلت تحت الحد الأدنى (3 قطع)", tsDaysAgo(2)),
    )
}
