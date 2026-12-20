package com.shkvorch.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.shkvorch.app.data.RecipesData

@Database(entities = [RecipeEntity::class], version = 2, exportSchema = false)
@TypeConverters(RecipeConverters::class)
abstract class RecipeDatabase : RoomDatabase() {
    abstract fun recipeDao(): RecipeDao

    companion object {
        /**
         * v1.2 cached illustrations for every imported recipe. From v1.3 only the 12 bundled
         * demo recipes keep a local photo; imported recipes render RecipeImagePlaceholder
         * until a real imageUrl is available. Migration keeps the downloaded cache intact.
         */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE recipes ADD COLUMN hasLocalImage INTEGER NOT NULL DEFAULT 0"
                )
                val demoIds = RecipesData.recipes.joinToString(", ") {
                    "'" + it.id.replace("'", "''") + "'"
                }
                db.execSQL(
                    "UPDATE recipes SET hasLocalImage = 1 WHERE id IN ($demoIds)"
                )
            }
        }

        @Volatile
        private var instance: RecipeDatabase? = null

        fun get(context: Context): RecipeDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    RecipeDatabase::class.java,
                    "shkvorch.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
    }
}
