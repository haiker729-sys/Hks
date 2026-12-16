package com.example.core.utils

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

data class CurrencyOption(
    val code: String,
    val symbol: String,
    val locale: Locale,
    val label: String
)

object CurrencyFormatter {
    val supportedCurrencies = listOf(
        CurrencyOption("INR", "₹", Locale.Builder().setLanguage("en").setRegion("IN").build(), "Indian Rupee (₹)"),
        CurrencyOption("USD", "$", Locale.US, "US Dollar ($)"),
        CurrencyOption("EUR", "€", Locale.Builder().setLanguage("en").setRegion("IE").build(), "Euro (€)"),
        CurrencyOption("GBP", "£", Locale.UK, "British Pound (£)"),
        CurrencyOption("AED", "AED ", Locale.Builder().setLanguage("en").setRegion("AE").build(), "UAE Dirham (AED)")
    )

    fun optionForCode(code: String): CurrencyOption =
        supportedCurrencies.firstOrNull { it.code == code } ?: supportedCurrencies.first()

    fun format(
        amount: Double,
        currencyCode: String = "INR",
        showDecimals: Boolean = false
    ): String {
        val option = optionForCode(currencyCode)
        val fmt = NumberFormat.getNumberInstance(option.locale).apply {
            maximumFractionDigits = if (showDecimals) 2 else 0
            minimumFractionDigits = if (showDecimals) 2 else 0
        }
        val sign = if (amount < 0) "-" else ""
        return "$sign${option.symbol}${fmt.format(abs(amount))}"
    }

    fun formatCompact(amount: Double, currencyCode: String = "INR"): String {
        val option = optionForCode(currencyCode)
        val absVal = abs(amount)
        val sign = if (amount < 0) "-" else ""
        if (currencyCode == "INR") {
            if (absVal >= 10_000_000) {
                return String.format(Locale.US, "%s%s%.2fCr", sign, option.symbol, absVal / 10_000_000)
            }
            if (absVal >= 100_000) {
                return String.format(Locale.US, "%s%s%.2fL", sign, option.symbol, absVal / 100_000)
            }
            if (absVal >= 1_000) {
                return String.format(Locale.US, "%s%s%.1fK", sign, option.symbol, absVal / 1_000)
            }
        }
        return format(amount, currencyCode = currencyCode)
    }
}
