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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PaymentMethod
import com.example.data.model.Sale
import com.example.data.model.Shift
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SaleStatusBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDateTime
import com.example.ui.components.formatRupiah
import com.example.ui.theme.LocalKasirinColors
import com.example.ui.theme.PriceTextStyle
import com.example.ui.viewmodel.UiState

@Composable
fun ShiftAndHistoryScreen(
    shiftsState: UiState<List<Shift>>,
    salesState: UiState<List<Sale>>,
    onOpenShift: (Long) -> Unit,
    onCloseShift: (Shift, Long) -> Unit,
    onSaleClick: (Sale) -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Riwayat, 1 = Shift
    var statusFilter by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var showOpenShiftDialog by remember { mutableStateOf(false) }
    var shiftToClose by remember { mutableStateOf<Shift?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Shift & Riwayat Transaksi",
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(modifier = Modifier.height(10.dp))

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                modifier = Modifier.height(48.dp),
            ) {
                Text("Riwayat Transaksi")
            }
            SegmentedButton(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                modifier = Modifier.height(48.dp),
            ) {
                Text("Shift Kasir")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (selectedTab == 0) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Cari nomor struk atau pelanggan...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(8.dp))

            val filterOptions = listOf(
                null to "Semua",
                "paid" to "Lunas",
                "credit" to "Piutang",
                "void" to "Void",
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filterOptions) { (key, label) ->
                    FilterChip(
                        selected = statusFilter == key,
                        onClick = { statusFilter = key },
                        label = { Text(label) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            when (salesState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> EmptyStateCard(
                    icon = Icons.Rounded.WarningAmber,
                    title = "Gagal Memuat Transaksi",
                    message = salesState.message,
                )
                is UiState.Success -> {
                    val q = searchQuery.trim().lowercase()
                    val filtered = salesState.data.filter { sale ->
                        val stOk = statusFilter == null || sale.status == statusFilter
                        val qOk = q.isEmpty() ||
                            sale.invoiceNo.lowercase().contains(q) ||
                            sale.customerName.lowercase().contains(q)
                        stOk && qOk
                    }
                    if (filtered.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Rounded.ReceiptLong,
                            title = "Belum Ada Transaksi",
                            message = "Transaksi yang selesai di layar Kasir akan tampil di sini beserta rincian struk & opsi void.",
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 24.dp),
                        ) {
                            items(filtered, key = { it.id }) { sale ->
                                SaleHistoryCard(sale = sale, onClick = { onSaleClick(sale) })
                            }
                        }
                    }
                }
            }
        } else {
            when (shiftsState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> EmptyStateCard(
                    icon = Icons.Rounded.WarningAmber,
                    title = "Gagal Memuat Shift",
                    message = shiftsState.message,
                )
                is UiState.Success -> {
                    val activeShift = shiftsState.data.firstOrNull { it.status == "open" }
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        item {
                            if (activeShift != null) {
                                ActiveShiftCard(
                                    shift = activeShift,
                                    onCloseClick = { shiftToClose = activeShift },
                                )
                            } else {
                                EmptyStateCard(
                                    icon = Icons.Rounded.PointOfSale,
                                    title = "Tidak Ada Shift Aktif",
                                    message = "Buka shift kasir untuk memantau modal awal dan kas tunai yang diharapkan saat tutup shift.",
                                    actionLabel = "Buka Shift Baru",
                                    onAction = { showOpenShiftDialog = true },
                                )
                            }
                        }

                        val closedShifts = shiftsState.data.filter { it.status == "closed" }
                        if (closedShifts.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Riwayat Shift Selesai",
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(top = 6.dp),
                                )
                            }
                            items(closedShifts, key = { it.id }) { shift ->
                                ClosedShiftCard(shift = shift)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showOpenShiftDialog) {
        var openingInput by remember { mutableStateOf("200000") }
        AlertDialog(
            onDismissRequest = { showOpenShiftDialog = false },
            title = { Text("Buka Shift Kasir") },
            text = {
                OutlinedTextField(
                    value = openingInput,
                    onValueChange = { openingInput = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Modal Awal Laci (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showOpenShiftDialog = false
                        onOpenShift(openingInput.toLongOrNull() ?: 0L)
                    },
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Buka Shift")
                }
            },
            dismissButton = {
                TextButton(onClick = { showOpenShiftDialog = false }, modifier = Modifier.height(48.dp)) {
                    Text("Batal")
                }
            },
        )
    }

    shiftToClose?.let { target ->
        var closingInput by remember { mutableStateOf(target.expectedCash.toString()) }
        val closingVal = closingInput.toLongOrNull() ?: 0L
        val diff = closingVal - target.expectedCash
        AlertDialog(
            onDismissRequest = { shiftToClose = null },
            title = { Text("Tutup Shift Kasir") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Estimasi Kas Sistem: ${formatRupiah(target.expectedCash)}",
                        style = PriceTextStyle.copy(fontSize = 16.sp),
                    )
                    OutlinedTextField(
                        value = closingInput,
                        onValueChange = { closingInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Uang Tunai Fisik di Laci (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = "Selisih: ${formatRupiah(diff)}",
                        style = PriceTextStyle.copy(fontSize = 15.sp),
                        color = if (diff == 0L) LocalKasirinColors.current.success else LocalKasirinColors.current.warning,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        shiftToClose = null
                        onCloseShift(target, closingVal)
                    },
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Finalkan Tutup Shift")
                }
            },
            dismissButton = {
                TextButton(onClick = { shiftToClose = null }, modifier = Modifier.height(48.dp)) {
                    Text("Batal")
                }
            },
        )
    }
}

@Composable
private fun SaleHistoryCard(sale: Sale, onClick: () -> Unit) {
    val ext = LocalKasirinColors.current
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sale_card_${sale.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, ext.border),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = sale.invoiceNo,
                        style = PriceTextStyle.copy(fontSize = 15.sp),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "${formatDateTime(sale.createdAt)} • ${sale.customerName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText,
                    )
                }
                SaleStatusBadge(status = sale.status)
            }
            HorizontalDivider(color = ext.border)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${sale.itemCount} item • ${PaymentMethod.fromKey(sale.paymentMethod).label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.mutedText,
                )
                Text(
                    text = formatRupiah(sale.total),
                    style = PriceTextStyle.copy(fontSize = 18.sp),
                    color = if (sale.status == "void") ext.mutedText else MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun ActiveShiftCard(shift: Shift, onCloseClick: () -> Unit) {
    val ext = LocalKasirinColors.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, ext.success),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Shift Kasir Berjalan", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${shift.staffName} • Dibuka ${formatDateTime(shift.openedAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText,
                    )
                }
                StatusPill(
                    label = "Aktif",
                    icon = Icons.Rounded.CheckCircle,
                    containerColor = ext.successContainer,
                    contentColor = ext.onSuccessContainer,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text("Modal Awal", style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                    Text(formatRupiah(shift.openingCash), style = PriceTextStyle.copy(fontSize = 16.sp))
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Kas Diharapkan", style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                    Text(
                        text = formatRupiah(shift.expectedCash),
                        style = PriceTextStyle.copy(fontSize = 18.sp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Button(
                onClick = onCloseClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("close_shift_button"),
                shape = RoundedCornerShape(12.dp),
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Tutup Shift & Hitung Kas")
            }
        }
    }
}

@Composable
private fun ClosedShiftCard(shift: Shift) {
    val ext = LocalKasirinColors.current
    val diff = shift.closingCash - shift.expectedCash
    Card(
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
                Text(shift.staffName, style = MaterialTheme.typography.titleSmall)
                Surface(
                    color = if (diff == 0L) ext.successContainer else ext.warningContainer,
                    shape = RoundedCornerShape(100.dp),
                ) {
                    Text(
                        text = if (diff == 0L) "Cocok" else "Selisih ${formatRupiah(diff)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (diff == 0L) ext.onSuccessContainer else ext.onWarningContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
            Text(
                text = "Buka: ${formatDateTime(shift.openedAt)} • Tutup: ${formatDateTime(shift.closedAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = ext.mutedText,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Sistem: ${formatRupiah(shift.expectedCash)}",
                    style = PriceTextStyle.copy(fontSize = 13.sp),
                    color = ext.mutedText,
                )
                Text(
                    text = "Fisik: ${formatRupiah(shift.closingCash)}",
                    style = PriceTextStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                )
            }
        }
    }
}
