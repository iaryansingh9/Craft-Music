package com.craftmusic.android

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import com.craftmusic.core.model.MediaKind
import com.craftmusic.core.model.MediaTrack
import com.craftmusic.platform.LocalMediaScanner
import com.craftmusic.ui.theme.AmbientPaletteExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AndroidLocalMediaScanner(
    private val context: Context,
) : LocalMediaScanner {

    override suspend fun scanDeviceMedia(): List<MediaTrack> = withContext(Dispatchers.IO) {
        val found = mutableListOf<MediaTrack>()
        found += scanAudio()
        found += scanVideo()
        found
    }

    private fun scanAudio(): List<MediaTrack> {
        val list = mutableListOf<MediaTrack>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.SIZE,
        )
        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.DURATION} > 8000",
                null,
                "${MediaStore.Audio.Media.DATE_ADDED} DESC",
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)

                while (cursor.moveToNext()) {
                    val mediaId = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(collection, mediaId).toString()
                    val title = cursor.getString(titleCol).orEmpty().ifBlank { "Local Audio" }
                    val artist = cursor.getString(artistCol).orEmpty().ifBlank { "Unknown Artist" }
                    val album = cursor.getString(albumCol).orEmpty().ifBlank { "Device Storage" }
                    val durationSec = (cursor.getLong(durationCol) / 1000L).coerceAtLeast(1L).toInt()
                    val mime = cursor.getString(mimeCol).orEmpty()
                    val kb = (cursor.getLong(sizeCol) / 1024L).coerceAtLeast(1L)
                    val track = MediaTrack(
                        id = "ms_aud_$mediaId",
                        sourceUrl = contentUri,
                        title = title,
                        artist = artist,
                        album = album,
                        durationSeconds = durationSec,
                        thumbnailUrl = "",
                        kind = MediaKind.AUDIO,
                        codecLabel = mime.substringAfter('/').uppercase().ifBlank { "AUDIO" },
                        viewCountLabel = "$kb KB",
                        mood = "Local Audio",
                        isLocal = true,
                        localFilePath = contentUri,
                        isOfflineAvailable = true,
                        offlineFilePath = contentUri,
                    )
                    list.add(track.copy(ambientColors = AmbientPaletteExtractor.extractForTrack(track)))
                }
            }
        }
        return list
    }

    private fun scanVideo(): List<MediaTrack> {
        val list = mutableListOf<MediaTrack>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.TITLE,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.SIZE,
        )
        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                null,
                null,
                "${MediaStore.Video.Media.DATE_ADDED} DESC",
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)

                while (cursor.moveToNext()) {
                    val mediaId = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(collection, mediaId).toString()
                    val title = cursor.getString(titleCol).orEmpty().ifBlank { "Local Video" }
                    val durationSec = (cursor.getLong(durationCol) / 1000L).coerceAtLeast(1L).toInt()
                    val mime = cursor.getString(mimeCol).orEmpty()
                    val mb = (cursor.getLong(sizeCol) / (1024L * 1024L)).coerceAtLeast(1L)
                    val track = MediaTrack(
                        id = "ms_vid_$mediaId",
                        sourceUrl = contentUri,
                        title = title,
                        artist = "Local Video",
                        album = "Device Videos",
                        durationSeconds = durationSec,
                        thumbnailUrl = "",
                        kind = MediaKind.VIDEO,
                        codecLabel = mime.substringAfter('/').uppercase().ifBlank { "VIDEO" },
                        viewCountLabel = "$mb MB",
                        mood = "Local Video",
                        isLocal = true,
                        localFilePath = contentUri,
                        isOfflineAvailable = true,
                        offlineFilePath = contentUri,
                    )
                    list.add(track.copy(ambientColors = AmbientPaletteExtractor.extractForTrack(track)))
                }
            }
        }
        return list
    }
}
