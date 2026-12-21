package com.shkvorch.app.data

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.shkvorch.app.domain.RecipeRules
import com.shkvorch.app.domain.SeenEntry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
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
    val todayKey: String = LocalDate.now().toString(),
    val recipes: List<Recipe> = RecipesData.recipes,
    val usingSeedFallback: Boolean = true,
    val isSyncing: Boolean = false,
    val lastSyncAt: Long? = null,
    val syncError: String? = null,
    val dataVersion: Int = 0
)

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val repository = RecipeRepository(application)
    private var state by mutableStateOf(loadState())

    val uiState: AppUiState
        get() = state

    init {
        ensureToday()
        loadCachedAndSync()
    }

    fun ensureToday() {
        val today = LocalDate.now()
        val todayKey = today.toString()
        val todayEpochDay = today.toEpochDay()
        val choices = state.dailyChoices.toMutableMap()
        val history = state.history.mapValues { it.value.toList() }.toMutableMap()
        val recipesById = state.recipes.associateBy { it.id }
        var changed = state.todayKey != todayKey

        for (category in listOf(MealCategory.LUNCH, MealCategory.DINNER)) {
            val key = dailyKey(todayKey, category)
            val saved = choices[key]?.let { recipesById[it] }
            val pool = state.recipes.filter { it.category == category }
            if (pool.isNotEmpty() && (saved == null || saved.category != category)) {
                val chosen = RecipeRules.chooseDaily(
                    pool = pool,
                    history = history[category].orEmpty(),
                    todayEpochDay = todayEpochDay,
                    seed = RecipeRules.stableHash("$todayKey:${category.apiName}")
                )
                choices[key] = chosen.id
                history[category] = RecipeRules.addSeen(
                    history[category].orEmpty(),
                    todayEpochDay,
                    chosen.id
                )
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
            state = state.copy(
                todayKey = todayKey,
                dailyChoices = choices,
                history = history
            )
            persist()
        }
    }

    fun dailyRecipe(category: MealCategory): Recipe {
        val pool = state.recipes.filter { it.category == category }
        if (pool.isEmpty()) return state.recipes.first()
        val savedId = state.dailyChoices[dailyKey(state.todayKey, category)]
        return pool.firstOrNull { it.id == savedId } ?: pool.first()
    }

    fun breakfastRecipes(): List<Recipe> =
        RecipeRules.breakfastForToday(state.recipes, state.todayKey)

    fun visibleRecipes(): List<Recipe> =
        RecipeRules.filterRecipes(
            recipes = state.recipes,
            query = state.searchQuery,
            category = state.categoryFilter,
            quickOnly = state.quickOnly
        )

    fun favoriteRecipes(): List<Recipe> = state.recipes.filter { it.id in state.favorites }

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
        val pool = state.recipes.filter { it.category == category }
        if (pool.isEmpty()) return
        val today = LocalDate.now()
        val key = dailyKey(state.todayKey, category)
        val current = dailyRecipe(category)
        val next = RecipeRules.swapDaily(
            pool = pool,
            currentId = current.id,
            history = state.history[category].orEmpty(),
            todayEpochDay = today.toEpochDay()
        )
        val choices = state.dailyChoices.toMutableMap().apply { put(key, next.id) }
        val history = state.history.toMutableMap().apply {
            put(
                category,
                RecipeRules.addSeen(
                    this[category].orEmpty(),
                    today.toEpochDay(),
                    next.id
                )
            )
        }
        state = state.copy(dailyChoices = choices, history = history)
        persist()
    }

    fun toggleFavorite(id: String): Boolean {
        if (state.recipes.none { it.id == id }) return false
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

    /**
     * Re-downloads the public database and replaces the Room cache in a transaction.
     * Until it succeeds the UI keeps showing the existing Room cache or the 12 bundled
     * demo recipes, so the app remains usable offline.
     */
    fun refreshRecipes() {
        if (state.isSyncing) return
        viewModelScope.launch {
            state = state.copy(isSyncing = true, syncError = null)
            try {
                val fresh = repository.fetchAndCache(prefs.getInt(KEY_DATA_VERSION, 0))
                if (fresh.recipes.isEmpty()) throw IllegalStateException("Пустая база рецептов")
                val now = System.currentTimeMillis()
                prefs.edit()
                    .putLong(KEY_LAST_SYNC_AT, now)
                    .putInt(KEY_DATA_VERSION, fresh.dataVersion)
                    .apply()
                state = state.copy(
                    recipes = fresh.recipes,
                    usingSeedFallback = false,
                    isSyncing = false,
                    lastSyncAt = now,
                    syncError = null,
                    dataVersion = fresh.dataVersion
                )
                ensureToday()
            } catch (cancelled: CancellationException) {
                state = state.copy(isSyncing = false)
                throw cancelled
            } catch (error: Exception) {
                state = state.copy(
                    isSyncing = false,
                    syncError = if (state.usingSeedFallback) {
                        "Не удалось загрузить базу — показаны 12 демо-рецептов."
                    } else {
                        "Не удалось обновить базу — используется сохранённый кэш."
                    }
                )
            }
        }
    }

    private fun loadCachedAndSync() {
        viewModelScope.launch {
            val cached = runCatching { repository.cachedRecipes() }.getOrDefault(emptyList())
            if (cached.isNotEmpty()) {
                state = state.copy(
                    recipes = cached,
                    usingSeedFallback = false,
                    lastSyncAt = prefs.getLong(KEY_LAST_SYNC_AT, 0L).takeIf { it > 0L },
                    dataVersion = prefs.getInt(KEY_DATA_VERSION, 0)
                )
                ensureToday()
            }
            // Check the remote dataVersion on every process start so a freshly
            // published recipe database (for example with new Commons photos) is
            // picked up immediately. Cached recipes stay visible during the check.
            refreshRecipes()
        }
    }

    private fun loadState(): AppUiState {
        val favorites = prefs.getStringSet(KEY_FAVORITES, emptySet()).orEmpty().toSet()
        return AppUiState(
            favorites = favorites,
            showKcal = prefs.getBoolean(KEY_SHOW_KCAL, true),
            dailyChoices = parseChoices(prefs.getString(KEY_DAILY_CHOICES, null)),
            history = parseHistory(prefs.getString(KEY_HISTORY, null)),
            todayKey = LocalDate.now().toString(),
            lastSyncAt = prefs.getLong(KEY_LAST_SYNC_AT, 0L).takeIf { it > 0L },
            dataVersion = prefs.getInt(KEY_DATA_VERSION, 0)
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
                    if (recipeId.isNotBlank()) put(key, recipeId)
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
                        val recipeId = pieces[1].takeIf { it.isNotBlank() } ?: continue
                        entries.add(SeenEntry(epochDay, recipeId))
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
        private const val KEY_LAST_SYNC_AT = "last_recipe_sync_at"
        private const val KEY_DATA_VERSION = "recipe_data_version"
    }
}
