package com.shkvorch.app

import com.google.gson.Gson
import com.shkvorch.app.data.MealCategory
import com.shkvorch.app.data.RecipesData
import com.shkvorch.app.data.local.RecipeEntity
import com.shkvorch.app.domain.RecipeRules
import com.shkvorch.app.domain.SeenEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.InputStreamReader
import java.util.zip.GZIPInputStream

/**
 * Contract tests for the gzipped database published as data/recipes.json.gz.
 *
 * These tests parse the file directly (without Android/Room runtime) so they also
 * protect the GitHub Raw payload from schema regressions.
 */
class DatabaseContractTest {
    private data class TestDatabase(
        val schemaVersion: Int,
        val dataVersion: Int = 0,
        val imagesCount: Int = 0,
        val count: Int,
        val recipes: List<RecipeEntity>
    )

    private fun databaseFile(): File {
        var directory: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (directory != null) {
            val candidate = File(directory, "data/recipes.json.gz")
            if (candidate.isFile) return candidate
            directory = directory.parentFile
        }
        error("data/recipes.json.gz not found above ${System.getProperty("user.dir")}")
    }

    private fun loadDatabase(): TestDatabase {
        val gson = Gson()
        GZIPInputStream(databaseFile().inputStream()).use { gzip ->
            InputStreamReader(gzip, Charsets.UTF_8).use { reader ->
                return gson.fromJson(reader, TestDatabase::class.java)
                    ?: error("Could not parse data/recipes.json.gz")
            }
        }
    }

    @Test
    fun gzippedDatabaseMatchesTheAppContract() {
        val database = loadDatabase()
        assertEquals(2, database.schemaVersion)
        assertTrue(database.dataVersion >= 4)
        assertEquals(database.count, database.recipes.size)
        assertTrue(database.recipes.size in 1500..2000)
        assertTrue(database.recipes.all { it.id.isNotBlank() && it.title.isNotBlank() })
        assertTrue(database.recipes.all { it.ingredients.isNotEmpty() && it.steps.isNotEmpty() })
        assertTrue(database.recipes.all { it.timeMinutes > 0 && it.baseServings > 0 })
        assertTrue(
            database.recipes.all {
                MealCategory.fromApiName(it.category) != null
            }
        )
        val breakfasts = database.recipes.filter { it.category == "breakfast" }
        assertTrue(breakfasts.isNotEmpty())
        assertTrue(breakfasts.all { it.timeMinutes <= 20 })
        val ids = database.recipes.map { it.id }.toSet()
        assertTrue(RecipesData.recipes.all { it.id in ids })

        val localImages = database.recipes.filter { it.hasLocalImage }
        assertEquals(12, localImages.size)
        assertTrue(localImages.all { it.imageAsset.isNotBlank() })
        val imported = database.recipes.filterNot { it.hasLocalImage }
        assertTrue(imported.all { it.imageAsset.isEmpty() })
        val importedWithImages = imported.filterNot { it.imageUrl.isNullOrBlank() }
        assertTrue("Expected at least 1000 imported recipes with photos", importedWithImages.size >= 1000)
        assertEquals(database.imagesCount, importedWithImages.size)
        assertTrue(
            importedWithImages.all {
                it.imageUrl!!.startsWith("https://thumb.wikimedia.org/") ||
                    it.imageUrl.startsWith("https://upload.wikimedia.org/")
            }
        )
        val mapped = database.recipes.mapNotNull { it.toRecipeOrNull() }
        assertEquals(12, mapped.count { it.imageRes != 0 })
        assertEquals(
            importedWithImages.size,
            mapped.count { it.imageRes == 0 && it.imageUrl != null }
        )
    }

    @Test
    fun remoteDatabaseSupportsFourteenDayRotation() {
        val lunch = loadDatabase().recipes
            .filter { it.category == "lunch" }
            .mapNotNull { it.toRecipeOrNull() }
        assertTrue(lunch.size >= 14)

        val startDay = 20_000L
        val history = mutableListOf<SeenEntry>()
        val shown = mutableListOf<String>()
        val startedAt = System.nanoTime()
        for (offset in 0 until 14) {
            val picked = RecipeRules.chooseDaily(
                pool = lunch,
                history = history,
                todayEpochDay = startDay + offset,
                seed = RecipeRules.stableHash("db-day-$offset")
            )
            shown.add(picked.id)
            history.add(SeenEntry(startDay + offset, picked.id))
        }
        val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000
        assertEquals(14, shown.distinct().size)
        assertTrue("14-day selection took ${elapsedMs}ms", elapsedMs < 1_000)
    }
}
