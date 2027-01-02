package com.craftmusic.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class MediaKind { AUDIO, VIDEO }

@Serializable
enum class PlaybackMode { AUDIO, VIDEO }

@Serializable
data class LyricLine(
    val timeSeconds: Int,
    val text: String,
)

@Serializable
data class AmbientColors(
    val dominantArgb: Long,
    val vibrantArgb: Long,
    val darkArgb: Long,
)

@Serializable
data class MediaTrack(
    val id: String,
    val sourceUrl: String,
    val title: String,
    val artist: String,
    val album: String = "Single",
    val durationSeconds: Int,
    val thumbnailUrl: String = "",
    val kind: MediaKind = MediaKind.AUDIO,
    val codecLabel: String = "OPUS 160k",
    val viewCountLabel: String = "",
    val mood: String = "All",
    val ambientColors: AmbientColors = AmbientColors(
        dominantArgb = 0xFF3B82F6,
        vibrantArgb = 0xFF93C5FD,
        darkArgb = 0xFF0A192F,
    ),
    val lyrics: List<LyricLine> = emptyList(),
    val isLiked: Boolean = false,
    val isLocal: Boolean = false,
    val localFilePath: String? = null,
    val isOfflineAvailable: Boolean = false,
    val offlineFilePath: String? = null,
    val needsMetadataHydration: Boolean = false,
) {
    val isPlayableOffline: Boolean
        get() = isLocal || !localFilePath.isNullOrBlank() || isOfflineAvailable || !offlineFilePath.isNullOrBlank()
}

@Serializable
data class StreamCandidate(
    val url: String,
    val formatId: String,
    val formatLabel: String,
    val containerExtension: String,
    val codec: String,
    val bitrateKbps: Int,
    val resolutionLabel: String = "",
    val isVideo: Boolean,
    val isAdaptiveOnly: Boolean = false,
    val estimatedSizeBytes: Long = 0L,
)

@Serializable
data class TrackStreamsBundle(
    val track: MediaTrack,
    val bestAudioUrl: String?,
    val bestVideoUrl: String?,
    val pairedAudioForVideoUrl: String?,
    val fallbackAudioUrl: String? = null,
    val fallbackVideoUrl: String? = null,
    val audioOptions: List<StreamCandidate>,
    val videoOptions: List<StreamCandidate>,
    val captions: List<LyricLine> = emptyList(),
    val relatedTracks: List<MediaTrack> = emptyList(),
)

@Serializable
data class ExtractedPlaylist(
    val sourceUrl: String,
    val title: String,
    val curator: String = "InnerTube",
    val tracks: List<MediaTrack>,
)
