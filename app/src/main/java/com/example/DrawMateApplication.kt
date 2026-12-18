package com.example

import android.app.Application
import com.example.data.local.AppPreferences
import com.example.data.local.DrawMateDatabase
import com.example.data.local.ImageStorageManager
import com.example.data.repository.DrawingRepository

class DrawMateApplication : Application() {
    val database: DrawMateDatabase by lazy { DrawMateDatabase.getInstance(this) }
    val preferences: AppPreferences by lazy { AppPreferences(this) }
    val imageStorage: ImageStorageManager by lazy { ImageStorageManager(this) }
    val repository: DrawingRepository by lazy {
        DrawingRepository(
            dao = database.drawingDao(),
            storage = imageStorage,
            prefs = preferences
        )
    }
}
