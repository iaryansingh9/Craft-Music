package com.craftmusic.android

import android.app.Activity
import android.content.Intent
import android.view.WindowManager
import com.craftmusic.core.model.MediaTrack
import com.craftmusic.platform.PlatformSystemHooks
import kotlinx.coroutines.CompletableDeferred
import java.lang.ref.WeakReference

class AndroidPlatformHooks(
    activity: Activity? = null,
) : PlatformSystemHooks {

    private var activityRef: WeakReference<Activity?> = WeakReference(activity)
    private var csvLauncher: (() -> Unit)? = null
    private var pendingCsvCompleter: CompletableDeferred<String?>? = null

    fun attachActivity(activity: Activity?, launchCsvPicker: () -> Unit) {
        activityRef = WeakReference(activity)
        csvLauncher = launchCsvPicker
    }

    fun deliverPickedCsvContent(content: String?) {
        pendingCsvCompleter?.complete(content)
        pendingCsvCompleter = null
    }

    override val platformName: String = "Android"
    override val supportsKeepScreenOn: Boolean = true

    override fun setKeepScreenAwake(enabled: Boolean) {
        val act = activityRef.get() ?: return
        act.runOnUiThread {
            if (enabled) {
                act.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                act.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    override fun updateSystemMediaSession(
        track: MediaTrack,
        isPlaying: Boolean,
        positionSeconds: Int,
        durationSeconds: Int,
    ) {
        // Media3 MediaSessionService manages lock-screen Notification & Bluetooth AVRCP automatically
    }

    override suspend fun pickCsvFileContent(): String? {
        val launcher = csvLauncher ?: return null
        val deferred = CompletableDeferred<String?>()
        pendingCsvCompleter = deferred
        activityRef.get()?.runOnUiThread { launcher() } ?: launcher()
        return deferred.await()
    }

    override suspend fun pickLocalMediaFolder(): String? = null

    override fun shareTrackLink(title: String, url: String) {
        val act = activityRef.get() ?: return
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, "$title\n$url")
        }
        act.startActivity(Intent.createChooser(shareIntent, "Share via Craft Music"))
    }

    override fun openExternalUrl(url: String) {
        val act = activityRef.get() ?: return
        runCatching {
            val viewIntent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))
            act.startActivity(viewIntent)
        }
    }
}
