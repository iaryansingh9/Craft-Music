package com.craftmusic.desktop

import com.craftmusic.core.model.DownloadStatus
import com.craftmusic.core.model.DownloadTask
import com.craftmusic.core.model.MediaTrack
import com.craftmusic.core.model.StorageDestination
import com.craftmusic.platform.DownloadProgressEvent
import com.craftmusic.platform.OfflineDownloadManager
import com.craftmusic.platform.SampleAudioGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class DesktopDownloadManager : OfflineDownloadManager {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val pausedIds = ConcurrentHashMap.newKeySet<String>()
    private val cancelledIds = ConcurrentHashMap.newKeySet<String>()

    private fun resolveTargetDir(isVideo: Boolean, destination: StorageDestination): File {
        val home = File(System.getProperty("user.home").orEmpty())
        val dir = when (destination) {
            StorageDestination.APP_INTERNAL -> File(home, ".craftmusic/offline")
            StorageDestination.PUBLIC_FOLDER -> if (isVideo) {
                File(home, "Videos/CraftMusic")
            } else {
                File(home, "Music/CraftMusic")
            }
        }
        dir.mkdirs()
        return dir
    }

    private fun sanitizeFileName(raw: String): String =
        raw.replace(Regex("[^A-Za-z0-9._ -]"), "_").trim().take(64).ifBlank { "craft_track" }

    override fun enqueueDownload(
        task: DownloadTask,
        primaryStreamUrl: String,
        secondaryAudioStreamUrl: String?,
        destination: StorageDestination,
    ): Flow<DownloadProgressEvent> = flow {
        pausedIds.remove(task.id)
        cancelledIds.remove(task.id)

        val dir = resolveTargetDir(task.isVideo, destination)
        val ext = when {
            task.formatLabel.contains("opus", ignoreCase = true) -> "opus"
            task.formatLabel.contains("m4a", ignoreCase = true) -> "m4a"
            task.formatLabel.contains("mkv", ignoreCase = true) -> "mkv"
            task.formatLabel.contains("webm", ignoreCase = true) -> "webm"
            task.formatLabel.contains("mp4", ignoreCase = true) -> "mp4"
            else -> if (task.isVideo) "webm" else "opus"
        }
        val baseName = "${sanitizeFileName(task.title)}_${task.trackId.take(8)}"
        val targetFile = File(dir, "$baseName.$ext")

        if (primaryStreamUrl.startsWith("http://") || primaryStreamUrl.startsWith("https://")) {
            var failureReason: String? = null
            val streamSucceeded = runCatching {
                val ua = com.craftmusic.data.extractor.OkHttpNewPipeDownloader.streamUserAgentForUrl(primaryStreamUrl)
                val req = Request.Builder()
                    .url(primaryStreamUrl)
                    .header("User-Agent", ua)
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    val body = resp.body ?: error("Empty response body")
                    val contentLen = body.contentLength()
                    val tempVideo = if (!secondaryAudioStreamUrl.isNullOrBlank()) {
                        File(dir, "$baseName.part_primary")
                    } else {
                        targetFile
                    }

                    body.byteStream().use { input ->
                        FileOutputStream(tempVideo).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            var totalRead = 0L
                            var lastEmit = 0f
                            while (true) {
                                if (cancelledIds.contains(task.id)) {
                                    tempVideo.delete()
                                    emit(DownloadProgressEvent(task.id, 0f, DownloadStatus.FAILED, error = "Cancelled"))
                                    return@flow
                                }
                                while (pausedIds.contains(task.id)) {
                                    emit(DownloadProgressEvent(task.id, lastEmit, DownloadStatus.PAUSED))
                                    delay(350L)
                                    if (cancelledIds.contains(task.id)) {
                                        tempVideo.delete()
                                        emit(DownloadProgressEvent(task.id, 0f, DownloadStatus.FAILED, error = "Cancelled"))
                                        return@flow
                                    }
                                }
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                totalRead += read
                                val pct = if (contentLen > 0) {
                                    (totalRead.toFloat() / contentLen.toFloat()).coerceIn(0.02f, 0.90f)
                                } else {
                                    ((totalRead % 4_000_000L).toFloat() / 4_000_000f).coerceIn(0.1f, 0.85f)
                                }
                                if (pct - lastEmit >= 0.04f) {
                                    lastEmit = pct
                                    emit(DownloadProgressEvent(task.id, pct, DownloadStatus.DOWNLOADING))
                                }
                            }
                        }
                    }

                    if (!secondaryAudioStreamUrl.isNullOrBlank()) {
                        emit(DownloadProgressEvent(task.id, 0.92f, DownloadStatus.MUXING))
                        val tempAudio = File(dir, "$baseName.part_audio")
                        val audioOk = downloadToFile(secondaryAudioStreamUrl, tempAudio)
                        if (audioOk && tryMuxWithFfmpeg(tempVideo, tempAudio, targetFile)) {
                            tempVideo.delete()
                            tempAudio.delete()
                        } else {
                            tempAudio.delete()
                            tempVideo.renameTo(targetFile)
                        }
                    }
                    true
                }
            }.onFailure { err ->
                failureReason = err.message
            }.getOrDefault(false)

            if (streamSucceeded && targetFile.exists() && targetFile.length() > 0L) {
                emit(DownloadProgressEvent(task.id, 1f, DownloadStatus.COMPLETED, savedPath = targetFile.absolutePath))
                return@flow
            }

            // Desktop optional yt-dlp download fallback if installed on PATH
            if (tryDownloadWithYtDlp(task, targetFile)) {
                emit(DownloadProgressEvent(task.id, 1f, DownloadStatus.COMPLETED, savedPath = targetFile.absolutePath))
                return@flow
            }

            targetFile.delete()
            emit(
                DownloadProgressEvent(
                    taskId = task.id,
                    progress = 0f,
                    status = DownloadStatus.FAILED,
                    error = failureReason ?: "Desktop stream download failed",
                ),
            )
            return@flow
        }

        // Offline bundled demo generation ONLY for non-HTTP demo items
        val fallbackWav = File(dir, "$baseName.wav")
        for (step in listOf(0.25f, 0.55f, 0.85f)) {
            if (cancelledIds.contains(task.id)) {
                emit(DownloadProgressEvent(task.id, 0f, DownloadStatus.FAILED, error = "Cancelled"))
                return@flow
            }
            while (pausedIds.contains(task.id)) {
                emit(DownloadProgressEvent(task.id, step, DownloadStatus.PAUSED))
                delay(300L)
            }
            emit(DownloadProgressEvent(task.id, step, DownloadStatus.DOWNLOADING))
            delay(220L)
        }
        val demoTrack = MediaTrack(
            id = task.trackId,
            sourceUrl = "",
            title = task.title,
            artist = task.artist,
            durationSeconds = 20,
        )
        SampleAudioGenerator.writeWarmAmbientWav(fallbackWav, demoTrack, durationSec = 20)
        emit(DownloadProgressEvent(task.id, 1f, DownloadStatus.COMPLETED, savedPath = fallbackWav.absolutePath))
    }.flowOn(Dispatchers.IO)

    private fun findYtDlpExecutable(): String? {
        val names = listOf("yt-dlp", "yt-dlp.exe")
        for (dir in System.getenv("PATH").orEmpty().split(File.pathSeparator)) {
            for (name in names) {
                val f = File(dir, name)
                if (f.exists() && f.canExecute()) return f.absolutePath
            }
        }
        return null
    }

    private fun tryDownloadWithYtDlp(task: DownloadTask, targetFile: File): Boolean {
        val exe = findYtDlpExecutable() ?: return false
        if (task.trackId.length != 11) return false
        return runCatching {
            val formatArg = if (task.isVideo) "bestvideo[height<=1080]+bestaudio/best" else "bestaudio/best"
            val proc = ProcessBuilder(
                exe,
                "-f",
                formatArg,
                "-o",
                targetFile.absolutePath,
                "https://www.youtube.com/watch?v=${task.trackId}",
            ).redirectErrorStream(true).start()
            proc.waitFor(180, TimeUnit.SECONDS) && proc.exitValue() == 0 && targetFile.exists() && targetFile.length() > 0L
        }.getOrDefault(false)
    }

    private fun downloadToFile(url: String, out: File): Boolean = runCatching {
        val ua = com.craftmusic.data.extractor.OkHttpNewPipeDownloader.streamUserAgentForUrl(url)
        val req = Request.Builder().url(url).header("User-Agent", ua).build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return false
            val body = resp.body ?: return false
            body.byteStream().use { input ->
                FileOutputStream(out).use { output -> input.copyTo(output) }
            }
        }
        true
    }.getOrDefault(false)

    private fun tryMuxWithFfmpeg(videoFile: File, audioFile: File, outputFile: File): Boolean = runCatching {
        val proc = ProcessBuilder(
            "ffmpeg",
            "-y",
            "-i", videoFile.absolutePath,
            "-i", audioFile.absolutePath,
            "-c", "copy",
            outputFile.absolutePath,
        ).redirectErrorStream(true).start()
        proc.waitFor() == 0 && outputFile.exists() && outputFile.length() > 0L
    }.getOrDefault(false)

    override fun pauseDownload(taskId: String) {
        if (!pausedIds.add(taskId)) {
            pausedIds.remove(taskId)
        }
    }

    override fun cancelDownload(taskId: String) {
        cancelledIds.add(taskId)
        pausedIds.remove(taskId)
    }

    override fun deleteOfflineFile(filePath: String): Boolean {
        if (filePath.isBlank()) return false
        return runCatching { File(filePath).delete() }.getOrDefault(false)
    }

    override fun ensureSeededOfflineDemoFile(track: MediaTrack): String? {
        val dir = resolveTargetDir(isVideo = false, destination = StorageDestination.APP_INTERNAL)
        val file = File(dir, "seeded_${track.id}.wav")
        return runCatching {
            SampleAudioGenerator.writeWarmAmbientWav(file, track, durationSec = 20).absolutePath
        }.getOrNull()
    }

    override fun getDefaultDownloadRootDescription(destination: StorageDestination): String {
        val home = System.getProperty("user.home").orEmpty()
        return when (destination) {
            StorageDestination.APP_INTERNAL -> "$home/.craftmusic/offline (App Internal)"
            StorageDestination.PUBLIC_FOLDER -> "$home/Music/CraftMusic & Videos/CraftMusic"
        }
    }
}
