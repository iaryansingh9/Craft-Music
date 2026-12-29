package com.craftmusic.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class CraftMusicApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannels()
    }

    private fun ensureNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            val playbackChannel = NotificationChannel(
                PLAYBACK_CHANNEL_ID,
                "Craft Music Playback",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Lock screen and background media controls"
                setShowBadge(false)
            }
            val downloadChannel = NotificationChannel(
                DOWNLOAD_CHANNEL_ID,
                "Offline Downloads",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Progress notifications for offline tracks and videos"
            }
            nm.createNotificationChannel(playbackChannel)
            nm.createNotificationChannel(downloadChannel)
        }
    }

    companion object {
        const val PLAYBACK_CHANNEL_ID = "craft_playback_channel"
        const val DOWNLOAD_CHANNEL_ID = "craft_download_channel"
    }
}
