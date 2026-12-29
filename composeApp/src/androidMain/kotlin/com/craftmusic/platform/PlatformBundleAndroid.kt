package com.craftmusic.platform

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.craftmusic.android.AndroidDownloadManager
import com.craftmusic.android.AndroidLocalMediaScanner
import com.craftmusic.android.AndroidMediaController
import com.craftmusic.android.AndroidPlatformHooks
import com.craftmusic.core.database.DatabaseDriverFactory
import com.craftmusic.core.model.MediaTrack

class AndroidPlatformBundle(context: Context) : CraftPlatformBundle {
    private val appContext = context.applicationContext
    override val driverFactory: DatabaseDriverFactory = DatabaseDriverFactory(appContext)
    private val androidController = AndroidMediaController(appContext)
    override val mediaController: PlatformMediaController = androidController
    override val localScanner: LocalMediaScanner = AndroidLocalMediaScanner(appContext)
    override val downloadManager: OfflineDownloadManager = AndroidDownloadManager(appContext)
    override val systemHooks: PlatformSystemHooks = AndroidPlatformHooks()

    @Composable
    override fun VideoPlayerSurface(
        track: MediaTrack?,
        isVideoMode: Boolean,
        modifier: Modifier,
    ) {
        androidController.AndroidVideoSurfaceView(
            isVideoMode = isVideoMode,
            modifier = modifier,
        )
    }
}

actual fun createCraftPlatformBundle(platformContext: Any?): CraftPlatformBundle {
    val ctx = platformContext as? Context
        ?: error("Android Context is required to initialize AndroidPlatformBundle")
    return AndroidPlatformBundle(ctx)
}
