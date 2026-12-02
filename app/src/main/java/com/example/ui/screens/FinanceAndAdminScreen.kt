package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.firebase.KasirinRepository
import com.example.data.model.AuditLog
import com.example.data.model.Customer
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.Receivable
import com.example.data.model.ReceivablePayment
import com.example.data.model.ReceivableStatus
import com.example.data.model.Sale
import com.example.data.model.StaffMember
import com.example.data.model.StoreAccount
import com.example.data.model.UserRole
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatSummaryCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDateMillis
import com.example.ui.components.formatDateTime
import com.example.ui.components.formatRupiah
import com.example.ui.components.formatShortDay
import com.example.ui.theme.LocalKasirinColors
import com.example.ui.theme.PriceTextStyle
import com.example.ui.viewmodel.UiState
import com.google.firebase.Timestamp
import java.util.Calendar

@Composable
fun FinanceAndAdminScreen(
    storeAccountState: UiState<StoreAccount?>,
    accessibleStoresState: UiState<List<StoreAccount>>,
    settingsState: UiState<Map<String, String>>,
    salesState: UiState<List<Sale>>,
    productsState: UiState<List<Product>>,
    receivablesState: UiState<List<Receivable>>,
    customersState: UiState<List<Customer>>,
    staffState: UiState<List<StaffMember>>,
    auditLogsState: UiState<List<AuditLog>>,
    currentUserEmail: String,
    isSuperAdmin: Boolean,
    isCurrentStoreAdmin: Boolean,
    isRemoteSession: Boolean,
    isLocalMode: Boolean,
    onOpenStoreSwitcher: () -> Unit,
    onRequestGoogleSignIn: () -> Unit,
    onSaveCustomer: (String?, String, String, String) -> Unit,
    onSaveStaff: (String?, String, String, String, Boolean) -> Unit,
    onRemoveStaff: (StaffMember) -> Unit,
    onLoadPayments: suspend (String) -> List<ReceivablePayment>,
    onRecordPayment: (Receivable, Long, PaymentMethod, String) -> Unit,
    onUpdateStoreProfile: (String, String, String, String) -> Unit,
    onSwitchRole: (String) -> Unit,
    onSignOut: () -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0: Laporan, 1: Piutang, 2: Pelanggan, 3: Admin & Staf, 4: Pengaturan
    var activeReceivable by remember { mutableStateOf<Receivable?>(null) }
    var showCustomerDialog by remember { mutableStateOf(false) }
    var showStaffDialog by remember { mutableStateOf(false) }
    var staffDialogDefaultRole by remember { mutableStateOf("admin") }
    var editingStaff by remember { mutableStateOf<StaffMember?>(null) }
    var staffPendingRevoke by remember { mutableStateOf<StaffMember?>(null) }

    val storeAccount = (storeAccountState as? UiState.Success)?.data
    val accessibleStores = (accessibleStoresState as? UiState.Success)?.data.orEmpty()
    val settings = (settingsState as? UiState.Success)?.data.orEmpty()
    val sales = (salesState as? UiState.Success)?.data.orEmpty()
    val products = (productsState as? UiState.Success)?.data.orEmpty()
    val receivables = (receivablesState as? UiState.Success)?.data.orEmpty()
    val customers = (customersState as? UiState.Success)?.data.orEmpty()
    val staffList = (staffState as? UiState.Success)?.data.orEmpty()
    val auditLogs = (auditLogsState as? UiState.Success)?.data.orEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Laporan, Piutang & Admin",
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(modifier = Modifier.height(10.dp))

        val tabs = listOf("Laporan", "Piutang", "Pelanggan", "Admin & Staf", "Pengaturan")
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
            0 -> ReportsOverviewTab(sales = sales, products = products, receivables = receivables)
            1 -> ReceivablesTab(
                receivables = receivables,
                onSelectReceivable = { activeReceivable = it },
            )
            2 -> CustomersTab(
                customers = customers,
                onAddClick = { showCustomerDialog = true },
            )
            3 -> StaffAndAuditTab(
                storeAccount = storeAccount,
                staffList = staffList,
                auditLogs = auditLogs,
                isCurrentStoreAdmin = isCurrentStoreAdmin,
                isLocalMode = isLocalMode,
                accessibleStoreCount = accessibleStores.size,
                onOpenStoreSwitcher = onOpenStoreSwitcher,
                onRequestGoogleSignIn = onRequestGoogleSignIn,
                onAddAdminClick = {
                    editingStaff = null
                    staffDialogDefaultRole = "admin"
                    showStaffDialog = true
                },
                onAddKasirClick = {
                    editingStaff = null
                    staffDialogDefaultRole = "kasir"
                    showStaffDialog = true
                },
                onEditStaffClick = { member ->
                    if (isCurrentStoreAdmin && member.id != "owner_staff") {
                        editingStaff = member
                        staffDialogDefaultRole = member.role
                        showStaffDialog = true
                    }
                },
                onRevokeStaffClick = { member ->
                    staffPendingRevoke = member
                },
            )
            4 -> SettingsTab(
                storeAccount = storeAccount,
                accessibleStoreCount = accessibleStores.size,
                currentUserEmail = currentUserEmail,
                isSuperAdmin = isSuperAdmin,
                isCurrentStoreAdmin = isCurrentStoreAdmin,
                isRemoteSession = isRemoteSession,
                isLocalMode = isLocalMode,
                receiptFooter = settings["receipt_footer"] ?: "Terima kasih telah berbelanja!",
                onOpenStoreSwitcher = onOpenStoreSwitcher,
                onRequestGoogleSignIn = onRequestGoogleSignIn,
                onSaveProfile = onUpdateStoreProfile,
                onSwitchRole = onSwitchRole,
                onSignOut = onSignOut,
            )
        }
    }

    activeReceivable?.let { rec ->
        ReceivablePaymentDialog(
            receivable = rec,
            onLoadPayments = onLoadPayments,
            onDismiss = { activeReceivable = null },
            onPay = { amount, method, note ->
                activeReceivable = null
                onRecordPayment(rec, amount, method, note)
            },
        )
    }

    if (showCustomerDialog) {
        AddCustomerDialog(
            onDismiss = { showCustomerDialog = false },
            onSave = { name, phone, addr ->
                showCustomerDialog = false
                onSaveCustomer(null, name, phone, addr)
            },
        )
    }

    if (showStaffDialog) {
        AddStaffDialog(
            existing = editingStaff,
            defaultRole = staffDialogDefaultRole,
            onDismiss = {
                showStaffDialog = false
                editingStaff = null
            },
            onSave = { name, email, role ->
                val targetId = editingStaff?.id
                showStaffDialog = false
                editingStaff = null
                onSaveStaff(targetId, name, email, role, true)
            },
        )
    }

    staffPendingRevoke?.let { member ->
        AlertDialog(
            onDismissRequest = { staffPendingRevoke = null },
            title = { Text("Cabut Akses ${member.name}?") },
            text = {
                Text(
                    text = if (member.email.isNotBlank()) {
                        "Akun ${member.email} tidak lagi bisa membuka toko ini dari perangkat lain."
                    } else {
                        "Data staf ${member.name} akan dihapus dari daftar toko."
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        staffPendingRevoke = null
                        onRemoveStaff(member)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Cabut Akses")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { staffPendingRevoke = null },
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Batal")
                }
            },
        )
    }
}

