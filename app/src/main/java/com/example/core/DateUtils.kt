package com.example.core

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object DateUtils {
    private val isoFormat: SimpleDateFormat
        get() = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }

    private val displayFormat: SimpleDateFormat
        get() = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

    fun todayIso(): String = isoFormat.format(Date())

    fun parseIso(iso: String): Date? = try {
        if (iso.isBlank()) null else isoFormat.parse(iso.trim())
    } catch (_: Exception) {
        null
    }

    fun formatDisplay(iso: String): String {
        val date = parseIso(iso) ?: return if (iso.isBlank()) "Not set" else iso
        return displayFormat.format(date)
    }

    /**
     * Calculates warranty expiry strictly from verified purchase date + duration in months.
     * Returns empty string if either purchaseDate is invalid or durationMonths <= 0.
     */
    fun calculateExpiryIso(purchaseDateIso: String, durationMonths: Int): String {
        val purchaseDate = parseIso(purchaseDateIso) ?: return ""
        if (durationMonths <= 0) return ""
        val cal = Calendar.getInstance().apply {
            time = purchaseDate
            add(Calendar.MONTH, durationMonths)
        }
        return isoFormat.format(cal.time)
    }

    fun addDaysIso(iso: String, days: Int): String {
        val base = parseIso(iso) ?: Date()
        val cal = Calendar.getInstance().apply {
            time = base
            add(Calendar.DAY_OF_YEAR, days)
        }
        return isoFormat.format(cal.time)
    }

    fun daysUntil(iso: String): Int? {
        val target = parseIso(iso) ?: return null
        val nowCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val diffMs = target.time - nowCal.timeInMillis
        return TimeUnit.MILLISECONDS.toDays(diffMs).toInt()
    }

    fun formatCurrency(amount: Double, currencyCode: String = "INR"): String {
        val symbol = when (currencyCode.uppercase(Locale.US)) {
            "INR" -> "₹"
            "USD" -> "$"
            "EUR" -> "€"
            "GBP" -> "£"
            else -> "$currencyCode "
        }
        val formatter = NumberFormat.getNumberInstance(
            if (currencyCode.equals("INR", ignoreCase = true)) Locale("en", "IN") else Locale.US
        ).apply {
            maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
            minimumFractionDigits = 0
        }
        return "$symbol${formatter.format(amount)}"
    }

    fun monthlyNormalized(price: Double, frequency: String): Double = when (frequency.uppercase(Locale.US)) {
        "WEEKLY" -> price * 52.0 / 12.0
        "MONTHLY" -> price
        "QUARTERLY" -> price / 3.0
        "YEARLY" -> price / 12.0
        else -> price
    }

    fun yearlyNormalized(price: Double, frequency: String): Double = when (frequency.uppercase(Locale.US)) {
        "WEEKLY" -> price * 52.0
        "MONTHLY" -> price * 12.0
        "QUARTERLY" -> price * 4.0
        "YEARLY" -> price
        else -> price * 12.0
    }
}
