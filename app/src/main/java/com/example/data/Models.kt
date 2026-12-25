package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class CurrencyCode(val code: String, val labelAr: String, val symbol: String) {
    YER("YER", "ريال يمني", "ر.ي"),
    SAR("SAR", "ريال سعودي", "ر.س"),
    USD("USD", "دولار أمريكي", "$");

    companion object {
        fun fromRaw(raw: String): CurrencyCode =
            entries.firstOrNull { it.name == raw } ?: SAR
    }
}

enum class StaffRole(val labelAr: String, val shortAr: String) {
    MANAGER("المدير العام", "مدير عام"),
    ACCOUNTANT("محاسب مالي", "محاسب"),
    SALESPERSON("موظف مبيعات", "مبيعات"),
    WAREHOUSE("أمين مستودع", "مستودع");

    companion object {
        fun fromRaw(raw: String): StaffRole =
            entries.firstOrNull { it.name == raw } ?: MANAGER
    }
}

enum class WorkspaceMode(val labelAr: String) {
    REAL("البيانات الفعلية"),
    DEMO("البيانات التجريبية")
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val companyName: String = "شركة الميزان للتجارة",
    val defaultCurrency: String = "SAR",
    val taxRate: Double = 15.0,
    val usdRate: Double = 530.0,
    val sarRate: Double = 140.0,
    val darkModeEnabled: Boolean = false,
    val activeRole: String = "MANAGER",
    val email: String = "",
    val displayName: String = "",
    val phone: String = "",
    val address: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val currency: CurrencyCode get() = CurrencyCode.fromRaw(defaultCurrency)
    val role: StaffRole get() = StaffRole.fromRaw(activeRole)

    fun exchangeRateFor(code: CurrencyCode): Double = when (code) {
        CurrencyCode.YER -> 1.0
        CurrencyCode.SAR -> sarRate.coerceAtLeast(1.0)
        CurrencyCode.USD -> usdRate.coerceAtLeast(1.0)
    }

    fun convertToYer(amount: Double, from: CurrencyCode, rateOverride: Double? = null): Double {
        val rate = rateOverride?.takeIf { it > 0.0 } ?: exchangeRateFor(from)
        return amount * rate
    }

    fun convertFromYer(amountYer: Double, to: CurrencyCode): Double =
        amountYer / exchangeRateFor(to)
}

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val name: String = "",
    val barcode: String = "",
    val category: String = "عام",
    val unit: String = "قطعة",
    val warehouse: String = "المستودع الرئيسي",
    val costPrice: Double = 0.0,
    val salePrice: Double = 0.0,
    val stockQty: Double = 0.0,
    val minStock: Double = 5.0,
    val currency: String = "SAR",
    val expiryDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val lowStock: Boolean get() = stockQty <= minStock
    val currencyCode: CurrencyCode get() = CurrencyCode.fromRaw(currency)
}

@Keep
@IgnoreExtraProperties
data class Contact(
    @DocumentId val id: String = "",
    val name: String = "",
    val type: String = "CUSTOMER", // CUSTOMER or SUPPLIER
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val balance: Double = 0.0, // Positive = owes us (customer) or we owe them (supplier)
    val creditLimit: Double = 0.0,
    val currency: String = "SAR",
    val dueDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val isCustomer: Boolean get() = type == "CUSTOMER"
    val currencyCode: CurrencyCode get() = CurrencyCode.fromRaw(currency)
}

@Keep
@IgnoreExtraProperties
data class InvoiceLineItem(
    val productId: String = "",
    val name: String = "",
    val qty: Double = 0.0,
    val unitPrice: Double = 0.0,
    val total: Double = 0.0,
) {
    fun toMap(): Map<String, Any> = mapOf(
        "productId" to productId,
        "name" to name,
        "qty" to qty,
        "unitPrice" to unitPrice,
        "total" to total,
    )
}

@Keep
@IgnoreExtraProperties
data class Invoice(
    @DocumentId val id: String = "",
    val invoiceNumber: String = "",
    val kind: String = "SALE", // SALE, SALE_RETURN, PURCHASE, PURCHASE_RETURN
    val contactId: String = "",
    val contactName: String = "",
    val paymentMethod: String = "CASH", // CASH, CREDIT, BANK
    val currency: String = "SAR",
    val exchangeRate: Double = 140.0,
    val subtotal: Double = 0.0,
    val discount: Double = 0.0,
    val tax: Double = 0.0,
    val total: Double = 0.0,
    val amountPaid: Double = 0.0,
    val status: String = "POSTED", // POSTED, CANCELLED
    val items: List<Map<String, Any>> = emptyList(),
    val notes: String = "",
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val currencyCode: CurrencyCode get() = CurrencyCode.fromRaw(currency)
    val cancelled: Boolean get() = status == "CANCELLED"
    val parsedItems: List<InvoiceLineItem>
        get() = items.map { m ->
            InvoiceLineItem(
                productId = m["productId"] as? String ?: "",
                name = m["name"] as? String ?: "",
                qty = (m["qty"] as? Number)?.toDouble() ?: 0.0,
                unitPrice = (m["unitPrice"] as? Number)?.toDouble() ?: 0.0,
                total = (m["total"] as? Number)?.toDouble() ?: 0.0,
            )
        }
    val remaining: Double get() = (total - amountPaid).coerceAtLeast(0.0)
}