@Composable
private fun ReportsOverviewTab(
    sales: List<Sale>,
    products: List<Product>,
    receivables: List<Receivable>,
) {
    val ext = LocalKasirinColors.current
    val validSales = remember(sales) { sales.filter { it.status != "void" } }
    val todayStartMillis = remember {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    val todaySales = remember(validSales, todayStartMillis) {
        validSales.filter { (it.createdAt ?: Timestamp.now()).toDate().time >= todayStartMillis }
    }
    val todayRevenue = todaySales.sumOf { it.total }
    val todayProfit = todaySales.sumOf { it.total - it.totalCost }
    val totalRevenue = validSales.sumOf { it.total }
    val totalProfit = validSales.sumOf { it.total - it.totalCost }
    val openReceivableTotal = receivables.filter { it.status != "paid" }.sumOf { it.remaining }

    // Group last 7 sales/days for chart
    val dailyBars = remember(validSales) {
        val grouped = validSales
            .groupBy { formatShortDay(it.createdAt) }
            .entries
            .take(7)
            .map { (day, list) ->
                Triple(day, list.sumOf { it.total }, list.sumOf { (it.total - it.totalCost).coerceAtLeast(0L) })
            }
            .reversed()
        grouped
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatSummaryCard(
                    title = "Omzet Hari Ini",
                    value = formatRupiah(todayRevenue),
                    subtitle = "${todaySales.size} transaksi",
                    icon = Icons.Rounded.TrendingUp,
                    accentColor = MaterialTheme.colorScheme.primary,
                    accentContainer = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.weight(1f),
                )
                StatSummaryCard(
                    title = "Laba Kotor Hari Ini",
                    value = formatRupiah(todayProfit),
                    subtitle = "Snapshot modal",
                    icon = Icons.Rounded.Payments,
                    accentColor = ext.success,
                    accentContainer = ext.successContainer,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatSummaryCard(
                    title = "Total Omzet",
                    value = formatRupiah(totalRevenue),
                    subtitle = "Laba: ${formatRupiah(totalProfit)}",
                    icon = Icons.Rounded.ReceiptLong,
                    accentColor = MaterialTheme.colorScheme.primary,
                    accentContainer = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.weight(1f),
                )
                StatSummaryCard(
                    title = "Piutang Berjalan",
                    value = formatRupiah(openReceivableTotal),
                    subtitle = "${receivables.count { it.status != "paid" }} tagihan aktif",
                    icon = Icons.Rounded.AccountBalanceWallet,
                    accentColor = ext.warning,
                    accentContainer = ext.warningContainer,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, ext.border),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Grafik Omzet & Laba Harian", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("■ Omzet", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text("■ Laba", style = MaterialTheme.typography.labelSmall, color = ext.success)
                        }
                    }

                    if (dailyBars.isEmpty()) {
                        Text(
                            text = "Grafik akan terisi otomatis setelah transaksi penjualan dicatat.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.mutedText,
                        )
                    } else {
                        val primaryColor = MaterialTheme.colorScheme.primary
                        val profitColor = ext.success
                        val maxVal = dailyBars.maxOf { it.second }.coerceAtLeast(1L).toFloat()

                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                        ) {
                            val groupWidth = size.width / dailyBars.size.coerceAtLeast(1)
                            val barWidth = (groupWidth * 0.28f).coerceAtMost(28.dp.toPx())
                            val gap = 4.dp.toPx()

                            dailyBars.forEachIndexed { idx, (_, rev, prof) ->
                                val centerX = idx * groupWidth + groupWidth / 2f
                                val revHeight = (rev.toFloat() / maxVal) * (size.height - 12.dp.toPx())
                                val profHeight = (prof.toFloat() / maxVal) * (size.height - 12.dp.toPx())

                                drawRoundRect(
                                    color = primaryColor,
                                    topLeft = Offset(centerX - barWidth - gap / 2f, size.height - revHeight),
                                    size = Size(barWidth, revHeight.coerceAtLeast(4f)),
                                    cornerRadius = CornerRadius(8f, 8f),
                                )
                                drawRoundRect(
                                    color = profitColor,
                                    topLeft = Offset(centerX + gap / 2f, size.height - profHeight),
                                    size = Size(barWidth, profHeight.coerceAtLeast(4f)),
                                    cornerRadius = CornerRadius(8f, 8f),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround,
                        ) {
                            dailyBars.forEach { (day, _, _) ->
                                Text(day, style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                            }
                        }
                    }
                }
            }
        }

        item {
            val inventoryValue = products.sumOf { (it.stock.coerceAtLeast(0L)) * it.costPrice }
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, ext.border),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Estimasi Nilai Aset Stok (Modal)", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "${products.size} SKU terdaftar",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.mutedText,
                        )
                    }
                    Text(
                        text = formatRupiah(inventoryValue),
                        style = PriceTextStyle.copy(fontSize = 18.sp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun ReceivablesTab(
    receivables: List<Receivable>,
    onSelectReceivable: (Receivable) -> Unit,
) {
    val ext = LocalKasirinColors.current
    if (receivables.isEmpty()) {
        EmptyStateCard(
            icon = Icons.Rounded.AccountBalanceWallet,
            title = "Belum Ada Catatan Piutang",
            message = "Transaksi dengan metode Piutang / Tempo akan otomatis muncul di sini untuk pelacakan cicilan.",
        )
    } else {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            items(receivables, key = { it.id }) { rec ->
                val st = ReceivableStatus.fromKey(rec.status)
                Card(
                    onClick = { onSelectReceivable(rec) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, ext.border),
                    shape = RoundedCornerShape(16.dp),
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rec.customerName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${rec.invoiceNo} • Tempo ${formatDateMillis(rec.dueDateMillis)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.mutedText,
                                )
                            }
                            StatusPill(
                                label = st.label,
                                icon = if (st == ReceivableStatus.PAID) Icons.Rounded.CheckCircle else Icons.Rounded.Schedule,
                                containerColor = if (st == ReceivableStatus.PAID) ext.successContainer else ext.warningContainer,
                                contentColor = if (st == ReceivableStatus.PAID) ext.onSuccessContainer else ext.onWarningContainer,
                            )
                        }
                        HorizontalDivider(color = ext.border)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Terbayar: ${formatRupiah(rec.paid)} / ${formatRupiah(rec.total)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.mutedText,
                            )
                            Text(
                                text = "Sisa ${formatRupiah(rec.remaining)}",
                                style = PriceTextStyle.copy(fontSize = 15.sp),
                                color = if (rec.remaining > 0L) MaterialTheme.colorScheme.error else ext.success,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomersTab(
    customers: List<Customer>,
    onAddClick: () -> Unit,
) {
    val ext = LocalKasirinColors.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
            onClick = onAddClick,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("add_customer_button"),
            shape = RoundedCornerShape(12.dp),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Tambah Pelanggan")
        }

        if (customers.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Rounded.Person,
                title = "Belum Ada Data Pelanggan",
                message = "Tambahkan pelanggan tetap agar mudah mencatat transaksi tempo/piutang.",
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                items(customers, key = { it.id }) { cust ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, ext.border),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(cust.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${cust.phone.ifBlank { "-" }} • ${cust.address.ifBlank { "-" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.mutedText,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StaffAndAuditTab(
    storeAccount: StoreAccount?,
    staffList: List<StaffMember>,
    auditLogs: List<AuditLog>,
    isCurrentStoreAdmin: Boolean,
    isLocalMode: Boolean,
    accessibleStoreCount: Int,
    onOpenStoreSwitcher: () -> Unit,
    onRequestGoogleSignIn: () -> Unit,
    onAddAdminClick: () -> Unit,
    onAddKasirClick: () -> Unit,
    onEditStaffClick: (StaffMember) -> Unit,
    onRevokeStaffClick: (StaffMember) -> Unit,
) {
    val ext = LocalKasirinColors.current
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudDone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = if (isLocalMode) "Mode Lokal Emulator" else "Akses Admin Jarak Jauh",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    Text(
                        text = if (isLocalMode) {
                            "Data tersimpan di perangkat ini. Masuk dengan akun Google (misal ${KasirinRepository.BOOTSTRAPPED_ADMIN_EMAIL}) kapan saja untuk mengaktifkan sinkronisasi Cloud & Admin Jarak Jauh."
                        } else {
                            "Super Admin bawaan: ${KasirinRepository.BOOTSTRAPPED_ADMIN_EMAIL}. Login dengan Google dari perangkat mana saja menggunakan email tersebut atau email Admin terdaftar untuk memantau & mengelola ${storeAccount?.storeName ?: "toko ini"} secara jauh."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (isCurrentStoreAdmin) {
                            Button(
                                onClick = onAddAdminClick,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("add_remote_admin_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Tambah Admin")
                            }
                        }
                        OutlinedButton(
                            onClick = if (isLocalMode) onRequestGoogleSignIn else onOpenStoreSwitcher,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("open_store_switcher_admin_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(
                                imageVector = if (isLocalMode) Icons.Rounded.CloudDone else Icons.Rounded.SwapHoriz,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isLocalMode) "Sync Google" else "Toko ($accessibleStoreCount)")
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Daftar User, Admin & Kasir (${staffList.size})", style = MaterialTheme.typography.titleMedium)
                if (isCurrentStoreAdmin) {
                    OutlinedButton(
                        onClick = onAddKasirClick,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("add_kasir_button"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Tambah Kasir")
                    }
                }
            }
        }

        items(staffList, key = { it.id }) { st ->
            val isRemoteEnabled = st.email.isNotBlank()
            val isOwnerAccount = st.id == "owner_staff"
            Card(
                onClick = { onEditStaffClick(st) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, ext.border),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(st.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = if (isRemoteEnabled) {
                                "${st.email} • Akses jarak jauh aktif"
                            } else {
                                "Akun lokal toko (tanpa login jarak jauh)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isRemoteEnabled) MaterialTheme.colorScheme.primary else ext.mutedText,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        StatusPill(
                            label = if (st.role == "admin") "Admin" else "Kasir",
                            icon = Icons.Rounded.Badge,
                            containerColor = if (st.role == "admin") MaterialTheme.colorScheme.primaryContainer else ext.warningContainer,
                            contentColor = if (st.role == "admin") MaterialTheme.colorScheme.primary else ext.onWarningContainer,
                        )
                        if (isCurrentStoreAdmin && !isOwnerAccount) {
                            IconButton(
                                onClick = { onRevokeStaffClick(st) },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Cabut akses ${st.name}",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
        }
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text("Jejak Audit Log (${auditLogs.size})", style = MaterialTheme.typography.titleMedium)
        }
        if (auditLogs.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.History,
                    title = "Audit Log Masih Kosong",
                    message = "Aktivitas sensitif seperti void transaksi, perubahan harga, dan opname akan tercatat permanen.",
                )
            }
        } else {
            items(auditLogs, key = { it.id }) { log ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, ext.border),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("${log.action} (${log.entity})", style = MaterialTheme.typography.titleSmall)
                            Text(formatDateTime(log.createdAt), style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                        }
                        Text("Oleh: ${log.staffName}", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                        Text("Sebelum: ${log.oldValue}", style = MaterialTheme.typography.bodySmall)
                        Text("Sesudah: ${log.newValue}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsTab(
    storeAccount: StoreAccount?,
    accessibleStoreCount: Int,
    currentUserEmail: String,
    isSuperAdmin: Boolean,
    isCurrentStoreAdmin: Boolean,
    isRemoteSession: Boolean,
    isLocalMode: Boolean,
    receiptFooter: String,
    onOpenStoreSwitcher: () -> Unit,
    onRequestGoogleSignIn: () -> Unit,
    onSaveProfile: (String, String, String, String) -> Unit,
    onSwitchRole: (String) -> Unit,
    onSignOut: () -> Unit,
) {
    val ext = LocalKasirinColors.current
    var storeName by remember(storeAccount?.storeName) { mutableStateOf(storeAccount?.storeName ?: "Toko Kasirin") }
    var ownerName by remember(storeAccount?.name) { mutableStateOf(storeAccount?.name ?: "Pemilik") }
    var footer by remember(receiptFooter) { mutableStateOf(receiptFooter) }
    val activeRole = UserRole.fromKey(storeAccount?.role)

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, ext.border),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Akses Toko & Sesi Jarak Jauh", style = MaterialTheme.typography.titleMedium)
                    val accessBadge = when {
                        isLocalMode -> "Mode Lokal Perangkat (Tanpa Login Google)"
                        isSuperAdmin && isRemoteSession -> "Super Admin (Mengelola Toko Jarak Jauh)"
                        isSuperAdmin -> "Super Admin & Pemilik"
                        isRemoteSession && isCurrentStoreAdmin -> "Admin Jarak Jauh"
                        isRemoteSession -> "Kasir Jarak Jauh"
                        else -> "Pemilik Toko"
                    }
                    Text(
                        text = "Toko Aktif: ${storeAccount?.storeName ?: "Toko Kasirin"}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Status Akses: $accessBadge",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText,
                    )
                    if (!isLocalMode) {
                        OutlinedButton(
                            onClick = onOpenStoreSwitcher,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_store_switcher_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Pilih / Pindah Toko ($accessibleStoreCount)")
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, ext.border),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Mode Peran Aktif", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        UserRole.entries.forEach { role ->
                            FilterChip(
                                selected = activeRole == role,
                                onClick = { if (isCurrentStoreAdmin) onSwitchRole(role.key) },
                                enabled = isCurrentStoreAdmin,
                                leadingIcon = {
                                    Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(role.label) },
                                modifier = Modifier.height(44.dp),
                            )
                        }
                    }
                    HorizontalDivider(color = ext.border)
                    Text("Identitas Toko & Struk", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = storeName,
                        onValueChange = { storeName = it },
                        enabled = isCurrentStoreAdmin,
                        label = { Text("Nama Toko") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = ownerName,
                        onValueChange = { ownerName = it },
                        enabled = isCurrentStoreAdmin,
                        label = { Text("Nama Kasir / Pemilik") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = footer,
                        onValueChange = { footer = it },
                        enabled = isCurrentStoreAdmin,
                        label = { Text("Catatan Kaki Struk") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = { onSaveProfile(storeName, ownerName, activeRole.key, footer) },
                        enabled = isCurrentStoreAdmin && storeName.isNotBlank() && ownerName.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(if (isCurrentStoreAdmin) "Simpan Pengaturan Toko" else "Hanya Admin yang Dapat Mengubah")
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, ext.border),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (isLocalMode) {
                        Text("Sinkronisasi Cloud & Remote Admin", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Saat ini Anda berjalan di Mode Lokal (langsung terbuka di emulator). Masuk dengan Google jika ingin menyimpan data ke Cloud & mengakses toko dari jarak jauh.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.mutedText,
                        )
                        Button(
                            onClick = onRequestGoogleSignIn,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("connect_google_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Rounded.CloudDone, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Masuk dengan Google (Sync Cloud)")
                        }
                    } else {
                        Text("Akun Google Masuk Saat Ini", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = currentUserEmail.ifBlank { storeAccount?.email?.ifBlank { "-" } ?: "-" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = ext.mutedText,
                        )
                        OutlinedButton(
                            onClick = onSignOut,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("sign_out_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Keluar Akun Google")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReceivablePaymentDialog(
    receivable: Receivable,
    onLoadPayments: suspend (String) -> List<ReceivablePayment>,
    onDismiss: () -> Unit,
    onPay: (Long, PaymentMethod, String) -> Unit,
) {
    var payments by remember { mutableStateOf<List<ReceivablePayment>>(emptyList()) }
    var amountInput by remember { mutableStateOf(receivable.remaining.toString()) }
    var method by remember { mutableStateOf(PaymentMethod.CASH) }
    var note by remember { mutableStateOf("") }

    LaunchedEffect(receivable.id) {
        payments = onLoadPayments(receivable.id)
    }

    val amountVal = amountInput.toLongOrNull() ?: 0L
    val canPay = receivable.remaining > 0L && amountVal in 1L..receivable.remaining

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cicilan Piutang • ${receivable.customerName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Sisa Tagihan: ${formatRupiah(receivable.remaining)}",
                    style = PriceTextStyle.copy(fontSize = 18.sp),
                    color = MaterialTheme.colorScheme.primary,
                )
                if (receivable.remaining > 0L) {
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it.filter { c -> c.isDigit() } },
                        label = { Text("Nominal Bayar (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(PaymentMethod.CASH, PaymentMethod.QRIS, PaymentMethod.TRANSFER)) { m ->
                            FilterChip(
                                selected = method == m,
                                onClick = { method = m },
                                label = { Text(m.label) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Catatan Pembayaran") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (payments.isNotEmpty()) {
                    HorizontalDivider(color = LocalKasirinColors.current.border)
                    Text("Riwayat Cicilan", style = MaterialTheme.typography.labelMedium)
                    payments.take(5).forEach { pay ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${formatDateTime(pay.paidAt)} (${PaymentMethod.fromKey(pay.method).label})",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(formatRupiah(pay.amount), style = PriceTextStyle.copy(fontSize = 13.sp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (receivable.remaining > 0L) {
                Button(
                    onClick = { onPay(amountVal, method, note.ifBlank { "Cicilan piutang" }) },
                    enabled = canPay,
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Catat Pembayaran")
                }
            } else {
                Button(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                    Text("Tutup")
                }
            }
        },
        dismissButton = if (receivable.remaining > 0L) {
            {
                TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                    Text("Batal")
                }
            }
        } else null,
    )
}

@Composable
private fun AddCustomerDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Pelanggan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Pelanggan *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("No. HP / WhatsApp") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Alamat") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, phone, address) },
                enabled = name.isNotBlank(),
                modifier = Modifier.height(48.dp),
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) { Text("Batal") }
        },
    )
}

@Composable
private fun AddStaffDialog(
    existing: StaffMember?,
    defaultRole: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit,
) {
    var name by remember(existing?.id) { mutableStateOf(existing?.name ?: "") }
    var email by remember(existing?.id) { mutableStateOf(existing?.email ?: "") }
    var role by remember(existing?.id, defaultRole) { mutableStateOf(existing?.role ?: defaultRole) }

    val cleanEmail = email.trim()
    val emailValid = if (role == "admin") {
        cleanEmail.contains("@") && cleanEmail.contains(".")
    } else {
        cleanEmail.isEmpty() || (cleanEmail.contains("@") && cleanEmail.contains("."))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when {
                    existing != null -> "Ubah Akses User"
                    role == "admin" -> "Tambah User Admin Jarak Jauh"
                    else -> "Tambah Kasir / Staf"
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama User *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("staff_name_input"),
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = {
                        Text(
                            if (role == "admin") "Email Google Admin *"
                            else "Email Google (Opsional u/ Akses Jauh)"
                        )
                    },
                    placeholder = { Text("contoh@gmail.com") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("staff_email_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = role == "admin",
                        onClick = { role = "admin" },
                        label = { Text("Admin Jarak Jauh") },
                        modifier = Modifier.height(42.dp),
                    )
                    FilterChip(
                        selected = role == "kasir",
                        onClick = { role = "kasir" },
                        label = { Text("Kasir") },
                        modifier = Modifier.height(42.dp),
                    )
                }
                Text(
                    text = if (role == "admin") {
                        "User Admin dapat masuk dari HP lain menggunakan akun Google ini untuk memantau laporan, mengedit harga/stok, dan mengelola toko secara jarak jauh."
                    } else {
                        "Jika diisi email Google, kasir bisa masuk dari perangkat lain untuk membantu transaksi POS & melihat katalog."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalKasirinColors.current.mutedText,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, cleanEmail, role) },
                enabled = name.isNotBlank() && emailValid,
                modifier = Modifier.height(48.dp).testTag("save_staff_button"),
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) { Text("Batal") }
        },
    )
}
