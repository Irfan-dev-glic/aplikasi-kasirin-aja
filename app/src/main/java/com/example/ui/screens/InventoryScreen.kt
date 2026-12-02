package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Category
import com.example.data.model.Product
import com.example.data.model.Purchase
import com.example.data.model.PurchaseLineInput
import com.example.data.model.StockCount
import com.example.data.model.StockCountLineInput
import com.example.data.model.StockMovement
import com.example.data.model.StockMovementType
import com.example.data.model.Supplier
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ProductStockBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDateMillis
import com.example.ui.components.formatDateTime
import com.example.ui.components.formatRupiah
import com.example.ui.theme.LocalKasirinColors
import com.example.ui.theme.PriceTextStyle
import com.example.ui.viewmodel.UiState

@Composable
fun InventoryScreen(
    productsState: UiState<List<Product>>,
    categoriesState: UiState<List<Category>>,
    suppliersState: UiState<List<Supplier>>,
    purchasesState: UiState<List<Purchase>>,
    movementsState: UiState<List<StockMovement>>,
    stockCountsState: UiState<List<StockCount>>,
    onSaveProduct: (Product?, String, String, String, Category?, String, Long, Long, Long, Long, Boolean) -> Unit,
    onSaveCategory: (String?, String) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onAdjustStock: (Product, Long, String, String) -> Unit,
    onSaveSupplier: (String?, String, String, String) -> Unit,
    onReceivePurchase: (Supplier?, String, List<PurchaseLineInput>) -> Unit,
    onFinalizeStockCount: (List<StockCountLineInput>, String) -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0: Produk, 1: Pergerakan, 2: Pembelian, 3: Opname
    var searchQuery by remember { mutableStateOf("") }
    var lowStockOnly by remember { mutableStateOf(false) }

    var showProductDialog by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var adjustingProduct by remember { mutableStateOf<Product?>(null) }
    var showSupplierDialog by remember { mutableStateOf(false) }
    var showPurchaseDialog by remember { mutableStateOf(false) }
    var showOpnameDialog by remember { mutableStateOf(false) }

    val products = (productsState as? UiState.Success)?.data.orEmpty()
    val categories = (categoriesState as? UiState.Success)?.data.orEmpty()
    val suppliers = (suppliersState as? UiState.Success)?.data.orEmpty()
    val purchases = (purchasesState as? UiState.Success)?.data.orEmpty()
    val movements = (movementsState as? UiState.Success)?.data.orEmpty()
    val stockCounts = (stockCountsState as? UiState.Success)?.data.orEmpty()

    val lowStockCount = products.count { it.stock <= it.minStock }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Produk & Manajemen Stok",
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(modifier = Modifier.height(10.dp))

        val tabs = listOf("Produk", "Pergerakan", "Pembelian", "Opname")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(tabs.indices.toList()) { idx ->
                FilterChip(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    label = { Text(tabs[idx]) },
                    modifier = Modifier.height(42.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        when (selectedTab) {
            0 -> {
                if (lowStockCount > 0) {
                    val ext = LocalKasirinColors.current
                    Surface(
                        color = ext.warningContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = ext.onWarningContainer,
                                )
                                Text(
                                    text = "$lowStockCount produk stoknya menipis / habis",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ext.onWarningContainer,
                                )
                            }
                            TextButton(onClick = { lowStockOnly = !lowStockOnly }) {
                                Text(if (lowStockOnly) "Lihat Semua" else "Filter")
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            editingProduct = null
                            showProductDialog = true
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("add_product_button"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Produk")
                    }
                    OutlinedButton(
                        onClick = { showCategoryDialog = true },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("manage_category_button"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.Category, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Kategori (${categories.size})")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari nama produk, SKU, barcode...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(10.dp))

                val q = searchQuery.trim().lowercase()
                val filtered = products.filter { p ->
                    val lowOk = !lowStockOnly || p.stock <= p.minStock
                    val qOk = q.isEmpty() || p.name.lowercase().contains(q) || p.sku.lowercase().contains(q)
                    lowOk && qOk
                }

                if (filtered.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Rounded.Inventory2,
                        title = "Belum Ada Produk",
                        message = "Tambahkan produk dan kategori agar kasir bisa melakukan transaksi penjualan.",
                        actionLabel = "Tambah Produk",
                        onAction = {
                            editingProduct = null
                            showProductDialog = true
                        },
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        items(filtered, key = { it.id }) { prod ->
                            InventoryProductCard(
                                product = prod,
                                onEdit = {
                                    editingProduct = prod
                                    showProductDialog = true
                                },
                                onAdjust = { adjustingProduct = prod },
                            )
                        }
                    }
                }
            }

            1 -> {
                if (movements.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Rounded.SwapVert,
                        title = "Belum Ada Pergerakan Stok",
                        message = "Setiap penjualan, pembelian supplier, void, dan opname tercatat otomatis sebagai ledger stok.",
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        items(movements, key = { it.id }) { mov ->
                            StockMovementCard(mov)
                        }
                    }
                }
            }

            2 -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { showPurchaseDialog = true },
                        enabled = products.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("add_purchase_button"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pembelian Baru")
                    }
                    OutlinedButton(
                        onClick = { showSupplierDialog = true },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("add_supplier_button"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.LocalShipping, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Supplier (${suppliers.size})")
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (purchases.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Rounded.LocalShipping,
                        title = "Belum Ada Pembelian Supplier",
                        message = "Catat kulakan / pembelian barang masuk untuk menambah stok dan memperbarui harga modal.",
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        items(purchases, key = { it.id }) { po ->
                            PurchaseCard(po)
                        }
                    }
                }
            }

            3 -> {
                Button(
                    onClick = { showOpnameDialog = true },
                    enabled = products.isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("start_opname_button"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Rounded.FactCheck, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Mulai Stock Opname Baru")
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (stockCounts.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Rounded.FactCheck,
                        title = "Belum Ada Riwayat Opname",
                        message = "Cocokkan jumlah stok fisik di rak dengan stok sistem dan catat selisihnya secara otomatis.",
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        items(stockCounts, key = { it.id }) { count ->
                            StockCountCard(count)
                        }
                    }
                }
            }
        }
    }

    if (showProductDialog) {
        ProductEditorDialog(
            existing = editingProduct,
            categories = categories,
            onDismiss = { showProductDialog = false },
            onSave = { name, sku, barcode, cat, unit, cost, sell, initStock, min, active ->
                showProductDialog = false
                onSaveProduct(editingProduct, name, sku, barcode, cat, unit, cost, sell, initStock, min, active)
            },
        )
    }

    if (showCategoryDialog) {
        CategoryManagerDialog(
            categories = categories,
            onDismiss = { showCategoryDialog = false },
            onSaveCategory = onSaveCategory,
            onDeleteCategory = onDeleteCategory,
        )
    }

    adjustingProduct?.let { prod ->
        StockAdjustmentDialog(
            product = prod,
            onDismiss = { adjustingProduct = null },
            onConfirm = { delta, type, note ->
                adjustingProduct = null
                onAdjustStock(prod, delta, type, note)
            },
        )
    }

    if (showSupplierDialog) {
        SupplierQuickDialog(
            suppliers = suppliers,
            onDismiss = { showSupplierDialog = false },
            onAddSupplier = { name, phone, addr -> onSaveSupplier(null, name, phone, addr) },
        )
    }

    if (showPurchaseDialog) {
        PurchaseOrderDialog(
            suppliers = suppliers,
            products = products,
            onDismiss = { showPurchaseDialog = false },
            onConfirm = { sup, inv, lines ->
                showPurchaseDialog = false
                onReceivePurchase(sup, inv, lines)
            },
        )
    }

    if (showOpnameDialog) {
        StockOpnameDialog(
            products = products,
            onDismiss = { showOpnameDialog = false },
            onConfirm = { lines, note ->
                showOpnameDialog = false
                onFinalizeStockCount(lines, note)
            },
        )
    }
}

@Composable
private fun InventoryProductCard(
    product: Product,
    onEdit: () -> Unit,
    onAdjust: () -> Unit,
) {
    val ext = LocalKasirinColors.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, ext.border),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(product.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${product.sku} • ${product.categoryName.ifBlank { "Umum" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText,
                    )
                }
                ProductStockBadge(product = product)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Modal: ${formatRupiah(product.costPrice)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText,
                    )
                    Text(
                        text = "Jual: ${formatRupiah(product.sellPrice)}",
                        style = PriceTextStyle.copy(fontSize = 16.sp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onAdjust,
                        modifier = Modifier.height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Stok")
                    }
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit ${product.name}")
                    }
                }
            }
        }
    }
}

