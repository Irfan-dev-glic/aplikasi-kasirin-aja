package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PosDataSource
import com.example.data.firebase.KasirinRepository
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
import com.example.data.model.Shift
import com.example.data.model.StaffMember
import com.example.data.model.StockCount
import com.example.data.model.StockCountLineInput
import com.example.data.model.StockMovement
import com.example.data.model.StoreAccount
import com.example.data.model.Supplier
import com.example.data.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class PosCartState(
    val lines: List<CartLine> = emptyList(),
    val searchQuery: String = "",
    val selectedCategoryId: String? = null,
    val discountRupiah: Long = 0L,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val selectedCustomer: Customer? = null,
    val isCheckingOut: Boolean = false,
    val pendingClientUuid: String = UUID.randomUUID().toString(),
) {
    val subtotal: Long get() = lines.sumOf { it.subtotal }
    val effectiveDiscount: Long get() = discountRupiah.coerceIn(0L, subtotal)
    val total: Long get() = (subtotal - effectiveDiscount).coerceAtLeast(0L)
    val totalItems: Long get() = lines.sumOf { it.qty }
}

@OptIn(ExperimentalCoroutinesApi::class)
class KasirinViewModel(
    private val repository: PosDataSource,
    val currentUserId: String,
    currentUserEmailRaw: String = Firebase.auth.currentUser?.email ?: "",
    val isLocalMode: Boolean = false,
) : ViewModel() {

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5000L
    }

    val currentUserEmail: String = currentUserEmailRaw.trim().lowercase(Locale.ROOT)
    val isSuperAdmin: Boolean = currentUserEmail == KasirinRepository.BOOTSTRAPPED_ADMIN_EMAIL

    private val _activeStoreOwnerId = MutableStateFlow(currentUserId)
    val activeStoreOwnerId: StateFlow<String> = _activeStoreOwnerId.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureStoreInitialized()
        }
    }

    private fun <T> Flow<T>.toUiState(defaultError: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(UiState.Error(rootError.localizedMessage ?: defaultError))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading,
            )

    val accessibleStores: StateFlow<UiState<List<StoreAccount>>> =
        repository.observeAccessibleStores(currentUserId, currentUserEmail)
            .toUiState("Gagal memuat daftar akses toko")

    val storeAccount: StateFlow<UiState<StoreAccount?>> =
        _activeStoreOwnerId
            .flatMapLatest { ownerId -> repository.observeStoreAccount(ownerId) }
            .toUiState("Gagal memuat profil toko")

    val categories: StateFlow<UiState<List<Category>>> =
        _activeStoreOwnerId
            .flatMapLatest { ownerId -> repository.observeCategories(ownerId) }
            .toUiState("Gagal memuat kategori")

    val products: StateFlow<UiState<List<Product>>> =
        _activeStoreOwnerId
            .flatMapLatest { ownerId -> repository.observeProducts(ownerId) }
            .toUiState("Gagal memuat produk")

    val suppliers: StateFlow<UiState<List<Supplier>>> =
        _activeStoreOwnerId
            .flatMapLatest { ownerId -> repository.observeSuppliers(ownerId) }
            .toUiState("Gagal memuat supplier")

    val customers: StateFlow<UiState<List<Customer>>> =
        _activeStoreOwnerId
            .flatMapLatest { ownerId -> repository.observeCustomers(ownerId) }
            .toUiState("Gagal memuat pelanggan")

    val staff: StateFlow<UiState<List<StaffMember>>> =
        _activeStoreOwnerId
            .flatMapLatest { ownerId -> repository.observeStaff(ownerId) }
            .toUiState("Gagal memuat data user & staf")

    val shifts: StateFlow<UiState<List<Shift>>> =
        _activeStoreOwnerId
            .flatMapLatest { ownerId -> repository.observeShifts(ownerId) }
            .toUiState("Gagal memuat data shift")

    val sales: StateFlow<UiState<List<Sale>>> =
        _activeStoreOwnerId
            .flatMapLatest { ownerId -> repository.observeSales(ownerId) }
            .toUiState("Gagal memuat riwayat transaksi")

    val purchases: StateFlow<UiState<List<Purchase>>> =
        _activeStoreOwnerId
            .flatMapLatest { ownerId -> repository.observePurchases(ownerId) }
            .toUiState("Gagal memuat data pembelian")

    val stockMovements: StateFlow<UiState<List<StockMovement>>> =
        _activeStoreOwnerId
            .flatMapLatest { ownerId -> repository.observeStockMovements(ownerId) }
            .toUiState("Gagal memuat pergerakan stok")

    val stockCounts: StateFlow<UiState<List<StockCount>>> =
        _activeStoreOwnerId
            .flatMapLatest { ownerId -> repository.observeStockCounts(ownerId) }
            .toUiState("Gagal memuat riwayat opname")

    val receivables: StateFlow<UiState<List<Receivable>>> =
        _activeStoreOwnerId
            .flatMapLatest { ownerId -> repository.observeReceivables(ownerId) }
            .toUiState("Gagal memuat daftar piutang")

    val auditLogs: StateFlow<UiState<List<AuditLog>>> =
        _activeStoreOwnerId
            .flatMapLatest { ownerId -> repository.observeAuditLogs(ownerId) }
            .toUiState("Gagal memuat audit log")

    val settings: StateFlow<UiState<Map<String, String>>> =
        _activeStoreOwnerId
            .flatMapLatest { ownerId -> repository.observeSettings(ownerId) }
            .toUiState("Gagal memuat pengaturan")

    private val _cartState = MutableStateFlow(PosCartState())
    val cartState: StateFlow<PosCartState> = _cartState.asStateFlow()

    private val _activeReceipt = MutableStateFlow<ReceiptPayload?>(null)
    val activeReceipt: StateFlow<ReceiptPayload?> = _activeReceipt.asStateFlow()

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessage: SharedFlow<String> = _snackbarMessage.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    fun isCurrentStoreAdmin(): Boolean {
        val ownerId = _activeStoreOwnerId.value
        if (ownerId == currentUserId || isSuperAdmin) return true
        val acc = (storeAccount.value as? UiState.Success)?.data
        return currentUserEmail.isNotBlank() &&
            acc?.adminEmails?.any { it.equals(currentUserEmail, ignoreCase = true) } == true
    }

    fun isRemoteSession(): Boolean = _activeStoreOwnerId.value != currentUserId

    fun switchActiveStore(store: StoreAccount) {
        val targetOwnerId = store.userId.ifBlank { store.id }
        if (targetOwnerId.isBlank() || targetOwnerId == _activeStoreOwnerId.value) return
        _activeStoreOwnerId.value = targetOwnerId
        _activeReceipt.value = null
        clearCart()
        _snackbarMessage.tryEmit("Mengakses toko: ${store.storeName}")
    }

    private fun currentStaffName(): String {
        if (isRemoteSession()) {
            val authName = Firebase.auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
            if (authName != null) return authName
            if (currentUserEmail.isNotBlank()) return currentUserEmail.substringBefore("@")
            return if (isCurrentStoreAdmin()) "Admin Jarak Jauh" else "Kasir"
        }
        val acc = (storeAccount.value as? UiState.Success)?.data
        return acc?.name?.takeIf { it.isNotBlank() } ?: "Kasir"
    }

    fun activeRole(): UserRole {
        val acc = (storeAccount.value as? UiState.Success)?.data
        return UserRole.fromKey(acc?.role)
    }

    fun activeOpenShift(): Shift? {
        val list = (shifts.value as? UiState.Success)?.data ?: return null
        return list.firstOrNull { it.status == "open" }
    }

    fun setSearchQuery(query: String) {
        _cartState.update { it.copy(searchQuery = query) }
    }

    fun setSelectedCategory(categoryId: String?) {
        _cartState.update { it.copy(selectedCategoryId = categoryId) }
    }

    fun addToCart(product: Product) {
        if (!product.active) {
            _snackbarMessage.tryEmit("Produk sedang nonaktif")
            return
        }
        _cartState.update { state ->
            val existing = state.lines.firstOrNull { it.product.id == product.id }
            val updatedLines = if (existing == null) {
                state.lines + CartLine(product = product, qty = 1L)
            } else {
                state.lines.map {
                    if (it.product.id == product.id) it.copy(product = product, qty = it.qty + 1L) else it
                }
            }
            state.copy(lines = updatedLines)
        }
    }

    fun updateCartQty(productId: String, newQty: Long) {
        _cartState.update { state ->
            val updated = if (newQty <= 0L) {
                state.lines.filterNot { it.product.id == productId }
            } else {
                state.lines.map { if (it.product.id == productId) it.copy(qty = newQty) else it }
            }
            state.copy(lines = updated)
        }
    }

    fun clearCart() {
        _cartState.update {
            it.copy(
                lines = emptyList(),
                discountRupiah = 0L,
                selectedCustomer = null,
                paymentMethod = PaymentMethod.CASH,
                pendingClientUuid = UUID.randomUUID().toString(),
            )
        }
    }

    fun setDiscount(discount: Long) {
        _cartState.update { it.copy(discountRupiah = discount.coerceAtLeast(0L)) }
    }

    fun setPaymentMethod(method: PaymentMethod) {
        _cartState.update { it.copy(paymentMethod = method) }
    }

    fun setSelectedCustomer(customer: Customer?) {
        _cartState.update { it.copy(selectedCustomer = customer) }
    }

    fun checkout(paidAmount: Long, dueDaysFromNow: Int = 7) {
        val state = _cartState.value
        if (state.isCheckingOut || state.lines.isEmpty()) return

        viewModelScope.launch {
            _cartState.update { it.copy(isCheckingOut = true) }
            val dueMillis = System.currentTimeMillis() + (dueDaysFromNow.coerceAtLeast(1) * 86_400_000L)
            val result = repository.checkoutSale(
                storeOwnerId = _activeStoreOwnerId.value,
                clientUuid = state.pendingClientUuid,
                lines = state.lines,
                discount = state.effectiveDiscount,
                paymentMethod = state.paymentMethod,
                paidAmount = paidAmount,
                customer = state.selectedCustomer,
                activeShift = activeOpenShift(),
                staffName = currentStaffName(),
                dueDateMillis = dueMillis,
            )
            _cartState.update { it.copy(isCheckingOut = false) }
            result.onSuccess { receipt ->
                _activeReceipt.value = receipt
                clearCart()
                _snackbarMessage.tryEmit("Transaksi ${receipt.sale.invoiceNo} tersimpan")
            }.onFailure { err ->
                _snackbarMessage.tryEmit(err.localizedMessage ?: "Gagal memproses transaksi")
            }
        }
    }

    fun dismissReceipt() {
        _activeReceipt.value = null
    }

    fun openReceiptForSale(sale: Sale) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.getSaleItems(_activeStoreOwnerId.value, sale.id)
            _isBusy.value = false
            result.onSuccess { items ->
                _activeReceipt.value = ReceiptPayload(sale, items)
            }.onFailure { err ->
                _snackbarMessage.tryEmit(err.localizedMessage ?: "Gagal memuat rincian struk")
            }
        }
    }

    fun voidSale(sale: Sale, reason: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.voidSale(_activeStoreOwnerId.value, sale, reason, currentStaffName())
            _isBusy.value = false
            result.onSuccess {
                _activeReceipt.value = null
                _snackbarMessage.tryEmit("Transaksi ${sale.invoiceNo} berhasil di-void")
            }.onFailure { err ->
                _snackbarMessage.tryEmit(err.localizedMessage ?: "Gagal melakukan void transaksi")
            }
        }
    }

    fun openShift(openingCash: Long) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.openShift(_activeStoreOwnerId.value, currentStaffName(), openingCash)
            _isBusy.value = false
            result.onSuccess {
                _snackbarMessage.tryEmit("Shift kasir dibuka")
            }.onFailure { err ->
                _snackbarMessage.tryEmit(err.localizedMessage ?: "Gagal membuka shift")
            }
        }
    }

    fun closeShift(shift: Shift, closingCash: Long) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.closeShift(_activeStoreOwnerId.value, shift, closingCash)
            _isBusy.value = false
            result.onSuccess {
                _snackbarMessage.tryEmit("Shift ditutup dan direkap")
            }.onFailure { err ->
                _snackbarMessage.tryEmit(err.localizedMessage ?: "Gagal menutup shift")
            }
        }
    }

    fun saveCategory(id: String?, name: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveCategory(_activeStoreOwnerId.value, id, name)
                .onSuccess { _snackbarMessage.tryEmit("Kategori disimpan") }
                .onFailure { _snackbarMessage.tryEmit(it.localizedMessage ?: "Gagal menyimpan kategori") }
            _isBusy.value = false
        }
    }

    fun deleteCategory(id: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteCategory(_activeStoreOwnerId.value, id)
                .onSuccess { _snackbarMessage.tryEmit("Kategori dihapus") }
                .onFailure { _snackbarMessage.tryEmit(it.localizedMessage ?: "Gagal menghapus kategori") }
            _isBusy.value = false
        }
    }

    fun saveProduct(
        existing: Product?,
        name: String,
        sku: String,
        barcode: String,
        category: Category?,
        unit: String,
        costPrice: Long,
        sellPrice: Long,
        initialStock: Long,
        minStock: Long,
        active: Boolean,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveProduct(
                storeOwnerId = _activeStoreOwnerId.value,
                existing = existing,
                name = name,
                sku = sku,
                barcode = barcode,
                categoryId = category?.id ?: (existing?.categoryId ?: ""),
                categoryName = category?.name ?: (existing?.categoryName ?: "Umum"),
                unit = unit,
                costPrice = costPrice,
                sellPrice = sellPrice,
                initialStock = initialStock,
                minStock = minStock,
                active = active,
                staffName = currentStaffName(),
            ).onSuccess {
                _snackbarMessage.tryEmit("Produk disimpan")
            }.onFailure {
                _snackbarMessage.tryEmit(it.localizedMessage ?: "Gagal menyimpan produk")
            }
            _isBusy.value = false
        }
    }

    fun adjustStock(product: Product, deltaQty: Long, type: String, note: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.adjustStock(_activeStoreOwnerId.value, product, deltaQty, type, note, currentStaffName())
                .onSuccess { _snackbarMessage.tryEmit("Stok ${product.name} diperbarui") }
                .onFailure { _snackbarMessage.tryEmit(it.localizedMessage ?: "Gagal mengubah stok") }
            _isBusy.value = false
        }
    }

    fun receivePurchase(supplier: Supplier?, invoiceNo: String, lines: List<PurchaseLineInput>) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.receivePurchase(_activeStoreOwnerId.value, supplier, invoiceNo, lines, currentStaffName())
                .onSuccess { _snackbarMessage.tryEmit("Pembelian supplier diterima & stok bertambah") }
                .onFailure { _snackbarMessage.tryEmit(it.localizedMessage ?: "Gagal mencatat pembelian") }
            _isBusy.value = false
        }
    }

    fun finalizeStockCount(lines: List<StockCountLineInput>, note: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.finalizeStockCount(_activeStoreOwnerId.value, lines, note, currentStaffName())
                .onSuccess { _snackbarMessage.tryEmit("Stock opname difinalkan") }
                .onFailure { _snackbarMessage.tryEmit(it.localizedMessage ?: "Gagal menyimpan opname") }
            _isBusy.value = false
        }
    }

    fun saveSupplier(id: String?, name: String, phone: String, address: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveSupplier(_activeStoreOwnerId.value, id, name, phone, address)
                .onSuccess { _snackbarMessage.tryEmit("Supplier disimpan") }
                .onFailure { _snackbarMessage.tryEmit(it.localizedMessage ?: "Gagal menyimpan supplier") }
            _isBusy.value = false
        }
    }

    fun saveCustomer(id: String?, name: String, phone: String, address: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveCustomer(_activeStoreOwnerId.value, id, name, phone, address)
                .onSuccess { _snackbarMessage.tryEmit("Pelanggan disimpan") }
                .onFailure { _snackbarMessage.tryEmit(it.localizedMessage ?: "Gagal menyimpan pelanggan") }
            _isBusy.value = false
        }
    }

    fun saveStaff(id: String?, name: String, email: String, role: String, active: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveStaffMember(_activeStoreOwnerId.value, id, name, email, role, active)
                .onSuccess {
                    val roleLabel = if (role == "admin") "Admin Jarak Jauh" else "Kasir"
                    val msg = if (email.isNotBlank()) {
                        "$roleLabel tersimpan & akses jarak jauh disinkronkan"
                    } else {
                        "Data staf disimpan"
                    }
                    _snackbarMessage.tryEmit(msg)
                }
                .onFailure { _snackbarMessage.tryEmit(it.localizedMessage ?: "Gagal menyimpan user/staf") }
            _isBusy.value = false
        }
    }

    fun removeStaff(staff: StaffMember) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.removeStaffMember(_activeStoreOwnerId.value, staff)
                .onSuccess { _snackbarMessage.tryEmit("Akses ${staff.name} dicabut") }
                .onFailure { _snackbarMessage.tryEmit(it.localizedMessage ?: "Gagal menghapus akses staf") }
            _isBusy.value = false
        }
    }

    suspend fun loadReceivablePayments(receivableId: String): List<ReceivablePayment> {
        return repository.getReceivablePayments(_activeStoreOwnerId.value, receivableId).getOrDefault(emptyList())
    }

    fun recordReceivablePayment(receivable: Receivable, amount: Long, method: PaymentMethod, note: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.recordReceivablePayment(_activeStoreOwnerId.value, receivable, amount, method, note)
                .onSuccess { _snackbarMessage.tryEmit("Pembayaran cicilan piutang dicatat") }
                .onFailure { _snackbarMessage.tryEmit(it.localizedMessage ?: "Gagal mencatat cicilan") }
            _isBusy.value = false
        }
    }

    fun updateStoreProfile(storeName: String, ownerName: String, role: String, receiptFooter: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateStoreProfile(_activeStoreOwnerId.value, storeName, ownerName, role, receiptFooter)
                .onSuccess { _snackbarMessage.tryEmit("Pengaturan toko diperbarui") }
                .onFailure { _snackbarMessage.tryEmit(it.localizedMessage ?: "Gagal memperbarui pengaturan") }
            _isBusy.value = false
        }
    }

    fun switchRole(role: String) {
        viewModelScope.launch {
            repository.switchWorkspaceRole(_activeStoreOwnerId.value, role)
                .onSuccess { _snackbarMessage.tryEmit("Mode peran beralih ke ${UserRole.fromKey(role).label}") }
                .onFailure { _snackbarMessage.tryEmit(it.localizedMessage ?: "Gagal mengganti peran") }
        }
    }

    fun seedStarterCatalog() {
        viewModelScope.launch {
            _isBusy.value = true
            repository.seedStarterCatalog(_activeStoreOwnerId.value, currentStaffName())
                .onSuccess { _snackbarMessage.tryEmit("Contoh katalog UMKM berhasil ditambahkan") }
                .onFailure { _snackbarMessage.tryEmit(it.localizedMessage ?: "Gagal menambahkan contoh produk") }
            _isBusy.value = false
        }
    }
}
