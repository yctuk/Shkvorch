package com.shkvorch.app.data

import androidx.annotation.DrawableRes

enum class MealCategory(
    val label: String,
    val filterLabel: String,
    val apiName: String
) {
    BREAKFAST("Завтрак", "Завтраки", "breakfast"),
    LUNCH("Обед", "Обеды", "lunch"),
    DINNER("Ужин", "Ужины", "dinner");

    companion object {
        fun fromApiName(value: String): MealCategory? = entries.firstOrNull { it.apiName == value }
    }
}

data class Ingredient(
    val quantity: Double?,
    val unit: String,
    val name: String,
    val amountText: String? = null
)

data class Recipe(
    val id: String,
    val title: String,
    val heroTitle: String,
    val category: MealCategory,
    val timeMinutes: Int,
    val kcal: Int?,
    val baseServings: Int,
    val tags: List<String>,
    val description: String,
    @DrawableRes val imageRes: Int,
    val sourceName: String,
    val sourceUrl: String,
    val ingredients: List<Ingredient>,
    val steps: List<String>,
    val tip: String?,
    val imageUrl: String? = null
)

data class PhotoCredit(
    val label: String,
    val author: String,
    val license: String,
    val pageUrl: String?,
    val licenseUrl: String?
)
