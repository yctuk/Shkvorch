package com.shkvorch.app.domain

import com.shkvorch.app.data.Ingredient
import com.shkvorch.app.data.MealCategory
import com.shkvorch.app.data.Recipe
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

data class SeenEntry(
    val epochDay: Long,
    val recipeId: String
)

object RecipeRules {
    const val COOLDOWN_DAYS = 14L
    private const val HISTORY_KEEP_DAYS = 30L
    private val spaces = Regex("\\s+")
    private val numberFormat = DecimalFormat("0.##", DecimalFormatSymbols(Locale("ru"))).apply {
        isGroupingUsed = false
    }

    fun normalize(value: String): String =
        value.lowercase(Locale.ROOT).replace('ё', 'е').replace(spaces, " ").trim()

    fun stableHash(value: String): Int {
        var hash = 2166136261.toInt()
        for (character in value) {
            hash = hash xor character.code
            hash *= 16777619
        }
        return hash
    }

    fun floorMod(value: Int, divisor: Int): Int = ((value % divisor) + divisor) % divisor

    fun recentIds(history: List<SeenEntry>, todayEpochDay: Long): Set<String> =
        history.asSequence()
            .filter { it.epochDay > todayEpochDay - COOLDOWN_DAYS && it.epochDay <= todayEpochDay }
            .map { it.recipeId }
            .toSet()

    fun trimHistory(history: List<SeenEntry>, todayEpochDay: Long): List<SeenEntry> =
        history.asSequence()
            .filter { it.epochDay > todayEpochDay - HISTORY_KEEP_DAYS }
            .distinctBy { it.epochDay to it.recipeId }
            .toList()

    fun addSeen(history: List<SeenEntry>, todayEpochDay: Long, recipeId: String): List<SeenEntry> =
        trimHistory(history + SeenEntry(todayEpochDay, recipeId), todayEpochDay)

    fun chooseDaily(
        pool: List<Recipe>,
        history: List<SeenEntry>,
        todayEpochDay: Long,
        seed: Int
    ): Recipe {
        require(pool.isNotEmpty()) { "Cannot pick a recipe from an empty pool" }
        val recent = recentIds(history, todayEpochDay)
        val fresh = pool.filter { it.id !in recent }
        val candidates = fresh.ifEmpty { pool }
        return candidates[floorMod(seed, candidates.size)]
    }

    fun swapDaily(
        pool: List<Recipe>,
        currentId: String,
        history: List<SeenEntry>,
        todayEpochDay: Long
    ): Recipe {
        require(pool.isNotEmpty()) { "Cannot swap in an empty recipe pool" }
        val currentIndex = pool.indexOfFirst { it.id == currentId }
        val start = if (currentIndex >= 0) currentIndex else -1
        val recent = recentIds(history, todayEpochDay)

        for (offset in 1..pool.size) {
            val candidate = pool[(start + offset + pool.size) % pool.size]
            if (candidate.id != currentId && candidate.id !in recent) return candidate
        }
        for (offset in 1..pool.size) {
            val candidate = pool[(start + offset + pool.size) % pool.size]
            if (candidate.id != currentId) return candidate
        }
        return pool.first()
    }

    fun breakfastForToday(
        breakfastRecipes: List<Recipe>,
        dayKey: String
    ): List<Recipe> =
        breakfastRecipes
            .filter { it.category == MealCategory.BREAKFAST && it.timeMinutes <= 20 }
            .sortedBy { stableHash("$dayKey|${it.id}") }
            .take(5)

    fun filterRecipes(
        recipes: List<Recipe>,
        query: String,
        category: MealCategory?,
        quickOnly: Boolean
    ): List<Recipe> {
        val tokens = normalize(query).split(' ').filter { it.isNotBlank() }
        return recipes.filter { recipe ->
            val categoryMatches = category == null || recipe.category == category
            val timeMatches = !quickOnly || recipe.timeMinutes <= 20
            val searchable = normalize(
                buildList {
                    add(recipe.title)
                    add(recipe.heroTitle)
                    add(recipe.description)
                    addAll(recipe.tags)
                    add(recipe.category.label)
                    add(recipe.category.filterLabel)
                    add(recipe.sourceName)
                    addAll(recipe.ingredients.map { it.name })
                }.joinToString(" ")
            )
            categoryMatches && timeMatches && tokens.all { searchable.contains(it) }
        }
    }

    private fun pluralIndex(count: Int): Int {
        val number = abs(count)
        val mod10 = number % 10
        val mod100 = number % 100
        if (mod10 == 1 && mod100 != 11) return 0
        if (mod10 in 2..4 && mod100 !in 12..14) return 1
        return 2
    }

    fun pluralWord(count: Int, one: String, few: String, many: String): String {
        val forms = listOf(one, few, many)
        return forms[pluralIndex(count)]
    }

    fun plural(count: Int, one: String, few: String, many: String): String =
        "$count ${pluralWord(count, one, few, many)}"

    fun formatNumber(value: Double): String = numberFormat.format(value)

    private fun formatUnit(unit: String, value: Double): String {
        val forms = when (unit) {
            "ломтик" -> listOf("ломтик", "ломтика", "ломтиков")
            "веточка" -> listOf("веточка", "веточки", "веточек")
            "зубчик" -> listOf("зубчик", "зубчика", "зубчиков")
            "листик" -> listOf("листик", "листика", "листиков")
            "чашка" -> listOf("чашка", "чашки", "чашек")
            "банка" -> listOf("банка", "банки", "банок")
            "пакетик" -> listOf("пакетик", "пакетика", "пакетиков")
            "кусочек" -> listOf("кусочек", "кусочка", "кусочков")
            "стакан" -> listOf("стакан", "стакана", "стаканов")
            "щепотка" -> listOf("щепотка", "щепотки", "щепоток")
            "пучок" -> listOf("пучок", "пучка", "пучков")
            "горсть" -> listOf("горсть", "горсти", "горстей")
            "головка" -> listOf("головка", "головки", "головок")
            "пачка" -> listOf("пачка", "пачки", "пачек")
            "упаковка" -> listOf("упаковка", "упаковки", "упаковок")
            "кочан" -> listOf("кочан", "кочана", "кочанов")
            "клубень" -> listOf("клубень", "клубня", "клубней")
            "стебель" -> listOf("стебель", "стебля", "стеблей")
            "долька" -> listOf("долька", "дольки", "долек")
            else -> null
        } ?: return unit

        val rounded = (value * 100.0).roundToInt() / 100.0
        val whole = rounded.toInt()
        return if (abs(rounded - whole) > 0.001) forms[1] else forms[pluralIndex(whole)]
    }

    fun formatAmount(recipe: Recipe, ingredient: Ingredient, servings: Int): String {
        ingredient.amountText?.let { return it }
        val quantity = ingredient.quantity ?: return "по вкусу"
        val scaled = quantity * servings / recipe.baseServings
        val rounded = when {
            scaled >= 100 -> (scaled / 5.0).roundToInt() * 5.0
            scaled >= 10 -> scaled.roundToInt().toDouble()
            scaled >= 1 -> (scaled * 10.0).roundToInt() / 10.0
            else -> (scaled * 100.0).roundToInt() / 100.0
        }
        val number = formatNumber(rounded)
        val unit = formatUnit(ingredient.unit, rounded)
        return if (unit.isBlank()) number else "$number $unit"
    }
}
