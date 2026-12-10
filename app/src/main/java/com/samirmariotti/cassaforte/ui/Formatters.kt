package com.samirmariotti.cassaforte.ui

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = listOf("KB", "MB", "GB")
    var value = bytes.toDouble() / 1024.0
    var index = 0
    while (value >= 1024.0 && index < units.lastIndex) {
        value /= 1024.0
        index++
    }
    return String.format(Locale.ITALY, "%.1f %s", value, units[index])
}

fun formatDate(millis: Long): String =
    SimpleDateFormat("d MMM yyyy", Locale.ITALIAN).format(Date(millis))
