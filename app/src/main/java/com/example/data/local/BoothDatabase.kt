package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        BoothSessionEntity::class,
        BoothPhotoEntity::class,
        BoothThemeEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class BoothDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
    abstract fun photoDao(): PhotoDao
    abstract fun themeDao(): ThemeDao

    companion object {
        @Volatile
        private var INSTANCE: BoothDatabase? = null

        fun getInstance(context: Context): BoothDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BoothDatabase::class.java,
                    "lensabooth.db"
                ).fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
