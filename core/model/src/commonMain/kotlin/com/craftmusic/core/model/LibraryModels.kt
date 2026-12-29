package com.craftmusic.core.model

import kotlinx.serialization.Serializable

enum class AppScreen {
    HOME,
    SEARCH,
    LOCAL,
    LIBRARY,
    DOWNLOADS,
    NOW_PLAYING,
    DESK_DOCK,
    SETTINGS,
    ABOUT,
}

enum class SearchFilterTab(val title: String) {
    ALL("All"),
    SONGS("Songs"),
    VIDEOS("Videos"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    PLAYLISTS("Playlists"),
}

enum class LocalMediaTab(val title: String) {
    AUDIO("Local Audio"),
    VIDEO("Local Videos"),
}

enum class LocalSortOrder(val title: String) {
    DATE("Date"),
    NAME("Name"),
    DURATION("Duration"),
}

@Serializable
enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    MUXING,
    PAUSED,
    COMPLETED,
    FAILED,
}

@Serializable
data class LocalPlaylist(
    val id: String,
    val name: String,
    val sourceLabel: String = "Custom Playlist",
    val trackIds: List<String> = emptyList(),
    val isPinnedLiked: Boolean = false,
    val createdAtMs: Long = 0L,
)

@Serializable
data class DownloadTask(
    val id: String,
    val trackId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String = "",
    val formatLabel: String,
    val isVideo: Boolean,
    val expectedSizeLabel: String,
    val progressPercent: Int = 0,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val storageDestination: StorageDestination = StorageDestination.APP_INTERNAL,
    val savedFilePath: String? = null,
    val primaryUrl: String? = null,
    val secondaryAudioUrl: String? = null,
)

@Serializable
data class DownloadPresetOption(
    val id: String,
    val title: String,
    val subtitle: String,
    val sizeEstimate: String,
    val isVideo: Boolean,
    val container: String,
)
