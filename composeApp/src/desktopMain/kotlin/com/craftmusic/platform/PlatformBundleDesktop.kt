package com.craftmusic.platform

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.craftmusic.core.database.DatabaseDriverFactory
import com.craftmusic.core.model.MediaTrack
import com.craftmusic.desktop.DesktopDownloadManager
import com.craftmusic.desktop.DesktopLocalScanner
import com.craftmusic.desktop.DesktopMediaController
import com.craftmusic.desktop.DesktopPlatformHooks
import javax.imageio.ImageIO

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

    @Composable
    override fun CraftBrandIcon(modifier: Modifier) {
        val logoBitmap = remember {
            runCatching {
                Thread.currentThread().contextClassLoader
                    .getResourceAsStream("icon.png")
                    ?.use { ImageIO.read(it)?.toComposeImageBitmap() }
            }.getOrNull()
        }
        if (logoBitmap != null) {
            Image(
                bitmap = logoBitmap,
                contentDescription = "Craft Music logo",
                contentScale = ContentScale.Crop,
                modifier = modifier.clip(RoundedCornerShape(10.dp)),
            )
        } else {
            Box(
                modifier = modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF202123)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White)
            }
        }
    }
}

actual fun createCraftPlatformBundle(platformContext: Any?): CraftPlatformBundle = DesktopPlatformBundle()
