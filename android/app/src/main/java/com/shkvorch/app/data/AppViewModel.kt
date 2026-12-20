package com.shkvorch.app.data

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.shkvorch.app.domain.RecipeRules
import com.shkvorch.app.domain.SeenEntry
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime

enum class AppTab(val label: String) {
    TODAY("Сегодня"),
    RECIPES("Рецепты"),
    FAVORITES("Избранное"),
    PROFILE("Профиль")
}

data class AppUiState(
    val tab: AppTab = AppTab.TODAY,
    val meal: MealCategory =
        if (LocalTime.now().hour >= 16) MealCategory.DINNER else MealCategory.LUNCH,
    val favorites: Set<String> = emptySet(),
    val showKcal: Boolean = true,
    val searchQuery: String = "",
    val categoryFilter: MealCategory? = null,
    val quickOnly: Boolean = false,
    val dailyChoices: Map<String, String> = emptyMap(),
    val history: Map<MealCategory, List<SeenEntry>> = emptyMap(),
    val todayKey: String = LocalDate.now().toString()
)

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private var state by mutableStateOf(loadState())

    val uiState: AppUiState
        get() = state

    init {
        ensureToday()
    }

    fun ensureToday() {
        val today = LocalDate.now()
        val todayKey = today.toString()
        val todayEpochDay = today.toEpochDay()
        val choices = state.dailyChoices.toMutableMap()
        val history = state.history.mapValues { it.value.toList() }.toMutableMap()
        var changed = state.todayKey != todayKey

        for (category in listOf(MealCategory.LUNCH, MealCategory.DINNER)) {
            val key = dailyKey(todayKey, category)
            val saved = choices[key]?.let { RecipesData.byId[it] }
            if (saved == null || saved.category != category) {
                val chosen = RecipeRules.chooseDaily(
                    pool = RecipesData.byCategory(category),
                    history = history[category].orEmpty(),
                    todayEpochDay = todayEpochDay,
                    seed = RecipeRules.stableHash("$todayKey:${category.apiName}")
                )
                choices[key] = chosen.id
                history[category] = RecipeRules.addSeen(history[category].orEmpty(), todayEpochDay, chosen.id)
                changed = true
            }
        }

        for (category in MealCategory.entries) {
            val trimmed = RecipeRules.trimHistory(history[category].orEmpty(), todayEpochDay)
            if (trimmed != history[category].orEmpty()) {
                history[category] = trimmed
                changed = true
            }
        }

        if (changed) {
            state = state.copy(todayKey = todayKey, dailyChoices = choices, history = history)
            persist()
        }
    }

    fun dailyRecipe(category: MealCategory): Recipe {
        val savedId = state.dailyChoices[dailyKey(state.todayKey, category)]
        val saved = savedId?.let { RecipesData.byId[it] }
        return if (saved != null && saved.category == category) saved
        else RecipesData.byCategory(category).first()
    }

    fun breakfastRecipes(): List<Recipe> =
        RecipeRules.breakfastForToday(RecipesData.byCategory(MealCategory.BREAKFAST), state.todayKey)

    fun visibleRecipes(): List<Recipe> =
        RecipeRules.filterRecipes(
            recipes = RecipesData.recipes,
            query = state.searchQuery,
            category = state.categoryFilter,
            quickOnly = state.quickOnly
        )

    fun favoriteRecipes(): List<Recipe> = RecipesData.recipes.filter { it.id in state.favorites }

    fun selectTab(tab: AppTab) {
        state = state.copy(tab = tab)
    }

    fun selectMeal(meal: MealCategory) {
        if (meal == MealCategory.LUNCH || meal == MealCategory.DINNER) {
            state = state.copy(meal = meal)
        }
    }

    fun swapDaily(category: MealCategory) {
        ensureToday()
        val today = LocalDate.now()
        val key = dailyKey(state.todayKey, category)
        val current = dailyRecipe(category)
        val next = RecipeRules.swapDaily(
            pool = RecipesData.byCategory(category),
            currentId = current.id,
            history = state.history[category].orEmpty(),
            todayEpochDay = today.toEpochDay()
        )
        val choices = state.dailyChoices.toMutableMap().apply { put(key, next.id) }
        val history = state.history.toMutableMap().apply {
            put(category, RecipeRules.addSeen(this[category].orEmpty(), today.toEpochDay(), next.id))
        }
        state = state.copy(dailyChoices = choices, history = history)
        persist()
    }

    fun toggleFavorite(id: String): Boolean {
        if (!RecipesData.byId.containsKey(id)) return false
        val added = id !in state.favorites
        state = state.copy(
            favorites = if (added) state.favorites + id else state.favorites - id
        )
        persist()
        return added
    }

    fun setShowKcal(value: Boolean) {
        if (state.showKcal == value) return
        state = state.copy(showKcal = value)
        persist()
    }

    fun setSearchQuery(value: String) {
        state = state.copy(searchQuery = value)
    }

    fun setCategoryFilter(category: MealCategory?) {
        state = state.copy(categoryFilter = category)
    }

    fun setQuickOnly(value: Boolean) {
        state = state.copy(quickOnly = value)
    }

    fun resetFilters() {
        state = state.copy(searchQuery = "", categoryFilter = null, quickOnly = false)
    }

    fun openBreakfastCatalog() {
        state = state.copy(
            tab = AppTab.RECIPES,
            searchQuery = "",
            categoryFilter = MealCategory.BREAKFAST,
            quickOnly = false
        )
    }

    private fun loadState(): AppUiState {
        val favorites = prefs.getStringSet(KEY_FAVORITES, emptySet()).orEmpty()
            .filter { RecipesData.byId.containsKey(it) }
            .toSet()
        return AppUiState(
            favorites = favorites,
            showKcal = prefs.getBoolean(KEY_SHOW_KCAL, true),
            dailyChoices = parseChoices(prefs.getString(KEY_DAILY_CHOICES, null)),
            history = parseHistory(prefs.getString(KEY_HISTORY, null)),
            todayKey = LocalDate.now().toString()
        )
    }

    private fun persist() {
        val choicesJson = JSONObject()
        state.dailyChoices.forEach { (key, value) -> choicesJson.put(key, value) }

        val historyJson = JSONObject()
        for (category in MealCategory.entries) {
            val array = JSONArray()
            state.history[category].orEmpty().forEach { entry ->
                array.put("${entry.epochDay}|${entry.recipeId}")
            }
            historyJson.put(category.apiName, array)
        }

        prefs.edit()
            .putStringSet(KEY_FAVORITES, state.favorites.toSet())
            .putBoolean(KEY_SHOW_KCAL, state.showKcal)
            .putString(KEY_DAILY_CHOICES, choicesJson.toString())
            .putString(KEY_HISTORY, historyJson.toString())
            .apply()
    }

    private fun parseChoices(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            val json = JSONObject(raw)
            buildMap {
                for (key in json.keys()) {
                    val recipeId = json.optString(key)
                    if (RecipesData.byId.containsKey(recipeId)) put(key, recipeId)
                }
            }
        } catch (error: Exception) {
            emptyMap()
        }
    }

    private fun parseHistory(raw: String?): Map<MealCategory, List<SeenEntry>> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            val json = JSONObject(raw)
            buildMap {
                for (category in MealCategory.entries) {
                    val array = json.optJSONArray(category.apiName) ?: continue
                    val entries = mutableListOf<SeenEntry>()
                    for (index in 0 until array.length()) {
                        val pieces = array.optString(index).split("|", limit = 2)
                        if (pieces.size != 2) continue
                        val epochDay = pieces[0].toLongOrNull() ?: continue
                        val recipe = RecipesData.byId[pieces[1]] ?: continue
                        if (recipe.category == category) entries.add(SeenEntry(epochDay, recipe.id))
                    }
                    put(category, entries)
                }
            }
        } catch (error: Exception) {
            emptyMap()
        }
    }

    private fun dailyKey(day: String, category: MealCategory): String = "$day|${category.apiName}"

    companion object {
        private const val PREFS_NAME = "shkvorch_prefs"
        private const val KEY_FAVORITES = "favorites"
        private const val KEY_SHOW_KCAL = "show_kcal"
        private const val KEY_DAILY_CHOICES = "daily_choices"
        private const val KEY_HISTORY = "history"
    }
}
