package com.example.data

import com.example.data.model.AuditLog
import com.example.data.model.CartLine
import com.example.data.model.Category
import com.example.data.model.Customer
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.Purchase
import com.example.data.model.PurchaseLineInput
import com.example.data.model.ReceiptPayload
import com.example.data.model.Receivable
import com.example.data.model.ReceivablePayment
import com.example.data.model.Sale
import com.example.data.model.SaleItem
import com.example.data.model.Shift
import com.example.data.model.StaffMember
import com.example.data.model.StockCount
import com.example.data.model.StockCountLineInput
import com.example.data.model.StockMovement
import com.example.data.model.StoreAccount
import com.example.data.model.Supplier
import kotlinx.coroutines.flow.Flow

interface PosDataSource {
    fun isBootstrappedAdmin(): Boolean
    fun observeStoreAccount(storeOwnerId: String): Flow<StoreAccount?>
    fun observeAccessibleStores(uid: String, email: String): Flow<List<StoreAccount>>
    fun observeCategories(storeOwnerId: String): Flow<List<Category>>
    fun observeProducts(storeOwnerId: String): Flow<List<Product>>
    fun observeSuppliers(storeOwnerId: String): Flow<List<Supplier>>
    fun observeCustomers(storeOwnerId: String): Flow<List<Customer>>
    fun observeStaff(storeOwnerId: String): Flow<List<StaffMember>>
    fun observeShifts(storeOwnerId: String): Flow<List<Shift>>
    fun observeSales(storeOwnerId: String): Flow<List<Sale>>
    fun observePurchases(storeOwnerId: String): Flow<List<Purchase>>
    fun observeStockMovements(storeOwnerId: String): Flow<List<StockMovement>>
    fun observeStockCounts(storeOwnerId: String): Flow<List<StockCount>>
    fun observeReceivables(storeOwnerId: String): Flow<List<Receivable>>
    fun observeAuditLogs(storeOwnerId: String): Flow<List<AuditLog>>
    fun observeSettings(storeOwnerId: String): Flow<Map<String, String>>

    suspend fun ensureStoreInitialized(): Result<Unit>

    suspend fun updateStoreProfile(
        storeOwnerId: String,
        storeName: String,
        ownerName: String,
        role: String,
        receiptFooter: String,
    ): Result<Unit>

    suspend fun switchWorkspaceRole(storeOwnerId: String, role: String): Result<Unit>
    suspend fun saveCategory(storeOwnerId: String, id: String?, name: String): Result<Unit>
    suspend fun deleteCategory(storeOwnerId: String, id: String): Result<Unit>

    suspend fun saveProduct(
        storeOwnerId: String,
        existing: Product?,
        name: String,
        sku: String,
        barcode: String,
        categoryId: String,
        categoryName: String,
        unit: String,
        costPrice: Long,
        sellPrice: Long,
        initialStock: Long,
        minStock: Long,
        active: Boolean,
        staffName: String,
    ): Result<Unit>

    suspend fun adjustStock(
        storeOwnerId: String,
        product: Product,
        deltaQty: Long,
        type: String,
        note: String,
        staffName: String,
    ): Result<Unit>

    suspend fun saveSupplier(
        storeOwnerId: String,
        id: String?,
        name: String,
        phone: String,
        address: String,
    ): Result<Unit>

    suspend fun saveCustomer(
        storeOwnerId: String,
        id: String?,
        name: String,
        phone: String,
        address: String,
    ): Result<Unit>

    suspend fun saveStaffMember(
        storeOwnerId: String,
        id: String?,
        name: String,
        email: String,
        role: String,
        active: Boolean,
    ): Result<Unit>

    suspend fun removeStaffMember(storeOwnerId: String, staff: StaffMember): Result<Unit>
    suspend fun openShift(storeOwnerId: String, staffName: String, openingCash: Long): Result<Unit>
    suspend fun closeShift(storeOwnerId: String, shift: Shift, closingCash: Long): Result<Unit>

    suspend fun checkoutSale(
        storeOwnerId: String,
        clientUuid: String,
        lines: List<CartLine>,
        discount: Long,
        paymentMethod: PaymentMethod,
        paidAmount: Long,
        customer: Customer?,
        activeShift: Shift?,
        staffName: String,
        dueDateMillis: Long,
    ): Result<ReceiptPayload>

    suspend fun getSaleItems(storeOwnerId: String, saleId: String): Result<List<SaleItem>>
    suspend fun voidSale(storeOwnerId: String, sale: Sale, reason: String, staffName: String): Result<Unit>

    suspend fun receivePurchase(
        storeOwnerId: String,
        supplier: Supplier?,
        invoiceNo: String,
        lines: List<PurchaseLineInput>,
        staffName: String,
    ): Result<Unit>

    suspend fun finalizeStockCount(
        storeOwnerId: String,
        lines: List<StockCountLineInput>,
        note: String,
        staffName: String,
    ): Result<Unit>

    suspend fun getReceivablePayments(storeOwnerId: String, receivableId: String): Result<List<ReceivablePayment>>

    suspend fun recordReceivablePayment(
        storeOwnerId: String,
        receivable: Receivable,
        amount: Long,
        method: PaymentMethod,
        note: String,
    ): Result<Unit>

    suspend fun seedStarterCatalog(storeOwnerId: String, staffName: String): Result<Unit>
}
