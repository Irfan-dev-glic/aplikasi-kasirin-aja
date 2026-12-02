package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Category
import com.example.data.model.Product
import com.example.data.model.PurchaseLineInput
import com.example.data.model.StockCountLineInput
import com.example.data.model.Supplier
import com.example.ui.components.formatRupiah
import com.example.ui.theme.LocalKasirinColors
import com.example.ui.theme.PriceTextStyle

@Composable
fun ProductEditorDialog(
    existing: Product?,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSave: (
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
    ) -> Unit,
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var sku by remember { mutableStateOf(existing?.sku ?: "") }
    var barcode by remember { mutableStateOf(existing?.barcode ?: "") }
    var unit by remember { mutableStateOf(existing?.unit ?: "pcs") }
    var costPrice by remember { mutableStateOf(existing?.costPrice?.toString() ?: "") }
    var sellPrice by remember { mutableStateOf(existing?.sellPrice?.toString() ?: "") }
    var initialStock by remember { mutableStateOf(existing?.stock?.toString() ?: "0") }
    var minStock by remember { mutableStateOf(existing?.minStock?.toString() ?: "5") }
    var active by remember { mutableStateOf(existing?.active ?: true) }
    var selectedCategory by remember {
        mutableStateOf(categories.firstOrNull { it.id == existing?.categoryId })
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Tambah Produk" else "Ubah Produk") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Produk *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sku,
                        onValueChange = { sku = it },
                        label = { Text("SKU") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it },
                        label = { Text("Satuan") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f),
                    )
                }
                OutlinedTextField(
                    value = barcode,
                    onValueChange = { barcode = it },
                    label = { Text("Barcode (Opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (categories.isNotEmpty()) {
                    Text("Kategori", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(categories, key = { it.id }) { cat ->
                            FilterChip(
                                selected = selectedCategory?.id == cat.id,
                                onClick = { selectedCategory = if (selectedCategory?.id == cat.id) null else cat },
                                label = { Text(cat.name) },
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = costPrice,
                        onValueChange = { costPrice = it.filter { c -> c.isDigit() } },
                        label = { Text("Harga Modal (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = sellPrice,
                        onValueChange = { sellPrice = it.filter { c -> c.isDigit() } },
                        label = { Text("Harga Jual (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (existing == null) {
                        OutlinedTextField(
                            value = initialStock,
                            onValueChange = { initialStock = it.filter { c -> c.isDigit() } },
                            label = { Text("Stok Awal") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    OutlinedTextField(
                        value = minStock,
                        onValueChange = { minStock = it.filter { c -> c.isDigit() } },
                        label = { Text("Batas Menipis") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Produk Aktif Dijual", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name,
                        sku,
                        barcode,
                        selectedCategory,
                        unit,
                        costPrice.toLongOrNull() ?: 0L,
                        sellPrice.toLongOrNull() ?: 0L,
                        initialStock.toLongOrNull() ?: 0L,
                        minStock.toLongOrNull() ?: 5L,
                        active,
                    )
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.height(48.dp),
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Batal")
            }
        },
    )
}

@Composable
fun CategoryManagerDialog(
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSaveCategory: (String?, String) -> Unit,
    onDeleteCategory: (String) -> Unit,
) {
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kelola Kategori") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Kategori Baru") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            if (newName.isNotBlank()) {
                                onSaveCategory(null, newName)
                                newName = ""
                            }
                        },
                        modifier = Modifier.height(52.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Tambah kategori")
                    }
                }
                HorizontalDivider(color = LocalKasirinColors.current.border)
                LazyColumn(
                    modifier = Modifier.heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(categories, key = { it.id }) { cat ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(cat.name, style = MaterialTheme.typography.bodyMedium)
                            IconButton(
                                onClick = { onDeleteCategory(cat.id) },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Hapus ${cat.name}",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Selesai")
            }
        },
    )
}

@Composable
fun StockAdjustmentDialog(
    product: Product,
    onDismiss: () -> Unit,
    onConfirm: (deltaQty: Long, type: String, note: String) -> Unit,
) {
    var mode by remember { mutableStateOf("in") } // in | out
    var qtyInput by remember { mutableStateOf("1") }
    var note by remember { mutableStateOf("") }
    val qtyVal = (qtyInput.toLongOrNull() ?: 0L).coerceAtLeast(0L)
    val delta = if (mode == "in") qtyVal else -qtyVal

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sesuaikan Stok") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${product.name} (Saat ini: ${product.stock} ${product.unit})",
                    style = MaterialTheme.typography.titleSmall,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = mode == "in",
                        onClick = { mode = "in" },
                        label = { Text("Stok Masuk (+)") },
                    )
                    FilterChip(
                        selected = mode == "out",
                        onClick = { mode = "out" },
                        label = { Text("Stok Keluar (-)") },
                    )
                }
                OutlinedTextField(
                    value = qtyInput,
                    onValueChange = { qtyInput = it.filter { c -> c.isDigit() } },
                    label = { Text("Jumlah (${product.unit})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan (contoh: Restok / Rusak)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(delta, mode, note.ifBlank { if (mode == "in") "Penambahan stok" else "Pengurangan stok" }) },
                enabled = qtyVal > 0L,
                modifier = Modifier.height(48.dp),
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Batal")
            }
        },
    )
}

@Composable
fun PurchaseOrderDialog(
    suppliers: List<Supplier>,
    products: List<Product>,
    onDismiss: () -> Unit,
    onConfirm: (Supplier?, String, List<PurchaseLineInput>) -> Unit,
) {
    var selectedSupplier by remember { mutableStateOf(suppliers.firstOrNull()) }
    var invoiceNo by remember { mutableStateOf("") }
    var selectedProduct by remember { mutableStateOf(products.firstOrNull()) }
    var qtyInput by remember { mutableStateOf("10") }
    var costInput by remember { mutableStateOf(selectedProduct?.costPrice?.toString() ?: "0") }
    var lines by remember { mutableStateOf<List<PurchaseLineInput>>(emptyList()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Catat Pembelian Supplier") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = invoiceNo,
                    onValueChange = { invoiceNo = it },
                    label = { Text("No. Faktur Supplier (Opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (suppliers.isNotEmpty()) {
                    Text("Supplier", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(suppliers, key = { it.id }) { sup ->
                            FilterChip(
                                selected = selectedSupplier?.id == sup.id,
                                onClick = { selectedSupplier = sup },
                                label = { Text(sup.name) },
                            )
                        }
                    }
                }
                HorizontalDivider(color = LocalKasirinColors.current.border)
                Text("Tambah Barang Masuk", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(products, key = { it.id }) { prod ->
                        FilterChip(
                            selected = selectedProduct?.id == prod.id,
                            onClick = {
                                selectedProduct = prod
                                costInput = prod.costPrice.toString()
                            },
                            label = { Text(prod.name) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyInput,
                        onValueChange = { qtyInput = it.filter { c -> c.isDigit() } },
                        label = { Text("Qty") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.8f),
                    )
                    OutlinedTextField(
                        value = costInput,
                        onValueChange = { costInput = it.filter { c -> c.isDigit() } },
                        label = { Text("Harga Beli/Unit") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1.2f),
                    )
                }
                OutlinedButton(
                    onClick = {
                        val prod = selectedProduct ?: return@OutlinedButton
                        val qty = qtyInput.toLongOrNull() ?: 0L
                        val cost = costInput.toLongOrNull() ?: 0L
                        if (qty > 0L) {
                            lines = lines.filterNot { it.product.id == prod.id } + PurchaseLineInput(prod, qty, cost)
                        }
                    },
                    enabled = selectedProduct != null && (qtyInput.toLongOrNull() ?: 0L) > 0L,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Text("Tambah ke Daftar Pembelian")
                }

                lines.forEach { line ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(line.product.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${line.qty} x ${formatRupiah(line.costPrice)} = ${formatRupiah(line.subtotal)}",
                                    style = PriceTextStyle.copy(fontSize = 13.sp),
                                )
                            }
                            IconButton(
                                onClick = { lines = lines.filterNot { it.product.id == line.product.id } },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus item")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedSupplier, invoiceNo, lines) },
                enabled = lines.isNotEmpty(),
                modifier = Modifier.height(48.dp),
            ) {
                Text("Terima & Tambah Stok")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Batal")
            }
        },
    )
}

@Composable
fun StockOpnameDialog(
    products: List<Product>,
    onDismiss: () -> Unit,
    onConfirm: (List<StockCountLineInput>, String) -> Unit,
) {
    val physicalMap = remember(products) {
        mutableStateMapOf<String, String>().apply {
            products.forEach { put(it.id, it.stock.coerceAtLeast(0L).toString()) }
        }
    }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Stock Opname Fisik") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan Opname (mis: Opname Bulanan)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(
                    modifier = Modifier.heightIn(max = 300.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(products, key = { it.id }) { product ->
                        val phys = physicalMap[product.id]?.toLongOrNull() ?: product.stock.coerceAtLeast(0L)
                        val diff = phys - product.stock
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(product.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Sistem: ${product.stock} • Selisih: ${if (diff >= 0) "+$diff" else "$diff"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (diff == 0L) LocalKasirinColors.current.mutedText else LocalKasirinColors.current.warning,
                                )
                            }
                            OutlinedTextField(
                                value = physicalMap[product.id] ?: "0",
                                onValueChange = { physicalMap[product.id] = it.filter { c -> c.isDigit() } },
                                label = { Text("Fisik") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(0.65f),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val inputs = products.map { prod ->
                        val phys = (physicalMap[prod.id]?.toLongOrNull() ?: prod.stock).coerceAtLeast(0L)
                        StockCountLineInput(product = prod, physicalQty = phys)
                    }
                    onConfirm(inputs, note)
                },
                enabled = products.isNotEmpty(),
                modifier = Modifier.height(48.dp),
            ) {
                Text("Finalkan Opname")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Batal")
            }
        },
    )
}
