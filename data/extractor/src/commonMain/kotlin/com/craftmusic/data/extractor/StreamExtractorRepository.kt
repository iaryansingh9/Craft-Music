package com.craftmusic.data.extractor

import com.craftmusic.core.model.ExtractedPlaylist
import com.craftmusic.core.model.MediaTrack
import com.craftmusic.core.model.SearchFilterTab
import com.craftmusic.core.model.StreamingSource
import com.craftmusic.core.model.TrackStreamsBundle

/**
 * Isolated extraction boundary so InnerTube, Mystify, NewPipeExtractor, and yt-dlp stay cleanly modularized.
 */
interface StreamExtractorRepository {
    fun prewarm() {}
    suspend fun getHomeFeed(): Result<List<MediaTrack>>
    suspend fun getHomeFeed(source: StreamingSource): Result<List<MediaTrack>> = getHomeFeed()
    suspend fun search(query: String, filter: SearchFilterTab = SearchFilterTab.ALL): Result<List<MediaTrack>>
    suspend fun search(
        query: String,
        filter: SearchFilterTab = SearchFilterTab.ALL,
        source: StreamingSource = StreamingSource.INNERTUBE,
    ): Result<List<MediaTrack>> = search(query, filter)

    suspend fun resolveStreams(videoIdOrUrl: String): Result<TrackStreamsBundle>
    suspend fun resolveTrackStreams(
        track: MediaTrack,
        source: StreamingSource = StreamingSource.INNERTUBE,
    ): Result<TrackStreamsBundle> = resolveStreams(track.sourceUrl.ifBlank { track.id })

    suspend fun getRadioQueue(
        track: MediaTrack,
        source: StreamingSource = StreamingSource.INNERTUBE,
    ): Result<List<MediaTrack>> = Result.success(emptyList())

    suspend fun extractPlaylist(playlistUrl: String): Result<ExtractedPlaylist>
    suspend fun hydrateVideoId(videoId: String): Result<MediaTrack>
    fun parseGoogleTakeoutCsv(csvContent: String): List<String>
}
