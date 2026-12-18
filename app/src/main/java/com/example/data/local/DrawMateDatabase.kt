package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [DrawingEntity::class, DrawingCollection::class],
    version = 1,
    exportSchema = false
)
abstract class DrawMateDatabase : RoomDatabase() {
    abstract fun drawingDao(): DrawingDao

    companion object {
        @Volatile
        private var INSTANCE: DrawMateDatabase? = null

        fun getInstance(context: Context): DrawMateDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DrawMateDatabase::class.java,
                    "drawmate_studio.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
