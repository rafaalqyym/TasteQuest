package com.example.tastequest.util

import androidx.annotation.StringRes
import com.example.tastequest.R
import com.example.tastequest.model.CategoryStat
import com.example.tastequest.model.FoodCategories
import com.example.tastequest.model.FoodEntry
import com.example.tastequest.model.FoodStats
import com.example.tastequest.model.SortMode
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface AuthValidationResult {
    data object Valid : AuthValidationResult
    data class InvalidName(
        val message: String,
        @StringRes val messageRes: Int = R.string.val_name_required
    ) : AuthValidationResult

    data class InvalidEmail(
        val message: String,
        @StringRes val messageRes: Int = R.string.val_email_invalid
    ) : AuthValidationResult

    data class InvalidPassword(
        val message: String,
        @StringRes val messageRes: Int = R.string.val_password_short
    ) : AuthValidationResult
}

sealed interface FoodValidationResult {
    data object Valid : FoodValidationResult
    data class InvalidName(
        val message: String,
        @StringRes val messageRes: Int = R.string.val_food_name_required
    ) : FoodValidationResult

    data class InvalidPrice(
        val message: String,
        @StringRes val messageRes: Int = R.string.val_price_invalid
    ) : FoodValidationResult

    data class InvalidRating(
        val message: String,
        @StringRes val messageRes: Int = R.string.val_rating_invalid
    ) : FoodValidationResult
}

object TasteUtils {
    private val indoLocale = Locale.forLanguageTag("id-ID")
    private val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun todayIsoDate(): String = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())

    fun formatDateDisplay(isoDate: String): String {
        return try {
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).parse(isoDate)
            if (parsed != null) {
                SimpleDateFormat("d MMM yyyy", indoLocale).format(parsed)
            } else {
                isoDate
            }
        } catch (_: Exception) {
            isoDate
        }
    }

    fun formatRupiah(amount: Long, emptyFallback: String = "Tidak dicatat"): String {
        if (amount <= 0L) return emptyFallback
        val formatter = NumberFormat.getIntegerInstance(indoLocale)
        return "Rp ${formatter.format(amount)}"
    }

    fun ratingStars(rating: Int): String {
        val clamped = rating.coerceIn(1, 5)
        return "★".repeat(clamped) + "☆".repeat(5 - clamped)
    }

    fun ratingDescription(rating: Int): String = when (rating.coerceIn(1, 5)) {
        1 -> "Kurang cocok"
        2 -> "Biasa saja"
        3 -> "Cukup enak"
        4 -> "Enak!"
        else -> "Favorit banget!"
    }

    @StringRes
    fun ratingDescriptionRes(rating: Int): Int = when (rating.coerceIn(1, 5)) {
        1 -> R.string.rating_desc_1
        2 -> R.string.rating_desc_2
        3 -> R.string.rating_desc_3
        4 -> R.string.rating_desc_4
        else -> R.string.rating_desc_5
    }

    fun validateAuthInput(
        isRegister: Boolean,
        name: String,
        email: String,
        password: String
    ): AuthValidationResult {
        if (isRegister && name.trim().isEmpty()) {
            return AuthValidationResult.InvalidName("Nama lengkap wajib diisi")
        }
        val cleanEmail = email.trim()
        if (!emailRegex.matches(cleanEmail)) {
            return AuthValidationResult.InvalidEmail("Masukkan alamat email yang valid")
        }
        if (password.length < 6) {
            return AuthValidationResult.InvalidPassword("Kata sandi minimal 6 karakter")
        }
        return AuthValidationResult.Valid
    }

    fun validateFoodInput(
        foodName: String,
        priceText: String,
        rating: Int
    ): FoodValidationResult {
        if (foodName.trim().isEmpty()) {
            return FoodValidationResult.InvalidName("Nama makanan/minuman wajib diisi")
        }
        val trimmedPrice = priceText.trim()
        if (trimmedPrice.isNotEmpty()) {
            val parsed = trimmedPrice.toLongOrNull()
            if (parsed == null || parsed < 0L) {
                return FoodValidationResult.InvalidPrice("Masukkan nominal harga yang valid")
            }
        }
        if (rating !in 1..5) {
            return FoodValidationResult.InvalidRating("Rating harus antara 1 sampai 5 bintang")
        }
        return FoodValidationResult.Valid
    }

    fun filterEntries(
        entries: List<FoodEntry>,
        query: String,
        category: String,
        sortMode: SortMode = SortMode.LATEST
    ): List<FoodEntry> {
        val cleanQuery = query.trim()
        val filtered = entries.filter { entry ->
            val matchesQuery = cleanQuery.isEmpty() ||
                entry.foodName.contains(cleanQuery, ignoreCase = true) ||
                entry.place.contains(cleanQuery, ignoreCase = true)
            val matchesCategory = category == FoodCategories.ALL_FILTER || entry.category == category
            matchesQuery && matchesCategory
        }
        return when (sortMode) {
            SortMode.LATEST -> filtered.sortedWith(
                compareByDescending<FoodEntry> { it.dateTried }.thenByDescending { it.createdAt }
            )
            SortMode.HIGHEST_RATING -> filtered.sortedWith(
                compareByDescending<FoodEntry> { it.rating }
                    .thenByDescending { it.dateTried }
                    .thenByDescending { it.createdAt }
            )
        }
    }

    fun computeStats(entries: List<FoodEntry>): FoodStats {
        if (entries.isEmpty()) {
            return FoodStats(
                totalCount = 0,
                averageRating = 0.0,
                favoriteCategory = null,
                totalSpent = 0L,
                categoryBreakdown = emptyList(),
                topRated = emptyList()
            )
        }

        val grouped = entries.groupBy { it.category }
        val breakdown = grouped.map { (cat, list) ->
            CategoryStat(
                category = cat,
                count = list.size,
                averageRating = list.map { it.rating }.average()
            )
        }.sortedByDescending { it.count }

        val topRated = entries.sortedWith(
            compareByDescending<FoodEntry> { it.rating }
                .thenByDescending { it.dateTried }
                .thenByDescending { it.createdAt }
        ).take(5)

        return FoodStats(
            totalCount = entries.size,
            averageRating = entries.map { it.rating }.average(),
            favoriteCategory = breakdown.firstOrNull()?.category,
            totalSpent = entries.sumOf { it.price.coerceAtLeast(0L) },
            categoryBreakdown = breakdown,
            topRated = topRated
        )
    }
}
