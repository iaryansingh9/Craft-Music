package com.craftmusic.android

import android.content.ContentValues
import android.content.Context
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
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

class AndroidDownloadManager(
    private val context: Context,
) : OfflineDownloadManager {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val pausedIds = ConcurrentHashMap.newKeySet<String>()
    private val cancelledIds = ConcurrentHashMap.newKeySet<String>()

    private fun appInternalDir(): File {
        val dir = File(context.filesDir, "offline_media")
        dir.mkdirs()
        return dir
    }

    private fun sanitizeFileName(raw: String): String =
        raw.replace(Regex("[^A-Za-z0-9._ -]"), "_").trim().take(60).ifBlank { "craft_track" }

    override fun enqueueDownload(
        task: DownloadTask,
        primaryStreamUrl: String,
        secondaryAudioStreamUrl: String?,
        destination: StorageDestination,
    ): Flow<DownloadProgressEvent> = flow {
        pausedIds.remove(task.id)
        cancelledIds.remove(task.id)

        val internalDir = appInternalDir()
        val ext = when {
            task.formatLabel.contains("opus", ignoreCase = true) -> "opus"
            task.formatLabel.contains("m4a", ignoreCase = true) -> "m4a"
            task.formatLabel.contains("mkv", ignoreCase = true) -> "mkv"
            task.formatLabel.contains("webm", ignoreCase = true) -> "webm"
            task.formatLabel.contains("mp4", ignoreCase = true) -> "mp4"
            else -> if (task.isVideo) "mp4" else "opus"
        }
        val baseName = "${sanitizeFileName(task.title)}_${task.trackId.take(8)}"
        val stagingFile = File(internalDir, "$baseName.$ext")

        if (primaryStreamUrl.startsWith("http://") || primaryStreamUrl.startsWith("https://")) {
            var errorMessage: String? = null
            val ok = runCatching {
                val ua = com.craftmusic.data.extractor.OkHttpNewPipeDownloader.streamUserAgentForUrl(primaryStreamUrl)
                val req = Request.Builder().url(primaryStreamUrl).header("User-Agent", ua).build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    val body = resp.body ?: error("No response body")
                    val total = body.contentLength()
                    val tempPrimary = if (!secondaryAudioStreamUrl.isNullOrBlank()) {
                        File(internalDir, "$baseName.primary_part")
                    } else {
                        stagingFile
                    }

                    body.byteStream().use { input ->
                        FileOutputStream(tempPrimary).use { output ->
                            val buf = ByteArray(16 * 1024)
                            var readBytes = 0L
                            var lastPct = 0f
                            while (true) {
                                if (cancelledIds.contains(task.id)) {
                                    tempPrimary.delete()
                                    emit(DownloadProgressEvent(task.id, 0f, DownloadStatus.FAILED, error = "Cancelled"))
                                    return@flow
                                }
                                while (pausedIds.contains(task.id)) {
                                    emit(DownloadProgressEvent(task.id, lastPct, DownloadStatus.PAUSED))
                                    delay(350L)
                                }
                                val r = input.read(buf)
                                if (r == -1) break
                                output.write(buf, 0, r)
                                readBytes += r
                                val pct = if (total > 0) (readBytes.toFloat() / total).coerceIn(0.02f, 0.90f) else 0.5f
                                if (pct - lastPct >= 0.05f) {
                                    lastPct = pct
                                    emit(DownloadProgressEvent(task.id, pct, DownloadStatus.DOWNLOADING))
                                }
                            }
                        }
                    }

                    if (!secondaryAudioStreamUrl.isNullOrBlank()) {
                        emit(DownloadProgressEvent(task.id, 0.92f, DownloadStatus.MUXING))
                        val tempAudio = File(internalDir, "$baseName.audio_part")
                        val audioOk = downloadSimple(secondaryAudioStreamUrl, tempAudio)
                        if (!audioOk || !tryAndroidMuxer(tempPrimary, tempAudio, stagingFile)) {
                            tempPrimary.renameTo(stagingFile)
                        } else {
                            tempPrimary.delete()
                        }
                        tempAudio.delete()
                    }
                    true
                }
            }.onFailure { err ->
                errorMessage = err.message ?: "Download failed"
            }.getOrDefault(false)

            if (ok && stagingFile.exists() && stagingFile.length() > 0L) {
                val finalLocation = if (destination == StorageDestination.PUBLIC_FOLDER) {
                    exportToMediaStore(stagingFile, baseName, task.title, task.artist, ext, task.isVideo) ?: stagingFile.absolutePath
                } else {
                    stagingFile.absolutePath
                }
                emit(DownloadProgressEvent(task.id, 1f, DownloadStatus.COMPLETED, savedPath = finalLocation))
                return@flow
            } else {
                stagingFile.delete()
                emit(
                    DownloadProgressEvent(
                        taskId = task.id,
                        progress = 0f,
                        status = DownloadStatus.FAILED,
                        error = errorMessage ?: "Stream download failed — retry in another format",
                    ),
                )
                return@flow
            }
        }

        // Offline bundled demo generation ONLY for non-HTTP demo URLs
        for (pct in listOf(0.25f, 0.58f, 0.88f)) {
            if (cancelledIds.contains(task.id)) {
                emit(DownloadProgressEvent(task.id, 0f, DownloadStatus.FAILED, error = "Cancelled"))
                return@flow
            }
            while (pausedIds.contains(task.id)) {
                emit(DownloadProgressEvent(task.id, pct, DownloadStatus.PAUSED))
                delay(300L)
            }
            emit(DownloadProgressEvent(task.id, pct, DownloadStatus.DOWNLOADING))
            delay(200L)
        }
        val wavFile = File(internalDir, "$baseName.wav")
        SampleAudioGenerator.writeWarmAmbientWav(
            wavFile,
            MediaTrack(
                id = task.trackId,
                sourceUrl = "",
                title = task.title,
                artist = task.artist,
                durationSeconds = 20,
            ),
            durationSec = 20,
        )
        val savedPath = if (destination == StorageDestination.PUBLIC_FOLDER) {
            exportToMediaStore(wavFile, baseName, task.title, task.artist, "wav", isVideo = false) ?: wavFile.absolutePath
        } else {
            wavFile.absolutePath
        }
        emit(DownloadProgressEvent(task.id, 1f, DownloadStatus.COMPLETED, savedPath = savedPath))
    }.flowOn(Dispatchers.IO)

    private fun downloadSimple(url: String, out: File): Boolean = runCatching {
        val ua = com.craftmusic.data.extractor.OkHttpNewPipeDownloader.streamUserAgentForUrl(url)
        val req = Request.Builder().url(url).header("User-Agent", ua).build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return false
            resp.body?.byteStream()?.use { inp ->
                FileOutputStream(out).use { o -> inp.copyTo(o) }
            } ?: return false
        }
        true
    }.getOrDefault(false)

    private fun tryAndroidMuxer(videoFile: File, audioFile: File, outFile: File): Boolean = runCatching {
        // Android MediaMuxer cleanly combines compatible H.264/AAC or VP9/Opus WEBM tracks
        val vExt = android.media.MediaExtractor().apply { setDataSource(videoFile.absolutePath) }
        val aExt = android.media.MediaExtractor().apply { setDataSource(audioFile.absolutePath) }
        val formatFlag = if (outFile.extension.equals("webm", ignoreCase = true) &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP
        ) {
            MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM
        } else {
            MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4
        }
        val muxer = MediaMuxer(outFile.absolutePath, formatFlag)
        var vOutTrack = -1
        for (i in 0 until vExt.trackCount) {
            val fmt = vExt.getTrackFormat(i)
            if (fmt.getString(android.media.MediaFormat.KEY_MIME)?.startsWith("video/") == true) {
                vExt.selectTrack(i)
                vOutTrack = muxer.addTrack(fmt)
                break
            }
        }
        var aOutTrack = -1
        for (i in 0 until aExt.trackCount) {
            val fmt = aExt.getTrackFormat(i)
            if (fmt.getString(android.media.MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                aExt.selectTrack(i)
                aOutTrack = muxer.addTrack(fmt)
                break
            }
        }
        if (vOutTrack < 0 && aOutTrack < 0) {
            muxer.release()
            vExt.release()
            aExt.release()
            return false
        }
        muxer.start()
        val buf = java.nio.ByteBuffer.allocate(512 * 1024)
        val info = android.media.MediaCodec.BufferInfo()

        fun copyTrack(ext: android.media.MediaExtractor, trackIdx: Int) {
            if (trackIdx < 0) return
            while (true) {
                val sampleSize = ext.readSampleData(buf, 0)
                if (sampleSize < 0) break
                info.offset = 0
                info.size = sampleSize
                info.presentationTimeUs = ext.sampleTime
                info.flags = ext.sampleFlags
                muxer.writeSampleData(trackIdx, buf, info)
                ext.advance()
            }
        }

        copyTrack(vExt, vOutTrack)
        copyTrack(aExt, aOutTrack)
        muxer.stop()
        muxer.release()
        vExt.release()
        aExt.release()
        outFile.exists() && outFile.length() > 0L
    }.getOrDefault(false)

    private fun exportToMediaStore(
        sourceFile: File,
        fileBaseName: String,
        trackTitle: String,
        artist: String,
        ext: String,
        isVideo: Boolean,
    ): String? =
        runCatching {
            val resolver = context.contentResolver
            val mime = when (ext.lowercase()) {
                "opus" -> "audio/opus"
                "m4a" -> "audio/mp4"
                "wav" -> "audio/wav"
                "webm" -> if (isVideo) "video/webm" else "audio/webm"
                "mkv" -> "video/x-matroska"
                else -> if (isVideo) "video/mp4" else "audio/mpeg"
            }
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                if (isVideo) MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                else MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                else MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            }
            val relPath = if (isVideo) {
                "${Environment.DIRECTORY_MOVIES}/CraftMusic"
            } else {
                "${Environment.DIRECTORY_MUSIC}/CraftMusic"
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, "$fileBaseName.$ext")
                put(MediaStore.MediaColumns.TITLE, trackTitle)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                if (!isVideo) {
                    put(MediaStore.Audio.Media.ARTIST, artist)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(collection, values) ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { inp -> inp.copyTo(out) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            sourceFile.delete()
            uri.toString()
        }.getOrNull()

    override fun pauseDownload(taskId: String) {
        if (!pausedIds.add(taskId)) pausedIds.remove(taskId)
    }

    override fun cancelDownload(taskId: String) {
        cancelledIds.add(taskId)
        pausedIds.remove(taskId)
    }

    override fun deleteOfflineFile(filePath: String): Boolean {
        if (filePath.isBlank()) return false
        return runCatching {
            if (filePath.startsWith("content://")) {
                context.contentResolver.delete(Uri.parse(filePath), null, null) > 0
            } else {
                File(filePath).delete()
            }
        }.getOrDefault(false)
    }

    override fun ensureSeededOfflineDemoFile(track: MediaTrack): String? {
        val file = File(appInternalDir(), "seeded_${track.id}.wav")
        return runCatching {
            SampleAudioGenerator.writeWarmAmbientWav(file, track, durationSec = 20).absolutePath
        }.getOrNull()
    }

    override fun getDefaultDownloadRootDescription(destination: StorageDestination): String =
        when (destination) {
            StorageDestination.APP_INTERNAL -> "App Internal Private Storage"
            StorageDestination.PUBLIC_FOLDER -> "Music/CraftMusic & Movies/CraftMusic"
        }
}
