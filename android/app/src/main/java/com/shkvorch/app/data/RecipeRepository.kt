package com.shkvorch.app.data

import android.content.Context
import androidx.room.withTransaction
import com.google.gson.Gson
import com.shkvorch.app.data.local.RecipeDatabase
import com.shkvorch.app.data.local.RecipeEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream

class RecipeRepository(context: Context) {
    private val database = RecipeDatabase.get(context)
    private val dao = database.recipeDao()
    private val gson = Gson()

    suspend fun cachedRecipes(): List<Recipe> = withContext(Dispatchers.IO) {
        dao.getAll().mapNotNull { it.toRecipeOrNull() }
    }

    /**
     * Downloads the public gzipped JSON database, validates it and replaces the Room cache
     * in one transaction. If the primary Raw GitHub link is unavailable, a jsDelivr mirror
     * is tried. A failed download never clears the existing offline cache.
     */
    suspend fun fetchAndCache(knownDataVersion: Int = 0): RecipeSyncResult = withContext(Dispatchers.IO) {
        var lastError: Exception? = null
        for (sourceUrl in SOURCE_URLS) {
            try {
                val remote = download(sourceUrl)
                if (remote.schemaVersion != SCHEMA_VERSION) {
                    throw IOException("Неподдерживаемая версия базы: ${remote.schemaVersion}")
                }
                val validRecipes = remote.recipes.filter { it.isUsable() }
                if (validRecipes.size < MIN_RECIPE_COUNT) {
                    throw IOException("База неполная: ${validRecipes.size} рецептов")
                }
                val shouldReplace =
                    remote.dataVersion > knownDataVersion ||
                        dao.count() < MIN_RECIPE_COUNT
                if (shouldReplace) {
                    database.withTransaction {
                        dao.clear()
                        dao.insertAll(validRecipes)
                    }
                }
                return@withContext RecipeSyncResult(
                    recipes = validRecipes.mapNotNull { it.toRecipeOrNull() },
                    dataVersion = remote.dataVersion,
                    dataChanged = shouldReplace
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                lastError = error
            }
        }
        throw IOException("Не удалось загрузить базу рецептов", lastError)
    }

    private fun download(sourceUrl: String): RemoteDatabase {
        val connection = (URL(sourceUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            requestMethod = "GET"
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Shkvorch/1.4")
            setRequestProperty("Accept", "application/gzip,application/json;q=0.9,*/*;q=0.8")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("HTTP $code при загрузке базы")
            GZIPInputStream(connection.inputStream.buffered()).use { gzip ->
                InputStreamReader(gzip, Charsets.UTF_8).buffered().use { reader ->
                    return gson.fromJson(reader, RemoteDatabase::class.java)
                        ?: throw IOException("Пустой ответ сервера")
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private data class RemoteDatabase(
        val schemaVersion: Int = 0,
        val dataVersion: Int = 0,
        val generatedAt: String? = null,
        val count: Int = 0,
        val recipes: List<RecipeEntity> = emptyList()
    )

    companion object {
        const val RECIPES_URL =
            "https://raw.githubusercontent.com/yctuk/Shkvorch/main/data/recipes.json.gz"
        private const val SCHEMA_VERSION = 2
        private const val MIN_RECIPE_COUNT = 100
        private val SOURCE_URLS = listOf(
            RECIPES_URL,
            "https://cdn.jsdelivr.net/gh/yctuk/Shkvorch@main/data/recipes.json.gz"
        )
    }
}

data class RecipeSyncResult(
    val recipes: List<Recipe>,
    val dataVersion: Int,
    val dataChanged: Boolean
)
