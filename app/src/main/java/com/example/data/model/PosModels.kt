package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole(val key: String, val label: String) {
    ADMIN("admin", "Admin / Pemilik"),
    KASIR("kasir", "Kasir");

    companion object {
        fun fromKey(raw: String?): UserRole =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: ADMIN
    }
}

enum class PaymentMethod(val key: String, val label: String) {
    CASH("cash", "Tunai"),
    QRIS("qris", "QRIS"),
    TRANSFER("transfer", "Transfer"),
    CREDIT("credit", "Piutang / Tempo");

    companion object {
        fun fromKey(raw: String?): PaymentMethod =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: CASH
    }
}

enum class SaleStatus(val key: String, val label: String) {
    PAID("paid", "Lunas"),
    CREDIT("credit", "Piutang"),
    VOID("void", "Void");

    companion object {
        fun fromKey(raw: String?): SaleStatus =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: PAID
    }
}

enum class ShiftStatus(val key: String, val label: String) {
    OPEN("open", "Aktif"),
    CLOSED("closed", "Ditutup");

    companion object {
        fun fromKey(raw: String?): ShiftStatus =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: OPEN
    }
}

enum class ReceivableStatus(val key: String, val label: String) {
    OPEN("open", "Belum Lunas"),
    PARTIAL("partial", "Cicilan"),
    PAID("paid", "Lunas");

    companion object {
        fun fromKey(raw: String?): ReceivableStatus =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: OPEN
    }
}

enum class StockMovementType(val key: String, val label: String) {
    IN("in", "Masuk"),
    OUT("out", "Keluar"),
    SALE("sale", "Penjualan"),
    ADJUST("adjust", "Opname / Koreksi"),
    VOID("void", "Void");

    companion object {
        fun fromKey(raw: String?): StockMovementType =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: ADJUST
    }
}

@Keep
@IgnoreExtraProperties
data class StoreAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val storeName: String = "Toko Kasirin",
    val role: String = "admin",
    val active: Boolean = true,
    val adminEmails: List<String> = emptyList(),
    val memberEmails: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StaffMember(
    @DocumentId val id: String = "",
    val name: String = "",
    val email: String = "",
    val role: String = "kasir",
    val active: Boolean = true,
    val memberEmails: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Category(
    @DocumentId val id: String = "",
    val name: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val categoryId: String = "",
    val categoryName: String = "",
    val sku: String = "",
    val barcode: String = "",
    val name: String = "",
    val unit: String = "pcs",
    val costPrice: Long = 0L,
    val sellPrice: Long = 0L,
    val stock: Long = 0L,
    val minStock: Long = 5L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Supplier(
    @DocumentId val id: String = "",
    val name: String = "",
    val phone: String = "",
    val address: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Customer(
    @DocumentId val id: String = "",
    val name: String = "",
    val phone: String = "",
    val address: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Shift(
    @DocumentId val id: String = "",
    val staffName: String = "",
    val openingCash: Long = 0L,
    val closingCash: Long = 0L,
    val expectedCash: Long = 0L,
    val status: String = "open",
    @ServerTimestamp val openedAt: Timestamp? = null,
    val closedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Sale(
    @DocumentId val id: String = "",
    val clientUuid: String = "",
    val invoiceNo: String = "",
    val shiftId: String = "",
    val staffName: String = "",
    val customerId: String = "",
    val customerName: String = "Umum",
    val subtotal: Long = 0L,
    val discount: Long = 0L,
    val total: Long = 0L,
    val totalCost: Long = 0L,
    val paymentMethod: String = "cash",
    val paidAmount: Long = 0L,
    val changeAmount: Long = 0L,
    val status: String = "paid",
    val itemCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SaleItem(
    @DocumentId val id: String = "",
    val productId: String = "",
    val productName: String = "",
    val qty: Long = 0L,
    val unitPrice: Long = 0L,
    val costPrice: Long = 0L,
    val subtotal: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Purchase(
    @DocumentId val id: String = "",
    val supplierId: String = "",
    val supplierName: String = "",
    val staffName: String = "",
    val invoiceNo: String = "",
    val total: Long = 0L,
    val status: String = "received",
    val purchaseDateMillis: Long = 0L,
    val itemCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PurchaseItem(
    @DocumentId val id: String = "",
    val productId: String = "",
    val productName: String = "",
    val qty: Long = 0L,
    val costPrice: Long = 0L,
    val subtotal: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StockMovement(
    @DocumentId val id: String = "",
    val productId: String = "",
    val productName: String = "",
    val staffName: String = "",
    val type: String = "in",
    val qty: Long = 0L,
    val refType: String = "manual",
    val refId: String = "",
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StockCount(
    @DocumentId val id: String = "",
    val staffName: String = "",
    val status: String = "final",
    val countDateMillis: Long = 0L,
    val note: String = "",
    val itemCount: Long = 0L,
    val totalDiff: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StockCountItem(
    @DocumentId val id: String = "",
    val productId: String = "",
    val productName: String = "",
    val systemQty: Long = 0L,
    val physicalQty: Long = 0L,
    val difference: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Receivable(
    @DocumentId val id: String = "",
    val saleId: String = "",
    val invoiceNo: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val total: Long = 0L,
    val paid: Long = 0L,
    val dueDateMillis: Long = 0L,
    val status: String = "open",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val remaining: Long get() = (total - paid).coerceAtLeast(0L)
}

@Keep
@IgnoreExtraProperties
data class ReceivablePayment(
    @DocumentId val id: String = "",
    val amount: Long = 0L,
    val method: String = "cash",
    val note: String = "",
    @ServerTimestamp val paidAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val staffName: String = "",
    val action: String = "",
    val entity: String = "",
    val entityId: String = "",
    val oldValue: String = "",
    val newValue: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StoreSetting(
    @DocumentId val id: String = "",
    val key: String = "",
    val value: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class CartLine(
    val product: Product,
    val qty: Long,
) {
    val subtotal: Long get() = product.sellPrice * qty
    val totalCost: Long get() = product.costPrice * qty
}

data class PurchaseLineInput(
    val product: Product,
    val qty: Long,
    val costPrice: Long,
) {
    val subtotal: Long get() = qty * costPrice
}

data class StockCountLineInput(
    val product: Product,
    val physicalQty: Long,
) {
    val difference: Long get() = physicalQty - product.stock
}

data class ReceiptPayload(
    val sale: Sale,
    val items: List<SaleItem>,
)
