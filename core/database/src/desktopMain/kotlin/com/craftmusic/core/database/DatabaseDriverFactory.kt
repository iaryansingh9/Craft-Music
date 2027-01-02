package com.craftmusic.core.database

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import java.io.File

actual class DatabaseDriverFactory {
    actual fun createDriver(): SqlDriver {
        val os = System.getProperty("os.name").orEmpty().lowercase()
        val baseDir = when {
            os.contains("win") -> File(System.getenv("APPDATA") ?: System.getProperty("user.home"), "CraftMusic")
            else -> File(System.getProperty("user.home"), ".local/share/CraftMusic")
        }
        baseDir.mkdirs()
        val dbFile = File(baseDir, "craftmusic.db")
        val driver = JdbcSqliteDriver("jdbc:sqlite:${dbFile.absolutePath}")
        val currentVersion = runCatching {
            driver.executeQuery(
                identifier = null,
                sql = "PRAGMA user_version;",
                mapper = { cursor ->
                    QueryResult.Value(
                        if (cursor.next().value) (cursor.getLong(0) ?: 0L) else 0L
                    )
                },
                parameters = 0,
            ).value
        }.getOrDefault(0L)

        if (currentVersion == 0L) {
            CraftMusicDatabase.Schema.create(driver)
            driver.execute(null, "PRAGMA user_version = ${CraftMusicDatabase.Schema.version};", 0)
        } else if (currentVersion < CraftMusicDatabase.Schema.version) {
            CraftMusicDatabase.Schema.migrate(driver, currentVersion, CraftMusicDatabase.Schema.version)
            driver.execute(null, "PRAGMA user_version = ${CraftMusicDatabase.Schema.version};", 0)
        }
        ensureTrackEntityLocalColumns(driver)
        return driver
    }

    private fun ensureTrackEntityLocalColumns(driver: SqlDriver) {
        val existingCols = runCatching {
            driver.executeQuery(
                identifier = null,
                sql = "PRAGMA table_info(TrackEntity);",
                mapper = { cursor ->
                    val cols = mutableSetOf<String>()
                    while (cursor.next().value) {
                        cursor.getString(1)?.let { cols.add(it) }
                    }
                    QueryResult.Value(cols)
                },
                parameters = 0,
            ).value
        }.getOrDefault(emptySet())

        if ("isLocal" !in existingCols) {
            runCatching { driver.execute(null, "ALTER TABLE TrackEntity ADD COLUMN isLocal INTEGER NOT NULL DEFAULT 0;", 0) }
        }
        if ("localFilePath" !in existingCols) {
            runCatching { driver.execute(null, "ALTER TABLE TrackEntity ADD COLUMN localFilePath TEXT;", 0) }
        }
    }
}
