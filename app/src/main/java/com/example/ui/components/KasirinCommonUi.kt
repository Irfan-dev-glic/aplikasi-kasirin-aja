package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.ReceiptPayload
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalKasirinColors
import com.example.ui.theme.PriceTextStyle

@Composable
fun StatusPill(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(100.dp),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun ProductStockBadge(product: Product, modifier: Modifier = Modifier) {
    val ext = LocalKasirinColors.current
    when {
        product.stock <= 0 -> StatusPill(
            label = "Habis (${product.stock})",
            icon = Icons.Rounded.ErrorOutline,
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
            modifier = modifier,
        )
        product.stock <= product.minStock -> StatusPill(
            label = "Menipis (${product.stock} ${product.unit})",
            icon = Icons.Rounded.WarningAmber,
            containerColor = ext.warningContainer,
            contentColor = ext.onWarningContainer,
            modifier = modifier,
        )
        else -> StatusPill(
            label = "Stok ${product.stock} ${product.unit}",
            icon = Icons.Rounded.CheckCircle,
            containerColor = ext.successContainer,
            contentColor = ext.onSuccessContainer,
            modifier = modifier,
        )
    }
}

@Composable
fun SaleStatusBadge(status: String, modifier: Modifier = Modifier) {
    val ext = LocalKasirinColors.current
    when (status) {
        "paid" -> StatusPill(
            label = "Lunas",
            icon = Icons.Rounded.CheckCircle,
            containerColor = ext.successContainer,
            contentColor = ext.onSuccessContainer,
            modifier = modifier,
        )
        "credit" -> StatusPill(
            label = "Piutang",
            icon = Icons.Rounded.Schedule,
            containerColor = ext.warningContainer,
            contentColor = ext.onWarningContainer,
            modifier = modifier,
        )
        else -> StatusPill(
            label = "Void",
            icon = Icons.Rounded.Block,
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
            modifier = modifier,
        )
    }
}

@Composable
fun StatSummaryCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    accentContainer: Color,
    modifier: Modifier = Modifier,
) {
    val ext = LocalKasirinColors.current
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, ext.border),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = ext.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Surface(
                    color = accentContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(32.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            Text(
                text = value,
                style = PriceTextStyle.copy(fontSize = 19.sp),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = ext.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val ext = LocalKasirinColors.current
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, ext.border),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.size(56.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = ext.mutedText,
                textAlign = TextAlign.Center,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onAction,
                    modifier = Modifier.height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun ReceiptDialog(
    storeName: String,
    receiptFooter: String,
    payload: ReceiptPayload,
    onDismiss: () -> Unit,
    onVoidClick: (() -> Unit)? = null,
) {
    val ext = LocalKasirinColors.current
    val sale = payload.sale
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.ReceiptLong,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = storeName.ifBlank { "Toko Kasirin" },
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = sale.invoiceNo,
                    style = PriceTextStyle.copy(fontSize = 13.sp),
                    color = ext.mutedText,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = formatDateTime(sale.createdAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText,
                    )
                    SaleStatusBadge(status = sale.status)
                }
                Text(
                    text = "Kasir: ${sale.staffName} • Pelanggan: ${sale.customerName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.mutedText,
                )

                HorizontalDivider(color = ext.border)

                payload.items.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = item.productName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "${item.qty} x ${formatRupiah(item.unitPrice)}",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = ext.mutedText,
                            )
                        }
                        Text(
                            text = formatRupiah(item.subtotal),
                            style = PriceTextStyle.copy(fontSize = 14.sp),
                        )
                    }
                }

                HorizontalDivider(color = ext.border)

                ReceiptSummaryRow("Subtotal", formatRupiah(sale.subtotal))
                if (sale.discount > 0L) {
                    ReceiptSummaryRow("Diskon", "-${formatRupiah(sale.discount)}")
                }
                ReceiptSummaryRow(
                    label = "Total",
                    value = formatRupiah(sale.total),
                    bold = true,
                )
                ReceiptSummaryRow(
                    label = "Metode (${PaymentMethod.fromKey(sale.paymentMethod).label})",
                    value = formatRupiah(sale.paidAmount),
                )
                if (sale.changeAmount > 0L) {
                    ReceiptSummaryRow("Kembalian", formatRupiah(sale.changeAmount))
                }
                if (sale.status == "credit") {
                    ReceiptSummaryRow(
                        label = "Sisa Piutang",
                        value = formatRupiah((sale.total - sale.paidAmount).coerceAtLeast(0L)),
                    )
                }

                if (receiptFooter.isNotBlank()) {
                    HorizontalDivider(color = ext.border)
                    Text(
                        text = receiptFooter,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("close_receipt_button"),
            ) {
                Text("Tutup")
            }
        },
        dismissButton = if (onVoidClick != null && sale.status != "void") {
            {
                OutlinedButton(
                    onClick = onVoidClick,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("void_sale_button"),
                ) {
                    Text("Void Transaksi", color = MaterialTheme.colorScheme.error)
                }
            }
        } else null,
    )
}

@Composable
private fun ReceiptSummaryRow(
    label: String,
    value: String,
    bold: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        )
        Text(
            text = value,
            style = PriceTextStyle.copy(
                fontSize = if (bold) 16.sp else 14.sp,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            ),
        )
    }
}
