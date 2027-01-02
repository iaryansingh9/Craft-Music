package com.craftmusic.core.database

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver

actual class DatabaseDriverFactory(private val context: Context) {
    actual fun createDriver(): SqlDriver {
        return AndroidSqliteDriver(
            schema = CraftMusicDatabase.Schema,
            context = context,
            name = "craftmusic.db",
            callback = object : AndroidSqliteDriver.Callback(CraftMusicDatabase.Schema) {
                override fun onOpen(db: SupportSQLiteDatabase) {
                    super.onOpen(db)
                    ensureTrackEntityLocalColumns(db)
                }
            },
        )
    }

    private fun ensureTrackEntityLocalColumns(db: SupportSQLiteDatabase) {
        val existingCols = mutableSetOf<String>()
        db.query("PRAGMA table_info(TrackEntity);").use { cursor ->
            val nameIdx = cursor.getColumnIndex("name")
            while (cursor.moveToNext()) {
                if (nameIdx >= 0) {
                    existingCols.add(cursor.getString(nameIdx))
                }
            }
        }
        if ("isLocal" !in existingCols) {
            db.execSQL("ALTER TABLE TrackEntity ADD COLUMN isLocal INTEGER NOT NULL DEFAULT 0;")
        }
        if ("localFilePath" !in existingCols) {
            db.execSQL("ALTER TABLE TrackEntity ADD COLUMN localFilePath TEXT;")
        }
    }
}
