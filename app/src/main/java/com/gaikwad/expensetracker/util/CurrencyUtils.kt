package com.gaikwad.expensetracker.util

import java.text.DecimalFormat
import java.text.NumberFormat
import java.util.Locale

data class CurrencyConfig(
    val code: String,
    val symbol: String,
    val name: String,
    val rateFromINR: Double,
    val decimals: Int
)

object CurrencyUtils {
    val CURRENCIES = mapOf(
        "INR" to CurrencyConfig("INR", "₹", "Indian Rupee", 1.0, 0),
        "USD" to CurrencyConfig("USD", "$", "US Dollar", 0.012, 2),
        "EUR" to CurrencyConfig("EUR", "€", "Euro", 0.011, 2),
        "GBP" to CurrencyConfig("GBP", "£", "British Pound", 0.0094, 2),
        "JPY" to CurrencyConfig("JPY", "¥", "Japanese Yen", 1.8, 0),
        "AUD" to CurrencyConfig("AUD", "A$", "Australian Dollar", 0.0185, 2),
        "CAD" to CurrencyConfig("CAD", "C$", "Canadian Dollar", 0.0165, 2),
        "SGD" to CurrencyConfig("SGD", "S$", "Singapore Dollar", 0.016, 2),
        "AED" to CurrencyConfig("AED", "AED ", "UAE Dirham", 0.044, 2)
    )

    val ALL_CURRENCIES = CURRENCIES.values.toList()

    fun convertFromINR(amountINR: Double, currencyCode: String): Double {
        val config = CURRENCIES[currencyCode] ?: CURRENCIES["INR"]!!
        return amountINR * config.rateFromINR
    }

    fun convertToINR(displayAmount: Double, currencyCode: String): Double {
        val config = CURRENCIES[currencyCode] ?: CURRENCIES["INR"]!!
        if (config.rateFromINR <= 0) return displayAmount
        return Math.round((displayAmount / config.rateFromINR) * 100.0) / 100.0
    }

    fun formatCurrency(
        amountINR: Double,
        currencyCode: String,
        isPrivacyMode: Boolean = false,
        compact: Boolean = false
    ): String {
        if (isPrivacyMode) {
            val config = CURRENCIES[currencyCode] ?: CURRENCIES["INR"]!!
            return "${config.symbol}••••"
        }

        val config = CURRENCIES[currencyCode] ?: CURRENCIES["INR"]!!
        val converted = convertFromINR(amountINR, currencyCode)
        val absVal = Math.abs(converted)
        val sign = if (converted < 0) "-" else ""

        if (compact && currencyCode == "INR" && absVal >= 100000) {
            val lakhs = absVal / 100000.0
            val df = DecimalFormat("#.#")
            return "$sign${config.symbol}${df.format(lakhs)}L"
        }

        val formatter = NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = if (config.decimals == 0) 0 else if (absVal % 1.0 == 0.0) 0 else 2
            maximumFractionDigits = config.decimals
        }

        return "$sign${config.symbol}${formatter.format(absVal)}"
    }
}
