package com.example.tastequest.model

data class FoodEntry(
    val id: Long = 0L,
    val userId: String,
    val foodName: String,
    val category: String,
    val price: Long,
    val place: String,
    val rating: Int,
    val notes: String,
    val photoUrl: String,
    val dateTried: String,
    val createdAt: Long = System.currentTimeMillis()
)

object FoodCategories {
    const val ALL_FILTER = "Semua"
    val ITEMS = listOf("Makanan", "Minuman", "Camilan", "Dessert", "Lainnya")
    val FILTER_ITEMS = listOf(ALL_FILTER) + ITEMS
}

enum class SortMode {
    LATEST,
    HIGHEST_RATING
}

data class CategoryStat(
    val category: String,
    val count: Int,
    val averageRating: Double
)

data class FoodStats(
    val totalCount: Int,
    val averageRating: Double,
    val favoriteCategory: String?,
    val totalSpent: Long,
    val categoryBreakdown: List<CategoryStat>,
    val topRated: List<FoodEntry>
)