@Composable
private fun StockMovementCard(mov: StockMovement) {
    val ext = LocalKasirinColors.current
    val type = StockMovementType.fromKey(mov.type)
    val isPlus = mov.qty > 0
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, ext.border),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(mov.productName, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "${type.label} • ${mov.note.ifBlank { mov.refType }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.mutedText,
                )
                Text(
                    text = "${formatDateTime(mov.createdAt)} • ${mov.staffName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.mutedText,
                )
            }
            Text(
                text = if (isPlus) "+${mov.qty}" else "${mov.qty}",
                style = PriceTextStyle.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                color = if (isPlus) ext.success else MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun PurchaseCard(po: Purchase) {
    val ext = LocalKasirinColors.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, ext.border),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(po.invoiceNo, style = PriceTextStyle.copy(fontSize = 15.sp))
                StatusPill(
                    label = "Diterima",
                    icon = Icons.Rounded.LocalShipping,
                    containerColor = ext.successContainer,
                    contentColor = ext.onSuccessContainer,
                )
            }
            Text(
                text = "${po.supplierName} • ${po.itemCount} jenis barang",
                style = MaterialTheme.typography.bodySmall,
                color = ext.mutedText,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formatDateMillis(po.purchaseDateMillis),
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.mutedText,
                )
                Text(
                    text = formatRupiah(po.total),
                    style = PriceTextStyle.copy(fontSize = 16.sp),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun StockCountCard(count: StockCount) {
    val ext = LocalKasirinColors.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, ext.border),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(formatDateMillis(count.countDateMillis), style = MaterialTheme.typography.titleSmall)
                StatusPill(
                    label = "Final",
                    icon = Icons.Rounded.FactCheck,
                    containerColor = ext.successContainer,
                    contentColor = ext.onSuccessContainer,
                )
            }
            Text(
                text = "${count.itemCount} produk diperiksa • Selisih total: ${if (count.totalDiff >= 0) "+${count.totalDiff}" else "${count.totalDiff}"}",
                style = MaterialTheme.typography.bodySmall,
                color = ext.mutedText,
            )
            Text(
                text = "${count.note} • Oleh ${count.staffName}",
                style = MaterialTheme.typography.labelSmall,
                color = ext.mutedText,
            )
        }
    }
}

@Composable
private fun SupplierQuickDialog(
    suppliers: List<Supplier>,
    onDismiss: () -> Unit,
    onAddSupplier: (String, String, String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Daftar & Tambah Supplier") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Supplier *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("No. Telepon") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Alamat") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onAddSupplier(name, phone, address)
                            name = ""; phone = ""; address = ""
                        }
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text("Simpan Supplier")
                }
                if (suppliers.isNotEmpty()) {
                    HorizontalDivider(color = LocalKasirinColors.current.border)
                    suppliers.take(5).forEach { s ->
                        Text("${s.name} • ${s.phone.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Tutup")
            }
        },
    )
}
