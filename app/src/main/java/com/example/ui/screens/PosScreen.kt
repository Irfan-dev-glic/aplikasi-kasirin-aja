package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CartLine
import com.example.data.model.Category
import com.example.data.model.Customer
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.Shift
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ProductStockBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.formatRupiah
import com.example.ui.theme.LocalKasirinColors
import com.example.ui.theme.PriceTextStyle
import com.example.ui.viewmodel.PosCartState
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosScreen(
    productsState: UiState<List<Product>>,
    categoriesState: UiState<List<Category>>,
    customersState: UiState<List<Customer>>,
    activeShift: Shift?,
    cartState: PosCartState,
    storeName: String,
    accessibleStoreCount: Int,
    isRemoteSession: Boolean,
    isSuperAdmin: Boolean,
    isLocalMode: Boolean,
    onOpenStoreSwitcher: () -> Unit,
    onRequestGoogleSignIn: () -> Unit,
    onSearchChange: (String) -> Unit,
    onCategorySelect: (String?) -> Unit,
    onAddProduct: (Product) -> Unit,
    onUpdateQty: (String, Long) -> Unit,
    onClearCart: () -> Unit,
    onDiscountChange: (Long) -> Unit,
    onPaymentMethodSelect: (PaymentMethod) -> Unit,
    onCustomerSelect: (Customer?) -> Unit,
    onCheckout: (paidAmount: Long, dueDays: Int) -> Unit,
    onOpenShift: (Long) -> Unit,
    onGoToAddProduct: () -> Unit,
    onSeedStarter: () -> Unit,
) {
    var showCartSheet by remember { mutableStateOf(false) }
    var showPaymentDialog by remember { mutableStateOf(false) }
    var showOpenShiftDialog by remember { mutableStateOf(false) }

    val products = (productsState as? UiState.Success)?.data.orEmpty().filter { it.active }
    val categories = (categoriesState as? UiState.Success)?.data.orEmpty()
    val customers = (customersState as? UiState.Success)?.data.orEmpty()

    val filteredProducts = remember(products, cartState.searchQuery, cartState.selectedCategoryId) {
        val q = cartState.searchQuery.trim().lowercase()
        products.filter { prod ->
            val catOk = cartState.selectedCategoryId == null || prod.categoryId == cartState.selectedCategoryId
            val searchOk = q.isEmpty() ||
                prod.name.lowercase().contains(q) ||
                prod.sku.lowercase().contains(q) ||
                prod.barcode.lowercase().contains(q)
            catOk && searchOk
        }
    }

    val qtyByProductId = remember(cartState.lines) {
        cartState.lines.associate { it.product.id to it.qty }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isTabletLayout = maxWidth >= 720.dp

        Row(modifier = Modifier.fillMaxSize()) {
            // Left / Main Catalog Column
            Column(
                modifier = Modifier
                    .weight(if (isTabletLayout) 1.35f else 1f)
                    .fillMaxHeight()
                    .padding(horizontal = 16.dp),
            ) {
                Spacer(modifier = Modifier.height(10.dp))

                // Store & Shift Header Banner
                PosHeaderRow(
                    storeName = storeName,
                    activeShift = activeShift,
                    accessibleStoreCount = accessibleStoreCount,
                    isRemoteSession = isRemoteSession,
                    isSuperAdmin = isSuperAdmin,
                    isLocalMode = isLocalMode,
                    onOpenStoreSwitcher = onOpenStoreSwitcher,
                    onRequestGoogleSignIn = onRequestGoogleSignIn,
                    onOpenShiftClick = { showOpenShiftDialog = true },
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Search + Barcode/SKU Enter Quick Add
                OutlinedTextField(
                    value = cartState.searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Cari produk, SKU, atau barcode...") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = "Cari produk")
                    },
                    trailingIcon = {
                        if (cartState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Hapus pencarian")
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.QrCodeScanner,
                                contentDescription = "Input barcode",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            val exact = products.firstOrNull {
                                it.barcode.equals(cartState.searchQuery.trim(), ignoreCase = true) ||
                                    it.sku.equals(cartState.searchQuery.trim(), ignoreCase = true)
                            }
                            if (exact != null) {
                                onAddProduct(exact)
                                onSearchChange("")
                            }
                        }
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pos_search_input"),
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Category Chips
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    item {
                        FilterChip(
                            selected = cartState.selectedCategoryId == null,
                            onClick = { onCategorySelect(null) },
                            label = { Text("Semua (${products.size})") },
                            modifier = Modifier.height(40.dp),
                        )
                    }
                    items(categories, key = { it.id }) { cat ->
                        FilterChip(
                            selected = cartState.selectedCategoryId == cat.id,
                            onClick = {
                                onCategorySelect(if (cartState.selectedCategoryId == cat.id) null else cat.id)
                            },
                            label = { Text(cat.name) },
                            modifier = Modifier.height(40.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Product Grid Content
                when (productsState) {
                    is UiState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    is UiState.Error -> {
                        EmptyStateCard(
                            icon = Icons.Rounded.WarningAmber,
                            title = "Gagal Memuat Produk",
                            message = productsState.message,
                        )
                    }
                    is UiState.Success -> {
                        if (products.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    EmptyStateCard(
                                        icon = Icons.Rounded.Storefront,
                                        title = "Katalog Produk Masih Kosong",
                                        message = "Tambahkan produk pertama toko Anda atau muat contoh katalog UMKM untuk mencoba transaksi kasir.",
                                        actionLabel = "Tambah Produk Baru",
                                        onAction = onGoToAddProduct,
                                    )
                                    OutlinedButton(
                                        onClick = onSeedStarter,
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("seed_starter_button"),
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Text("Isi Contoh Katalog UMKM")
                                    }
                                }
                            }
                        } else if (filteredProducts.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Rounded.Search,
                                title = "Produk Tidak Ditemukan",
                                message = "Coba kata kunci atau kategori lain.",
                                actionLabel = "Reset Filter",
                                onAction = {
                                    onSearchChange("")
                                    onCategorySelect(null)
                                },
                            )
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 156.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = if (isTabletLayout) 16.dp else 92.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                items(filteredProducts, key = { it.id }) { product ->
                                    PosProductCard(
                                        product = product,
                                        qtyInCart = qtyByProductId[product.id] ?: 0L,
                                        onClick = { onAddProduct(product) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Right Cart Pane on Tablet
            if (isTabletLayout) {
                Surface(
                    tonalElevation = 1.dp,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, LocalKasirinColors.current.border),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    CartPanel(
                        cartState = cartState,
                        onUpdateQty = onUpdateQty,
                        onClearCart = onClearCart,
                        onCheckoutClick = { showPaymentDialog = true },
                    )
                }
            }
        }

        // Sticky Bottom Cart Bar on Phone
        if (!isTabletLayout && cartState.lines.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = RoundedCornerShape(18.dp),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .clickable { showCartSheet = true }
                    .testTag("mobile_cart_bar"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ShoppingCart,
                                contentDescription = "Keranjang",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(8.dp).size(20.dp),
                            )
                        }
                        Column {
                            Text(
                                text = "${cartState.totalItems} item di keranjang",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                            )
                            Text(
                                text = formatRupiah(cartState.total),
                                style = PriceTextStyle.copy(fontSize = 18.sp),
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.secondary,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(
                            text = "Bayar",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }
    }

    if (showCartSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCartSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Box(modifier = Modifier.height(520.dp)) {
                CartPanel(
                    cartState = cartState,
                    onUpdateQty = onUpdateQty,
                    onClearCart = onClearCart,
                    onCheckoutClick = {
                        showCartSheet = false
                        showPaymentDialog = true
                    },
                )
            }
        }
    }

    if (showPaymentDialog) {
        PaymentCheckoutDialog(
            cartState = cartState,
            customers = customers,
            onDiscountChange = onDiscountChange,
            onPaymentMethodSelect = onPaymentMethodSelect,
            onCustomerSelect = onCustomerSelect,
            onDismiss = { showPaymentDialog = false },
            onConfirmPay = { paidAmount, dueDays ->
                showPaymentDialog = false
                onCheckout(paidAmount, dueDays)
            },
        )
    }

    if (showOpenShiftDialog) {
        OpenShiftQuickDialog(
            onDismiss = { showOpenShiftDialog = false },
            onConfirm = { openingCash ->
                showOpenShiftDialog = false
                onOpenShift(openingCash)
            },
        )
    }
}

@Composable
private fun PosHeaderRow(
    storeName: String,
    activeShift: Shift?,
    accessibleStoreCount: Int,
    isRemoteSession: Boolean,
    isSuperAdmin: Boolean,
    isLocalMode: Boolean,
    onOpenStoreSwitcher: () -> Unit,
    onRequestGoogleSignIn: () -> Unit,
    onOpenShiftClick: () -> Unit,
) {
    val ext = LocalKasirinColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = storeName.ifBlank { "Toko Kasirin" },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isLocalMode) {
                    Surface(
                        onClick = onRequestGoogleSignIn,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(100.dp),
                        modifier = Modifier.testTag("pos_local_sync_pill"),
                    ) {
                        Text(
                            text = "Lokal • Sync",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                } else if (isRemoteSession) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(100.dp),
                    ) {
                        Text(
                            text = "Jarak Jauh",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                } else if (isSuperAdmin) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(100.dp),
                    ) {
                        Text(
                            text = "Admin",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Text(
                text = if (activeShift != null) {
                    "Shift ${activeShift.staffName} • Kas ${formatRupiah(activeShift.expectedCash)}"
                } else {
                    "Belum ada shift aktif"
                },
                style = MaterialTheme.typography.bodySmall,
                color = ext.mutedText,
            )
        }
        if (!isLocalMode && (accessibleStoreCount > 1 || isSuperAdmin || isRemoteSession)) {
            IconButton(
                onClick = onOpenStoreSwitcher,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("store_switcher_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapHoriz,
                    contentDescription = "Pindah Toko Akses Jarak Jauh",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
        if (activeShift != null) {
            StatusPill(
                label = "Shift Aktif",
                icon = Icons.Rounded.CheckCircle,
                containerColor = ext.successContainer,
                contentColor = ext.onSuccessContainer,
            )
        } else {
            OutlinedButton(
                onClick = onOpenShiftClick,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("quick_open_shift_button"),
                shape = RoundedCornerShape(12.dp),
            ) {
                Icon(Icons.Rounded.PointOfSale, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Buka Shift")
            }
        }
    }
}

@Composable
private fun PosProductCard(
    product: Product,
    qtyInCart: Long,
    onClick: () -> Unit,
) {
    val ext = LocalKasirinColors.current
    val isSelected = qtyInCart > 0L
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pos_product_${product.id}"),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
            else MaterialTheme.colorScheme.surface,
        ),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else ext.border,
        ),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = product.categoryName.ifBlank { product.sku },
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (isSelected) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(100.dp),
                    ) {
                        Text(
                            text = "x$qtyInCart",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            Text(
                text = product.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                minLines = 2,
            )

            ProductStockBadge(product = product)

            Text(
                text = formatRupiah(product.sellPrice),
                style = PriceTextStyle.copy(fontSize = 18.sp),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CartPanel(
    cartState: PosCartState,
    onUpdateQty: (String, Long) -> Unit,
    onClearCart: () -> Unit,
    onCheckoutClick: () -> Unit,
) {
    val ext = LocalKasirinColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ShoppingCart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Keranjang (${cartState.totalItems})",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            if (cartState.lines.isNotEmpty()) {
                TextButton(
                    onClick = onClearCart,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Kosongkan", color = MaterialTheme.colorScheme.error)
                }
            }
        }

        HorizontalDivider(color = ext.border, modifier = Modifier.padding(vertical = 8.dp))

        if (cartState.lines.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Tap produk di daftar untuk menambahkan ke struk belanja.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.mutedText,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(cartState.lines, key = { it.product.id }) { line ->
                    CartLineRow(
                        line = line,
                        onDecrease = { onUpdateQty(line.product.id, line.qty - 1L) },
                        onIncrease = { onUpdateQty(line.product.id, line.qty + 1L) },
                    )
                }
            }
        }

        HorizontalDivider(color = ext.border, modifier = Modifier.padding(vertical = 10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Subtotal", style = MaterialTheme.typography.bodyMedium, color = ext.mutedText)
            Text(formatRupiah(cartState.subtotal), style = PriceTextStyle.copy(fontSize = 15.sp))
        }
        if (cartState.effectiveDiscount > 0L) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Diskon", style = MaterialTheme.typography.bodyMedium, color = ext.mutedText)
                Text("-${formatRupiah(cartState.effectiveDiscount)}", style = PriceTextStyle.copy(fontSize = 15.sp))
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Total Bayar", style = MaterialTheme.typography.titleMedium)
            Text(
                text = formatRupiah(cartState.total),
                style = PriceTextStyle.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = onCheckoutClick,
            enabled = cartState.lines.isNotEmpty() && !cartState.isCheckingOut,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("checkout_button"),
            shape = RoundedCornerShape(14.dp),
        ) {
            if (cartState.isCheckingOut) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp,
                )
            } else {
                Text("Proses Pembayaran", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun CartLineRow(
    line: CartLine,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    val ext = LocalKasirinColors.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = line.product.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${formatRupiah(line.product.sellPrice)} • ${formatRupiah(line.subtotal)}",
                    style = PriceTextStyle.copy(fontSize = 13.sp),
                    color = ext.mutedText,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onDecrease,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Kurangi jumlah")
                }
                Text(
                    text = "${line.qty}",
                    style = PriceTextStyle.copy(fontSize = 16.sp),
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                IconButton(
                    onClick = onIncrease,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Tambah jumlah")
                }
            }
        }
    }
}

@Composable
private fun PaymentCheckoutDialog(
    cartState: PosCartState,
    customers: List<Customer>,
    onDiscountChange: (Long) -> Unit,
    onPaymentMethodSelect: (PaymentMethod) -> Unit,
    onCustomerSelect: (Customer?) -> Unit,
    onDismiss: () -> Unit,
    onConfirmPay: (paidAmount: Long, dueDays: Int) -> Unit,
) {
    val ext = LocalKasirinColors.current
    var discountInput by remember {
        mutableStateOf(if (cartState.discountRupiah > 0L) cartState.discountRupiah.toString() else "")
    }
    var paidInput by remember(cartState.total, cartState.paymentMethod) {
        mutableStateOf(
            if (cartState.paymentMethod == PaymentMethod.CREDIT) "0"
            else cartState.total.toString()
        )
    }
    var dueDays by remember { mutableIntStateOf(7) }

    val paidAmount = paidInput.toLongOrNull() ?: 0L
    val change = (paidAmount - cartState.total).coerceAtLeast(0L)
    val canConfirm = when (cartState.paymentMethod) {
        PaymentMethod.CASH -> paidAmount >= cartState.total
        PaymentMethod.CREDIT -> cartState.selectedCustomer != null && paidAmount <= cartState.total
        else -> true
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pembayaran") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Total Card
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Total Tagihan",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = formatRupiah(cartState.total),
                            style = PriceTextStyle.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                // Discount
                OutlinedTextField(
                    value = discountInput,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }
                        discountInput = digits
                        onDiscountChange(digits.toLongOrNull() ?: 0L)
                    },
                    label = { Text("Diskon (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                // Payment Methods
                Text("Metode Pembayaran", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PaymentMethod.entries) { method ->
                        FilterChip(
                            selected = cartState.paymentMethod == method,
                            onClick = { onPaymentMethodSelect(method) },
                            leadingIcon = {
                                val icon = when (method) {
                                    PaymentMethod.CASH -> Icons.Rounded.Payments
                                    PaymentMethod.QRIS -> Icons.Rounded.QrCodeScanner
                                    PaymentMethod.TRANSFER -> Icons.Rounded.AccountBalance
                                    PaymentMethod.CREDIT -> Icons.Rounded.Schedule
                                }
                                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(method.label) },
                            modifier = Modifier.height(44.dp),
                        )
                    }
                }

                // Customer Selector
                Text(
                    text = if (cartState.paymentMethod == PaymentMethod.CREDIT) {
                        "Pelanggan (Wajib untuk Piutang)"
                    } else {
                        "Pelanggan (Opsional)"
                    },
                    style = MaterialTheme.typography.titleSmall,
                )
                if (customers.isEmpty()) {
                    Text(
                        text = if (cartState.paymentMethod == PaymentMethod.CREDIT) {
                            "Belum ada data pelanggan. Tambahkan pelanggan di tab Laporan > Pelanggan terlebih dahulu."
                        } else {
                            "Transaksi dicatat sebagai Umum."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (cartState.paymentMethod == PaymentMethod.CREDIT) MaterialTheme.colorScheme.error else ext.mutedText,
                    )
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (cartState.paymentMethod != PaymentMethod.CREDIT) {
                            item {
                                FilterChip(
                                    selected = cartState.selectedCustomer == null,
                                    onClick = { onCustomerSelect(null) },
                                    label = { Text("Umum") },
                                )
                            }
                        }
                        items(customers, key = { it.id }) { customer ->
                            FilterChip(
                                selected = cartState.selectedCustomer?.id == customer.id,
                                onClick = { onCustomerSelect(customer) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(customer.name) },
                            )
                        }
                    }
                }

                // Cash / Credit Inputs
                if (cartState.paymentMethod == PaymentMethod.CASH) {
                    OutlinedTextField(
                        value = paidInput,
                        onValueChange = { paidInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Uang Diterima (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val quickOptions = listOf(
                        "Uang Pas" to cartState.total,
                        "20rb" to 20_000L,
                        "50rb" to 50_000L,
                        "100rb" to 100_000L,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(quickOptions) { (label, amount) ->
                            OutlinedButton(
                                onClick = { paidInput = amount.toString() },
                                modifier = Modifier.height(42.dp),
                            ) {
                                Text(label)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Kembalian", style = MaterialTheme.typography.bodyMedium, color = ext.mutedText)
                        Text(
                            text = formatRupiah(change),
                            style = PriceTextStyle.copy(fontSize = 18.sp),
                            color = if (paidAmount >= cartState.total) ext.success else MaterialTheme.colorScheme.error,
                        )
                    }
                } else if (cartState.paymentMethod == PaymentMethod.CREDIT) {
                    OutlinedTextField(
                        value = paidInput,
                        onValueChange = { paidInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Uang Muka / DP (Rp, boleh 0)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text("Jatuh Tempo", style = MaterialTheme.typography.labelMedium, color = ext.mutedText)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(3, 7, 14, 30)) { days ->
                            FilterChip(
                                selected = dueDays == days,
                                onClick = { dueDays = days },
                                label = { Text("$days Hari") },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalPaid = when (cartState.paymentMethod) {
                        PaymentMethod.CASH, PaymentMethod.CREDIT -> paidAmount
                        else -> cartState.total
                    }
                    onConfirmPay(finalPaid, dueDays)
                },
                enabled = canConfirm,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("confirm_payment_button"),
            ) {
                Text("Selesaikan")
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
private fun OpenShiftQuickDialog(
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
) {
    var openingCashInput by remember { mutableStateOf("200000") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Buka Shift Kasir") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Catat modal uang tunai awal di laci kasir sebelum memulai transaksi.",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = openingCashInput,
                    onValueChange = { openingCashInput = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Modal Awal Laci (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(openingCashInput.toLongOrNull() ?: 0L) },
                modifier = Modifier.height(48.dp),
            ) {
                Text("Buka Shift")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Batal")
            }
        },
    )
}
