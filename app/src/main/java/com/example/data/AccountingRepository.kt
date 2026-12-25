package com.example.data

import android.content.Context
import com.example.R
import com.example.util.Formatters
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class AccountingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول عبر Google للوصول إلى البيانات السحابية.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> observeSubcollection(
        collection: String,
        clazz: Class<T>,
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/$collection"
        emitAll(
            userDoc(uid).collection(collection)
                .snapshots()
                .map { snap ->
                    snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            userDoc(uid)
                .snapshots()
                .map { snap ->
                    snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeProducts(): Flow<List<Product>> = observeSubcollection("products", Product::class.java)
    fun observeContacts(): Flow<List<Contact>> = observeSubcollection("contacts", Contact::class.java)
    fun observeInvoices(): Flow<List<Invoice>> = observeSubcollection("invoices", Invoice::class.java)
    fun observeAccounts(): Flow<List<LedgerAccount>> = observeSubcollection("accounts", LedgerAccount::class.java)
    fun observeJournals(): Flow<List<JournalEntry>> = observeSubcollection("journal_entries", JournalEntry::class.java)
    fun observeVouchers(): Flow<List<Voucher>> = observeSubcollection("vouchers", Voucher::class.java)
    fun observeStaff(): Flow<List<StaffMember>> = observeSubcollection("staff_members", StaffMember::class.java)
    fun observeAuditLogs(): Flow<List<AuditLog>> = observeSubcollection("audit_logs", AuditLog::class.java)

    suspend fun ensureInitialized(email: String, displayName: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val uRef = userDoc(uid)
            path = uRef.path
            val snap = uRef.get().await()
            if (!snap.exists()) {
                val batch = db.batch()
                val profileMap = mapOf(
                    "userId" to uid,
                    "companyName" to "شركة الميزان للتجارة",
                    "defaultCurrency" to "SAR",
                    "taxRate" to 15.0,
                    "usdRate" to 530.0,
                    "sarRate" to 140.0,
                    "darkModeEnabled" to false,
                    "activeRole" to "MANAGER",
                    "email" to email.ifBlank { null },
                    "displayName" to displayName.ifBlank { null },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                batch.set(uRef, profileMap)

                // Seed empty real Chart of Accounts (balances start at 0.0 — zero fake transactions!)
                DemoSeedData.defaultChartOfAccounts.forEach { acc ->
                    val accRef = uRef.collection("accounts").document(acc.id)
                    batch.set(
                        accRef,
                        mapOf(
                            "code" to acc.code,
                            "name" to acc.name,
                            "type" to acc.type,
                            "balance" to 0.0,
                            "currency" to "SAR",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                // Default owner staff entry
                val staffRef = uRef.collection("staff_members").document("owner")
                batch.set(
                    staffRef,
                    mapOf(
                        "name" to displayName.ifBlank { "المدير العام" },
                        "email" to email.ifBlank { "owner@almizan.app" },
                        "role" to "MANAGER",
                        "active" to true,
                        "permissions" to RolePermissions.defaultPermissions(StaffRole.MANAGER),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        companyName: String,
        defaultCurrency: CurrencyCode,
        taxRate: Double,
        usdRate: Double,
        sarRate: Double,
        darkModeEnabled: Boolean,
        activeRole: StaffRole,
        phone: String,
        address: String,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val payload = mapOf(
                "companyName" to companyName.trim().take(120).ifBlank { "شركة الميزان" },
                "defaultCurrency" to defaultCurrency.code,
                "taxRate" to taxRate.coerceIn(0.0, 100.0),
                "usdRate" to usdRate.coerceAtLeast(1.0),
                "sarRate" to sarRate.coerceAtLeast(1.0),
                "darkModeEnabled" to darkModeEnabled,
                "activeRole" to activeRole.name,
                "phone" to phone.trim().take(40),
                "address" to address.trim().take(240),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleDarkMode(enabled: Boolean): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "darkModeEnabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveProduct(product: Product, actor: String, role: StaffRole): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/products"
        return try {
            val uid = requireUserId()
            val docId = product.id.ifBlank { "p_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
            val ref = userDoc(uid).collection("products").document(docId)
            path = ref.path
            val isNew = product.id.isBlank()
            val base = mutableMapOf<String, Any>(
                "name" to product.name.trim().take(150),
                "barcode" to product.barcode.trim().take(64),
                "category" to product.category.trim().take(80).ifBlank { "عام" },
                "unit" to product.unit.trim().take(40).ifBlank { "قطعة" },
                "warehouse" to product.warehouse.trim().take(80).ifBlank { "المستودع الرئيسي" },
                "costPrice" to product.costPrice.coerceAtLeast(0.0),
                "salePrice" to product.salePrice.coerceAtLeast(0.0),
                "stockQty" to product.stockQty,
                "minStock" to product.minStock.coerceAtLeast(0.0),
                "currency" to product.currencyCode.code,
                "expiryDate" to product.expiryDate.trim().take(32),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (isNew) {
                base["createdAt"] = FieldValue.serverTimestamp()
                val batch = db.batch()
                batch.set(ref, base)
                batch.set(newAuditRef(uid), auditMap(actor, role, "إضافة صنف", "PRODUCT", "إضافة ${product.name}"))
                batch.commit().await()
            } else {
                ref.update(base).await()
                addAuditLog(uid, actor, role, "تعديل صنف", "PRODUCT", "تحديث بيانات ${product.name}")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(productId: String, name: String, actor: String, role: StaffRole): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/products/$productId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("products").document(productId)
            path = ref.path
            ref.delete().await()
            addAuditLog(uid, actor, role, "حذف صنف", "PRODUCT", "حذف الصنف $name")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveContact(contact: Contact, actor: String, role: StaffRole): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/contacts"
        return try {
            val uid = requireUserId()
            val docId = contact.id.ifBlank { "c_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
            val ref = userDoc(uid).collection("contacts").document(docId)
            path = ref.path
            val isNew = contact.id.isBlank()
            val map = mutableMapOf<String, Any>(
                "name" to contact.name.trim().take(150),
                "type" to if (contact.type == "SUPPLIER") "SUPPLIER" else "CUSTOMER",
                "phone" to contact.phone.trim().take(40),
                "email" to contact.email.trim().take(160),
                "address" to contact.address.trim().take(240),
                "balance" to contact.balance,
                "creditLimit" to contact.creditLimit.coerceAtLeast(0.0),
                "currency" to contact.currencyCode.code,
                "dueDate" to contact.dueDate.trim().take(32),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (isNew) {
                map["createdAt"] = FieldValue.serverTimestamp()
                val batch = db.batch()
                batch.set(ref, map)
                val typeLabel = if (contact.isCustomer) "عميل" else "مورد"
                batch.set(newAuditRef(uid), auditMap(actor, role, "إضافة $typeLabel", "CONTACT", "إضافة ${contact.name}"))
                batch.commit().await()
            } else {
                ref.update(map).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun postInvoiceAtomic(
        invoice: Invoice,
        products: List<Product>,
        contacts: List<Contact>,
        accounts: List<LedgerAccount>,
        actor: String,
        role: StaffRole,
        profile: UserProfile,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/invoices"
        return try {
            val uid = requireUserId()
            require(invoice.parsedItems.isNotEmpty()) { "يجب إضافة صنف واحد على الأقل للفاتورة" }
            val docId = invoice.id.ifBlank { "inv_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
            val invRef = userDoc(uid).collection("invoices").document(docId)
            path = invRef.path
            val batch = db.batch()

            // 1. Write Invoice
            val invMap = mutableMapOf<String, Any>(
                "invoiceNumber" to invoice.invoiceNumber,
                "kind" to invoice.kind,
                "contactId" to invoice.contactId,
                "contactName" to invoice.contactName,
                "paymentMethod" to invoice.paymentMethod,
                "currency" to invoice.currency,
                "exchangeRate" to invoice.exchangeRate.coerceAtLeast(1.0),
                "subtotal" to invoice.subtotal.coerceAtLeast(0.0),
                "discount" to invoice.discount.coerceAtLeast(0.0),
                "tax" to invoice.tax.coerceAtLeast(0.0),
                "total" to invoice.total.coerceAtLeast(0.0),
                "amountPaid" to invoice.amountPaid.coerceAtLeast(0.0),
                "status" to "POSTED",
                "items" to invoice.items,
                "notes" to invoice.notes.take(500),
                "createdBy" to actor.take(120),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            batch.set(invRef, invMap)

            // 2. Automatically adjust inventory quantities
            val stockSign = when (invoice.kind) {
                "SALE" -> -1.0
                "SALE_RETURN" -> 1.0
                "PURCHASE" -> 1.0
                "PURCHASE_RETURN" -> -1.0
                else -> -1.0
            }
            invoice.parsedItems.forEach { line ->
                val prod = products.firstOrNull { it.id == line.productId }
                if (prod != null) {
                    val pRef = userDoc(uid).collection("products").document(prod.id)
                    batch.update(
                        pRef,
                        mapOf(
                            "stockQty" to (prod.stockQty + stockSign * line.qty),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }

            // 3. Adjust Contact balance for remaining credit amount
            val remaining = invoice.remaining
            if (remaining > 0.005 && invoice.contactId.isNotBlank()) {
                val contact = contacts.firstOrNull { it.id == invoice.contactId }
                if (contact != null) {
                    val balDelta = when (invoice.kind) {
                        "SALE", "PURCHASE" -> remaining
                        else -> -remaining
                    }
                    val cRef = userDoc(uid).collection("contacts").document(contact.id)
                    batch.update(
                        cRef,
                        mapOf(
                            "balance" to (contact.balance + balDelta),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }

            // 4. Create balanced double-entry Journal Entry (converted to base currency SAR)
            val baseAmountYer = profile.convertToYer(invoice.total, invoice.currencyCode, invoice.exchangeRate)
            val baseAmount = profile.convertFromYer(baseAmountYer, profile.currency)
            val debitCode: String
            val debitName: String
            val creditCode: String
            val creditName: String
            when (invoice.kind) {
                "SALE" -> {
                    debitCode = if (invoice.paymentMethod == "BANK") "1020" else if (invoice.paymentMethod == "CREDIT") "1100" else "1010"
                    debitName = accounts.firstOrNull { it.code == debitCode }?.name ?: "الصندوق / العملاء"
                    creditCode = "4010"
                    creditName = accounts.firstOrNull { it.code == creditCode }?.name ?: "إيرادات المبيعات"
                }
                "SALE_RETURN" -> {
                    debitCode = "4010"
                    debitName = accounts.firstOrNull { it.code == debitCode }?.name ?: "إيرادات المبيعات"
                    creditCode = if (invoice.paymentMethod == "BANK") "1020" else if (invoice.paymentMethod == "CREDIT") "1100" else "1010"
                    creditName = accounts.firstOrNull { it.code == creditCode }?.name ?: "الصندوق / العملاء"
                }
                "PURCHASE" -> {
                    debitCode = "1200"
                    debitName = accounts.firstOrNull { it.code == debitCode }?.name ?: "المخزون السلعي"
                    creditCode = if (invoice.paymentMethod == "BANK") "1020" else if (invoice.paymentMethod == "CREDIT") "2010" else "1010"
                    creditName = accounts.firstOrNull { it.code == creditCode }?.name ?: "الموردون / الصندوق"
                }
                else -> {
                    debitCode = if (invoice.paymentMethod == "BANK") "1020" else if (invoice.paymentMethod == "CREDIT") "2010" else "1010"
                    debitName = accounts.firstOrNull { it.code == debitCode }?.name ?: "الموردون / الصندوق"
                    creditCode = "1200"
                    creditName = accounts.firstOrNull { it.code == creditCode }?.name ?: "المخزون السلعي"
                }
            }

            val jeId = "je_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val jeRef = userDoc(uid).collection("journal_entries").document(jeId)
            batch.set(
                jeRef,
                mapOf(
                    "entryNumber" to "JE-${invoice.invoiceNumber}",
                    "reference" to invoice.invoiceNumber,
                    "description" to "قيد آلي للفاتورة ${invoice.invoiceNumber} — ${invoice.contactName}",
                    "currency" to profile.defaultCurrency,
                    "exchangeRate" to profile.exchangeRateFor(profile.currency),
                    "totalDebit" to baseAmount,
                    "totalCredit" to baseAmount,
                    "entryDate" to Formatters.todayIso(),
                    "status" to "POSTED",
                    "lines" to listOf(
                        JournalLine(debitCode, debitName, baseAmount, 0.0).toMap(),
                        JournalLine(creditCode, creditName, 0.0, baseAmount).toMap(),
                    ),
                    "createdBy" to actor.take(120),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            // Update Account balances safely
            accounts.firstOrNull { it.code == debitCode }?.let { acc ->
                val aRef = userDoc(uid).collection("accounts").document(acc.id)
                val delta = if (acc.type == "ASSET" || acc.type == "EXPENSE") baseAmount else -baseAmount
                batch.update(aRef, mapOf("balance" to acc.balance + delta, "updatedAt" to FieldValue.serverTimestamp()))
            }
            accounts.firstOrNull { it.code == creditCode }?.let { acc ->
                val aRef = userDoc(uid).collection("accounts").document(acc.id)
                val delta = if (acc.type == "LIABILITY" || acc.type == "EQUITY" || acc.type == "REVENUE") baseAmount else -baseAmount
                batch.update(aRef, mapOf("balance" to acc.balance + delta, "updatedAt" to FieldValue.serverTimestamp()))
            }

            // 5. Audit Log
            batch.set(
                newAuditRef(uid),
                auditMap(
                    actor,
                    role,
                    "ترحيل فاتورة",
                    "INVOICE",
                    "${invoice.invoiceNumber} — ${Formatters.money(invoice.total, invoice.currencyCode.symbol)}"
                )
            )

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelInvoice(
        invoice: Invoice,
        products: List<Product>,
        actor: String,
        role: StaffRole,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/invoices/${invoice.id}"
        return try {
            val uid = requireUserId()
            require(RolePermissions.canCancelInvoice(role)) { "صلاحية إلغاء الفواتير مقتصرة على المدير العام والمحاسب" }
            require(!invoice.cancelled) { "الفاتورة ملغاة مسبقًا" }
            val ref = userDoc(uid).collection("invoices").document(invoice.id)
            path = ref.path
            val batch = db.batch()
            batch.update(
                ref,
                mapOf(
                    "status" to "CANCELLED",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            // Restore stock
            val restoreSign = when (invoice.kind) {
                "SALE", "PURCHASE_RETURN" -> 1.0
                else -> -1.0
            }
            invoice.parsedItems.forEach { line ->
                val prod = products.firstOrNull { it.id == line.productId }
                if (prod != null) {
                    batch.update(
                        userDoc(uid).collection("products").document(prod.id),
                        mapOf(
                            "stockQty" to (prod.stockQty + restoreSign * line.qty),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }
            batch.set(
                newAuditRef(uid),
                auditMap(actor, role, "إلغاء فاتورة", "INVOICE", "إلغاء الفاتورة ${invoice.invoiceNumber} وإعادة المخزون")
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun postVoucherAtomic(
        voucher: Voucher,
        contacts: List<Contact>,
        accounts: List<LedgerAccount>,
        actor: String,
        role: StaffRole,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/vouchers"
        return try {
            val uid = requireUserId()
            require(voucher.amount > 0.0) { "المبلغ يجب أن يكون أكبر من صفر" }
            val vId = voucher.id.ifBlank { "v_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
            val vRef = userDoc(uid).collection("vouchers").document(vId)
            path = vRef.path
            val batch = db.batch()

            batch.set(
                vRef,
                mapOf(
                    "voucherNumber" to voucher.voucherNumber,
                    "kind" to voucher.kind,
                    "contactId" to voucher.contactId,
                    "contactName" to voucher.contactName,
                    "accountCode" to voucher.accountCode,
                    "amount" to voucher.amount,
                    "currency" to voucher.currency,
                    "exchangeRate" to voucher.exchangeRate.coerceAtLeast(1.0),
                    "paymentMethod" to voucher.paymentMethod,
                    "description" to voucher.description.take(400),
                    "createdBy" to actor.take(120),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            // Update Contact balance
            contacts.firstOrNull { it.id == voucher.contactId }?.let { c ->
                batch.update(
                    userDoc(uid).collection("contacts").document(c.id),
                    mapOf(
                        "balance" to (c.balance - voucher.amount),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            // Journal Entry for Voucher
            val cashCode = if (voucher.paymentMethod == "BANK") "1020" else "1010"
            val cashName = accounts.firstOrNull { it.code == cashCode }?.name ?: "الصندوق"
            val counterName = accounts.firstOrNull { it.code == voucher.accountCode }?.name ?: "الذمم"
            val lines = if (voucher.kind == "RECEIPT") {
                listOf(
                    JournalLine(cashCode, cashName, voucher.amount, 0.0).toMap(),
                    JournalLine(voucher.accountCode, counterName, 0.0, voucher.amount).toMap(),
                )
            } else {
                listOf(
                    JournalLine(voucher.accountCode, counterName, voucher.amount, 0.0).toMap(),
                    JournalLine(cashCode, cashName, 0.0, voucher.amount).toMap(),
                )
            }
            val jeId = "je_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            batch.set(
                userDoc(uid).collection("journal_entries").document(jeId),
                mapOf(
                    "entryNumber" to "JE-${voucher.voucherNumber}",
                    "reference" to voucher.voucherNumber,
                    "description" to voucher.description.ifBlank { if (voucher.kind == "RECEIPT") "سند قبض" else "سند صرف" },
                    "currency" to voucher.currency,
                    "exchangeRate" to voucher.exchangeRate.coerceAtLeast(1.0),
                    "totalDebit" to voucher.amount,
                    "totalCredit" to voucher.amount,
                    "entryDate" to Formatters.todayIso(),
                    "status" to "POSTED",
                    "lines" to lines,
                    "createdBy" to actor.take(120),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            // Update cash account
            accounts.firstOrNull { it.code == cashCode }?.let { acc ->
                val delta = if (voucher.kind == "RECEIPT") voucher.amount else -voucher.amount
                batch.update(
                    userDoc(uid).collection("accounts").document(acc.id),
                    mapOf("balance" to acc.balance + delta, "updatedAt" to FieldValue.serverTimestamp())
                )
            }

            val label = if (voucher.kind == "RECEIPT") "سند قبض" else "سند صرف"
            batch.set(newAuditRef(uid), auditMap(actor, role, label, "VOUCHER", "${voucher.voucherNumber} — ${voucher.contactName} (${voucher.amount})"))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun postManualJournal(
        entryNumber: String,
        reference: String,
        description: String,
        currency: CurrencyCode,
        exchangeRate: Double,
        lines: List<JournalLine>,
        accounts: List<LedgerAccount>,
        actor: String,
        role: StaffRole,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/journal_entries"
        return try {
            val uid = requireUserId()
            require(lines.size >= 2) { "يجب أن يحتوي القيد على طرفين على الأقل" }
            val debit = lines.sumOf { it.debit }
            val credit = lines.sumOf { it.credit }
            require(kotlin.math.abs(debit - credit) <= 0.01 && debit > 0.0) {
                "القيد غير متوازن! يجب أن يتساوى إجمالي المدين مع الدائن"
            }
            val jeId = "je_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val ref = userDoc(uid).collection("journal_entries").document(jeId)
            path = ref.path
            val batch = db.batch()
            batch.set(
                ref,
                mapOf(
                    "entryNumber" to entryNumber,
                    "reference" to reference.take(80),
                    "description" to description.trim().take(400),
                    "currency" to currency.code,
                    "exchangeRate" to exchangeRate.coerceAtLeast(1.0),
                    "totalDebit" to debit,
                    "totalCredit" to credit,
                    "entryDate" to Formatters.todayIso(),
                    "status" to "POSTED",
                    "lines" to lines.map { it.toMap() },
                    "createdBy" to actor.take(120),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            lines.forEach { line ->
                accounts.firstOrNull { it.code == line.accountCode }?.let { acc ->
                    val net = if (acc.type == "ASSET" || acc.type == "EXPENSE") {
                        line.debit - line.credit
                    } else {
                        line.credit - line.debit
                    }
                    batch.update(
                        userDoc(uid).collection("accounts").document(acc.id),
                        mapOf("balance" to acc.balance + net, "updatedAt" to FieldValue.serverTimestamp())
                    )
                }
            }
            batch.set(newAuditRef(uid), auditMap(actor, role, "قيد يومية", "JOURNAL", "$entryNumber — $description"))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveStaffMember(member: StaffMember, actor: String, role: StaffRole): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/staff_members"
        return try {
            val uid = requireUserId()
            val id = member.id.ifBlank { "st_${UUID.randomUUID().toString().replace("-", "").take(12)}" }
            val ref = userDoc(uid).collection("staff_members").document(id)
            path = ref.path
            val data = mutableMapOf<String, Any>(
                "name" to member.name.trim().take(120),
                "email" to member.email.trim().take(160),
                "role" to member.role,
                "active" to member.active,
                "permissions" to member.permissions.take(20),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (member.id.isBlank()) {
                data["createdAt"] = FieldValue.serverTimestamp()
                val batch = db.batch()
                batch.set(ref, data)
                batch.set(newAuditRef(uid), auditMap(actor, role, "إضافة مستخدم", "STAFF", "إضافة ${member.name} (${member.roleEnum.labelAr})"))
                batch.commit().await()
            } else {
                ref.update(data).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun newAuditRef(uid: String) =
        userDoc(uid).collection("audit_logs")
            .document("log_${UUID.randomUUID().toString().replace("-", "").take(16)}")

    private fun auditMap(actor: String, role: StaffRole, action: String, entityType: String, summary: String): Map<String, Any> =
        mapOf(
            "actorName" to actor.take(120).ifBlank { "المستخدم" },
            "actorRole" to role.name,
            "action" to action.take(80),
            "entityType" to entityType.take(60),
            "summary" to summary.take(400),
            "createdAt" to FieldValue.serverTimestamp(),
        )

    private suspend fun addAuditLog(uid: String, actor: String, role: StaffRole, action: String, entityType: String, summary: String) {
        newAuditRef(uid).set(auditMap(actor, role, action, entityType, summary)).await()
    }
}
