package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.PosDataSource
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
import com.example.data.model.StoreSetting
import com.example.data.model.Supplier
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class KasirinRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) : PosDataSource {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val BOOTSTRAPPED_ADMIN_EMAIL = "muhammadhuasin9011@gmail.com"
    }

    private val storeMemberCache = ConcurrentHashMap<String, List<String>>()

    private fun normalizeEmail(raw: String?): String =
        raw?.trim()?.lowercase(Locale.ROOT)?.take(120) ?: ""

    private fun requireAuthUid(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google sebelum mengakses data.")
    }

    private fun currentUserEmail(): String = normalizeEmail(auth.currentUser?.email)

    override fun isBootstrappedAdmin(): Boolean = currentUserEmail() == BOOTSTRAPPED_ADMIN_EMAIL

    private fun userDoc(storeOwnerId: String) = db.collection("users").document(storeOwnerId)

    private fun cacheStoreMembers(account: StoreAccount?) {
        if (account == null) return
        val key = account.userId.ifBlank { account.id }
        if (key.isBlank()) return
        val merged = (account.memberEmails + account.adminEmails +
            listOfNotNull(
                normalizeEmail(account.email).takeIf { it.isNotBlank() },
                BOOTSTRAPPED_ADMIN_EMAIL,
            ))
            .map(::normalizeEmail)
            .filter { it.isNotBlank() }
            .distinct()
            .take(50)
        storeMemberCache[key] = merged
    }

    private suspend fun getOrLoadMemberEmails(storeOwnerId: String): List<String> {
        storeMemberCache[storeOwnerId]?.let { return it }
        return try {
            val snap = userDoc(storeOwnerId).get().await()
            val ownerEmail = normalizeEmail(snap.getString("email"))
            val members = (snap.get("memberEmails") as? List<*>)
                ?.mapNotNull { it as? String }
                ?.map(::normalizeEmail)
                .orEmpty()
            val admins = (snap.get("adminEmails") as? List<*>)
                ?.mapNotNull { it as? String }
                ?.map(::normalizeEmail)
                .orEmpty()
            val merged = (members + admins + listOfNotNull(
                ownerEmail.takeIf { it.isNotBlank() },
                BOOTSTRAPPED_ADMIN_EMAIL,
            )).filter { it.isNotBlank() }.distinct().take(50)
            storeMemberCache[storeOwnerId] = merged
            merged
        } catch (_: Exception) {
            listOf(BOOTSTRAPPED_ADMIN_EMAIL)
        }
    }

    private fun <T> observeCollection(
        storeOwnerId: String,
        collectionName: String,
        orderField: String = "createdAt",
        descending: Boolean = true,
        sortComparator: Comparator<T>? = null,
        mapper: (QuerySnapshot) -> List<T>,
    ): Flow<List<T>> = flow {
        require(storeOwnerId.isNotBlank()) { "Store Owner ID kosong" }
        val currentUid = auth.currentUser?.uid
        val currentEmail = currentUserEmail()
        val useDirectQuery = currentUid == storeOwnerId || isBootstrappedAdmin()
        val path = "users/$storeOwnerId/$collectionName"

        val query: Query = if (useDirectQuery) {
            userDoc(storeOwnerId).collection(collectionName)
                .orderBy(
                    orderField,
                    if (descending) Query.Direction.DESCENDING else Query.Direction.ASCENDING
                )
        } else {
            if (currentEmail.isBlank()) {
                emit(emptyList())
                return@flow
            }
            // Filtered query satisfies Firestore allow list guard without composite index
            userDoc(storeOwnerId).collection(collectionName)
                .whereArrayContains("memberEmails", currentEmail)
        }

        emitAll(
            query.snapshots()
                .map { snapshot ->
                    val items = mapper(snapshot)
                    if (!useDirectQuery && sortComparator != null) {
                        items.sortedWith(sortComparator)
                    } else {
                        items
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeStoreAccount(storeOwnerId: String): Flow<StoreAccount?> = flow {
        val path = "users/$storeOwnerId"
        emitAll(
            userDoc(storeOwnerId).snapshots()
                .map { snap ->
                    snap.toObject(StoreAccount::class.java, ServerTimestampBehavior.ESTIMATE)
                        ?.also { cacheStoreMembers(it) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override fun observeAccessibleStores(uid: String, email: String): Flow<List<StoreAccount>> {
        val cleanEmail = normalizeEmail(email)
        val ownStoreFlow = observeStoreAccount(uid)
            .catch { emit(null) }

        val remoteStoresFlow: Flow<List<StoreAccount>> = when {
            cleanEmail == BOOTSTRAPPED_ADMIN_EMAIL -> {
                db.collection("users").snapshots()
                    .map { snap ->
                        snap.toObjects(StoreAccount::class.java, ServerTimestampBehavior.ESTIMATE)
                            .onEach { cacheStoreMembers(it) }
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        emit(emptyList())
                    }
            }
            cleanEmail.isNotBlank() -> {
                db.collection("users")
                    .whereArrayContains("memberEmails", cleanEmail)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(StoreAccount::class.java, ServerTimestampBehavior.ESTIMATE)
                            .onEach { cacheStoreMembers(it) }
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        emit(emptyList())
                    }
            }
            else -> flowOf(emptyList())
        }

        return combine(ownStoreFlow, remoteStoresFlow) { own, remotes ->
            buildList {
                if (own != null) add(own)
                addAll(remotes)
            }
                .distinctBy { it.userId.ifBlank { it.id } }
                .sortedWith(
                    compareByDescending<StoreAccount> { (it.userId.ifBlank { it.id }) == uid }
                        .thenBy { it.storeName.lowercase(Locale.ROOT) }
                )
        }
    }

    override fun observeCategories(storeOwnerId: String): Flow<List<Category>> =
        observeCollection(
            storeOwnerId = storeOwnerId,
            collectionName = "categories",
            orderField = "name",
            descending = false,
            sortComparator = compareBy { it.name.lowercase(Locale.ROOT) },
        ) {
            it.toObjects(Category::class.java, ServerTimestampBehavior.ESTIMATE)
        }

    override fun observeProducts(storeOwnerId: String): Flow<List<Product>> =
        observeCollection(
            storeOwnerId = storeOwnerId,
            collectionName = "products",
            orderField = "name",
            descending = false,
            sortComparator = compareBy { it.name.lowercase(Locale.ROOT) },
        ) {
            it.toObjects(Product::class.java, ServerTimestampBehavior.ESTIMATE)
        }

    override fun observeSuppliers(storeOwnerId: String): Flow<List<Supplier>> =
        observeCollection(
            storeOwnerId = storeOwnerId,
            collectionName = "suppliers",
            orderField = "name",
            descending = false,
            sortComparator = compareBy { it.name.lowercase(Locale.ROOT) },
        ) {
            it.toObjects(Supplier::class.java, ServerTimestampBehavior.ESTIMATE)
        }

    override fun observeCustomers(storeOwnerId: String): Flow<List<Customer>> =
        observeCollection(
            storeOwnerId = storeOwnerId,
            collectionName = "customers",
            orderField = "name",
            descending = false,
            sortComparator = compareBy { it.name.lowercase(Locale.ROOT) },
        ) {
            it.toObjects(Customer::class.java, ServerTimestampBehavior.ESTIMATE)
        }

    override fun observeStaff(storeOwnerId: String): Flow<List<StaffMember>> =
        observeCollection(
            storeOwnerId = storeOwnerId,
            collectionName = "staff",
            orderField = "name",
            descending = false,
            sortComparator = compareBy { it.name.lowercase(Locale.ROOT) },
        ) {
            it.toObjects(StaffMember::class.java, ServerTimestampBehavior.ESTIMATE)
        }

    override fun observeShifts(storeOwnerId: String): Flow<List<Shift>> =
        observeCollection(
            storeOwnerId = storeOwnerId,
            collectionName = "shifts",
            orderField = "createdAt",
            descending = true,
            sortComparator = compareByDescending { it.createdAt?.toDate()?.time ?: 0L },
        ) {
            it.toObjects(Shift::class.java, ServerTimestampBehavior.ESTIMATE)
        }

    override fun observeSales(storeOwnerId: String): Flow<List<Sale>> =
        observeCollection(
            storeOwnerId = storeOwnerId,
            collectionName = "sales",
            orderField = "createdAt",
            descending = true,
            sortComparator = compareByDescending { it.createdAt?.toDate()?.time ?: 0L },
        ) {
            it.toObjects(Sale::class.java, ServerTimestampBehavior.ESTIMATE)
        }

    override fun observePurchases(storeOwnerId: String): Flow<List<Purchase>> =
        observeCollection(
            storeOwnerId = storeOwnerId,
            collectionName = "purchases",
            orderField = "createdAt",
            descending = true,
            sortComparator = compareByDescending { it.createdAt?.toDate()?.time ?: 0L },
        ) {
            it.toObjects(Purchase::class.java, ServerTimestampBehavior.ESTIMATE)
        }

    override fun observeStockMovements(storeOwnerId: String): Flow<List<StockMovement>> =
        observeCollection(
            storeOwnerId = storeOwnerId,
            collectionName = "stock_movements",
            orderField = "createdAt",
            descending = true,
            sortComparator = compareByDescending { it.createdAt?.toDate()?.time ?: 0L },
        ) {
            it.toObjects(StockMovement::class.java, ServerTimestampBehavior.ESTIMATE)
        }

    override fun observeStockCounts(storeOwnerId: String): Flow<List<StockCount>> =
        observeCollection(
            storeOwnerId = storeOwnerId,
            collectionName = "stock_counts",
            orderField = "createdAt",
            descending = true,
            sortComparator = compareByDescending { it.createdAt?.toDate()?.time ?: 0L },
        ) {
            it.toObjects(StockCount::class.java, ServerTimestampBehavior.ESTIMATE)
        }

    override fun observeReceivables(storeOwnerId: String): Flow<List<Receivable>> =
        observeCollection(
            storeOwnerId = storeOwnerId,
            collectionName = "receivables",
            orderField = "createdAt",
            descending = true,
            sortComparator = compareByDescending { it.createdAt?.toDate()?.time ?: 0L },
        ) {
            it.toObjects(Receivable::class.java, ServerTimestampBehavior.ESTIMATE)
        }

    override fun observeAuditLogs(storeOwnerId: String): Flow<List<AuditLog>> =
        observeCollection(
            storeOwnerId = storeOwnerId,
            collectionName = "audit_logs",
            orderField = "createdAt",
            descending = true,
            sortComparator = compareByDescending { it.createdAt?.toDate()?.time ?: 0L },
        ) {
            it.toObjects(AuditLog::class.java, ServerTimestampBehavior.ESTIMATE)
        }

    override fun observeSettings(storeOwnerId: String): Flow<Map<String, String>> =
        observeCollection(
            storeOwnerId = storeOwnerId,
            collectionName = "settings",
            orderField = "updatedAt",
            descending = true,
            sortComparator = compareByDescending { it.updatedAt?.toDate()?.time ?: 0L },
        ) { snapshot ->
            snapshot.toObjects(StoreSetting::class.java, ServerTimestampBehavior.ESTIMATE)
        }.map { list -> list.associate { it.key to it.value } }

    override suspend fun ensureStoreInitialized(): Result<Unit> {
        val current = auth.currentUser ?: return Result.failure(IllegalStateException("Belum login"))
        val path = "users/${current.uid}"
        return try {
            val docRef = userDoc(current.uid)
            val snap = docRef.get().await()
            val email = normalizeEmail(current.email)
            val defaultAdmins = listOfNotNull(
                email.takeIf { it.isNotBlank() },
                BOOTSTRAPPED_ADMIN_EMAIL,
            ).distinct().take(20)
            val defaultMembers = defaultAdmins.take(50)

            if (!snap.exists()) {
                val displayName = current.displayName?.takeIf { it.isNotBlank() }?.take(80) ?: "Pemilik Toko"
                val batch = db.batch()
                batch.set(
                    docRef,
                    mapOf(
                        "userId" to current.uid,
                        "name" to displayName,
                        "email" to email,
                        "storeName" to "Toko Kasirin",
                        "role" to "admin",
                        "active" to true,
                        "adminEmails" to defaultAdmins,
                        "memberEmails" to defaultMembers,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                batch.set(
                    docRef.collection("staff").document("owner_staff"),
                    mapOf(
                        "name" to displayName,
                        "email" to email,
                        "role" to "admin",
                        "active" to true,
                        "memberEmails" to defaultMembers,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                batch.set(
                    docRef.collection("settings").document("receipt_footer"),
                    mapOf(
                        "key" to "receipt_footer",
                        "value" to "Terima kasih telah berbelanja!",
                        "memberEmails" to defaultMembers,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                batch.commit().await()
                storeMemberCache[current.uid] = defaultMembers
            } else {
                val existingAdmins = (snap.get("adminEmails") as? List<*>)
                    ?.mapNotNull { it as? String }
                    ?.map(::normalizeEmail)
                    .orEmpty()
                val existingMembers = (snap.get("memberEmails") as? List<*>)
                    ?.mapNotNull { it as? String }
                    ?.map(::normalizeEmail)
                    .orEmpty()
                val updatedAdmins = (existingAdmins + defaultAdmins).distinct().take(20)
                val updatedMembers = (existingMembers + updatedAdmins).distinct().take(50)
                if (existingAdmins != updatedAdmins || existingMembers != updatedMembers) {
                    docRef.update(
                        mapOf(
                            "adminEmails" to updatedAdmins,
                            "memberEmails" to updatedMembers,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
                storeMemberCache[current.uid] = updatedMembers
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateStoreProfile(
        storeOwnerId: String,
        storeName: String,
        ownerName: String,
        role: String,
        receiptFooter: String,
    ): Result<Unit> {
        requireAuthUid()
        val cleanStore = storeName.trim().take(100)
        val cleanOwner = ownerName.trim().take(80)
        val cleanFooter = receiptFooter.trim().take(300)
        val cleanRole = if (role == "kasir") "kasir" else "admin"
        if (cleanStore.isEmpty()) return Result.failure(IllegalArgumentException("Nama toko wajib diisi"))
        if (cleanOwner.isEmpty()) return Result.failure(IllegalArgumentException("Nama pemilik wajib diisi"))
        val path = "users/$storeOwnerId"
        return try {
            val memberEmails = getOrLoadMemberEmails(storeOwnerId)
            val batch = db.batch()
            batch.update(
                userDoc(storeOwnerId),
                mapOf(
                    "storeName" to cleanStore,
                    "name" to cleanOwner,
                    "role" to cleanRole,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                userDoc(storeOwnerId).collection("settings").document("receipt_footer"),
                mapOf(
                    "key" to "receipt_footer",
                    "value" to cleanFooter,
                    "memberEmails" to memberEmails,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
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

    override suspend fun switchWorkspaceRole(storeOwnerId: String, role: String): Result<Unit> {
        requireAuthUid()
        val cleanRole = if (role == "kasir") "kasir" else "admin"
        val path = "users/$storeOwnerId"
        return try {
            userDoc(storeOwnerId).update(
                mapOf(
                    "role" to cleanRole,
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

    override suspend fun saveCategory(storeOwnerId: String, id: String?, name: String): Result<Unit> {
        val cleanName = name.trim().take(60)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Nama kategori tidak boleh kosong"))
        requireAuthUid()
        val path = "users/$storeOwnerId/categories"
        return try {
            val memberEmails = getOrLoadMemberEmails(storeOwnerId)
            val col = userDoc(storeOwnerId).collection("categories")
            if (id.isNullOrBlank()) {
                col.document().set(
                    mapOf(
                        "name" to cleanName,
                        "memberEmails" to memberEmails,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                col.document(id).update(
                    mapOf(
                        "name" to cleanName,
                        "memberEmails" to memberEmails,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteCategory(storeOwnerId: String, id: String): Result<Unit> {
        requireAuthUid()
        val path = "users/$storeOwnerId/categories/$id"
        return try {
            userDoc(storeOwnerId).collection("categories").document(id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun saveProduct(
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
    ): Result<Unit> {
        val cleanName = name.trim().take(100)
        val cleanSku = sku.trim().ifEmpty { "SKU-${System.currentTimeMillis() % 100000}" }.take(40)
        val cleanBarcode = barcode.trim().take(64)
        val cleanUnit = unit.trim().ifEmpty { "pcs" }.take(20)
        val cleanCatId = categoryId.trim().take(128)
        val cleanCatName = categoryName.trim().ifEmpty { "Umum" }.take(60)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Nama produk wajib diisi"))
        if (costPrice < 0 || sellPrice < 0 || minStock < 0) {
            return Result.failure(IllegalArgumentException("Harga dan stok minimum tidak boleh negatif"))
        }

        requireAuthUid()
        val path = "users/$storeOwnerId/products"
        return try {
            val memberEmails = getOrLoadMemberEmails(storeOwnerId)
            val batch = db.batch()
            if (existing == null) {
                val prodRef = userDoc(storeOwnerId).collection("products").document()
                batch.set(
                    prodRef,
                    mapOf(
                        "categoryId" to cleanCatId,
                        "categoryName" to cleanCatName,
                        "sku" to cleanSku,
                        "barcode" to cleanBarcode,
                        "name" to cleanName,
                        "unit" to cleanUnit,
                        "costPrice" to costPrice,
                        "sellPrice" to sellPrice,
                        "stock" to initialStock,
                        "minStock" to minStock,
                        "active" to active,
                        "memberEmails" to memberEmails,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                if (initialStock != 0L) {
                    val movRef = userDoc(storeOwnerId).collection("stock_movements").document()
                    batch.set(
                        movRef,
                        mapOf(
                            "productId" to prodRef.id,
                            "productName" to cleanName,
                            "staffName" to staffName.ifBlank { "Admin" }.take(80),
                            "type" to if (initialStock > 0) "in" else "out",
                            "qty" to initialStock,
                            "refType" to "manual",
                            "refId" to prodRef.id,
                            "note" to "Stok awal produk",
                            "memberEmails" to memberEmails,
                            "createdAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            } else {
                val prodRef = userDoc(storeOwnerId).collection("products").document(existing.id)
                batch.update(
                    prodRef,
                    mapOf(
                        "categoryId" to cleanCatId,
                        "categoryName" to cleanCatName,
                        "sku" to cleanSku,
                        "barcode" to cleanBarcode,
                        "name" to cleanName,
                        "unit" to cleanUnit,
                        "costPrice" to costPrice,
                        "sellPrice" to sellPrice,
                        "minStock" to minStock,
                        "active" to active,
                        "memberEmails" to memberEmails,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                if (existing.sellPrice != sellPrice || existing.costPrice != costPrice) {
                    val logRef = userDoc(storeOwnerId).collection("audit_logs").document()
                    batch.set(
                        logRef,
                        mapOf(
                            "staffName" to staffName.ifBlank { "Admin" }.take(80),
                            "action" to "edit_price",
                            "entity" to "products",
                            "entityId" to existing.id,
                            "oldValue" to "modal=${existing.costPrice},jual=${existing.sellPrice}",
                            "newValue" to "modal=$costPrice,jual=$sellPrice",
                            "memberEmails" to memberEmails,
                            "createdAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun adjustStock(
        storeOwnerId: String,
        product: Product,
        deltaQty: Long,
        type: String,
        note: String,
        staffName: String,
    ): Result<Unit> {
        if (deltaQty == 0L) return Result.failure(IllegalArgumentException("Jumlah perubahan stok tidak boleh 0"))
        requireAuthUid()
        val path = "users/$storeOwnerId/stock_movements"
        return try {
            val memberEmails = getOrLoadMemberEmails(storeOwnerId)
            val batch = db.batch()
            val prodRef = userDoc(storeOwnerId).collection("products").document(product.id)
            batch.update(
                prodRef,
                mapOf(
                    "stock" to FieldValue.increment(deltaQty),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            val movRef = userDoc(storeOwnerId).collection("stock_movements").document()
            batch.set(
                movRef,
                mapOf(
                    "productId" to product.id,
                    "productName" to product.name.take(100),
                    "staffName" to staffName.ifBlank { "Admin" }.take(80),
                    "type" to type,
                    "qty" to deltaQty,
                    "refType" to "manual",
                    "refId" to product.id,
                    "note" to note.trim().take(200),
                    "memberEmails" to memberEmails,
                    "createdAt" to FieldValue.serverTimestamp(),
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

    override suspend fun saveSupplier(
        storeOwnerId: String,
        id: String?,
        name: String,
        phone: String,
        address: String,
    ): Result<Unit> {
        val cleanName = name.trim().take(100)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Nama supplier wajib diisi"))
        requireAuthUid()
        val path = "users/$storeOwnerId/suppliers"
        return try {
            val memberEmails = getOrLoadMemberEmails(storeOwnerId)
            val col = userDoc(storeOwnerId).collection("suppliers")
            if (id.isNullOrBlank()) {
                col.document().set(
                    mapOf(
                        "name" to cleanName,
                        "phone" to phone.trim().take(30),
                        "address" to address.trim().take(200),
                        "memberEmails" to memberEmails,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                col.document(id).update(
                    mapOf(
                        "name" to cleanName,
                        "phone" to phone.trim().take(30),
                        "address" to address.trim().take(200),
                        "memberEmails" to memberEmails,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun saveCustomer(
        storeOwnerId: String,
        id: String?,
        name: String,
        phone: String,
        address: String,
    ): Result<Unit> {
        val cleanName = name.trim().take(100)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Nama pelanggan wajib diisi"))
        requireAuthUid()
        val path = "users/$storeOwnerId/customers"
        return try {
            val memberEmails = getOrLoadMemberEmails(storeOwnerId)
            val col = userDoc(storeOwnerId).collection("customers")
            if (id.isNullOrBlank()) {
                col.document().set(
                    mapOf(
                        "name" to cleanName,
                        "phone" to phone.trim().take(30),
                        "address" to address.trim().take(200),
                        "memberEmails" to memberEmails,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                col.document(id).update(
                    mapOf(
                        "name" to cleanName,
                        "phone" to phone.trim().take(30),
                        "address" to address.trim().take(200),
                        "memberEmails" to memberEmails,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun saveStaffMember(
        storeOwnerId: String,
        id: String?,
        name: String,
        email: String,
        role: String,
        active: Boolean,
    ): Result<Unit> {
        val cleanName = name.trim().take(80)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Nama user/staf wajib diisi"))
        val cleanEmail = normalizeEmail(email)
        if (cleanEmail.isNotBlank() && (!cleanEmail.contains("@") || !cleanEmail.contains("."))) {
            return Result.failure(IllegalArgumentException("Format email Google tidak valid"))
        }
        val cleanRole = if (role == "admin") "admin" else "kasir"
        requireAuthUid()
        val path = "users/$storeOwnerId/staff"
        return try {
            val storeSnap = userDoc(storeOwnerId).get().await()
            val ownerEmail = normalizeEmail(storeSnap.getString("email"))
            val existingAdmins = (storeSnap.get("adminEmails") as? List<*>)
                ?.mapNotNull { it as? String }
                ?.map(::normalizeEmail)
                ?.toMutableSet() ?: mutableSetOf()
            val existingMembers = (storeSnap.get("memberEmails") as? List<*>)
                ?.mapNotNull { it as? String }
                ?.map(::normalizeEmail)
                ?.toMutableSet() ?: mutableSetOf()

            if (ownerEmail.isNotBlank()) {
                existingAdmins.add(ownerEmail)
                existingMembers.add(ownerEmail)
            }
            existingAdmins.add(BOOTSTRAPPED_ADMIN_EMAIL)
            existingMembers.add(BOOTSTRAPPED_ADMIN_EMAIL)

            val col = userDoc(storeOwnerId).collection("staff")
            val oldEmail = if (!id.isNullOrBlank()) {
                normalizeEmail(col.document(id).get().await().getString("email"))
            } else ""

            if (oldEmail.isNotBlank() && oldEmail != cleanEmail && oldEmail != ownerEmail && oldEmail != BOOTSTRAPPED_ADMIN_EMAIL) {
                existingAdmins.remove(oldEmail)
                existingMembers.remove(oldEmail)
            }

            if (cleanEmail.isNotBlank()) {
                if (active) {
                    existingMembers.add(cleanEmail)
                    if (cleanRole == "admin") {
                        existingAdmins.add(cleanEmail)
                    } else if (cleanEmail != ownerEmail && cleanEmail != BOOTSTRAPPED_ADMIN_EMAIL) {
                        existingAdmins.remove(cleanEmail)
                    }
                } else if (cleanEmail != ownerEmail && cleanEmail != BOOTSTRAPPED_ADMIN_EMAIL) {
                    existingAdmins.remove(cleanEmail)
                    existingMembers.remove(cleanEmail)
                }
            }

            val updatedAdmins = existingAdmins.filter { it.isNotBlank() }.distinct().take(20)
            val updatedMembers = (existingMembers + updatedAdmins).filter { it.isNotBlank() }.distinct().take(50)

            userDoc(storeOwnerId).update(
                mapOf(
                    "adminEmails" to updatedAdmins,
                    "memberEmails" to updatedMembers,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            storeMemberCache[storeOwnerId] = updatedMembers

            if (id.isNullOrBlank()) {
                col.document().set(
                    mapOf(
                        "name" to cleanName,
                        "email" to cleanEmail,
                        "role" to cleanRole,
                        "active" to active,
                        "memberEmails" to updatedMembers,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                col.document(id).update(
                    mapOf(
                        "name" to cleanName,
                        "email" to cleanEmail,
                        "role" to cleanRole,
                        "active" to active,
                        "memberEmails" to updatedMembers,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            if (cleanEmail.isNotBlank() || oldEmail.isNotBlank()) {
                syncStoreMemberEmails(storeOwnerId, updatedMembers)
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun removeStaffMember(storeOwnerId: String, staff: StaffMember): Result<Unit> {
        if (staff.id == "owner_staff") {
            return Result.failure(IllegalArgumentException("Akun pemilik utama tidak dapat dihapus"))
        }
        requireAuthUid()
        val path = "users/$storeOwnerId/staff/${staff.id}"
        return try {
            val targetEmail = normalizeEmail(staff.email)
            val storeSnap = userDoc(storeOwnerId).get().await()
            val ownerEmail = normalizeEmail(storeSnap.getString("email"))
            val existingAdmins = (storeSnap.get("adminEmails") as? List<*>)
                ?.mapNotNull { it as? String }
                ?.map(::normalizeEmail)
                ?.toMutableSet() ?: mutableSetOf()
            val existingMembers = (storeSnap.get("memberEmails") as? List<*>)
                ?.mapNotNull { it as? String }
                ?.map(::normalizeEmail)
                ?.toMutableSet() ?: mutableSetOf()

            if (targetEmail.isNotBlank() && targetEmail != ownerEmail && targetEmail != BOOTSTRAPPED_ADMIN_EMAIL) {
                existingAdmins.remove(targetEmail)
                existingMembers.remove(targetEmail)
            }
            if (ownerEmail.isNotBlank()) {
                existingAdmins.add(ownerEmail)
                existingMembers.add(ownerEmail)
            }
            existingAdmins.add(BOOTSTRAPPED_ADMIN_EMAIL)
            existingMembers.add(BOOTSTRAPPED_ADMIN_EMAIL)

            val updatedAdmins = existingAdmins.filter { it.isNotBlank() }.distinct().take(20)
            val updatedMembers = (existingMembers + updatedAdmins).filter { it.isNotBlank() }.distinct().take(50)

            userDoc(storeOwnerId).collection("staff").document(staff.id).delete().await()
            userDoc(storeOwnerId).update(
                mapOf(
                    "adminEmails" to updatedAdmins,
                    "memberEmails" to updatedMembers,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            storeMemberCache[storeOwnerId] = updatedMembers

            if (targetEmail.isNotBlank()) {
                syncStoreMemberEmails(storeOwnerId, updatedMembers)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun syncStoreMemberEmails(storeOwnerId: String, memberEmails: List<String>) {
        val currentUid = auth.currentUser?.uid
        val currentEmail = currentUserEmail()
        val isDirect = currentUid == storeOwnerId || isBootstrappedAdmin()

        val collectionsWithUpdatedAt = listOf(
            "staff", "categories", "products", "suppliers", "customers",
            "shifts", "sales", "purchases", "stock_counts", "receivables", "settings",
        )
        val appendOnlyCollections = listOf("stock_movements", "audit_logs")

        val pendingUpdates = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()

        suspend fun collectDocs(collectionName: String, includeUpdatedAt: Boolean) {
            val snap = if (isDirect) {
                userDoc(storeOwnerId).collection(collectionName).get().await()
            } else {
                userDoc(storeOwnerId).collection(collectionName)
                    .whereArrayContains("memberEmails", currentEmail)
                    .get()
                    .await()
            }
            snap.documents.forEach { doc ->
                val payload = if (includeUpdatedAt) {
                    mapOf(
                        "memberEmails" to memberEmails,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                } else {
                    mapOf("memberEmails" to memberEmails)
                }
                pendingUpdates.add(doc.reference to payload)
            }
        }

        collectionsWithUpdatedAt.forEach { collectDocs(it, includeUpdatedAt = true) }
        appendOnlyCollections.forEach { collectDocs(it, includeUpdatedAt = false) }

        pendingUpdates.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { (ref, payload) -> batch.update(ref, payload) }
            batch.commit().await()
        }
    }

    override suspend fun openShift(storeOwnerId: String, staffName: String, openingCash: Long): Result<Unit> {
        if (openingCash < 0) return Result.failure(IllegalArgumentException("Modal awal tidak boleh negatif"))
        requireAuthUid()
        val path = "users/$storeOwnerId/shifts"
        return try {
            val memberEmails = getOrLoadMemberEmails(storeOwnerId)
            userDoc(storeOwnerId).collection("shifts").document().set(
                mapOf(
                    "staffName" to staffName.ifBlank { "Kasir" }.take(80),
                    "openingCash" to openingCash,
                    "closingCash" to 0L,
                    "expectedCash" to openingCash,
                    "status" to "open",
                    "memberEmails" to memberEmails,
                    "openedAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun closeShift(storeOwnerId: String, shift: Shift, closingCash: Long): Result<Unit> {
        if (closingCash < 0) return Result.failure(IllegalArgumentException("Kas fisik tidak boleh negatif"))
        requireAuthUid()
        val path = "users/$storeOwnerId/shifts/${shift.id}"
        return try {
            userDoc(storeOwnerId).collection("shifts").document(shift.id).update(
                mapOf(
                    "closingCash" to closingCash,
                    "expectedCash" to shift.expectedCash,
                    "status" to "closed",
                    "closedAt" to FieldValue.serverTimestamp(),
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

    override suspend fun checkoutSale(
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
    ): Result<ReceiptPayload> {
        if (lines.isEmpty()) return Result.failure(IllegalArgumentException("Keranjang masih kosong"))
        val subtotal = lines.sumOf { it.subtotal }
        val cleanDiscount = discount.coerceIn(0L, subtotal)
        val total = (subtotal - cleanDiscount).coerceAtLeast(0L)
        val totalCost = lines.sumOf { it.totalCost }

        if (paymentMethod == PaymentMethod.CASH && paidAmount < total) {
            return Result.failure(IllegalArgumentException("Jumlah bayar tunai kurang dari total belanja"))
        }
        if (paymentMethod == PaymentMethod.CREDIT && customer == null) {
            return Result.failure(IllegalArgumentException("Pilih pelanggan untuk transaksi piutang / tempo"))
        }

        requireAuthUid()
        val salePath = "users/$storeOwnerId/sales/$clientUuid"
        return try {
            val memberEmails = getOrLoadMemberEmails(storeOwnerId)

            val existingSale = userDoc(storeOwnerId).collection("sales").document(clientUuid).get().await()
            if (existingSale.exists()) {
                val saleObj = existingSale.toObject(Sale::class.java, ServerTimestampBehavior.ESTIMATE)!!
                val items = getSaleItems(storeOwnerId, clientUuid).getOrDefault(emptyList())
                return Result.success(ReceiptPayload(saleObj, items))
            }

            val invoiceNo = generateInvoiceNo("INV")
            val effectivePaid = when (paymentMethod) {
                PaymentMethod.CASH -> paidAmount
                PaymentMethod.CREDIT -> paidAmount.coerceIn(0L, total)
                else -> total
            }
            val changeAmount = if (paymentMethod == PaymentMethod.CASH) {
                (effectivePaid - total).coerceAtLeast(0L)
            } else 0L
            val saleStatus = if (paymentMethod == PaymentMethod.CREDIT && effectivePaid < total) "credit" else "paid"
            val cleanStaff = staffName.ifBlank { "Kasir" }.take(80)

            val batch = db.batch()
            val saleRef = userDoc(storeOwnerId).collection("sales").document(clientUuid)
            val saleMap = mapOf(
                "clientUuid" to clientUuid,
                "invoiceNo" to invoiceNo,
                "shiftId" to (activeShift?.id ?: ""),
                "staffName" to cleanStaff,
                "customerId" to (customer?.id ?: ""),
                "customerName" to (customer?.name ?: "Umum").take(100),
                "subtotal" to subtotal,
                "discount" to cleanDiscount,
                "total" to total,
                "totalCost" to totalCost,
                "paymentMethod" to paymentMethod.key,
                "paidAmount" to effectivePaid,
                "changeAmount" to changeAmount,
                "status" to saleStatus,
                "itemCount" to lines.size.toLong(),
                "memberEmails" to memberEmails,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            batch.set(saleRef, saleMap)

            val createdItems = mutableListOf<SaleItem>()
            lines.forEach { line ->
                val itemRef = saleRef.collection("items").document()
                val itemMap = mapOf(
                    "productId" to line.product.id,
                    "productName" to line.product.name.take(100),
                    "qty" to line.qty,
                    "unitPrice" to line.product.sellPrice,
                    "costPrice" to line.product.costPrice,
                    "subtotal" to line.subtotal,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
                batch.set(itemRef, itemMap)
                createdItems.add(
                    SaleItem(
                        id = itemRef.id,
                        productId = line.product.id,
                        productName = line.product.name,
                        qty = line.qty,
                        unitPrice = line.product.sellPrice,
                        costPrice = line.product.costPrice,
                        subtotal = line.subtotal,
                        createdAt = Timestamp.now(),
                    )
                )

                val prodRef = userDoc(storeOwnerId).collection("products").document(line.product.id)
                batch.update(
                    prodRef,
                    mapOf(
                        "stock" to FieldValue.increment(-line.qty),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )

                val movRef = userDoc(storeOwnerId).collection("stock_movements").document()
                batch.set(
                    movRef,
                    mapOf(
                        "productId" to line.product.id,
                        "productName" to line.product.name.take(100),
                        "staffName" to cleanStaff,
                        "type" to "sale",
                        "qty" to -line.qty,
                        "refType" to "sale",
                        "refId" to clientUuid,
                        "note" to "Penjualan $invoiceNo",
                        "memberEmails" to memberEmails,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            if (activeShift != null && activeShift.status == "open" && paymentMethod == PaymentMethod.CASH) {
                batch.update(
                    userDoc(storeOwnerId).collection("shifts").document(activeShift.id),
                    mapOf(
                        "expectedCash" to FieldValue.increment(total),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            if (saleStatus == "credit" && customer != null) {
                val recRef = userDoc(storeOwnerId).collection("receivables").document()
                val recStatus = if (effectivePaid > 0) "partial" else "open"
                batch.set(
                    recRef,
                    mapOf(
                        "saleId" to clientUuid,
                        "invoiceNo" to invoiceNo,
                        "customerId" to customer.id,
                        "customerName" to customer.name.take(100),
                        "total" to total,
                        "paid" to effectivePaid,
                        "dueDateMillis" to dueDateMillis,
                        "status" to recStatus,
                        "memberEmails" to memberEmails,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                if (effectivePaid > 0L) {
                    val payRef = recRef.collection("payments").document()
                    batch.set(
                        payRef,
                        mapOf(
                            "amount" to effectivePaid,
                            "method" to "cash",
                            "note" to "Uang muka $invoiceNo",
                            "paidAt" to FieldValue.serverTimestamp(),
                            "createdAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }

            batch.commit().await()

            val receiptSale = Sale(
                id = clientUuid,
                clientUuid = clientUuid,
                invoiceNo = invoiceNo,
                shiftId = activeShift?.id ?: "",
                staffName = cleanStaff,
                customerId = customer?.id ?: "",
                customerName = customer?.name ?: "Umum",
                subtotal = subtotal,
                discount = cleanDiscount,
                total = total,
                totalCost = totalCost,
                paymentMethod = paymentMethod.key,
                paidAmount = effectivePaid,
                changeAmount = changeAmount,
                status = saleStatus,
                itemCount = lines.size.toLong(),
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now(),
            )
            Result.success(ReceiptPayload(receiptSale, createdItems))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, salePath)
            Result.failure(e)
        }
    }

    override suspend fun getSaleItems(storeOwnerId: String, saleId: String): Result<List<SaleItem>> {
        requireAuthUid()
        val path = "users/$storeOwnerId/sales/$saleId/items"
        return try {
            val snap = userDoc(storeOwnerId).collection("sales").document(saleId).collection("items").get().await()
            val list = snap.toObjects(SaleItem::class.java, ServerTimestampBehavior.ESTIMATE)
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    override suspend fun voidSale(storeOwnerId: String, sale: Sale, reason: String, staffName: String): Result<Unit> {
        if (sale.status == "void") return Result.failure(IllegalStateException("Transaksi sudah di-void"))
        requireAuthUid()
        val path = "users/$storeOwnerId/sales/${sale.id}"
        return try {
            val memberEmails = getOrLoadMemberEmails(storeOwnerId)
            val saleItemsSnap = userDoc(storeOwnerId).collection("sales").document(sale.id).collection("items").get().await()
            val saleItems = saleItemsSnap.toObjects(SaleItem::class.java, ServerTimestampBehavior.ESTIMATE)
            val cleanStaff = staffName.ifBlank { "Admin" }.take(80)
            val cleanReason = reason.trim().ifEmpty { "Dibatalkan kasir/admin" }.take(150)

            val existingProductIds = mutableSetOf<String>()
            for (item in saleItems) {
                val pSnap = userDoc(storeOwnerId).collection("products").document(item.productId).get().await()
                if (pSnap.exists()) existingProductIds.add(item.productId)
            }

            val batch = db.batch()
            batch.update(
                userDoc(storeOwnerId).collection("sales").document(sale.id),
                mapOf(
                    "status" to "void",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            saleItems.forEach { item ->
                if (item.productId in existingProductIds) {
                    batch.update(
                        userDoc(storeOwnerId).collection("products").document(item.productId),
                        mapOf(
                            "stock" to FieldValue.increment(item.qty),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                val movRef = userDoc(storeOwnerId).collection("stock_movements").document()
                batch.set(
                    movRef,
                    mapOf(
                        "productId" to item.productId,
                        "productName" to item.productName.take(100),
                        "staffName" to cleanStaff,
                        "type" to "void",
                        "qty" to item.qty,
                        "refType" to "sale",
                        "refId" to sale.id,
                        "note" to "Void ${sale.invoiceNo}: $cleanReason".take(200),
                        "memberEmails" to memberEmails,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            val logRef = userDoc(storeOwnerId).collection("audit_logs").document()
            batch.set(
                logRef,
                mapOf(
                    "staffName" to cleanStaff,
                    "action" to "void_sale",
                    "entity" to "sales",
                    "entityId" to sale.id,
                    "oldValue" to "invoice=${sale.invoiceNo},status=${sale.status},total=${sale.total}",
                    "newValue" to "status=void,reason=$cleanReason".take(500),
                    "memberEmails" to memberEmails,
                    "createdAt" to FieldValue.serverTimestamp(),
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

    override suspend fun receivePurchase(
        storeOwnerId: String,
        supplier: Supplier?,
        invoiceNo: String,
        lines: List<PurchaseLineInput>,
        staffName: String,
    ): Result<Unit> {
        if (lines.isEmpty()) return Result.failure(IllegalArgumentException("Daftar barang pembelian kosong"))
        requireAuthUid()
        val path = "users/$storeOwnerId/purchases"
        return try {
            val memberEmails = getOrLoadMemberEmails(storeOwnerId)
            val cleanStaff = staffName.ifBlank { "Admin" }.take(80)
            val cleanInv = invoiceNo.trim().ifEmpty { generateInvoiceNo("PO") }.take(40)
            val total = lines.sumOf { it.subtotal }

            val batch = db.batch()
            val purchaseRef = userDoc(storeOwnerId).collection("purchases").document()
            batch.set(
                purchaseRef,
                mapOf(
                    "supplierId" to (supplier?.id ?: ""),
                    "supplierName" to (supplier?.name ?: "Supplier Umum").take(100),
                    "staffName" to cleanStaff,
                    "invoiceNo" to cleanInv,
                    "total" to total,
                    "status" to "received",
                    "purchaseDateMillis" to System.currentTimeMillis(),
                    "itemCount" to lines.size.toLong(),
                    "memberEmails" to memberEmails,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            lines.forEach { line ->
                val itemRef = purchaseRef.collection("items").document()
                batch.set(
                    itemRef,
                    mapOf(
                        "productId" to line.product.id,
                        "productName" to line.product.name.take(100),
                        "qty" to line.qty,
                        "costPrice" to line.costPrice,
                        "subtotal" to line.subtotal,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
                batch.update(
                    userDoc(storeOwnerId).collection("products").document(line.product.id),
                    mapOf(
                        "stock" to FieldValue.increment(line.qty),
                        "costPrice" to line.costPrice,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                val movRef = userDoc(storeOwnerId).collection("stock_movements").document()
                batch.set(
                    movRef,
                    mapOf(
                        "productId" to line.product.id,
                        "productName" to line.product.name.take(100),
                        "staffName" to cleanStaff,
                        "type" to "in",
                        "qty" to line.qty,
                        "refType" to "purchase",
                        "refId" to purchaseRef.id,
                        "note" to "Pembelian $cleanInv",
                        "memberEmails" to memberEmails,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun finalizeStockCount(
        storeOwnerId: String,
        lines: List<StockCountLineInput>,
        note: String,
        staffName: String,
    ): Result<Unit> {
        if (lines.isEmpty()) return Result.failure(IllegalArgumentException("Pilih minimal 1 produk untuk stock opname"))
        requireAuthUid()
        val path = "users/$storeOwnerId/stock_counts"
        return try {
            val memberEmails = getOrLoadMemberEmails(storeOwnerId)
            val cleanStaff = staffName.ifBlank { "Admin" }.take(80)
            val cleanNote = note.trim().ifEmpty { "Stock opname rutin" }.take(200)
            val totalDiff = lines.sumOf { it.difference }

            val batch = db.batch()
            val countRef = userDoc(storeOwnerId).collection("stock_counts").document()
            batch.set(
                countRef,
                mapOf(
                    "staffName" to cleanStaff,
                    "status" to "final",
                    "countDateMillis" to System.currentTimeMillis(),
                    "note" to cleanNote,
                    "itemCount" to lines.size.toLong(),
                    "totalDiff" to totalDiff,
                    "memberEmails" to memberEmails,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            lines.forEach { line ->
                val itemRef = countRef.collection("items").document()
                batch.set(
                    itemRef,
                    mapOf(
                        "productId" to line.product.id,
                        "productName" to line.product.name.take(100),
                        "systemQty" to line.product.stock,
                        "physicalQty" to line.physicalQty,
                        "difference" to line.difference,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
                if (line.difference != 0L) {
                    batch.update(
                        userDoc(storeOwnerId).collection("products").document(line.product.id),
                        mapOf(
                            "stock" to line.physicalQty,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    val movRef = userDoc(storeOwnerId).collection("stock_movements").document()
                    batch.set(
                        movRef,
                        mapOf(
                            "productId" to line.product.id,
                            "productName" to line.product.name.take(100),
                            "staffName" to cleanStaff,
                            "type" to "adjust",
                            "qty" to line.difference,
                            "refType" to "stock_count",
                            "refId" to countRef.id,
                            "note" to "Opname: $cleanNote".take(200),
                            "memberEmails" to memberEmails,
                            "createdAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }

            val logRef = userDoc(storeOwnerId).collection("audit_logs").document()
            batch.set(
                logRef,
                mapOf(
                    "staffName" to cleanStaff,
                    "action" to "stock_opname",
                    "entity" to "stock_counts",
                    "entityId" to countRef.id,
                    "oldValue" to "items=${lines.size}",
                    "newValue" to "totalDiff=$totalDiff,note=$cleanNote".take(500),
                    "memberEmails" to memberEmails,
                    "createdAt" to FieldValue.serverTimestamp(),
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

    override suspend fun getReceivablePayments(storeOwnerId: String, receivableId: String): Result<List<ReceivablePayment>> {
        requireAuthUid()
        val path = "users/$storeOwnerId/receivables/$receivableId/payments"
        return try {
            val snap = userDoc(storeOwnerId).collection("receivables")
                .document(receivableId)
                .collection("payments")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .get()
                .await()
            Result.success(snap.toObjects(ReceivablePayment::class.java, ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    override suspend fun recordReceivablePayment(
        storeOwnerId: String,
        receivable: Receivable,
        amount: Long,
        method: PaymentMethod,
        note: String,
    ): Result<Unit> {
        if (amount <= 0L) return Result.failure(IllegalArgumentException("Nominal cicilan harus > 0"))
        if (amount > receivable.remaining) {
            return Result.failure(IllegalArgumentException("Nominal melebihi sisa piutang"))
        }
        if (method == PaymentMethod.CREDIT) {
            return Result.failure(IllegalArgumentException("Pilih metode Tunai, QRIS, atau Transfer"))
        }
        requireAuthUid()
        val path = "users/$storeOwnerId/receivables/${receivable.id}"
        return try {
            val newPaid = receivable.paid + amount
            val newStatus = if (newPaid >= receivable.total) "paid" else "partial"

            val recRef = userDoc(storeOwnerId).collection("receivables").document(receivable.id)
            val saleRef = userDoc(storeOwnerId).collection("sales").document(receivable.saleId)
            val saleSnap = saleRef.get().await()

            val batch = db.batch()
            val payRef = recRef.collection("payments").document()
            batch.set(
                payRef,
                mapOf(
                    "amount" to amount,
                    "method" to method.key,
                    "note" to note.trim().take(200),
                    "paidAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                recRef,
                mapOf(
                    "paid" to newPaid,
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            if (saleSnap.exists() && saleSnap.getString("status") == "credit") {
                batch.update(
                    saleRef,
                    mapOf(
                        "paidAmount" to newPaid,
                        "status" to if (newStatus == "paid") "paid" else "credit",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun seedStarterCatalog(storeOwnerId: String, staffName: String): Result<Unit> {
        requireAuthUid()
        val path = "users/$storeOwnerId/products"
        return try {
            val memberEmails = getOrLoadMemberEmails(storeOwnerId)
            val batch = db.batch()
            val catFood = userDoc(storeOwnerId).collection("categories").document()
            val catDrink = userDoc(storeOwnerId).collection("categories").document()
            val catSnack = userDoc(storeOwnerId).collection("categories").document()

            batch.set(
                catFood,
                mapOf(
                    "name" to "Makanan",
                    "memberEmails" to memberEmails,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                catDrink,
                mapOf(
                    "name" to "Minuman",
                    "memberEmails" to memberEmails,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                catSnack,
                mapOf(
                    "name" to "Sembako & Snack",
                    "memberEmails" to memberEmails,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            data class Starter(
                val catId: String,
                val catName: String,
                val sku: String,
                val barcode: String,
                val name: String,
                val unit: String,
                val cost: Long,
                val sell: Long,
                val stock: Long,
                val min: Long,
            )

            val items = listOf(
                Starter(catDrink.id, "Minuman", "MNM-001", "8991001", "Es Kopi Susu Gula Aren", "cup", 8000, 18000, 35, 8),
                Starter(catDrink.id, "Minuman", "MNM-002", "8991002", "Teh Tarik Dingin", "cup", 5000, 12000, 28, 8),
                Starter(catDrink.id, "Minuman", "MNM-003", "8991003", "Air Mineral 600ml", "botol", 2200, 4000, 48, 12),
                Starter(catFood.id, "Makanan", "MKN-001", "8992001", "Nasi Goreng Spesial", "porsi", 12000, 22000, 20, 5),
                Starter(catFood.id, "Makanan", "MKN-002", "8992002", "Mie Ayam Bakso", "porsi", 10000, 18000, 4, 5),
                Starter(catSnack.id, "Sembako & Snack", "SNK-001", "8993001", "Keripik Singkong Pedas", "bks", 6500, 12000, 24, 6),
                Starter(catSnack.id, "Sembako & Snack", "SNK-002", "8993002", "Minyak Goreng 1L", "pouch", 15500, 19000, 14, 5),
                Starter(catSnack.id, "Sembako & Snack", "SNK-003", "8993003", "Beras Premium 5kg", "sak", 64000, 74000, 3, 5),
            )

            items.forEach { item ->
                val prodRef = userDoc(storeOwnerId).collection("products").document()
                batch.set(
                    prodRef,
                    mapOf(
                        "categoryId" to item.catId,
                        "categoryName" to item.catName,
                        "sku" to item.sku,
                        "barcode" to item.barcode,
                        "name" to item.name,
                        "unit" to item.unit,
                        "costPrice" to item.cost,
                        "sellPrice" to item.sell,
                        "stock" to item.stock,
                        "minStock" to item.min,
                        "active" to true,
                        "memberEmails" to memberEmails,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                val movRef = userDoc(storeOwnerId).collection("stock_movements").document()
                batch.set(
                    movRef,
                    mapOf(
                        "productId" to prodRef.id,
                        "productName" to item.name,
                        "staffName" to staffName.ifBlank { "Admin" }.take(80),
                        "type" to "in",
                        "qty" to item.stock,
                        "refType" to "manual",
                        "refId" to prodRef.id,
                        "note" to "Stok awal katalog UMKM",
                        "memberEmails" to memberEmails,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            val supRef = userDoc(storeOwnerId).collection("suppliers").document()
            batch.set(
                supRef,
                mapOf(
                    "name" to "PT Sumber Makmur Grosir",
                    "phone" to "0812-3456-7890",
                    "address" to "Jl. Raya Perdagangan No. 12",
                    "memberEmails" to memberEmails,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            val custRef = userDoc(storeOwnerId).collection("customers").document()
            batch.set(
                custRef,
                mapOf(
                    "name" to "Bu Rina (Warung Sebelah)",
                    "phone" to "0857-9988-1122",
                    "address" to "Jl. Melati No. 8",
                    "memberEmails" to memberEmails,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    private fun generateInvoiceNo(prefix: String): String {
        val datePart = SimpleDateFormat("yyMMdd", Locale.US).format(Date())
        val suffix = UUID.randomUUID().toString().take(4).uppercase(Locale.US)
        return "$prefix-$datePart-$suffix"
    }
}
