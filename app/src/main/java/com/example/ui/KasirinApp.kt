package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.PosDataSource
import com.example.data.firebase.KasirinRepository
import com.example.data.local.LocalKasirinDataSource
import com.example.data.model.Sale
import com.example.data.model.StoreAccount
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.signOutKasirin
import com.example.ui.components.ReceiptDialog
import com.example.ui.screens.FinanceAndAdminScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.PosScreen
import com.example.ui.screens.ShiftAndHistoryScreen
import com.example.ui.theme.LocalKasirinColors
import com.example.ui.viewmodel.KasirinViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import java.io.File

const val ROUTE_POS = "pos"
const val ROUTE_HISTORY = "history"
const val ROUTE_INVENTORY = "inventory"
const val ROUTE_ADMIN = "admin"

private data class NavDestinationItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val kasirinDestinations = listOf(
    NavDestinationItem(
        route = ROUTE_POS,
        labelRes = R.string.nav_pos,
        selectedIcon = Icons.Rounded.PointOfSale,
        unselectedIcon = Icons.Outlined.PointOfSale,
        testTag = "nav_pos",
    ),
    NavDestinationItem(
        route = ROUTE_HISTORY,
        labelRes = R.string.nav_history,
        selectedIcon = Icons.Rounded.ReceiptLong,
        unselectedIcon = Icons.Outlined.ReceiptLong,
        testTag = "nav_history",
    ),
    NavDestinationItem(
        route = ROUTE_INVENTORY,
        labelRes = R.string.nav_inventory,
        selectedIcon = Icons.Rounded.Inventory2,
        unselectedIcon = Icons.Outlined.Inventory2,
        testTag = "nav_inventory",
    ),
    NavDestinationItem(
        route = ROUTE_ADMIN,
        labelRes = R.string.nav_admin,
        selectedIcon = Icons.Rounded.BarChart,
        unselectedIcon = Icons.Outlined.BarChart,
        testTag = "nav_admin",
    ),
)

@Composable
fun AppNavigation() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var showGoogleAuthOverlay by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                showGoogleAuthOverlay = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                    showGoogleAuthOverlay = false
                },
                onUnauthenticated = {
                    // Tetap di Mode Lokal agar langsung masuk ke Home tanpa memblokir pengguna
                },
            )
        }
    }

    val user = currentUser
    if (showGoogleAuthOverlay && user == null) {
        BackHandler { showGoogleAuthOverlay = false }
        AuthScreen(
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
                showGoogleAuthOverlay = false
            },
            onContinueLocal = { showGoogleAuthOverlay = false },
        )
    } else {
        val isLocalMode = user == null
        val effectiveUserId = user?.uid ?: LocalKasirinDataSource.LOCAL_OWNER_ID
        val effectiveEmail = user?.email ?: ""
        key(effectiveUserId) {
            KasirinMainHost(
                currentUserId = effectiveUserId,
                currentUserEmail = effectiveEmail,
                isLocalMode = isLocalMode,
                onRequestGoogleSignIn = { showGoogleAuthOverlay = true },
            )
        }
    }
}

