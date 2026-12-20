package com.shkvorch.app.data.local

import androidx.room.TypeConverter
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.shkvorch.app.data.Ingredient

class RecipeConverters {
    private val gson = Gson()

    @TypeConverter
    fun stringListToJson(value: List<String>?): String =
        gson.toJson(value ?: emptyList<String>())

    @TypeConverter
    fun jsonToStringList(value: String?): List<String> =
        if (value.isNullOrBlank()) {
            emptyList()
        } else {
            gson.fromJson(value, object : TypeToken<List<String>>() {}.type) ?: emptyList()
        }

    @TypeConverter
    fun ingredientListToJson(value: List<Ingredient>?): String =
        gson.toJson(value ?: emptyList<Ingredient>())

    @TypeConverter
    fun jsonToIngredientList(value: String?): List<Ingredient> =
        if (value.isNullOrBlank()) {
            emptyList()
        } else {
            gson.fromJson(value, object : TypeToken<List<Ingredient>>() {}.type) ?: emptyList()
        }
}
