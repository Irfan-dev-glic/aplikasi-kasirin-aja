package com.example.data.local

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
import com.example.data.model.Supplier
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class LocalKasirinDataSource(
    private val storageFile: File,
) : PosDataSource {

    companion object {
        const val LOCAL_OWNER_ID = "local_emulator_store"
    }

    private data class LocalStoreState(
        val storeAccount: StoreAccount = StoreAccount(
            id = LOCAL_OWNER_ID,
            userId = LOCAL_OWNER_ID,
            name = "Kasir / Pemilik",
            email = "",
            storeName = "Toko Kasirin",
            role = "admin",
            active = true,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now(),
        ),
        val settings: Map<String, String> = mapOf(
            "receipt_footer" to "Terima kasih telah berbelanja!"
        ),
        val categories: List<Category> = emptyList(),
        val products: List<Product> = emptyList(),
        val suppliers: List<Supplier> = emptyList(),
        val customers: List<Customer> = emptyList(),
        val staff: List<StaffMember> = listOf(
            StaffMember(
                id = "owner_staff",
                name = "Pemilik Toko",
                email = "",
                role = "admin",
                active = true,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now(),
            )
        ),
        val shifts: List<Shift> = emptyList(),
        val sales: List<Sale> = emptyList(),
        val saleItemsBySaleId: Map<String, List<SaleItem>> = emptyMap(),
        val purchases: List<Purchase> = emptyList(),
        val stockMovements: List<StockMovement> = emptyList(),
        val stockCounts: List<StockCount> = emptyList(),
        val receivables: List<Receivable> = emptyList(),
        val receivablePaymentsByRecId: Map<String, List<ReceivablePayment>> = emptyMap(),
        val auditLogs: List<AuditLog> = emptyList(),
    )

    private val mutex = Mutex()
    private val stateFlow = MutableStateFlow(loadInitialState())

    private fun newId(): String = UUID.randomUUID().toString().replace("-", "").take(16)

    private fun generateInvoiceNo(prefix: String): String {
        val datePart = SimpleDateFormat("yyMMdd", Locale.US).format(Date())
        val suffix = UUID.randomUUID().toString().take(4).uppercase(Locale.US)
        return "$prefix-$datePart-$suffix"
    }

    private fun Timestamp?.toMillis(): Long = this?.toDate()?.time ?: System.currentTimeMillis()
    private fun millisToTs(ms: Long): Timestamp = Timestamp(Date(ms))

    private fun loadInitialState(): LocalStoreState {
        return try {
            if (!storageFile.exists()) return LocalStoreState()
            val raw = storageFile.readText()
            if (raw.isBlank()) return LocalStoreState()
            val root = JSONObject(raw)

            val accJson = root.optJSONObject("storeAccount")
            val storeAccount = if (accJson != null) {
                StoreAccount(
                    id = LOCAL_OWNER_ID,
                    userId = LOCAL_OWNER_ID,
                    name = accJson.optString("name", "Kasir / Pemilik"),
                    email = accJson.optString("email", ""),
                    storeName = accJson.optString("storeName", "Toko Kasirin"),
                    role = accJson.optString("role", "admin"),
                    active = accJson.optBoolean("active", true),
                    createdAt = millisToTs(accJson.optLong("createdAtMillis", System.currentTimeMillis())),
                    updatedAt = millisToTs(accJson.optLong("updatedAtMillis", System.currentTimeMillis())),
                )
            } else LocalStoreState().storeAccount

            val settingsMap = mutableMapOf("receipt_footer" to "Terima kasih telah berbelanja!")
            root.optJSONObject("settings")?.let { sObj ->
                val keys = sObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    settingsMap[k] = sObj.optString(k, "")
                }
            }

            val categories = root.optJSONArray("categories").mapObjects { j ->
                Category(
                    id = j.getString("id"),
                    name = j.getString("name"),
                    createdAt = millisToTs(j.optLong("createdAtMillis")),
                    updatedAt = millisToTs(j.optLong("updatedAtMillis")),
                )
            }

            val products = root.optJSONArray("products").mapObjects { j ->
                Product(
                    id = j.getString("id"),
                    categoryId = j.optString("categoryId", ""),
                    categoryName = j.optString("categoryName", "Umum"),
                    sku = j.optString("sku", ""),
                    barcode = j.optString("barcode", ""),
                    name = j.getString("name"),
                    unit = j.optString("unit", "pcs"),
                    costPrice = j.optLong("costPrice", 0L),
                    sellPrice = j.optLong("sellPrice", 0L),
                    stock = j.optLong("stock", 0L),
                    minStock = j.optLong("minStock", 5L),
                    active = j.optBoolean("active", true),
                    createdAt = millisToTs(j.optLong("createdAtMillis")),
                    updatedAt = millisToTs(j.optLong("updatedAtMillis")),
                )
            }

            val suppliers = root.optJSONArray("suppliers").mapObjects { j ->
                Supplier(
                    id = j.getString("id"),
                    name = j.getString("name"),
                    phone = j.optString("phone", ""),
                    address = j.optString("address", ""),
                    createdAt = millisToTs(j.optLong("createdAtMillis")),
                    updatedAt = millisToTs(j.optLong("updatedAtMillis")),
                )
            }

            val customers = root.optJSONArray("customers").mapObjects { j ->
                Customer(
                    id = j.getString("id"),
                    name = j.getString("name"),
                    phone = j.optString("phone", ""),
                    address = j.optString("address", ""),
                    createdAt = millisToTs(j.optLong("createdAtMillis")),
                    updatedAt = millisToTs(j.optLong("updatedAtMillis")),
                )
            }

            val staff = root.optJSONArray("staff").mapObjects { j ->
                StaffMember(
                    id = j.getString("id"),
                    name = j.getString("name"),
                    email = j.optString("email", ""),
                    role = j.optString("role", "kasir"),
                    active = j.optBoolean("active", true),
                    createdAt = millisToTs(j.optLong("createdAtMillis")),
                    updatedAt = millisToTs(j.optLong("updatedAtMillis")),
                )
            }.ifEmpty { LocalStoreState().staff }

            val shifts = root.optJSONArray("shifts").mapObjects { j ->
                val closedMillis = j.optLong("closedAtMillis", -1L)
                Shift(
                    id = j.getString("id"),
                    staffName = j.optString("staffName", "Kasir"),
                    openingCash = j.optLong("openingCash", 0L),
                    closingCash = j.optLong("closingCash", 0L),
                    expectedCash = j.optLong("expectedCash", 0L),
                    status = j.optString("status", "open"),
                    openedAt = millisToTs(j.optLong("openedAtMillis")),
                    closedAt = if (closedMillis > 0L) millisToTs(closedMillis) else null,
                    createdAt = millisToTs(j.optLong("createdAtMillis")),
                    updatedAt = millisToTs(j.optLong("updatedAtMillis")),
                )
            }

            val sales = root.optJSONArray("sales").mapObjects { j ->
                Sale(
                    id = j.getString("id"),
                    clientUuid = j.optString("clientUuid", j.getString("id")),
                    invoiceNo = j.optString("invoiceNo", ""),
                    shiftId = j.optString("shiftId", ""),
                    staffName = j.optString("staffName", "Kasir"),
                    customerId = j.optString("customerId", ""),
                    customerName = j.optString("customerName", "Umum"),
                    subtotal = j.optLong("subtotal", 0L),
                    discount = j.optLong("discount", 0L),
                    total = j.optLong("total", 0L),
                    totalCost = j.optLong("totalCost", 0L),
                    paymentMethod = j.optString("paymentMethod", "cash"),
                    paidAmount = j.optLong("paidAmount", 0L),
                    changeAmount = j.optLong("changeAmount", 0L),
                    status = j.optString("status", "paid"),
                    itemCount = j.optLong("itemCount", 0L),
                    createdAt = millisToTs(j.optLong("createdAtMillis")),
                    updatedAt = millisToTs(j.optLong("updatedAtMillis")),
                )
            }

            val saleItemsMap = mutableMapOf<String, List<SaleItem>>()
            root.optJSONObject("saleItemsBySaleId")?.let { siObj ->
                val keys = siObj.keys()
                while (keys.hasNext()) {
                    val saleId = keys.next()
                    saleItemsMap[saleId] = siObj.optJSONArray(saleId).mapObjects { j ->
                        SaleItem(
                            id = j.getString("id"),
                            productId = j.optString("productId", ""),
                            productName = j.optString("productName", ""),
                            qty = j.optLong("qty", 0L),
                            unitPrice = j.optLong("unitPrice", 0L),
                            costPrice = j.optLong("costPrice", 0L),
                            subtotal = j.optLong("subtotal", 0L),
                            createdAt = millisToTs(j.optLong("createdAtMillis")),
                        )
                    }
                }
            }

            val purchases = root.optJSONArray("purchases").mapObjects { j ->
                Purchase(
                    id = j.getString("id"),
                    supplierId = j.optString("supplierId", ""),
                    supplierName = j.optString("supplierName", "Supplier Umum"),
                    staffName = j.optString("staffName", "Admin"),
                    invoiceNo = j.optString("invoiceNo", ""),
                    total = j.optLong("total", 0L),
                    status = j.optString("status", "received"),
                    purchaseDateMillis = j.optLong("purchaseDateMillis", 0L),
                    itemCount = j.optLong("itemCount", 0L),
                    createdAt = millisToTs(j.optLong("createdAtMillis")),
                    updatedAt = millisToTs(j.optLong("updatedAtMillis")),
                )
            }

            val movements = root.optJSONArray("stockMovements").mapObjects { j ->
                StockMovement(
                    id = j.getString("id"),
                    productId = j.optString("productId", ""),
                    productName = j.optString("productName", ""),
                    staffName = j.optString("staffName", "Admin"),
                    type = j.optString("type", "in"),
                    qty = j.optLong("qty", 0L),
                    refType = j.optString("refType", "manual"),
                    refId = j.optString("refId", ""),
                    note = j.optString("note", ""),
                    createdAt = millisToTs(j.optLong("createdAtMillis")),
                )
            }

            val stockCounts = root.optJSONArray("stockCounts").mapObjects { j ->
                StockCount(
                    id = j.getString("id"),
                    staffName = j.optString("staffName", "Admin"),
                    status = j.optString("status", "final"),
                    countDateMillis = j.optLong("countDateMillis", 0L),
                    note = j.optString("note", ""),
                    itemCount = j.optLong("itemCount", 0L),
                    totalDiff = j.optLong("totalDiff", 0L),
                    createdAt = millisToTs(j.optLong("createdAtMillis")),
                    updatedAt = millisToTs(j.optLong("updatedAtMillis")),
                )
            }

            val receivables = root.optJSONArray("receivables").mapObjects { j ->
                Receivable(
                    id = j.getString("id"),
                    saleId = j.optString("saleId", ""),
                    invoiceNo = j.optString("invoiceNo", ""),
                    customerId = j.optString("customerId", ""),
                    customerName = j.optString("customerName", ""),
                    total = j.optLong("total", 0L),
                    paid = j.optLong("paid", 0L),
                    dueDateMillis = j.optLong("dueDateMillis", 0L),
                    status = j.optString("status", "open"),
                    createdAt = millisToTs(j.optLong("createdAtMillis")),
                    updatedAt = millisToTs(j.optLong("updatedAtMillis")),
                )
            }

            val paymentsMap = mutableMapOf<String, List<ReceivablePayment>>()
            root.optJSONObject("receivablePaymentsByRecId")?.let { rpObj ->
                val keys = rpObj.keys()
                while (keys.hasNext()) {
                    val recId = keys.next()
                    paymentsMap[recId] = rpObj.optJSONArray(recId).mapObjects { j ->
                        ReceivablePayment(
                            id = j.getString("id"),
                            amount = j.optLong("amount", 0L),
                            method = j.optString("method", "cash"),
                            note = j.optString("note", ""),
                            paidAt = millisToTs(j.optLong("paidAtMillis")),
                            createdAt = millisToTs(j.optLong("createdAtMillis")),
                        )
                    }
                }
            }

            val auditLogs = root.optJSONArray("auditLogs").mapObjects { j ->
                AuditLog(
                    id = j.getString("id"),
                    staffName = j.optString("staffName", ""),
                    action = j.optString("action", ""),
                    entity = j.optString("entity", ""),
                    entityId = j.optString("entityId", ""),
                    oldValue = j.optString("oldValue", ""),
                    newValue = j.optString("newValue", ""),
                    createdAt = millisToTs(j.optLong("createdAtMillis")),
                )
            }

            LocalStoreState(
                storeAccount = storeAccount,
                settings = settingsMap,
                categories = categories,
                products = products,
                suppliers = suppliers,
                customers = customers,
                staff = staff,
                shifts = shifts,
                sales = sales,
                saleItemsBySaleId = saleItemsMap,
                purchases = purchases,
                stockMovements = movements,
                stockCounts = stockCounts,
                receivables = receivables,
                receivablePaymentsByRecId = paymentsMap,
                auditLogs = auditLogs,
            )
        } catch (_: Exception) {
            LocalStoreState()
        }
    }

    private inline fun <T> JSONArray?.mapObjects(transform: (JSONObject) -> T): List<T> {
        if (this == null) return emptyList()
        val list = ArrayList<T>(length())
        for (i in 0 until length()) {
            val obj = optJSONObject(i) ?: continue
            list.add(transform(obj))
        }
        return list
    }

    private suspend fun updateAndPersist(block: (LocalStoreState) -> LocalStoreState) {
        mutex.withLock {
            val next = block(stateFlow.value)
            stateFlow.value = next
            withContext(Dispatchers.IO) {
                persistState(next)
            }
        }
    }

    private fun persistState(state: LocalStoreState) {
        try {
            storageFile.parentFile?.mkdirs()
            val root = JSONObject().apply {
                put("storeAccount", JSONObject().apply {
                    put("name", state.storeAccount.name)
                    put("email", state.storeAccount.email)
                    put("storeName", state.storeAccount.storeName)
                    put("role", state.storeAccount.role)
                    put("active", state.storeAccount.active)
                    put("createdAtMillis", state.storeAccount.createdAt.toMillis())
                    put("updatedAtMillis", state.storeAccount.updatedAt.toMillis())
                })
                put("settings", JSONObject().apply {
                    state.settings.forEach { (k, v) -> put(k, v) }
                })
                put("categories", JSONArray().apply {
                    state.categories.forEach { c ->
                        put(JSONObject().apply {
                            put("id", c.id)
                            put("name", c.name)
                            put("createdAtMillis", c.createdAt.toMillis())
                            put("updatedAtMillis", c.updatedAt.toMillis())
                        })
                    }
                })
                put("products", JSONArray().apply {
                    state.products.forEach { p ->
                        put(JSONObject().apply {
                            put("id", p.id)
                            put("categoryId", p.categoryId)
                            put("categoryName", p.categoryName)
                            put("sku", p.sku)
                            put("barcode", p.barcode)
                            put("name", p.name)
                            put("unit", p.unit)
                            put("costPrice", p.costPrice)
                            put("sellPrice", p.sellPrice)
                            put("stock", p.stock)
                            put("minStock", p.minStock)
                            put("active", p.active)
                            put("createdAtMillis", p.createdAt.toMillis())
                            put("updatedAtMillis", p.updatedAt.toMillis())
                        })
                    }
                })
                put("suppliers", JSONArray().apply {
                    state.suppliers.forEach { s ->
                        put(JSONObject().apply {
                            put("id", s.id)
                            put("name", s.name)
                            put("phone", s.phone)
                            put("address", s.address)
                            put("createdAtMillis", s.createdAt.toMillis())
                            put("updatedAtMillis", s.updatedAt.toMillis())
                        })
                    }
                })
                put("customers", JSONArray().apply {
                    state.customers.forEach { c ->
                        put(JSONObject().apply {
                            put("id", c.id)
                            put("name", c.name)
                            put("phone", c.phone)
                            put("address", c.address)
                            put("createdAtMillis", c.createdAt.toMillis())
                            put("updatedAtMillis", c.updatedAt.toMillis())
                        })
                    }
                })
                put("staff", JSONArray().apply {
                    state.staff.forEach { st ->
                        put(JSONObject().apply {
                            put("id", st.id)
                            put("name", st.name)
                            put("email", st.email)
                            put("role", st.role)
                            put("active", st.active)
                            put("createdAtMillis", st.createdAt.toMillis())
                            put("updatedAtMillis", st.updatedAt.toMillis())
                        })
                    }
                })
                put("shifts", JSONArray().apply {
                    state.shifts.forEach { sh ->
                        put(JSONObject().apply {
                            put("id", sh.id)
                            put("staffName", sh.staffName)
                            put("openingCash", sh.openingCash)
                            put("closingCash", sh.closingCash)
                            put("expectedCash", sh.expectedCash)
                            put("status", sh.status)
                            put("openedAtMillis", sh.openedAt.toMillis())
                            put("closedAtMillis", sh.closedAt?.toDate()?.time ?: -1L)
                            put("createdAtMillis", sh.createdAt.toMillis())
                            put("updatedAtMillis", sh.updatedAt.toMillis())
                        })
                    }
                })
                put("sales", JSONArray().apply {
                    state.sales.forEach { sa ->
                        put(JSONObject().apply {
                            put("id", sa.id)
                            put("clientUuid", sa.clientUuid)
                            put("invoiceNo", sa.invoiceNo)
                            put("shiftId", sa.shiftId)
                            put("staffName", sa.staffName)
                            put("customerId", sa.customerId)
                            put("customerName", sa.customerName)
                            put("subtotal", sa.subtotal)
                            put("discount", sa.discount)
                            put("total", sa.total)
                            put("totalCost", sa.totalCost)
                            put("paymentMethod", sa.paymentMethod)
                            put("paidAmount", sa.paidAmount)
                            put("changeAmount", sa.changeAmount)
                            put("status", sa.status)
                            put("itemCount", sa.itemCount)
                            put("createdAtMillis", sa.createdAt.toMillis())
                            put("updatedAtMillis", sa.updatedAt.toMillis())
                        })
                    }
                })
                put("saleItemsBySaleId", JSONObject().apply {
                    state.saleItemsBySaleId.forEach { (saleId, list) ->
                        put(saleId, JSONArray().apply {
                            list.forEach { it ->
                                put(JSONObject().apply {
                                    put("id", it.id)
                                    put("productId", it.productId)
                                    put("productName", it.productName)
                                    put("qty", it.qty)
                                    put("unitPrice", it.unitPrice)
                                    put("costPrice", it.costPrice)
                                    put("subtotal", it.subtotal)
                                    put("createdAtMillis", it.createdAt.toMillis())
                                })
                            }
                        })
                    }
                })
                put("purchases", JSONArray().apply {
                    state.purchases.forEach { p ->
                        put(JSONObject().apply {
                            put("id", p.id)
                            put("supplierId", p.supplierId)
                            put("supplierName", p.supplierName)
                            put("staffName", p.staffName)
                            put("invoiceNo", p.invoiceNo)
                            put("total", p.total)
                            put("status", p.status)
                            put("purchaseDateMillis", p.purchaseDateMillis)
                            put("itemCount", p.itemCount)
                            put("createdAtMillis", p.createdAt.toMillis())
                            put("updatedAtMillis", p.updatedAt.toMillis())
                        })
                    }
                })
                put("stockMovements", JSONArray().apply {
                    state.stockMovements.forEach { m ->
                        put(JSONObject().apply {
                            put("id", m.id)
                            put("productId", m.productId)
                            put("productName", m.productName)
                            put("staffName", m.staffName)
                            put("type", m.type)
                            put("qty", m.qty)
                            put("refType", m.refType)
                            put("refId", m.refId)
                            put("note", m.note)
                            put("createdAtMillis", m.createdAt.toMillis())
                        })
                    }
                })
                put("stockCounts", JSONArray().apply {
                    state.stockCounts.forEach { sc ->
                        put(JSONObject().apply {
                            put("id", sc.id)
                            put("staffName", sc.staffName)
                            put("status", sc.status)
                            put("countDateMillis", sc.countDateMillis)
                            put("note", sc.note)
                            put("itemCount", sc.itemCount)
                            put("totalDiff", sc.totalDiff)
                            put("createdAtMillis", sc.createdAt.toMillis())
                            put("updatedAtMillis", sc.updatedAt.toMillis())
                        })
                    }
                })
                put("receivables", JSONArray().apply {
                    state.receivables.forEach { r ->
                        put(JSONObject().apply {
                            put("id", r.id)
                            put("saleId", r.saleId)
                            put("invoiceNo", r.invoiceNo)
                            put("customerId", r.customerId)
                            put("customerName", r.customerName)
                            put("total", r.total)
                            put("paid", r.paid)
                            put("dueDateMillis", r.dueDateMillis)
                            put("status", r.status)
                            put("createdAtMillis", r.createdAt.toMillis())
                            put("updatedAtMillis", r.updatedAt.toMillis())
                        })
                    }
                })
                put("receivablePaymentsByRecId", JSONObject().apply {
                    state.receivablePaymentsByRecId.forEach { (recId, list) ->
                        put(recId, JSONArray().apply {
                            list.forEach { pay ->
                                put(JSONObject().apply {
                                    put("id", pay.id)
                                    put("amount", pay.amount)
                                    put("method", pay.method)
                                    put("note", pay.note)
                                    put("paidAtMillis", pay.paidAt.toMillis())
                                    put("createdAtMillis", pay.createdAt.toMillis())
                                })
                            }
                        })
                    }
                })
                put("auditLogs", JSONArray().apply {
                    state.auditLogs.forEach { a ->
                        put(JSONObject().apply {
                            put("id", a.id)
                            put("staffName", a.staffName)
                            put("action", a.action)
                            put("entity", a.entity)
                            put("entityId", a.entityId)
                            put("oldValue", a.oldValue)
                            put("newValue", a.newValue)
                            put("createdAtMillis", a.createdAt.toMillis())
                        })
                    }
                })
            }
            storageFile.writeText(root.toString())
        } catch (_: Exception) {
            // Keep running cleanly in memory even if disk write fails
        }
    }

    override fun isBootstrappedAdmin(): Boolean = false
    override fun observeStoreAccount(storeOwnerId: String): Flow<StoreAccount?> = stateFlow.map { it.storeAccount }
    override fun observeAccessibleStores(uid: String, email: String): Flow<List<StoreAccount>> =
        stateFlow.map { listOf(it.storeAccount) }
    override fun observeCategories(storeOwnerId: String): Flow<List<Category>> = stateFlow.map { it.categories }
    override fun observeProducts(storeOwnerId: String): Flow<List<Product>> = stateFlow.map { it.products }
    override fun observeSuppliers(storeOwnerId: String): Flow<List<Supplier>> = stateFlow.map { it.suppliers }
    override fun observeCustomers(storeOwnerId: String): Flow<List<Customer>> = stateFlow.map { it.customers }
    override fun observeStaff(storeOwnerId: String): Flow<List<StaffMember>> = stateFlow.map { it.staff }
    override fun observeShifts(storeOwnerId: String): Flow<List<Shift>> = stateFlow.map { it.shifts }
    override fun observeSales(storeOwnerId: String): Flow<List<Sale>> = stateFlow.map { it.sales }
    override fun observePurchases(storeOwnerId: String): Flow<List<Purchase>> = stateFlow.map { it.purchases }
    override fun observeStockMovements(storeOwnerId: String): Flow<List<StockMovement>> = stateFlow.map { it.stockMovements }
    override fun observeStockCounts(storeOwnerId: String): Flow<List<StockCount>> = stateFlow.map { it.stockCounts }
    override fun observeReceivables(storeOwnerId: String): Flow<List<Receivable>> = stateFlow.map { it.receivables }
    override fun observeAuditLogs(storeOwnerId: String): Flow<List<AuditLog>> = stateFlow.map { it.auditLogs }
    override fun observeSettings(storeOwnerId: String): Flow<Map<String, String>> = stateFlow.map { it.settings }

    override suspend fun ensureStoreInitialized(): Result<Unit> = Result.success(Unit)

    override suspend fun updateStoreProfile(
        storeOwnerId: String,
        storeName: String,
        ownerName: String,
        role: String,
        receiptFooter: String,
    ): Result<Unit> {
        val cleanStore = storeName.trim().take(100)
        val cleanOwner = ownerName.trim().take(80)
        val cleanFooter = receiptFooter.trim().take(300)
        val cleanRole = if (role == "kasir") "kasir" else "admin"
        if (cleanStore.isEmpty()) return Result.failure(IllegalArgumentException("Nama toko wajib diisi"))
        if (cleanOwner.isEmpty()) return Result.failure(IllegalArgumentException("Nama pemilik wajib diisi"))
        updateAndPersist { st ->
            st.copy(
                storeAccount = st.storeAccount.copy(
                    storeName = cleanStore,
                    name = cleanOwner,
                    role = cleanRole,
                    updatedAt = Timestamp.now(),
                ),
                settings = st.settings + ("receipt_footer" to cleanFooter),
            )
        }
        return Result.success(Unit)
    }

    override suspend fun switchWorkspaceRole(storeOwnerId: String, role: String): Result<Unit> {
        val cleanRole = if (role == "kasir") "kasir" else "admin"
        updateAndPersist { st ->
            st.copy(storeAccount = st.storeAccount.copy(role = cleanRole, updatedAt = Timestamp.now()))
        }
        return Result.success(Unit)
    }

    override suspend fun saveCategory(storeOwnerId: String, id: String?, name: String): Result<Unit> {
        val cleanName = name.trim().take(60)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Nama kategori tidak boleh kosong"))
        val now = Timestamp.now()
        updateAndPersist { st ->
            val updated = if (id.isNullOrBlank()) {
                st.categories + Category(id = newId(), name = cleanName, createdAt = now, updatedAt = now)
            } else {
                st.categories.map { if (it.id == id) it.copy(name = cleanName, updatedAt = now) else it }
            }.sortedBy { it.name.lowercase(Locale.ROOT) }
            st.copy(categories = updated)
        }
        return Result.success(Unit)
    }

    override suspend fun deleteCategory(storeOwnerId: String, id: String): Result<Unit> {
        updateAndPersist { st -> st.copy(categories = st.categories.filterNot { it.id == id }) }
        return Result.success(Unit)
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
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Nama produk wajib diisi"))
        if (costPrice < 0 || sellPrice < 0 || minStock < 0) {
            return Result.failure(IllegalArgumentException("Harga dan stok minimum tidak boleh negatif"))
        }
        val cleanSku = sku.trim().ifEmpty { "SKU-${System.currentTimeMillis() % 100000}" }.take(40)
        val cleanBarcode = barcode.trim().take(64)
        val cleanUnit = unit.trim().ifEmpty { "pcs" }.take(20)
        val cleanCatId = categoryId.trim().take(128)
        val cleanCatName = categoryName.trim().ifEmpty { "Umum" }.take(60)
        val now = Timestamp.now()

        updateAndPersist { st ->
            if (existing == null) {
                val prodId = newId()
                val newProd = Product(
                    id = prodId,
                    categoryId = cleanCatId,
                    categoryName = cleanCatName,
                    sku = cleanSku,
                    barcode = cleanBarcode,
                    name = cleanName,
                    unit = cleanUnit,
                    costPrice = costPrice,
                    sellPrice = sellPrice,
                    stock = initialStock,
                    minStock = minStock,
                    active = active,
                    createdAt = now,
                    updatedAt = now,
                )
                val newMovements = if (initialStock != 0L) {
                    listOf(
                        StockMovement(
                            id = newId(),
                            productId = prodId,
                            productName = cleanName,
                            staffName = staffName.ifBlank { "Admin" }.take(80),
                            type = if (initialStock > 0) "in" else "out",
                            qty = initialStock,
                            refType = "manual",
                            refId = prodId,
                            note = "Stok awal produk",
                            createdAt = now,
                        )
                    ) + st.stockMovements
                } else st.stockMovements
                st.copy(
                    products = (st.products + newProd).sortedBy { it.name.lowercase(Locale.ROOT) },
                    stockMovements = newMovements,
                )
            } else {
                val updatedProducts = st.products.map { p ->
                    if (p.id == existing.id) {
                        p.copy(
                            categoryId = cleanCatId,
                            categoryName = cleanCatName,
                            sku = cleanSku,
                            barcode = cleanBarcode,
                            name = cleanName,
                            unit = cleanUnit,
                            costPrice = costPrice,
                            sellPrice = sellPrice,
                            minStock = minStock,
                            active = active,
                            updatedAt = now,
                        )
                    } else p
                }.sortedBy { it.name.lowercase(Locale.ROOT) }
                val updatedLogs = if (existing.sellPrice != sellPrice || existing.costPrice != costPrice) {
                    listOf(
                        AuditLog(
                            id = newId(),
                            staffName = staffName.ifBlank { "Admin" }.take(80),
                            action = "edit_price",
                            entity = "products",
                            entityId = existing.id,
                            oldValue = "modal=${existing.costPrice},jual=${existing.sellPrice}",
                            newValue = "modal=$costPrice,jual=$sellPrice",
                            createdAt = now,
                        )
                    ) + st.auditLogs
                } else st.auditLogs
                st.copy(products = updatedProducts, auditLogs = updatedLogs)
            }
        }
        return Result.success(Unit)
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
        val now = Timestamp.now()
        updateAndPersist { st ->
            val updatedProducts = st.products.map { p ->
                if (p.id == product.id) p.copy(stock = p.stock + deltaQty, updatedAt = now) else p
            }
            val mov = StockMovement(
                id = newId(),
                productId = product.id,
                productName = product.name.take(100),
                staffName = staffName.ifBlank { "Admin" }.take(80),
                type = type,
                qty = deltaQty,
                refType = "manual",
                refId = product.id,
                note = note.trim().take(200),
                createdAt = now,
            )
            st.copy(products = updatedProducts, stockMovements = listOf(mov) + st.stockMovements)
        }
        return Result.success(Unit)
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
        val now = Timestamp.now()
        updateAndPersist { st ->
            val updated = if (id.isNullOrBlank()) {
                st.suppliers + Supplier(newId(), cleanName, phone.trim().take(30), address.trim().take(200), now, now)
            } else {
                st.suppliers.map {
                    if (it.id == id) it.copy(name = cleanName, phone = phone.trim().take(30), address = address.trim().take(200), updatedAt = now)
                    else it
                }
            }.sortedBy { it.name.lowercase(Locale.ROOT) }
            st.copy(suppliers = updated)
        }
        return Result.success(Unit)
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
        val now = Timestamp.now()
        updateAndPersist { st ->
            val updated = if (id.isNullOrBlank()) {
                st.customers + Customer(newId(), cleanName, phone.trim().take(30), address.trim().take(200), now, now)
            } else {
                st.customers.map {
                    if (it.id == id) it.copy(name = cleanName, phone = phone.trim().take(30), address = address.trim().take(200), updatedAt = now)
                    else it
                }
            }.sortedBy { it.name.lowercase(Locale.ROOT) }
            st.copy(customers = updated)
        }
        return Result.success(Unit)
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
        val cleanRole = if (role == "admin") "admin" else "kasir"
        val cleanEmail = email.trim().lowercase(Locale.ROOT).take(120)
        val now = Timestamp.now()
        updateAndPersist { st ->
            val updated = if (id.isNullOrBlank()) {
                st.staff + StaffMember(newId(), cleanName, cleanEmail, cleanRole, active, emptyList(), now, now)
            } else {
                st.staff.map {
                    if (it.id == id) it.copy(name = cleanName, email = cleanEmail, role = cleanRole, active = active, updatedAt = now)
                    else it
                }
            }.sortedBy { it.name.lowercase(Locale.ROOT) }
            st.copy(staff = updated)
        }
        return Result.success(Unit)
    }

    override suspend fun removeStaffMember(storeOwnerId: String, staff: StaffMember): Result<Unit> {
        if (staff.id == "owner_staff") {
            return Result.failure(IllegalArgumentException("Akun pemilik utama tidak dapat dihapus"))
        }
        updateAndPersist { st -> st.copy(staff = st.staff.filterNot { it.id == staff.id }) }
        return Result.success(Unit)
    }

    override suspend fun openShift(storeOwnerId: String, staffName: String, openingCash: Long): Result<Unit> {
        if (openingCash < 0) return Result.failure(IllegalArgumentException("Modal awal tidak boleh negatif"))
        val now = Timestamp.now()
        val shift = Shift(
            id = newId(),
            staffName = staffName.ifBlank { "Kasir" }.take(80),
            openingCash = openingCash,
            closingCash = 0L,
            expectedCash = openingCash,
            status = "open",
            openedAt = now,
            closedAt = null,
            createdAt = now,
            updatedAt = now,
        )
        updateAndPersist { st -> st.copy(shifts = listOf(shift) + st.shifts) }
        return Result.success(Unit)
    }

    override suspend fun closeShift(storeOwnerId: String, shift: Shift, closingCash: Long): Result<Unit> {
        if (closingCash < 0) return Result.failure(IllegalArgumentException("Kas fisik tidak boleh negatif"))
        val now = Timestamp.now()
        updateAndPersist { st ->
            val updated = st.shifts.map {
                if (it.id == shift.id) it.copy(closingCash = closingCash, status = "closed", closedAt = now, updatedAt = now)
                else it
            }
            st.copy(shifts = updated)
        }
        return Result.success(Unit)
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
        val existingSale = stateFlow.value.sales.firstOrNull { it.id == clientUuid }
        if (existingSale != null) {
            return Result.success(ReceiptPayload(existingSale, stateFlow.value.saleItemsBySaleId[clientUuid].orEmpty()))
        }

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

        val invoiceNo = generateInvoiceNo("INV")
        val effectivePaid = when (paymentMethod) {
            PaymentMethod.CASH -> paidAmount
            PaymentMethod.CREDIT -> paidAmount.coerceIn(0L, total)
            else -> total
        }
        val changeAmount = if (paymentMethod == PaymentMethod.CASH) (effectivePaid - total).coerceAtLeast(0L) else 0L
        val saleStatus = if (paymentMethod == PaymentMethod.CREDIT && effectivePaid < total) "credit" else "paid"
        val cleanStaff = staffName.ifBlank { "Kasir" }.take(80)
        val now = Timestamp.now()

        val sale = Sale(
            id = clientUuid,
            clientUuid = clientUuid,
            invoiceNo = invoiceNo,
            shiftId = activeShift?.id ?: "",
            staffName = cleanStaff,
            customerId = customer?.id ?: "",
            customerName = (customer?.name ?: "Umum").take(100),
            subtotal = subtotal,
            discount = cleanDiscount,
            total = total,
            totalCost = totalCost,
            paymentMethod = paymentMethod.key,
            paidAmount = effectivePaid,
            changeAmount = changeAmount,
            status = saleStatus,
            itemCount = lines.size.toLong(),
            createdAt = now,
            updatedAt = now,
        )

        val saleItems = lines.map { line ->
            SaleItem(
                id = newId(),
                productId = line.product.id,
                productName = line.product.name.take(100),
                qty = line.qty,
                unitPrice = line.product.sellPrice,
                costPrice = line.product.costPrice,
                subtotal = line.subtotal,
                createdAt = now,
            )
        }

        updateAndPersist { st ->
            val qtyByProd = lines.associate { it.product.id to it.qty }
            val updatedProducts = st.products.map { p ->
                val sold = qtyByProd[p.id] ?: 0L
                if (sold > 0L) p.copy(stock = p.stock - sold, updatedAt = now) else p
            }
            val newMovements = lines.map { line ->
                StockMovement(
                    id = newId(),
                    productId = line.product.id,
                    productName = line.product.name.take(100),
                    staffName = cleanStaff,
                    type = "sale",
                    qty = -line.qty,
                    refType = "sale",
                    refId = clientUuid,
                    note = "Penjualan $invoiceNo",
                    createdAt = now,
                )
            } + st.stockMovements

            val updatedShifts = if (activeShift != null && activeShift.status == "open" && paymentMethod == PaymentMethod.CASH) {
                st.shifts.map {
                    if (it.id == activeShift.id) it.copy(expectedCash = it.expectedCash + total, updatedAt = now) else it
                }
            } else st.shifts

            var updatedReceivables = st.receivables
            var updatedPayments = st.receivablePaymentsByRecId
            if (saleStatus == "credit" && customer != null) {
                val recId = newId()
                val recStatus = if (effectivePaid > 0L) "partial" else "open"
                val rec = Receivable(
                    id = recId,
                    saleId = clientUuid,
                    invoiceNo = invoiceNo,
                    customerId = customer.id,
                    customerName = customer.name.take(100),
                    total = total,
                    paid = effectivePaid,
                    dueDateMillis = dueDateMillis,
                    status = recStatus,
                    createdAt = now,
                    updatedAt = now,
                )
                updatedReceivables = listOf(rec) + st.receivables
                if (effectivePaid > 0L) {
                    val dp = ReceivablePayment(
                        id = newId(),
                        amount = effectivePaid,
                        method = "cash",
                        note = "Uang muka $invoiceNo",
                        paidAt = now,
                        createdAt = now,
                    )
                    updatedPayments = updatedPayments + (recId to listOf(dp))
                }
            }

            st.copy(
                products = updatedProducts,
                sales = listOf(sale) + st.sales,
                saleItemsBySaleId = st.saleItemsBySaleId + (clientUuid to saleItems),
                stockMovements = newMovements,
                shifts = updatedShifts,
                receivables = updatedReceivables,
                receivablePaymentsByRecId = updatedPayments,
            )
        }

        return Result.success(ReceiptPayload(sale, saleItems))
    }

    override suspend fun getSaleItems(storeOwnerId: String, saleId: String): Result<List<SaleItem>> =
        Result.success(stateFlow.value.saleItemsBySaleId[saleId].orEmpty())

    override suspend fun voidSale(storeOwnerId: String, sale: Sale, reason: String, staffName: String): Result<Unit> {
        if (sale.status == "void") return Result.failure(IllegalStateException("Transaksi sudah di-void"))
        val cleanStaff = staffName.ifBlank { "Admin" }.take(80)
        val cleanReason = reason.trim().ifEmpty { "Dibatalkan kasir/admin" }.take(150)
        val now = Timestamp.now()
        updateAndPersist { st ->
            val items = st.saleItemsBySaleId[sale.id].orEmpty()
            val restoreByProd = items.associate { it.productId to it.qty }
            val updatedProducts = st.products.map { p ->
                val add = restoreByProd[p.id] ?: 0L
                if (add > 0L) p.copy(stock = p.stock + add, updatedAt = now) else p
            }
            val voidMovs = items.map { item ->
                StockMovement(
                    id = newId(),
                    productId = item.productId,
                    productName = item.productName.take(100),
                    staffName = cleanStaff,
                    type = "void",
                    qty = item.qty,
                    refType = "sale",
                    refId = sale.id,
                    note = "Void ${sale.invoiceNo}: $cleanReason".take(200),
                    createdAt = now,
                )
            }
            val audit = AuditLog(
                id = newId(),
                staffName = cleanStaff,
                action = "void_sale",
                entity = "sales",
                entityId = sale.id,
                oldValue = "invoice=${sale.invoiceNo},status=${sale.status},total=${sale.total}",
                newValue = "status=void,reason=$cleanReason".take(500),
                createdAt = now,
            )
            st.copy(
                sales = st.sales.map { if (it.id == sale.id) it.copy(status = "void", updatedAt = now) else it },
                products = updatedProducts,
                stockMovements = voidMovs + st.stockMovements,
                auditLogs = listOf(audit) + st.auditLogs,
            )
        }
        return Result.success(Unit)
    }

    override suspend fun receivePurchase(
        storeOwnerId: String,
        supplier: Supplier?,
        invoiceNo: String,
        lines: List<PurchaseLineInput>,
        staffName: String,
    ): Result<Unit> {
        if (lines.isEmpty()) return Result.failure(IllegalArgumentException("Daftar barang pembelian kosong"))
        val cleanStaff = staffName.ifBlank { "Admin" }.take(80)
        val cleanInv = invoiceNo.trim().ifEmpty { generateInvoiceNo("PO") }.take(40)
        val total = lines.sumOf { it.subtotal }
        val now = Timestamp.now()
        val purchaseId = newId()
        updateAndPersist { st ->
            val byProd = lines.associateBy { it.product.id }
            val updatedProducts = st.products.map { p ->
                val line = byProd[p.id]
                if (line != null) p.copy(stock = p.stock + line.qty, costPrice = line.costPrice, updatedAt = now) else p
            }
            val newMovs = lines.map { line ->
                StockMovement(
                    id = newId(),
                    productId = line.product.id,
                    productName = line.product.name.take(100),
                    staffName = cleanStaff,
                    type = "in",
                    qty = line.qty,
                    refType = "purchase",
                    refId = purchaseId,
                    note = "Pembelian $cleanInv",
                    createdAt = now,
                )
            }
            val purchase = Purchase(
                id = purchaseId,
                supplierId = supplier?.id ?: "",
                supplierName = (supplier?.name ?: "Supplier Umum").take(100),
                staffName = cleanStaff,
                invoiceNo = cleanInv,
                total = total,
                status = "received",
                purchaseDateMillis = System.currentTimeMillis(),
                itemCount = lines.size.toLong(),
                createdAt = now,
                updatedAt = now,
            )
            st.copy(
                products = updatedProducts,
                purchases = listOf(purchase) + st.purchases,
                stockMovements = newMovs + st.stockMovements,
            )
        }
        return Result.success(Unit)
    }

    override suspend fun finalizeStockCount(
        storeOwnerId: String,
        lines: List<StockCountLineInput>,
        note: String,
        staffName: String,
    ): Result<Unit> {
        if (lines.isEmpty()) return Result.failure(IllegalArgumentException("Pilih minimal 1 produk untuk stock opname"))
        val cleanStaff = staffName.ifBlank { "Admin" }.take(80)
        val cleanNote = note.trim().ifEmpty { "Stock opname rutin" }.take(200)
        val totalDiff = lines.sumOf { it.difference }
        val now = Timestamp.now()
        val countId = newId()
        updateAndPersist { st ->
            val byProd = lines.associateBy { it.product.id }
            val updatedProducts = st.products.map { p ->
                val line = byProd[p.id]
                if (line != null && line.difference != 0L) p.copy(stock = line.physicalQty, updatedAt = now) else p
            }
            val diffMovs = lines.filter { it.difference != 0L }.map { line ->
                StockMovement(
                    id = newId(),
                    productId = line.product.id,
                    productName = line.product.name.take(100),
                    staffName = cleanStaff,
                    type = "adjust",
                    qty = line.difference,
                    refType = "stock_count",
                    refId = countId,
                    note = "Opname: $cleanNote".take(200),
                    createdAt = now,
                )
            }
            val stockCount = StockCount(
                id = countId,
                staffName = cleanStaff,
                status = "final",
                countDateMillis = System.currentTimeMillis(),
                note = cleanNote,
                itemCount = lines.size.toLong(),
                totalDiff = totalDiff,
                createdAt = now,
                updatedAt = now,
            )
            val audit = AuditLog(
                id = newId(),
                staffName = cleanStaff,
                action = "stock_opname",
                entity = "stock_counts",
                entityId = countId,
                oldValue = "items=${lines.size}",
                newValue = "totalDiff=$totalDiff,note=$cleanNote".take(500),
                createdAt = now,
            )
            st.copy(
                products = updatedProducts,
                stockCounts = listOf(stockCount) + st.stockCounts,
                stockMovements = diffMovs + st.stockMovements,
                auditLogs = listOf(audit) + st.auditLogs,
            )
        }
        return Result.success(Unit)
    }

    override suspend fun getReceivablePayments(storeOwnerId: String, receivableId: String): Result<List<ReceivablePayment>> =
        Result.success(stateFlow.value.receivablePaymentsByRecId[receivableId].orEmpty())

    override suspend fun recordReceivablePayment(
        storeOwnerId: String,
        receivable: Receivable,
        amount: Long,
        method: PaymentMethod,
        note: String,
    ): Result<Unit> {
        if (amount <= 0L) return Result.failure(IllegalArgumentException("Nominal cicilan harus > 0"))
        if (amount > receivable.remaining) return Result.failure(IllegalArgumentException("Nominal melebihi sisa piutang"))
        if (method == PaymentMethod.CREDIT) return Result.failure(IllegalArgumentException("Pilih metode Tunai, QRIS, atau Transfer"))
        val now = Timestamp.now()
        val newPaid = receivable.paid + amount
        val newStatus = if (newPaid >= receivable.total) "paid" else "partial"
        updateAndPersist { st ->
            val pay = ReceivablePayment(newId(), amount, method.key, note.trim().take(200), now, now)
            val updatedRecs = st.receivables.map {
                if (it.id == receivable.id) it.copy(paid = newPaid, status = newStatus, updatedAt = now) else it
            }
            val updatedSales = st.sales.map {
                if (it.id == receivable.saleId && it.status == "credit") {
                    it.copy(paidAmount = newPaid, status = if (newStatus == "paid") "paid" else "credit", updatedAt = now)
                } else it
            }
            val existingPays = st.receivablePaymentsByRecId[receivable.id].orEmpty()
            st.copy(
                receivables = updatedRecs,
                sales = updatedSales,
                receivablePaymentsByRecId = st.receivablePaymentsByRecId + (receivable.id to (listOf(pay) + existingPays)),
            )
        }
        return Result.success(Unit)
    }

    override suspend fun seedStarterCatalog(storeOwnerId: String, staffName: String): Result<Unit> {
        val now = Timestamp.now()
        val catFoodId = newId()
        val catDrinkId = newId()
        val catSnackId = newId()
        val cats = listOf(
            Category(catFoodId, "Makanan", now, now),
            Category(catDrinkId, "Minuman", now, now),
            Category(catSnackId, "Sembako & Snack", now, now),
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
        val starters = listOf(
            Starter(catDrinkId, "Minuman", "MNM-001", "8991001", "Es Kopi Susu Gula Aren", "cup", 8000, 18000, 35, 8),
            Starter(catDrinkId, "Minuman", "MNM-002", "8991002", "Teh Tarik Dingin", "cup", 5000, 12000, 28, 8),
            Starter(catDrinkId, "Minuman", "MNM-003", "8991003", "Air Mineral 600ml", "botol", 2200, 4000, 48, 12),
            Starter(catFoodId, "Makanan", "MKN-001", "8992001", "Nasi Goreng Spesial", "porsi", 12000, 22000, 20, 5),
            Starter(catFoodId, "Makanan", "MKN-002", "8992002", "Mie Ayam Bakso", "porsi", 10000, 18000, 4, 5),
            Starter(catSnackId, "Sembako & Snack", "SNK-001", "8993001", "Keripik Singkong Pedas", "bks", 6500, 12000, 24, 6),
            Starter(catSnackId, "Sembako & Snack", "SNK-002", "8993002", "Minyak Goreng 1L", "pouch", 15500, 19000, 14, 5),
            Starter(catSnackId, "Sembako & Snack", "SNK-003", "8993003", "Beras Premium 5kg", "sak", 64000, 74000, 3, 5),
        )
        val prods = mutableListOf<Product>()
        val movs = mutableListOf<StockMovement>()
        starters.forEach { s ->
            val pid = newId()
            prods.add(Product(pid, s.catId, s.catName, s.sku, s.barcode, s.name, s.unit, s.cost, s.sell, s.stock, s.min, true, now, now))
            movs.add(StockMovement(newId(), pid, s.name, staffName.ifBlank { "Admin" }.take(80), "in", s.stock, "manual", pid, "Stok awal katalog UMKM", now))
        }
        val sup = Supplier(newId(), "PT Sumber Makmur Grosir", "0812-3456-7890", "Jl. Raya Perdagangan No. 12", now, now)
        val cust = Customer(newId(), "Bu Rina (Warung Sebelah)", "0857-9988-1122", "Jl. Melati No. 8", now, now)
        updateAndPersist { st ->
            st.copy(
                categories = (st.categories + cats).sortedBy { it.name.lowercase(Locale.ROOT) },
                products = (st.products + prods).sortedBy { it.name.lowercase(Locale.ROOT) },
                stockMovements = movs + st.stockMovements,
                suppliers = (st.suppliers + sup).sortedBy { it.name.lowercase(Locale.ROOT) },
                customers = (st.customers + cust).sortedBy { it.name.lowercase(Locale.ROOT) },
            )
        }
        return Result.success(Unit)
    }
}
