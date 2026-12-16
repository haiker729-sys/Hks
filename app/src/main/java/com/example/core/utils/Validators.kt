package com.example.core.utils

object Validators {
    fun positiveAmountError(value: String): String? {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return "Amount is required"
        val parsed = trimmed.toDoubleOrNull() ?: return "Enter a valid numeric amount"
        if (parsed <= 0.0) return "Amount must be greater than 0"
        if (parsed > 1_000_000_000.0) return "Amount exceeds maximum allowed limit"
        return null
    }

    fun nonNegativeAmountError(value: String): String? {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return "Amount is required"
        val parsed = trimmed.toDoubleOrNull() ?: return "Enter a valid numeric amount"
        if (parsed < 0.0) return "Enter 0 or positive amount"
        if (parsed > 1_000_000_000.0) return "Amount exceeds maximum allowed limit"
        return null
    }

    fun requiredTextError(value: String, label: String = "This field", maxLength: Int = 80): String? {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return "$label is required"
        if (trimmed.length > maxLength) return "$label must be at most $maxLength characters"
        return null
    }

    fun pinError(value: String): String? {
        val trimmed = value.trim()
        if (trimmed.length != 4 || trimmed.any { !it.isDigit() }) {
            return "Enter a valid 4-digit PIN"
        }
        return null
    }
}
