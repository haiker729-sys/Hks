package com.example.core.constants

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LaptopMac
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

object DefaultCategories {
    val incomeCategories = listOf(
        "Salary",
        "Business",
        "Freelancing",
        "Investment returns",
        "Other income"
    )

    val expenseCategories = listOf(
        "Food",
        "Shopping",
        "Travel",
        "Education",
        "Bills",
        "Healthcare",
        "Entertainment",
        "Rent",
        "Transport",
        "Other"
    )

    val paymentMethods = listOf(
        "UPI",
        "Cash",
        "Debit Card",
        "Credit Card",
        "Net Banking",
        "Wallet"
    )

    fun iconForCategory(category: String): ImageVector = when (category) {
        "Salary" -> Icons.Outlined.Payments
        "Business" -> Icons.Outlined.Storefront
        "Freelancing" -> Icons.Outlined.LaptopMac
        "Investment returns" -> Icons.AutoMirrored.Rounded.TrendingUp
        "Other income" -> Icons.Outlined.AccountBalanceWallet
        "Food" -> Icons.Outlined.Restaurant
        "Shopping" -> Icons.Outlined.ShoppingBag
        "Travel" -> Icons.Outlined.FlightTakeoff
        "Education" -> Icons.Outlined.School
        "Bills" -> Icons.AutoMirrored.Outlined.ReceiptLong
        "Healthcare" -> Icons.Outlined.MedicalServices
        "Entertainment" -> Icons.Outlined.Movie
        "Rent" -> Icons.Outlined.Home
        "Transport" -> Icons.Outlined.DirectionsCar
        else -> Icons.Outlined.Category
    }

    val chartPalette = listOf(
        Color(0xFF7C3AED),
        Color(0xFF3B82F6),
        Color(0xFF10B981),
        Color(0xFFF59E0B),
        Color(0xFFEF4444),
        Color(0xFF06B6D4),
        Color(0xFFEC4899),
        Color(0xFF8B5CF6),
        Color(0xFF14B8A6),
        Color(0xFF64748B)
    )
}
