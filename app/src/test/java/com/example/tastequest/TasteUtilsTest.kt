package com.example.tastequest

import com.example.tastequest.model.FoodCategories
import com.example.tastequest.model.FoodEntry
import com.example.tastequest.model.SortMode
import com.example.tastequest.util.AuthValidationResult
import com.example.tastequest.util.FoodValidationResult
import com.example.tastequest.util.TasteUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TasteUtilsTest {

    private fun sampleEntries(): List<FoodEntry> = listOf(
        FoodEntry(
            id = 1L,
            userId = "a@test.com",
            foodName = "Ramen Ayam",
            category = "Makanan",
            price = 45000L,
            place = "Kedai Sato",
            rating = 5,
            notes = "Kuah gurih",
            photoUrl = "",
            dateTried = "2026-11-20",
            createdAt = 100L
        ),
        FoodEntry(
            id = 2L,
            userId = "a@test.com",
            foodName = "Matcha Latte",
            category = "Minuman",
            price = 32000L,
            place = "Kopi Bumi",
            rating = 4,
            notes = "Tidak terlalu manis",
            photoUrl = "",
            dateTried = "2026-11-25",
            createdAt = 200L
        ),
        FoodEntry(
            id = 3L,
            userId = "a@test.com",
            foodName = "Bakmi Goreng",
            category = "Makanan",
            price = 28000L,
            place = "Warung Pojok",
            rating = 3,
            notes = "Porsi pas",
            photoUrl = "",
            dateTried = "2026-11-22",
            createdAt = 150L
        )
    )

    @Test
    fun validateAuthInput_checksNameEmailAndPassword() {
        assertTrue(
            TasteUtils.validateAuthInput(true, "", "user@mail.com", "123456")
                is AuthValidationResult.InvalidName
        )
        assertTrue(
            TasteUtils.validateAuthInput(false, "", "invalid-email", "123456")
                is AuthValidationResult.InvalidEmail
        )
        assertTrue(
            TasteUtils.validateAuthInput(false, "", "user@mail.com", "123")
                is AuthValidationResult.InvalidPassword
        )
        assertEquals(
            AuthValidationResult.Valid,
            TasteUtils.validateAuthInput(true, "Budi", "user@mail.com", "123456")
        )
    }

    @Test
    fun validateFoodInput_checksNamePriceAndRating() {
        assertTrue(
            TasteUtils.validateFoodInput("   ", "15000", 5)
                is FoodValidationResult.InvalidName
        )
        assertTrue(
            TasteUtils.validateFoodInput("Sate Ayam", "-500", 5)
                is FoodValidationResult.InvalidPrice
        )
        assertTrue(
            TasteUtils.validateFoodInput("Sate Ayam", "20000", 0)
                is FoodValidationResult.InvalidRating
        )
        assertEquals(
            FoodValidationResult.Valid,
            TasteUtils.validateFoodInput("Sate Ayam", "", 4)
        )
    }

    @Test
    fun filterEntries_filtersByQueryCategoryAndSortMode() {
        val entries = sampleEntries()

        val byName = TasteUtils.filterEntries(entries, "ramen", FoodCategories.ALL_FILTER)
        assertEquals(1, byName.size)
        assertEquals("Ramen Ayam", byName.first().foodName)

        val byPlace = TasteUtils.filterEntries(entries, "kopi", FoodCategories.ALL_FILTER)
        assertEquals(1, byPlace.size)
        assertEquals("Matcha Latte", byPlace.first().foodName)

        val byCategoryLatest = TasteUtils.filterEntries(entries, "", "Makanan", SortMode.LATEST)
        assertEquals(listOf("Bakmi Goreng", "Ramen Ayam"), byCategoryLatest.map { it.foodName })

        val byHighest = TasteUtils.filterEntries(entries, "", FoodCategories.ALL_FILTER, SortMode.HIGHEST_RATING)
        assertEquals(listOf(5, 4, 3), byHighest.map { it.rating })
    }

    @Test
    fun computeStats_handlesEmptyAndPopulatedEntries() {
        val empty = TasteUtils.computeStats(emptyList())
        assertEquals(0, empty.totalCount)
        assertNull(empty.favoriteCategory)
        assertEquals(0L, empty.totalSpent)

        val stats = TasteUtils.computeStats(sampleEntries())
        assertEquals(3, stats.totalCount)
        assertEquals(4.0, stats.averageRating, 0.01)
        assertEquals("Makanan", stats.favoriteCategory)
        assertEquals(105000L, stats.totalSpent)
        assertEquals(2, stats.categoryBreakdown.size)
        assertEquals("Ramen Ayam", stats.topRated.first().foodName)
    }

    @Test
    fun formatters_formatStarsAndRupiahCorrectly() {
        assertEquals("★★★★☆", TasteUtils.ratingStars(4))
        assertEquals("Tidak dicatat", TasteUtils.formatRupiah(0L))
        assertTrue(TasteUtils.formatRupiah(25000L).startsWith("Rp "))
    }
}
