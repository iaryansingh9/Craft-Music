package com.craftmusic.desktop

import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.MenuScope
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.isTraySupported
import androidx.compose.ui.window.rememberWindowState
import com.craftmusic.core.database.CraftLocalRepository
import com.craftmusic.core.model.AppScreen
import com.craftmusic.data.extractor.NewPipeYouTubeExtractor
import com.craftmusic.platform.createCraftPlatformBundle
import com.craftmusic.ui.CraftMusicApp
import com.craftmusic.ui.CraftViewModel
import kotlinx.coroutines.runBlocking
import java.awt.GraphicsEnvironment
import javax.imageio.ImageIO

fun main(args: Array<String>) {
    val platformBundle = createCraftPlatformBundle()
    val extractor = NewPipeYouTubeExtractor()
    val repository = CraftLocalRepository(platformBundle.driverFactory)
    val viewModel = CraftViewModel(
        repository = repository,
        extractor = extractor,
        platform = platformBundle,
    )

    if (args.contains("--smoke-test") || GraphicsEnvironment.isHeadless()) {
        runBlocking {
            viewModel.awaitInitialLoad()
            val st = viewModel.uiState.value
            val takeOutSample = extractor.parseGoogleTakeoutCsv("Video ID,Time\ndQw4w9WgXcQ,2026-01-01\n")
            println(
                "CRAFT_MUSIC_SMOKE_OK tracks=${st.tracks.size} playlists=${st.playlists.size} " +
                    "theme=${st.settings.themeId} wave=${st.settings.normalWaveStyle} csvIds=$takeOutSample",
            )
            viewModel.close()
        }
        return
    }

    application {
        val windowState = rememberWindowState(width = 1240.dp, height = 820.dp)
        val iconPainter = runCatching {
            val stream = Thread.currentThread().contextClassLoader.getResourceAsStream("icon.png")
            stream?.use { ImageIO.read(it)?.toComposeImageBitmap()?.let { bmp -> BitmapPainter(bmp) } }
        }.getOrNull()

        if (isTraySupported && iconPainter != null) {
            Tray(
                icon = iconPainter,
                tooltip = "Craft Music — Ad-Free Player",
                menu = {
                    CraftTrayMenu(
                        onPlayPause = { viewModel.togglePlayPause() },
                        onNext = { viewModel.skipNext() },
                        onOpenDock = { viewModel.navigate(AppScreen.DESK_DOCK) },
                        onExit = {
                            viewModel.close()
                            exitApplication()
                        },
                    )
                },
            )
        }

        Window(
            onCloseRequest = {
                viewModel.close()
                exitApplication()
            },
            state = windowState,
            title = "Craft Music",
            icon = iconPainter,
        ) {
            CraftMusicApp(
                viewModel = viewModel,
                platformBundle = platformBundle,
                isDesktop = true,
            )
        }
    }
}

@androidx.compose.runtime.Composable
private fun MenuScope.CraftTrayMenu(
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onOpenDock: () -> Unit,
    onExit: () -> Unit,
) {
    Item("Play / Pause", onClick = onPlayPause)
    Item("Next Track", onClick = onNext)
    Item("Desk Dock Mode", onClick = onOpenDock)
    Separator()
    Item("Quit Craft Music", onClick = onExit)
}
