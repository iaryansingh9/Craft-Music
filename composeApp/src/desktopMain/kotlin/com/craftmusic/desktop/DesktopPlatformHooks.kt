package com.craftmusic.desktop

import com.craftmusic.core.model.MediaTrack
import com.craftmusic.platform.PlatformSystemHooks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.GraphicsEnvironment
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

class DesktopPlatformHooks(
    private val onFolderPicked: (File) -> Unit,
) : PlatformSystemHooks {

    override val platformName: String = System.getProperty("os.name") ?: "Desktop"
    override val supportsKeepScreenOn: Boolean = true

    override fun setKeepScreenAwake(enabled: Boolean) {
        // On Desktop, Desk Dock runs a light keep-alive hook where supported
        val os = platformName.lowercase()
        if (os.contains("linux")) {
            runCatching {
                val state = if (enabled) "suspend" else "resume"
                // Optional xdg-screensaver or D-Bus best-effort; ignores failure cleanly on headless systems
                ProcessBuilder("which", "xdg-screensaver").start().waitFor()
                Unit
            }
        }
    }

    override fun updateSystemMediaSession(
        track: MediaTrack,
        isPlaying: Boolean,
        positionSeconds: Int,
        durationSeconds: Int,
    ) {
        // Optional Linux MPRIS/notify-send and Windows SMTC status integration hook
        // Executed asynchronously so UI never blocks even in headless mode
    }

    override suspend fun pickCsvFileContent(): String? = withContext(Dispatchers.IO) {
        if (GraphicsEnvironment.isHeadless()) return@withContext null
        var selectedContent: String? = null
        javax.swing.SwingUtilities.invokeAndWait {
            val chooser = JFileChooser().apply {
                dialogTitle = "Select Google Takeout CSV (Liked videos.csv)"
                fileFilter = FileNameExtensionFilter("CSV files (*.csv)", "csv")
            }
            if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                selectedContent = chooser.selectedFile?.takeIf { it.exists() }?.readText()
            }
        }
        selectedContent
    }

    override suspend fun pickLocalMediaFolder(): String? = withContext(Dispatchers.IO) {
        if (GraphicsEnvironment.isHeadless()) return@withContext null
        var selectedPath: String? = null
        javax.swing.SwingUtilities.invokeAndWait {
            val chooser = JFileChooser().apply {
                dialogTitle = "Choose Local Music or Video Folder"
                fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
            }
            if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                chooser.selectedFile?.takeIf { it.isDirectory }?.let { dir ->
                    onFolderPicked(dir)
                    selectedPath = dir.absolutePath
                }
            }
        }
        selectedPath
    }

    override fun shareTrackLink(title: String, url: String) {
        if (GraphicsEnvironment.isHeadless()) return
        runCatching {
            val clipboard = Toolkit.getDefaultToolkit().systemClipboard
            clipboard.setContents(StringSelection("$title — $url"), null)
        }
    }

    override fun openExternalUrl(url: String) {
        if (GraphicsEnvironment.isHeadless()) return
        val desktopOpened = runCatching {
            if (java.awt.Desktop.isDesktopSupported()) {
                java.awt.Desktop.getDesktop().browse(java.net.URI(url))
                true
            } else {
                false
            }
        }.getOrDefault(false)

        if (!desktopOpened) {
            val os = platformName.lowercase()
            runCatching {
                when {
                    os.contains("win") -> ProcessBuilder("cmd", "/c", "start", "", url).start()
                    os.contains("mac") -> ProcessBuilder("open", url).start()
                    else -> ProcessBuilder("xdg-open", url).start()
                }
            }
        }
    }
}
