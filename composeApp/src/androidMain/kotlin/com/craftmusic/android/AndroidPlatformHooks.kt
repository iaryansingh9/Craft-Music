package com.craftmusic.android

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.util.Rational
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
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
    private var lastBrightness: Float = 0.65f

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
    override val supportsPictureInPicture: Boolean = true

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

    override fun setVideoFullscreen(enabled: Boolean) {
        val act = activityRef.get() ?: return
        act.runOnUiThread {
            val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
            if (enabled) {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
                act.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    override fun enterPictureInPicture() {
        val act = activityRef.get() ?: return
        act.runOnUiThread {
            runCatching {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                act.enterPictureInPictureMode(params)
            }
        }
    }

    override fun adjustScreenBrightness(delta: Float): Float {
        val act = activityRef.get()
        val current = act?.window?.attributes?.screenBrightness?.takeIf { it in 0.01f..1f } ?: lastBrightness
        val next = (current + delta).coerceIn(0.05f, 1.0f)
        lastBrightness = next
        act?.runOnUiThread {
            val attrs = act.window.attributes
            attrs.screenBrightness = next
            act.window.attributes = attrs
        }
        return next
    }

    override fun adjustMediaVolume(delta: Float): Float {
        val act = activityRef.get() ?: return 0.7f
        val audio = act.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 0.7f
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max.toFloat()
        val nextFrac = (cur + delta).coerceIn(0f, 1f)
        val targetStep = (nextFrac * max).toInt().coerceIn(0, max)
        runCatching {
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, targetStep, 0)
        }
        return targetStep.toFloat() / max.toFloat()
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