@Keep
@IgnoreExtraProperties
data class LedgerAccount(
    @DocumentId val id: String = "",
    val code: String = "",
    val name: String = "",
    val type: String = "ASSET", // ASSET, LIABILITY, EQUITY, REVENUE, EXPENSE
    val balance: Double = 0.0,
    val currency: String = "SAR",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val typeLabelAr: String
        get() = when (type) {
            "ASSET" -> "أصول"
            "LIABILITY" -> "التزامات"
            "EQUITY" -> "حقوق ملكية"
            "REVENUE" -> "إيرادات"
            "EXPENSE" -> "مصروفات"
            else -> "أخرى"
        }
}

@Keep
@IgnoreExtraProperties
data class JournalLine(
    val accountCode: String = "",
    val accountName: String = "",
    val debit: Double = 0.0,
    val credit: Double = 0.0,
) {
    fun toMap(): Map<String, Any> = mapOf(
        "accountCode" to accountCode,
        "accountName" to accountName,
        "debit" to debit,
        "credit" to credit,
    )
}

@Keep
@IgnoreExtraProperties
data class JournalEntry(
    @DocumentId val id: String = "",
    val entryNumber: String = "",
    val reference: String = "",
    val description: String = "",
    val currency: String = "SAR",
    val exchangeRate: Double = 140.0,
    val totalDebit: Double = 0.0,
    val totalCredit: Double = 0.0,
    val entryDate: String = "",
    val status: String = "POSTED", // POSTED, REVERSED
    val lines: List<Map<String, Any>> = emptyList(),
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val reversed: Boolean get() = status == "REVERSED"
    val parsedLines: List<JournalLine>
        get() = lines.map { m ->
            JournalLine(
                accountCode = m["accountCode"] as? String ?: "",
                accountName = m["accountName"] as? String ?: "",
                debit = (m["debit"] as? Number)?.toDouble() ?: 0.0,
                credit = (m["credit"] as? Number)?.toDouble() ?: 0.0,
            )
        }
}

@Keep
@IgnoreExtraProperties
data class Voucher(
    @DocumentId val id: String = "",
    val voucherNumber: String = "",
    val kind: String = "RECEIPT", // RECEIPT, PAYMENT
    val contactId: String = "",
    val contactName: String = "",
    val accountCode: String = "",
    val amount: Double = 0.0,
    val currency: String = "SAR",
    val exchangeRate: Double = 140.0,
    val paymentMethod: String = "CASH", // CASH, BANK
    val description: String = "",
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StaffMember(
    @DocumentId val id: String = "",
    val name: String = "",
    val email: String = "",
    val role: String = "SALESPERSON",
    val active: Boolean = true,
    val permissions: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val roleEnum: StaffRole get() = StaffRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorName: String = "",
    val actorRole: String = "",
    val action: String = "",
    val entityType: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

object RolePermissions {
    fun canManageSales(role: StaffRole): Boolean =
        role == StaffRole.MANAGER || role == StaffRole.ACCOUNTANT || role == StaffRole.SALESPERSON

    fun canCancelInvoice(role: StaffRole): Boolean =
        role == StaffRole.MANAGER || role == StaffRole.ACCOUNTANT

    fun canManagePurchases(role: StaffRole): Boolean =
        role == StaffRole.MANAGER || role == StaffRole.ACCOUNTANT || role == StaffRole.WAREHOUSE

    fun canManageInventory(role: StaffRole): Boolean =
        role == StaffRole.MANAGER || role == StaffRole.WAREHOUSE || role == StaffRole.ACCOUNTANT

    fun canManageAccounting(role: StaffRole): Boolean =
        role == StaffRole.MANAGER || role == StaffRole.ACCOUNTANT

    fun canManageUsers(role: StaffRole): Boolean = role == StaffRole.MANAGER

    fun defaultPermissions(role: StaffRole): List<String> = when (role) {
        StaffRole.MANAGER -> listOf("sales", "purchases", "inventory", "accounting", "contacts", "reports", "users", "cancel")
        StaffRole.ACCOUNTANT -> listOf("sales", "purchases", "inventory", "accounting", "contacts", "reports", "cancel")
        StaffRole.SALESPERSON -> listOf("sales", "contacts")
        StaffRole.WAREHOUSE -> listOf("inventory", "purchases")
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
