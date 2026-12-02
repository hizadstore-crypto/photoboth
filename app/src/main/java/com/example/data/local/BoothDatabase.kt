package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        BoothSessionEntity::class,
        BoothPhotoEntity::class,
        BoothThemeEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class BoothDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
    abstract fun photoDao(): PhotoDao
    abstract fun themeDao(): ThemeDao

    companion object {
        @Volatile
        private var INSTANCE: BoothDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE photos ADD COLUMN extraOriginalPathsJson TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE themes ADD COLUMN slotsJson TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE themes ADD COLUMN duplicateDualStrip INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): BoothDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BoothDatabase::class.java,
                    "lensabooth.db"
                ).addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