@Composable
private fun KasirinMainHost(
    currentUserId: String,
    currentUserEmail: String,
    isLocalMode: Boolean,
    onRequestGoogleSignIn: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: KasirinViewModel = viewModel(
        key = "$currentUserId:$currentUserEmail:$isLocalMode",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val dataSource: PosDataSource = if (isLocalMode) {
                    LocalKasirinDataSource(File(app.filesDir, "kasirin_local_store.json"))
                } else {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    KasirinRepository(db)
                }
                KasirinViewModel(
                    repository = dataSource,
                    currentUserId = currentUserId,
                    currentUserEmailRaw = currentUserEmail,
                    isLocalMode = isLocalMode,
                )
            }
        },
    )

    val accessibleStoresState by viewModel.accessibleStores.collectAsStateWithLifecycle()
    val activeStoreOwnerId by viewModel.activeStoreOwnerId.collectAsStateWithLifecycle()
    val storeAccountState by viewModel.storeAccount.collectAsStateWithLifecycle()
    val categoriesState by viewModel.categories.collectAsStateWithLifecycle()
    val productsState by viewModel.products.collectAsStateWithLifecycle()
    val suppliersState by viewModel.suppliers.collectAsStateWithLifecycle()
    val customersState by viewModel.customers.collectAsStateWithLifecycle()
    val staffState by viewModel.staff.collectAsStateWithLifecycle()
    val shiftsState by viewModel.shifts.collectAsStateWithLifecycle()
    val salesState by viewModel.sales.collectAsStateWithLifecycle()
    val purchasesState by viewModel.purchases.collectAsStateWithLifecycle()
    val movementsState by viewModel.stockMovements.collectAsStateWithLifecycle()
    val stockCountsState by viewModel.stockCounts.collectAsStateWithLifecycle()
    val receivablesState by viewModel.receivables.collectAsStateWithLifecycle()
    val auditLogsState by viewModel.auditLogs.collectAsStateWithLifecycle()
    val settingsState by viewModel.settings.collectAsStateWithLifecycle()
    val cartState by viewModel.cartState.collectAsStateWithLifecycle()
    val activeReceipt by viewModel.activeReceipt.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.snackbarMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    var salePendingVoid by remember { mutableStateOf<Sale?>(null) }
    var showStoreSwitcher by remember { mutableStateOf(false) }
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_POS

    val storeAccount = (storeAccountState as? UiState.Success)?.data
    val accessibleStores = (accessibleStoresState as? UiState.Success)?.data.orEmpty()
    val storeName = storeAccount?.storeName ?: "Toko Kasirin"
    val settings = (settingsState as? UiState.Success)?.data.orEmpty()
    val receiptFooter = settings["receipt_footer"] ?: "Terima kasih telah berbelanja!"
    val activeShift = (shiftsState as? UiState.Success)?.data?.firstOrNull { it.status == "open" }
    val isRemoteSession = activeStoreOwnerId != currentUserId
    val isCurrentStoreAdmin = activeStoreOwnerId == currentUserId ||
        viewModel.isSuperAdmin ||
        (viewModel.currentUserEmail.isNotBlank() &&
            storeAccount?.adminEmails?.any { it.equals(viewModel.currentUserEmail, ignoreCase = true) } == true)

    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        kasirinDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars),
                    ) {
                        kasirinDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_POS,
                    ) {
                        composable(ROUTE_POS) {
                            PosScreen(
                                productsState = productsState,
                                categoriesState = categoriesState,
                                customersState = customersState,
                                activeShift = activeShift,
                                cartState = cartState,
                                storeName = storeName,
                                accessibleStoreCount = accessibleStores.size,
                                isRemoteSession = isRemoteSession,
                                isSuperAdmin = viewModel.isSuperAdmin,
                                isLocalMode = isLocalMode,
                                onOpenStoreSwitcher = { showStoreSwitcher = true },
                                onRequestGoogleSignIn = onRequestGoogleSignIn,
                                onSearchChange = viewModel::setSearchQuery,
                                onCategorySelect = viewModel::setSelectedCategory,
                                onAddProduct = viewModel::addToCart,
                                onUpdateQty = viewModel::updateCartQty,
                                onClearCart = viewModel::clearCart,
                                onDiscountChange = viewModel::setDiscount,
                                onPaymentMethodSelect = viewModel::setPaymentMethod,
                                onCustomerSelect = viewModel::setSelectedCustomer,
                                onCheckout = viewModel::checkout,
                                onOpenShift = viewModel::openShift,
                                onGoToAddProduct = { navigateTo(ROUTE_INVENTORY) },
                                onSeedStarter = viewModel::seedStarterCatalog,
                            )
                        }
                        composable(ROUTE_HISTORY) {
                            ShiftAndHistoryScreen(
                                shiftsState = shiftsState,
                                salesState = salesState,
                                onOpenShift = viewModel::openShift,
                                onCloseShift = viewModel::closeShift,
                                onSaleClick = viewModel::openReceiptForSale,
                            )
                        }
                        composable(ROUTE_INVENTORY) {
                            InventoryScreen(
                                productsState = productsState,
                                categoriesState = categoriesState,
                                suppliersState = suppliersState,
                                purchasesState = purchasesState,
                                movementsState = movementsState,
                                stockCountsState = stockCountsState,
                                onSaveProduct = viewModel::saveProduct,
                                onSaveCategory = viewModel::saveCategory,
                                onDeleteCategory = viewModel::deleteCategory,
                                onAdjustStock = viewModel::adjustStock,
                                onSaveSupplier = viewModel::saveSupplier,
                                onReceivePurchase = viewModel::receivePurchase,
                                onFinalizeStockCount = viewModel::finalizeStockCount,
                            )
                        }
                        composable(ROUTE_ADMIN) {
                            FinanceAndAdminScreen(
                                storeAccountState = storeAccountState,
                                accessibleStoresState = accessibleStoresState,
                                settingsState = settingsState,
                                salesState = salesState,
                                productsState = productsState,
                                receivablesState = receivablesState,
                                customersState = customersState,
                                staffState = staffState,
                                auditLogsState = auditLogsState,
                                currentUserEmail = viewModel.currentUserEmail,
                                isSuperAdmin = viewModel.isSuperAdmin,
                                isCurrentStoreAdmin = isCurrentStoreAdmin,
                                isRemoteSession = isRemoteSession,
                                isLocalMode = isLocalMode,
                                onOpenStoreSwitcher = { showStoreSwitcher = true },
                                onRequestGoogleSignIn = onRequestGoogleSignIn,
                                onSaveCustomer = viewModel::saveCustomer,
                                onSaveStaff = viewModel::saveStaff,
                                onRemoveStaff = viewModel::removeStaff,
                                onLoadPayments = viewModel::loadReceivablePayments,
                                onRecordPayment = viewModel::recordReceivablePayment,
                                onUpdateStoreProfile = viewModel::updateStoreProfile,
                                onSwitchRole = viewModel::switchRole,
                                onSignOut = {
                                    signOutKasirin(credentialManager = credentialManager, scope = scope)
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showStoreSwitcher) {
        StoreSwitcherDialog(
            stores = accessibleStores,
            activeStoreOwnerId = activeStoreOwnerId,
            currentUserId = currentUserId,
            currentUserEmail = viewModel.currentUserEmail,
            isSuperAdmin = viewModel.isSuperAdmin,
            onSelectStore = { store ->
                showStoreSwitcher = false
                viewModel.switchActiveStore(store)
            },
            onDismiss = { showStoreSwitcher = false },
        )
    }

    activeReceipt?.let { payload ->
        ReceiptDialog(
            storeName = storeName,
            receiptFooter = receiptFooter,
            payload = payload,
            onDismiss = viewModel::dismissReceipt,
            onVoidClick = {
                salePendingVoid = payload.sale
            },
        )
    }

    salePendingVoid?.let { targetSale ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { salePendingVoid = null },
            title = { Text("Void Transaksi ${targetSale.invoiceNo}?") },
            text = {
                Column {
                    Text(
                        text = "Data transaksi tidak dihapus. Status berubah menjadi Void, stok dikembalikan otomatis, dan dicatat ke Audit Log.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Alasan Void *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val finalReason = reason
                        salePendingVoid = null
                        viewModel.voidSale(targetSale, finalReason)
                    },
                    enabled = reason.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Konfirmasi Void")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { salePendingVoid = null },
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Batal")
                }
            },
        )
    }
}

@Composable
private fun StoreSwitcherDialog(
    stores: List<StoreAccount>,
    activeStoreOwnerId: String,
    currentUserId: String,
    currentUserEmail: String,
    isSuperAdmin: Boolean,
    onSelectStore: (StoreAccount) -> Unit,
    onDismiss: () -> Unit,
) {
    val ext = LocalKasirinColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pilih Toko (Akses Jarak Jauh)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isSuperAdmin) {
                        "Login sebagai Super Admin (${currentUserEmail}). Semua toko yang terhubung tampil di bawah ini:"
                    } else {
                        "Pilih toko milik Anda atau toko yang memberi akses Admin/Kasir ke $currentUserEmail:"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.mutedText,
                )
                if (stores.isEmpty()) {
                    Text(
                        text = "Belum ada toko lain yang dibagikan ke akun ini.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(stores, key = { it.userId.ifBlank { it.id } }) { store ->
                            val ownerId = store.userId.ifBlank { store.id }
                            val isSelected = ownerId == activeStoreOwnerId
                            val roleLabel = when {
                                ownerId == currentUserId -> "Toko Saya"
                                isSuperAdmin -> "Super Admin"
                                store.adminEmails.any { it.equals(currentUserEmail, ignoreCase = true) } -> "Admin"
                                else -> "Kasir"
                            }
                            Card(
                                onClick = { onSelectStore(store) },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    else MaterialTheme.colorScheme.surface,
                                ),
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else ext.border,
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.size(38.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Storefront,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = store.storeName.ifBlank { "Toko Kasirin" },
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${store.email.ifBlank { store.name }} • $roleLabel",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ext.mutedText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Toko aktif saat ini",
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Tutup")
            }
        },
    )
}
