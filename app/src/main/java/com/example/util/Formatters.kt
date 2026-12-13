package com.example.util

import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.roundToLong

private val ptBrLocale = Locale("pt", "BR")

fun formatBrlCents(cents: Long): String {
    val formatter = NumberFormat.getCurrencyInstance(ptBrLocale)
    return formatter.format(cents / 100.0)
}

fun formatTimestampPtBr(timestamp: Timestamp?): String {
    val date = (timestamp ?: Timestamp.now()).toDate()
    val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm", ptBrLocale)
    return fmt.format(date)
}

fun formatKm(km: Long): String {
    val formatter = NumberFormat.getIntegerInstance(ptBrLocale)
    return "${formatter.format(km)} km"
}

fun generateOrderCode(): String {
    val millisTail = (System.currentTimeMillis() % 10000L).toString().padStart(4, '0')
    return "OS-2026-$millisTail"
}

fun parseBrlInputToCents(input: String): Long {
    val raw = input.replace("R$", "").replace(" ", "").trim()
    if (raw.isEmpty()) return 0L
    val normalized = when {
        raw.contains(",") -> raw.replace(".", "").replace(",", ".")
        raw.count { it == '.' } == 1 && raw.substringAfter('.').length <= 2 -> raw
        else -> raw.replace(".", "")
    }
    val value = normalized.toDoubleOrNull() ?: return 0L
    return (value * 100.0).roundToLong().coerceIn(0L, 100_000_000L)
}
