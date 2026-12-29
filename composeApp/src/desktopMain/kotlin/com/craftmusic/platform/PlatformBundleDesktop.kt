package com.craftmusic.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.craftmusic.core.database.DatabaseDriverFactory
import com.craftmusic.core.model.MediaTrack
import com.craftmusic.desktop.DesktopDownloadManager
import com.craftmusic.desktop.DesktopLocalScanner
import com.craftmusic.desktop.DesktopMediaController
import com.craftmusic.desktop.DesktopPlatformHooks

class DesktopPlatformBundle : CraftPlatformBundle {
    override val driverFactory: DatabaseDriverFactory = DatabaseDriverFactory()
    private val desktopController = DesktopMediaController()
    override val mediaController: PlatformMediaController = desktopController
    private val desktopScanner = DesktopLocalScanner()
    override val localScanner: LocalMediaScanner = desktopScanner
    override val downloadManager: OfflineDownloadManager = DesktopDownloadManager()
    override val systemHooks: PlatformSystemHooks = DesktopPlatformHooks(
        onFolderPicked = { dir -> desktopScanner.customDirectory = dir },
    )

    @Composable
    override fun VideoPlayerSurface(
        track: MediaTrack?,
        isVideoMode: Boolean,
        modifier: Modifier,
    ) {
        desktopController.DesktopVideoSurfaceView(
            track = track,
            isVideoMode = isVideoMode,
            modifier = modifier,
        )
    }
}

actual fun createCraftPlatformBundle(platformContext: Any?): CraftPlatformBundle = DesktopPlatformBundle()
