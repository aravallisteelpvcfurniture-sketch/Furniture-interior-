package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val indianLocale = Locale.Builder().setLanguage("en").setRegion("IN").build()

fun formatRupees(amount: Double): String {
    val nf = NumberFormat.getCurrencyInstance(indianLocale)
    nf.maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
    return nf.format(amount)
}

fun formatNumber(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else String.format(Locale.US, "%.2f", value)

fun formatDate(millis: Long): String =
    SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(millis))

fun formatDateKey(millis: Long = System.currentTimeMillis()): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))

fun formatMonthKey(millis: Long = System.currentTimeMillis()): String =
    SimpleDateFormat("yyyy-MM", Locale.US).format(Date(millis))

fun formatMonthDisplay(millis: Long): String =
    SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(Date(millis))

fun formatTimeShort(millis: Long): String =
    SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(millis))

fun formatDateTime(millis: Long): String =
    SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(millis))

fun dialPhone(context: Context, phone: String) {
    val cleaned = phone.trim()
    if (cleaned.isEmpty()) return
    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned"))
    context.startActivity(intent)
}

fun shareTextMessage(context: Context, title: String, message: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, message)
    }
    context.startActivity(Intent.createChooser(intent, title))
}
