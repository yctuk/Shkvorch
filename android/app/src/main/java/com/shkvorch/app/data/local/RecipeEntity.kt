package com.shkvorch.app.data.local

import androidx.annotation.DrawableRes
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.shkvorch.app.R
import com.shkvorch.app.data.Ingredient
import com.shkvorch.app.data.MealCategory
import com.shkvorch.app.data.Recipe

@Entity(
    tableName = "recipes",
    indices = [
        Index(value = ["category", "timeMinutes"]),
        Index(value = ["title"])
    ]
)
data class RecipeEntity(
    @PrimaryKey val id: String,
    val title: String,
    val heroTitle: String,
    val category: String,
    val timeMinutes: Int,
    val kcal: Int?,
    val baseServings: Int,
    val tags: List<String>,
    val description: String,
    val imageAsset: String,
    val imageUrl: String?,
    val sourceName: String,
    val sourceUrl: String,
    val originalSourceUrl: String?,
    val ingredients: List<Ingredient>,
    val steps: List<String>,
    val tip: String?,
    @ColumnInfo(defaultValue = "0")
    val hasLocalImage: Boolean
) {
    fun isUsable(): Boolean =
        id.isNotBlank() &&
            title.isNotBlank() &&
            heroTitle.isNotBlank() &&
            MealCategory.fromApiName(category) != null &&
            timeMinutes > 0 &&
            baseServings > 0 &&
            ingredients.isNotEmpty() &&
            steps.isNotEmpty()

    fun toRecipeOrNull(): Recipe? {
        val mealCategory = MealCategory.fromApiName(category) ?: return null
        return Recipe(
            id = id,
            title = title,
            heroTitle = heroTitle,
            category = mealCategory,
            timeMinutes = timeMinutes,
            kcal = kcal,
            baseServings = baseServings,
            tags = tags,
            description = description,
            imageRes = if (hasLocalImage) RecipeImageAssets.resourceFor(imageAsset) else 0,
            sourceName = sourceName,
            sourceUrl = sourceUrl,
            ingredients = ingredients,
            steps = steps,
            tip = tip,
            imageUrl = imageUrl
        )
    }
}

object RecipeImageAssets {
    @DrawableRes
    fun resourceFor(asset: String?): Int = when (asset) {
        "oatmeal" -> R.drawable.oatmeal
        "syrniki" -> R.drawable.syrniki
        "omelette" -> R.drawable.omelette
        "avocado_toast" -> R.drawable.avocado_toast
        "eggs_toast" -> R.drawable.eggs_toast
        "pumpkin_soup" -> R.drawable.pumpkin_soup
        "meatballs" -> R.drawable.meatballs
        "buddha_bowl" -> R.drawable.buddha_bowl
        "pasta" -> R.drawable.pasta
        "roast_chicken" -> R.drawable.roast_chicken
        "salmon" -> R.drawable.salmon
        "vegetable_stew" -> R.drawable.vegetable_stew
        else -> 0
    }
}
