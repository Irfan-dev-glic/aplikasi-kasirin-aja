package com.example.ui.components

import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val indoLocale = Locale("id", "ID")
private val rupiahFormatter = NumberFormat.getNumberInstance(indoLocale)
private val dateTimeFormatter = SimpleDateFormat("dd MMM yyyy, HH:mm", indoLocale)
private val dateFormatter = SimpleDateFormat("dd MMM yyyy", indoLocale)
private val shortDayFormatter = SimpleDateFormat("dd/MM", indoLocale)

fun formatRupiah(amount: Long): String {
    val absFormatted = rupiahFormatter.format(kotlin.math.abs(amount))
    return if (amount < 0) "-Rp $absFormatted" else "Rp $absFormatted"
}

fun formatDateTime(timestamp: Timestamp?): String {
    val date = (timestamp ?: Timestamp.now()).toDate()
    return dateTimeFormatter.format(date)
}

fun formatDateMillis(millis: Long): String {
    if (millis <= 0L) return "-"
    return dateFormatter.format(Date(millis))
}

fun formatShortDay(timestamp: Timestamp?): String {
    val date = (timestamp ?: Timestamp.now()).toDate()
    return shortDayFormatter.format(date)
}
