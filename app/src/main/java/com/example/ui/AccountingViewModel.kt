package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccountingRepository
import com.example.data.AuditLog
import com.example.data.Contact
import com.example.data.CurrencyCode
import com.example.data.DemoSeedData
import com.example.data.Invoice
import com.example.data.JournalEntry
import com.example.data.JournalLine
import com.example.data.LedgerAccount
import com.example.data.Product
import com.example.data.RolePermissions
import com.example.data.StaffMember
import com.example.data.StaffRole
import com.example.data.UserProfile
import com.example.data.Voucher
import com.example.data.WorkspaceMode
import com.example.util.Formatters
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class DashboardMetrics(
    val totalSales: Double = 0.0,
    val totalPurchases: Double = 0.0,
    val totalExpenses: Double = 0.0,
    val netProfit: Double = 0.0,
    val cashBalance: Double = 0.0,
    val bankBalance: Double = 0.0,
    val customerDebts: Double = 0.0,
    val supplierDebts: Double = 0.0,
    val lowStockCount: Int = 0,
)

data class AccountingUiState(
    val mode: WorkspaceMode = WorkspaceMode.REAL,
    val profile: UserProfile = UserProfile(),
    val products: List<Product> = emptyList(),
    val contacts: List<Contact> = emptyList(),
    val invoices: List<Invoice> = emptyList(),
    val accounts: List<LedgerAccount> = emptyList(),
    val journals: List<JournalEntry> = emptyList(),
    val vouchers: List<Voucher> = emptyList(),
    val staff: List<StaffMember> = emptyList(),
    val auditLogs: List<AuditLog> = emptyList(),
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val message: String? = null,
    val error: String? = null,
) {
    val activeRole: StaffRole get() = profile.role
    val currency: CurrencyCode get() = profile.currency
    val lowStockProducts: List<Product> get() = products.filter { it.lowStock }

    fun toBase(amount: Double, from: CurrencyCode, rateOverride: Double? = null): Double {
        val yer = profile.convertToYer(amount, from, rateOverride)
        return profile.convertFromYer(yer, profile.currency)
    }

    val metrics: DashboardMetrics
        get() {
            val activeInvoices = invoices.filter { !it.cancelled }
            val sales = activeInvoices.sumOf {
                when (it.kind) {
                    "SALE" -> toBase(it.total, it.currencyCode, it.exchangeRate)
                    "SALE_RETURN" -> -toBase(it.total, it.currencyCode, it.exchangeRate)
                    else -> 0.0
                }
            }
            val purchases = activeInvoices.sumOf {
                when (it.kind) {
                    "PURCHASE" -> toBase(it.total, it.currencyCode, it.exchangeRate)
                    "PURCHASE_RETURN" -> -toBase(it.total, it.currencyCode, it.exchangeRate)
                    else -> 0.0
                }
            }
            val cashBal = accounts.firstOrNull { it.code == "1010" }?.balance ?: 0.0
            val bankBal = accounts.firstOrNull { it.code == "1020" }?.balance ?: 0.0
            val expBal = accounts.filter { it.type == "EXPENSE" && it.code != "5010" }.sumOf { it.balance }
            val custDebts = contacts.filter { it.isCustomer && it.balance > 0 }.sumOf {
                toBase(it.balance, it.currencyCode)
            }
            val suppDebts = contacts.filter { !it.isCustomer && it.balance > 0 }.sumOf {
                toBase(it.balance, it.currencyCode)
            }
            val netProfit = sales - purchases - expBal
            return DashboardMetrics(
                totalSales = sales,
                totalPurchases = purchases,
                totalExpenses = expBal,
                netProfit = netProfit,
                cashBalance = cashBal,
                bankBalance = bankBal,
                customerDebts = custDebts,
                supplierDebts = suppDebts,
                lowStockCount = lowStockProducts.size,
            )
        }
}

