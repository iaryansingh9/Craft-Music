package com.craftmusic.platform

import android.content.Context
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.craftmusic.android.AndroidDownloadManager
import com.craftmusic.android.AndroidLocalMediaScanner
import com.craftmusic.android.AndroidMediaController
import com.craftmusic.android.AndroidPlatformHooks
import com.craftmusic.app.R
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

    @Composable
    override fun CraftBrandIcon(modifier: Modifier) {
        val logoBitmap = remember(appContext) {
            runCatching {
                val decoded = android.graphics.BitmapFactory.decodeResource(
                    appContext.resources,
                    R.drawable.craft_brand_logo,
                )
                (decoded ?: ContextCompat.getDrawable(appContext, R.drawable.craft_brand_logo)?.toBitmap(256, 256))
                    ?.asImageBitmap()
            }.getOrNull()
        }
        if (logoBitmap != null) {
            Image(
                bitmap = logoBitmap,
                contentDescription = "Craft Music logo",
                contentScale = ContentScale.Crop,
                modifier = modifier.clip(RoundedCornerShape(12.dp)),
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

actual fun createCraftPlatformBundle(platformContext: Any?): CraftPlatformBundle {
    val ctx = platformContext as? Context
        ?: error("Android Context is required to initialize AndroidPlatformBundle")
    return AndroidPlatformBundle(ctx)
}
