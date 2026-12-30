package com.craftmusic.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.craftmusic.core.database.DatabaseDriverFactory
import com.craftmusic.core.model.DownloadStatus
import com.craftmusic.core.model.DownloadTask
import com.craftmusic.core.model.MediaKind
import com.craftmusic.core.model.MediaTrack
import com.craftmusic.core.model.PlaybackMode
import com.craftmusic.core.model.PreferredAudioCodec
import com.craftmusic.core.model.PreferredVideoCodec
import com.craftmusic.core.model.StorageDestination
import com.craftmusic.core.model.TrackStreamsBundle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

data class PlaybackEngineState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionSeconds: Int = 0,
    val durationSeconds: Int = 0,
    val playbackMode: PlaybackMode = PlaybackMode.AUDIO,
    val activeSourceDescription: String = "",
    val errorMessage: String? = null,
    val hasActiveVideoSurface: Boolean = false,
)

interface PlatformMediaController {
    val state: StateFlow<PlaybackEngineState>

    fun playStream(
        track: MediaTrack,
        streamUrl: String,
        pairedAudioUrl: String? = null,
        mode: PlaybackMode,
    )

    fun playLocalOrOffline(
        track: MediaTrack,
        filePath: String,
        mode: PlaybackMode,
    )

    fun pause()
    fun resume()
    fun seekTo(seconds: Int)
    fun switchPlaybackMode(mode: PlaybackMode)
    fun stop()
    fun release()
}

interface LocalMediaScanner {
    suspend fun scanDeviceMedia(): List<MediaTrack>
}

data class DownloadProgressEvent(
    val taskId: String,
    val progress: Float,
    val status: DownloadStatus,
    val savedPath: String? = null,
    val error: String? = null,
)

interface OfflineDownloadManager {
    fun enqueueDownload(
        task: DownloadTask,
        primaryStreamUrl: String,
        secondaryAudioStreamUrl: String? = null,
        destination: StorageDestination,
    ): Flow<DownloadProgressEvent>

    fun pauseDownload(taskId: String)
    fun cancelDownload(taskId: String)
    fun deleteOfflineFile(filePath: String): Boolean
    fun ensureSeededOfflineDemoFile(track: MediaTrack): String?
    fun getDefaultDownloadRootDescription(destination: StorageDestination): String
}

interface PlatformSystemHooks {
    val platformName: String
    val supportsKeepScreenOn: Boolean

    fun setKeepScreenAwake(enabled: Boolean)
    fun updateSystemMediaSession(
        track: MediaTrack,
        isPlaying: Boolean,
        positionSeconds: Int,
        durationSeconds: Int,
    )

    suspend fun pickCsvFileContent(): String?
    suspend fun pickLocalMediaFolder(): String?
    fun shareTrackLink(title: String, url: String)
    fun openExternalUrl(url: String)
}

interface CraftPlatformBundle {
    val driverFactory: DatabaseDriverFactory
    val mediaController: PlatformMediaController
    val localScanner: LocalMediaScanner
    val downloadManager: OfflineDownloadManager
    val systemHooks: PlatformSystemHooks

    @Composable
    fun VideoPlayerSurface(
        track: MediaTrack?,
        isVideoMode: Boolean,
        modifier: Modifier,
    )

    @Composable
    fun CraftBrandIcon(modifier: Modifier)
}

expect fun createCraftPlatformBundle(platformContext: Any? = null): CraftPlatformBundle