class AccountingViewModel(
    private val repository: AccountingRepository?,
    private val currentUserId: String,
    private val userEmail: String,
    private val userDisplayName: String,
    initialMode: WorkspaceMode = if (repository == null) WorkspaceMode.DEMO else WorkspaceMode.REAL,
) : ViewModel() {

    private val _mode = MutableStateFlow(initialMode)
    private val _isSaving = MutableStateFlow(false)
    private val _message = MutableStateFlow<String?>(null)
    private val _error = MutableStateFlow<String?>(null)
    private val _localDarkMode = MutableStateFlow<Boolean?>(null)

    // Separate Demo Workspace state — completely isolated from Firestore!
    private val _demoProfile = MutableStateFlow(DemoSeedData.demoProfile)
    private val _demoProducts = MutableStateFlow(DemoSeedData.demoProducts)
    private val _demoContacts = MutableStateFlow(DemoSeedData.demoContacts)
    private val _demoInvoices = MutableStateFlow(DemoSeedData.demoInvoices)
    private val _demoAccounts = MutableStateFlow(DemoSeedData.defaultChartOfAccounts)
    private val _demoJournals = MutableStateFlow(DemoSeedData.demoJournals)
    private val _demoVouchers = MutableStateFlow(DemoSeedData.demoVouchers)
    private val _demoStaff = MutableStateFlow(DemoSeedData.demoStaff)
    private val _demoLogs = MutableStateFlow(DemoSeedData.demoLogs)

    private fun <T> safeFlow(flow: kotlinx.coroutines.flow.Flow<T>, fallback: T) =
        flow.catch { err ->
            val fsErr = generateSequence(err) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && err is CancellationException) throw err
            _error.value = fsErr?.localizedMessage ?: "تعذّر مزامنة بعض البيانات السحابية"
            emit(fallback)
        }

    private val realCoreFlow = if (repository != null) {
        combine(
            safeFlow(repository.observeProfile(), null),
            safeFlow(repository.observeProducts(), emptyList()),
            safeFlow(repository.observeContacts(), emptyList()),
            safeFlow(repository.observeInvoices(), emptyList()),
            safeFlow(repository.observeAccounts(), emptyList()),
        ) { profile, products, contacts, invoices, accounts ->
            RealCoreSnapshot(profile, products, contacts, invoices, accounts)
        }
    } else {
        kotlinx.coroutines.flow.flowOf(
            RealCoreSnapshot(null, emptyList(), emptyList(), emptyList(), emptyList())
        )
    }

    private val realSecondaryFlow = if (repository != null) {
        combine(
            safeFlow(repository.observeJournals(), emptyList()),
            safeFlow(repository.observeVouchers(), emptyList()),
            safeFlow(repository.observeStaff(), emptyList()),
            safeFlow(repository.observeAuditLogs(), emptyList()),
        ) { journals, vouchers, staff, logs ->
            RealSecondarySnapshot(journals, vouchers, staff, logs)
        }
    } else {
        kotlinx.coroutines.flow.flowOf(
            RealSecondarySnapshot(emptyList(), emptyList(), emptyList(), emptyList())
        )
    }

    private val demoCoreFlow = combine(
        _demoProfile, _demoProducts, _demoContacts, _demoInvoices, _demoAccounts
    ) { profile, products, contacts, invoices, accounts ->
        RealCoreSnapshot(profile, products, contacts, invoices, accounts)
    }

    private val demoSecondaryFlow = combine(
        _demoJournals, _demoVouchers, _demoStaff, _demoLogs
    ) { journals, vouchers, staff, logs ->
        RealSecondarySnapshot(journals, vouchers, staff, logs)
    }

    private val uiMetaFlow = combine(
        _mode, _isSaving, _message, _error, _localDarkMode
    ) { mode, saving, msg, err, darkOverride ->
        UiMeta(mode, saving, msg, err, darkOverride)
    }

    val uiState: StateFlow<AccountingUiState> = combine(
        realCoreFlow,
        realSecondaryFlow,
        demoCoreFlow,
        demoSecondaryFlow,
        uiMetaFlow,
    ) { rCore, rSec, dCore, dSec, meta ->
        val isDemo = meta.mode == WorkspaceMode.DEMO
        val core = if (isDemo) dCore else rCore
        val sec = if (isDemo) dSec else rSec
        val baseProfile = core.profile ?: UserProfile(
            userId = currentUserId,
            email = userEmail,
            displayName = userDisplayName,
        )
        val effectiveProfile = meta.darkOverride?.let { baseProfile.copy(darkModeEnabled = it) } ?: baseProfile
        AccountingUiState(
            mode = meta.mode,
            profile = effectiveProfile,
            products = core.products.sortedBy { it.name },
            contacts = core.contacts.sortedBy { it.name },
            invoices = core.invoices.sortedByDescending { it.createdAt ?: Timestamp(0, 0) },
            accounts = core.accounts.sortedBy { it.code },
            journals = sec.journals.sortedByDescending { it.createdAt ?: Timestamp(0, 0) },
            vouchers = sec.vouchers.sortedByDescending { it.createdAt ?: Timestamp(0, 0) },
            staff = sec.staff,
            auditLogs = sec.logs.sortedByDescending { it.createdAt ?: Timestamp(0, 0) },
            isLoading = false,
            isSaving = meta.saving,
            message = meta.message,
            error = meta.error,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = AccountingUiState(isLoading = true),
    )

    init {
        if (repository != null) {
            viewModelScope.launch {
                repository.ensureInitialized(userEmail, userDisplayName)
                    .onFailure { _error.value = it.localizedMessage ?: "تعذّر تهيئة حساب الشركة" }
            }
        }
    }

    fun clearFeedback() {
        _message.value = null
        _error.value = null
    }

    fun switchMode(newMode: WorkspaceMode) {
        if (newMode == WorkspaceMode.REAL && repository == null) {
            _error.value = "للوصول إلى البيانات السحابية الفعلية، يرجى تسجيل الخروج والدخول عبر Google"
            return
        }
        _mode.value = newMode
        _message.value = if (newMode == WorkspaceMode.DEMO) {
            "تم التبديل إلى البيانات التجريبية المنفصلة — لن تتأثر بياناتك الفعلية"
        } else {
            "تم العودة إلى السحابة الفعلية المتزامنة"
        }
    }

    fun toggleDarkMode() {
        val next = !uiState.value.profile.darkModeEnabled
        _localDarkMode.value = next
        if (_mode.value == WorkspaceMode.DEMO || repository == null) {
            _demoProfile.update { it.copy(darkModeEnabled = next) }
        } else {
            viewModelScope.launch {
                repository.toggleDarkMode(next)
            }
        }
    }

    fun saveSettings(
        companyName: String,
        currency: CurrencyCode,
        taxRate: Double,
        usdRate: Double,
        sarRate: Double,
        role: StaffRole,
        phone: String,
        address: String,
    ) {
        if (_isSaving.value) return
        if (_mode.value == WorkspaceMode.DEMO) {
            _demoProfile.update {
                it.copy(
                    companyName = companyName.ifBlank { it.companyName },
                    defaultCurrency = currency.code,
                    taxRate = taxRate.coerceIn(0.0, 100.0),
                    usdRate = usdRate.coerceAtLeast(1.0),
                    sarRate = sarRate.coerceAtLeast(1.0),
                    activeRole = role.name,
                    phone = phone,
                    address = address,
                )
            }
            _message.value = "تم تحديث الإعدادات في الوضع التجريبي"
            return
        }
        val repo = repository ?: return
        viewModelScope.launch {
            _isSaving.value = true
            repo.updateProfile(
                companyName = companyName,
                defaultCurrency = currency,
                taxRate = taxRate,
                usdRate = usdRate,
                sarRate = sarRate,
                darkModeEnabled = uiState.value.profile.darkModeEnabled,
                activeRole = role,
                phone = phone,
                address = address,
            ).onSuccess {
                _message.value = "تم حفظ الإعدادات وأسعار الصرف بنجاح"
            }.onFailure {
                _error.value = it.localizedMessage ?: "تعذّر حفظ الإعدادات"
            }
            _isSaving.value = false
        }
    }

    fun saveProduct(product: Product) {
        if (_isSaving.value) return
        val s = uiState.value
        if (!RolePermissions.canManageInventory(s.activeRole)) {
            _error.value = "لا تملك صلاحية تعديل المخزون (${s.activeRole.labelAr})"
            return
        }
        if (product.name.isBlank()) {
            _error.value = "يرجى إدخال اسم المنتج"
            return
        }
        if (_mode.value == WorkspaceMode.DEMO) {
            val id = product.id.ifBlank { "demo_p_${UUID.randomUUID().toString().take(8)}" }
            val updated = product.copy(id = id, updatedAt = Timestamp.now(), createdAt = product.createdAt ?: Timestamp.now())
            _demoProducts.update { list ->
                if (list.any { it.id == id }) list.map { if (it.id == id) updated else it } else list + updated
            }
            _demoLogs.update { listOf(AuditLog("l_${UUID.randomUUID()}", s.activeRole.labelAr, s.activeRole.name, "حفظ صنف", "PRODUCT", "تحديث ${updated.name}", Timestamp.now())) + it }
            _message.value = "تم حفظ الصنف في الوضع التجريبي"
            return
        }
        val repo = repository ?: return
        viewModelScope.launch {
            _isSaving.value = true
            repo.saveProduct(product, userDisplayName.ifBlank { s.activeRole.labelAr }, s.activeRole)
                .onSuccess { _message.value = "تم حفظ الصنف ومزامنته سحابيًا" }
                .onFailure { _error.value = it.localizedMessage ?: "تعذّر حفظ الصنف" }
            _isSaving.value = false
        }
    }

    fun deleteProduct(product: Product) {
        val s = uiState.value
        if (!RolePermissions.canManageInventory(s.activeRole)) {
            _error.value = "صلاحية غير كافية لحذف الصنف"
            return
        }
        if (_mode.value == WorkspaceMode.DEMO) {
            _demoProducts.update { list -> list.filterNot { it.id == product.id } }
            _message.value = "تم حذف الصنف تجريبيًا"
            return
        }
        val repo = repository ?: return
        viewModelScope.launch {
            repo.deleteProduct(product.id, product.name, userDisplayName.ifBlank { s.activeRole.labelAr }, s.activeRole)
                .onSuccess { _message.value = "تم حذف الصنف" }
                .onFailure { _error.value = it.localizedMessage ?: "تعذّر حذف الصنف" }
        }
    }

    fun saveContact(contact: Contact) {
        if (_isSaving.value) return
        val s = uiState.value
        if (contact.name.isBlank()) {
            _error.value = "يرجى إدخال اسم العميل أو المورد"
            return
        }
        if (_mode.value == WorkspaceMode.DEMO) {
            val id = contact.id.ifBlank { "demo_c_${UUID.randomUUID().toString().take(8)}" }
            val updated = contact.copy(id = id, updatedAt = Timestamp.now(), createdAt = contact.createdAt ?: Timestamp.now())
            _demoContacts.update { list ->
                if (list.any { it.id == id }) list.map { if (it.id == id) updated else it } else list + updated
            }
            _message.value = "تم حفظ الحساب في الوضع التجريبي"
            return
        }
        val repo = repository ?: return
        viewModelScope.launch {
            _isSaving.value = true
            repo.saveContact(contact, userDisplayName.ifBlank { s.activeRole.labelAr }, s.activeRole)
                .onSuccess { _message.value = "تم حفظ الحساب بنجاح" }
                .onFailure { _error.value = it.localizedMessage ?: "تعذّر حفظ الحساب" }
            _isSaving.value = false
        }
    }

    fun postInvoice(invoice: Invoice) {
        if (_isSaving.value) return
        val s = uiState.value
        val allowed = if (invoice.kind.startsWith("SALE")) {
            RolePermissions.canManageSales(s.activeRole)
        } else {
            RolePermissions.canManagePurchases(s.activeRole)
        }
        if (!allowed) {
            _error.value = "لا تملك صلاحية تنفيذ هذه العملية (${s.activeRole.labelAr})"
            return
        }
        if (invoice.parsedItems.isEmpty()) {
            _error.value = "أضف منتجًا واحدًا على الأقل للفاتورة"
            return
        }
        if (_mode.value == WorkspaceMode.DEMO) {
            val id = "demo_inv_${UUID.randomUUID().toString().take(8)}"
            val posted = invoice.copy(id = id, createdAt = Timestamp.now(), updatedAt = Timestamp.now(), status = "POSTED")
            _demoInvoices.update { listOf(posted) + it }
            val stockSign = when (invoice.kind) {
                "SALE", "PURCHASE_RETURN" -> -1.0
                else -> 1.0
            }
            _demoProducts.update { products ->
                products.map { p ->
                    val qtyDelta = posted.parsedItems.filter { it.productId == p.id }.sumOf { it.qty }
                    if (qtyDelta > 0) p.copy(stockQty = p.stockQty + stockSign * qtyDelta) else p
                }
            }
            if (posted.remaining > 0.005) {
                _demoContacts.update { contacts ->
                    contacts.map { c ->
                        if (c.id == posted.contactId) {
                            val d = if (posted.kind == "SALE" || posted.kind == "PURCHASE") posted.remaining else -posted.remaining
                            c.copy(balance = c.balance + d)
                        } else c
                    }
                }
            }
            val cashCode = if (posted.paymentMethod == "BANK") "1020" else "1010"
            val baseTotal = s.toBase(posted.total, posted.currencyCode, posted.exchangeRate)
            _demoAccounts.update { accs ->
                accs.map { a ->
                    when {
                        posted.kind == "SALE" && posted.paymentMethod != "CREDIT" && a.code == cashCode -> a.copy(balance = a.balance + baseTotal)
                        posted.kind == "SALE" && a.code == "4010" -> a.copy(balance = a.balance + baseTotal)
                        posted.kind == "PURCHASE" && posted.paymentMethod != "CREDIT" && a.code == cashCode -> a.copy(balance = a.balance - baseTotal)
                        else -> a
                    }
                }
            }
            _demoLogs.update {
                listOf(AuditLog("l_${UUID.randomUUID()}", s.activeRole.labelAr, s.activeRole.name, "ترحيل فاتورة", "INVOICE", "${posted.invoiceNumber} بمبلغ ${Formatters.money(posted.total, posted.currencyCode.symbol)}", Timestamp.now())) + it
            }
            _message.value = "تم ترحيل الفاتورة وتحديث المخزون والقيد الآلي (تجريبي)"
            return
        }
        val repo = repository ?: return
        viewModelScope.launch {
            _isSaving.value = true
            repo.postInvoiceAtomic(
                invoice = invoice,
                products = s.products,
                contacts = s.contacts,
                accounts = s.accounts,
                actor = userDisplayName.ifBlank { s.activeRole.labelAr },
                role = s.activeRole,
                profile = s.profile,
            ).onSuccess {
                _message.value = "تم ترحيل الفاتورة وتحديث المخزون والقيد المحاسبي آليًا"
            }.onFailure {
                _error.value = it.localizedMessage ?: "تعذّر ترحيل الفاتورة"
            }
            _isSaving.value = false
        }
    }

    fun cancelInvoice(invoice: Invoice) {
        if (_isSaving.value) return
        val s = uiState.value
        if (!RolePermissions.canCancelInvoice(s.activeRole)) {
            _error.value = "إلغاء الفواتير مقتصر على المدير العام والمحاسب"
            return
        }
        if (_mode.value == WorkspaceMode.DEMO) {
            _demoInvoices.update { list -> list.map { if (it.id == invoice.id) it.copy(status = "CANCELLED") else it } }
            _message.value = "تم إلغاء الفاتورة في الوضع التجريبي"
            return
        }
        val repo = repository ?: return
        viewModelScope.launch {
            _isSaving.value = true
            repo.cancelInvoice(invoice, s.products, userDisplayName.ifBlank { s.activeRole.labelAr }, s.activeRole)
                .onSuccess { _message.value = "تم إلغاء الفاتورة وإعادة الكميات للمخزون" }
                .onFailure { _error.value = it.localizedMessage ?: "تعذّر إلغاء الفاتورة" }
            _isSaving.value = false
        }
    }

    fun postVoucher(voucher: Voucher) {
        if (_isSaving.value) return
        val s = uiState.value
        if (!RolePermissions.canManageAccounting(s.activeRole)) {
            _error.value = "صلاحية السندات للمدير والمحاسب فقط"
            return
        }
        if (_mode.value == WorkspaceMode.DEMO) {
            val id = "demo_v_${UUID.randomUUID().toString().take(8)}"
            _demoVouchers.update { listOf(voucher.copy(id = id, createdAt = Timestamp.now())) + it }
            _demoContacts.update { list -> list.map { if (it.id == voucher.contactId) it.copy(balance = (it.balance - voucher.amount).coerceAtLeast(0.0)) else it } }
            val cashCode = if (voucher.paymentMethod == "BANK") "1020" else "1010"
            _demoAccounts.update { accs ->
                accs.map { a ->
                    if (a.code == cashCode) {
                        val delta = if (voucher.kind == "RECEIPT") voucher.amount else -voucher.amount
                        a.copy(balance = a.balance + delta)
                    } else a
                }
            }
            _message.value = "تم ترحيل السند في الوضع التجريبي"
            return
        }
        val repo = repository ?: return
        viewModelScope.launch {
            _isSaving.value = true
            repo.postVoucherAtomic(voucher, s.contacts, s.accounts, userDisplayName.ifBlank { s.activeRole.labelAr }, s.activeRole)
                .onSuccess { _message.value = "تم تسجيل السند وتحديث الرصيد والقيد المحاسبي" }
                .onFailure { _error.value = it.localizedMessage ?: "تعذّر تسجيل السند" }
            _isSaving.value = false
        }
    }

    fun postManualJournal(
        description: String,
        reference: String,
        currency: CurrencyCode,
        lines: List<JournalLine>,
    ) {
        if (_isSaving.value) return
        val s = uiState.value
        if (!RolePermissions.canManageAccounting(s.activeRole)) {
            _error.value = "صلاحية القيود اليومية للمدير والمحاسب فقط"
            return
        }
        val debit = lines.sumOf { it.debit }
        val credit = lines.sumOf { it.credit }
        if (debit <= 0.0 || kotlin.math.abs(debit - credit) > 0.01) {
            _error.value = "القيد غير متوازن: المدين (${Formatters.number(debit)}) لا يساوي الدائن (${Formatters.number(credit)})"
            return
        }
        val entryNo = "JE-${(1000..9999).random()}"
        val rate = s.profile.exchangeRateFor(currency)
        if (_mode.value == WorkspaceMode.DEMO) {
            val je = JournalEntry(
                id = "demo_je_${UUID.randomUUID().toString().take(8)}",
                entryNumber = entryNo,
                reference = reference,
                description = description,
                currency = currency.code,
                exchangeRate = rate,
                totalDebit = debit,
                totalCredit = credit,
                entryDate = Formatters.todayIso(),
                status = "POSTED",
                lines = lines.map { it.toMap() },
                createdBy = s.activeRole.labelAr,
                createdAt = Timestamp.now(),
            )
            _demoJournals.update { listOf(je) + it }
            _message.value = "تم ترحيل القيد المتوازن في الوضع التجريبي"
            return
        }
        val repo = repository ?: return
        viewModelScope.launch {
            _isSaving.value = true
            repo.postManualJournal(
                entryNumber = entryNo,
                reference = reference,
                description = description,
                currency = currency,
                exchangeRate = rate,
                lines = lines,
                accounts = s.accounts,
                actor = userDisplayName.ifBlank { s.activeRole.labelAr },
                role = s.activeRole,
            ).onSuccess {
                _message.value = "تم ترحيل القيد المزدوج المتوازن بنجاح"
            }.onFailure {
                _error.value = it.localizedMessage ?: "تعذّر ترحيل القيد"
            }
            _isSaving.value = false
        }
    }

    fun saveStaff(member: StaffMember) {
        if (_isSaving.value) return
        val s = uiState.value
        if (!RolePermissions.canManageUsers(s.activeRole)) {
            _error.value = "إدارة المستخدمين مقتصرة على المدير العام"
            return
        }
        if (_mode.value == WorkspaceMode.DEMO) {
            val id = member.id.ifBlank { "demo_st_${UUID.randomUUID().toString().take(6)}" }
            val updated = member.copy(id = id, permissions = RolePermissions.defaultPermissions(member.roleEnum))
            _demoStaff.update { list ->
                if (list.any { it.id == id }) list.map { if (it.id == id) updated else it } else list + updated
            }
            _message.value = "تم حفظ صلاحيات المستخدم تجريبيًا"
            return
        }
        val repo = repository ?: return
        viewModelScope.launch {
            _isSaving.value = true
            repo.saveStaffMember(
                member.copy(permissions = RolePermissions.defaultPermissions(member.roleEnum)),
                userDisplayName.ifBlank { s.activeRole.labelAr },
                s.activeRole,
            ).onSuccess {
                _message.value = "تم تحديث المستخدم والصلاحيات بنجاح"
            }.onFailure {
                _error.value = it.localizedMessage ?: "تعذّر حفظ المستخدم"
            }
            _isSaving.value = false
        }
    }

    private data class RealCoreSnapshot(
        val profile: UserProfile?,
        val products: List<Product>,
        val contacts: List<Contact>,
        val invoices: List<Invoice>,
        val accounts: List<LedgerAccount>,
    )

    private data class RealSecondarySnapshot(
        val journals: List<JournalEntry>,
        val vouchers: List<Voucher>,
        val staff: List<StaffMember>,
        val logs: List<AuditLog>,
    )

    private data class UiMeta(
        val mode: WorkspaceMode,
        val saving: Boolean,
        val message: String?,
        val error: String?,
        val darkOverride: Boolean?,
    )
}
