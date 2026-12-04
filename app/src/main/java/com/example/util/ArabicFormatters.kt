package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object ArabicFormatters {
    private val arabicLocale = Locale.forLanguageTag("ar")

    fun formatDateTime(millis: Long): String {
        val fmt = SimpleDateFormat("d MMM • hh:mm a", arabicLocale)
        return fmt.format(Date(millis))
    }

    fun formatShortDate(millis: Long): String {
        val fmt = SimpleDateFormat("EEEE d MMM", arabicLocale)
        return fmt.format(Date(millis))
    }

    fun formatTimeOnly(millis: Long): String {
        val fmt = SimpleDateFormat("hh:mm a", arabicLocale)
        return fmt.format(Date(millis))
    }

    fun formatRelativeElapsed(fromMillis: Long, nowMillis: Long): String {
        val diff = (nowMillis - fromMillis).coerceAtLeast(0L)
        val minutes = diff / 60_000L
        return when {
            minutes < 1 -> "الآن"
            minutes < 60 -> "منذ $minutes د"
            minutes < 24 * 60 -> {
                val hours = minutes / 60
                val remMin = minutes % 60
                if (remMin > 0) "منذ $hours س $remMin د" else "منذ $hours س"
            }
            else -> {
                val days = minutes / (24 * 60)
                "منذ $days يوم"
            }
        }
    }

    fun formatCurrency(amount: Double, currency: String): String {
        return if (amount % 1.0 == 0.0) {
            "${amount.toLong()} $currency"
        } else {
            "${String.format(Locale.US, "%.2f", amount)} $currency"
        }
    }

    fun isSameDay(aMillis: Long, bMillis: Long): Boolean {
        val c1 = Calendar.getInstance().apply { timeInMillis = aMillis }
        val c2 = Calendar.getInstance().apply { timeInMillis = bMillis }
        return c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) &&
            c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR)
    }
}
