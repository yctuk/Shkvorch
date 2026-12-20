package com.shkvorch.app

import com.shkvorch.app.data.Ingredient
import com.shkvorch.app.data.MealCategory
import com.shkvorch.app.data.Recipe
import com.shkvorch.app.data.RecipesData
import com.shkvorch.app.domain.RecipeRules
import com.shkvorch.app.domain.SeenEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipeRulesTest {

    @Test
    fun datasetHasTwelveEmbeddedFallbackRecipes() {
        assertEquals(12, RecipesData.recipes.size)
        val breakfasts = RecipesData.byCategory(MealCategory.BREAKFAST)
        assertEquals(5, breakfasts.size)
        assertTrue(breakfasts.all { it.timeMinutes <= 20 })
        assertEquals(3, RecipesData.byCategory(MealCategory.LUNCH).size)
        assertEquals(4, RecipesData.byCategory(MealCategory.DINNER).size)
    }

    @Test
    fun dailyPickAvoidsRecipesFromLastFourteenDays() {
        val pool = RecipesData.byCategory(MealCategory.LUNCH)
        val today = 20_000L
        val history = listOf(
            SeenEntry(today - 13, pool[0].id),
            SeenEntry(today - 10, pool[1].id)
        )
        val recentIds = setOf(pool[0].id, pool[1].id)
        repeat(100) { seed ->
            val picked = RecipeRules.chooseDaily(pool, history, today, seed)
            assertFalse(picked.id in recentIds)
            assertTrue(pool.any { it.id == picked.id })
        }
        assertEquals(pool[2].id, RecipeRules.chooseDaily(pool, history, today, 0).id)
    }

    @Test
    fun dailyPickFallsBackGracefullyWhenPoolIsExhausted() {
        val pool = RecipesData.byCategory(MealCategory.LUNCH)
        val today = 20_000L
        val history = pool.map { SeenEntry(today - 1, it.id) }
        val picked = RecipeRules.chooseDaily(pool, history, today, 0)
        assertTrue(pool.any { it.id == picked.id })
    }

    @Test
    fun fourteenDayCycleUsesEveryLunchOnceBeforeRepeating() {
        val pool = syntheticPool(MealCategory.LUNCH, 14)
        val startDay = 20_000L
        val history = mutableListOf<SeenEntry>()
        val shown = mutableListOf<String>()
        for (offset in 0 until 14) {
            val today = startDay + offset
            val picked = RecipeRules.chooseDaily(
                pool = pool,
                history = history,
                todayEpochDay = today,
                seed = RecipeRules.stableHash("day-$offset")
            )
            shown.add(picked.id)
            history.add(SeenEntry(today, picked.id))
        }
        assertEquals(14, shown.distinct().size)
        assertEquals(pool.map { it.id }.toSet(), shown.toSet())

        val fifteenth = RecipeRules.chooseDaily(
            pool = pool,
            history = history,
            todayEpochDay = startDay + 14,
            seed = RecipeRules.stableHash("day-14")
        )
        assertEquals(shown.first(), fifteenth.id)
    }

    @Test
    fun swapSkipsCurrentAndRecentRecipesWhenPossible() {
        val pool = RecipesData.byCategory(MealCategory.DINNER)
        val today = 20_000L
        val current = pool[0]
        val history = listOf(
            SeenEntry(today, current.id),
            SeenEntry(today - 2, pool[1].id)
        )
        val next = RecipeRules.swapDaily(pool, current.id, history, today)
        assertNotEquals(current.id, next.id)
        assertNotEquals(pool[1].id, next.id)
        assertTrue(next.id == pool[2].id || next.id == pool[3].id)
    }

    @Test
    fun swapStillReturnsDifferentRecipeWhenEverythingIsRecent() {
        val pool = RecipesData.byCategory(MealCategory.DINNER)
        val today = 20_000L
        val history = pool.map { SeenEntry(today - 1, it.id) }
        val next = RecipeRules.swapDaily(pool, pool[0].id, history, today)
        assertNotEquals(pool[0].id, next.id)
    }

    @Test
    fun searchIsCaseInsensitiveAndFindsIngredientRoots() {
        val all = RecipesData.recipes
        val chicken = RecipeRules.filterRecipes(all, "КУР", null, false)
        assertEquals(2, chicken.size)
        val coriander = RecipeRules.filterRecipes(all, "кОрИцА", null, false)
        assertEquals(1, coriander.size)
        val nothing = RecipeRules.filterRecipes(all, "суп из ананаса", null, false)
        assertTrue(nothing.isEmpty())
    }

    @Test
    fun filtersUseOnlyCategoryAndQuickTime() {
        val all = RecipesData.recipes
        val quickAll = RecipeRules.filterRecipes(all, "", null, true)
        assertEquals(6, quickAll.size)
        assertTrue(quickAll.all { it.timeMinutes <= 20 })
        val quickBreakfasts = RecipeRules.filterRecipes(all, "", MealCategory.BREAKFAST, true)
        assertEquals(5, quickBreakfasts.size)
        val breakfasts = RecipeRules.filterRecipes(all, "", MealCategory.BREAKFAST, false)
        assertEquals(5, breakfasts.size)
    }

    @Test
    fun breakfastRotationReturnsFiveUniqueQuickRecipes() {
        val breakfasts = RecipesData.byCategory(MealCategory.BREAKFAST)
        val firstDay = RecipeRules.breakfastForToday(breakfasts, "2026-12-20")
        val secondDay = RecipeRules.breakfastForToday(breakfasts, "2026-12-21")
        assertEquals(5, firstDay.size)
        assertEquals(5, firstDay.map { it.id }.distinct().size)
        assertEquals(firstDay, RecipeRules.breakfastForToday(breakfasts, "2026-12-20"))
        assertTrue(firstDay.all { it.category == MealCategory.BREAKFAST && it.timeMinutes <= 20 })
        assertNotEquals(firstDay.map { it.id }, secondDay.map { it.id })
    }

    @Test
    fun ingredientAmountsScaleWithServings() {
        val oatmeal = RecipesData.byId.getValue("oatmeal-pear")
        val flakes = oatmeal.ingredients[0]
        assertEquals("80 г", RecipeRules.formatAmount(oatmeal, flakes, 2))
        assertEquals("160 г", RecipeRules.formatAmount(oatmeal, flakes, 4))
        assertEquals("40 г", RecipeRules.formatAmount(oatmeal, flakes, 1))
    }

    @Test
    fun fixedAmountsAndNewUnitsAreFormatted() {
        val base = RecipesData.byId.getValue("oatmeal-pear")
        val pinch = Ingredient(quantity = 1.0, unit = "щепотка", name = "соль")
        assertEquals("1 щепотка", RecipeRules.formatAmount(base, pinch, 2))
        assertEquals("2 щепотки", RecipeRules.formatAmount(base, pinch, 4))

        val bunch = Ingredient(quantity = 1.0, unit = "пучок", name = "петрушка")
        assertEquals("1 пучок", RecipeRules.formatAmount(base, bunch, 2))
        assertEquals("2 пучка", RecipeRules.formatAmount(base, bunch, 4))
        assertEquals("5 пучков", RecipeRules.formatAmount(base, bunch, 10))

        val fixed = Ingredient(
            quantity = null,
            unit = "",
            name = "соль",
            amountText = "на кончике ножа"
        )
        assertEquals("на кончике ножа", RecipeRules.formatAmount(base, fixed, 4))
        val byTaste = Ingredient(quantity = null, unit = "", name = "перец")
        assertEquals("по вкусу", RecipeRules.formatAmount(base, byTaste, 2))
    }

    @Test
    fun pluralFormsAreCorrectForCounts() {
        assertEquals("1 порция", RecipeRules.plural(1, "порция", "порции", "порций"))
        assertEquals("2 порции", RecipeRules.plural(2, "порция", "порции", "порций"))
        assertEquals("5 порций", RecipeRules.plural(5, "порция", "порции", "порций"))
        assertEquals("21 порция", RecipeRules.plural(21, "порция", "порции", "порций"))
        assertFalse(RecipeRules.plural(3, "рецепт", "рецепта", "рецептов").endsWith("рецептов"))
    }

    private fun syntheticPool(category: MealCategory, size: Int): List<Recipe> {
        val sample = RecipesData.byCategory(category).first()
        return List(size) { index ->
            sample.copy(
                id = "test-${category.apiName}-$index",
                title = "Тестовый рецепт $index",
                heroTitle = "Тестовый рецепт $index"
            )
        }
    }
}
