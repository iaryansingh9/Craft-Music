package com.craftmusic.desktop

import com.craftmusic.core.model.MediaKind
import com.craftmusic.core.model.MediaTrack
import com.craftmusic.platform.LocalMediaScanner
import com.craftmusic.ui.theme.AmbientPaletteExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files
import kotlin.io.path.extension
import kotlin.io.path.isRegularFile

class DesktopLocalScanner : LocalMediaScanner {

    @Volatile
    var customDirectory: File? = null

    override suspend fun scanDeviceMedia(): List<MediaTrack> = withContext(Dispatchers.IO) {
        val homeDir = File(System.getProperty("user.home").orEmpty())
        val appInternalDir = File(homeDir, ".craftmusic/offline")
        val searchRoots = buildList {
            customDirectory?.let { add(it) }
            add(File(homeDir, "Music"))
            add(File(homeDir, "Videos"))
            add(File(homeDir, "Downloads"))
            add(appInternalDir)
        }.distinct().filter { it.exists() && it.isDirectory }

        val audioExts = setOf("mp3", "opus", "ogg", "m4a", "flac", "wav", "aac")
        val videoExts = setOf("mp4", "mkv", "webm", "mov", "avi")
        val discovered = mutableListOf<MediaTrack>()
        val seenPaths = HashSet<String>()

        for (root in searchRoots) {
            runCatching {
                Files.walk(root.toPath(), 4).use { stream ->
                    stream
                        .filter { it.isRegularFile() }
                        .forEach { path ->
                            val ext = path.extension.lowercase()
                            val kind = when (ext) {
                                in audioExts -> MediaKind.AUDIO
                                in videoExts -> MediaKind.VIDEO
                                else -> null
                            } ?: return@forEach

                            val absPath = path.toAbsolutePath().toString()
                            if (!seenPaths.add(absPath)) return@forEach

                            val file = path.toFile()
                            val cleanTitle = file.nameWithoutExtension
                                .replace('_', ' ')
                                .ifBlank { file.name }
                            val id = "local_${absPath.hashCode().toUInt().toString(16)}"

                            val placeholderTrack = MediaTrack(
                                id = id,
                                sourceUrl = absPath,
                                title = cleanTitle,
                                artist = file.parentFile?.name ?: "Local Folder",
                                album = "Device Storage",
                                durationSeconds = 180,
                                thumbnailUrl = "",
                                kind = kind,
                                codecLabel = ext.uppercase(),
                                viewCountLabel = "${(file.length() / 1024L).coerceAtLeast(1)} KB",
                                mood = if (kind == MediaKind.VIDEO) "Local Video" else "Local Audio",
                                isLocal = true,
                                localFilePath = absPath,
                                isOfflineAvailable = true,
                                offlineFilePath = absPath,
                            )
                            discovered.add(
                                placeholderTrack.copy(
                                    ambientColors = AmbientPaletteExtractor.extractForTrack(placeholderTrack),
                                ),
                            )
                        }
                }
            }
        }
        discovered
    }
}
