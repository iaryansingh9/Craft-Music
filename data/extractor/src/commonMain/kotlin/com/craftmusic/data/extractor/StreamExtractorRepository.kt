package com.craftmusic.data.extractor

import com.craftmusic.core.model.ExtractedPlaylist
import com.craftmusic.core.model.MediaTrack
import com.craftmusic.core.model.SearchFilterTab
import com.craftmusic.core.model.TrackStreamsBundle

/**
 * Isolated extraction boundary so updating NewPipeExtractor only touches :data:extractor.
 */
interface StreamExtractorRepository {
    suspend fun getHomeFeed(): Result<List<MediaTrack>>
    suspend fun search(query: String, filter: SearchFilterTab = SearchFilterTab.ALL): Result<List<MediaTrack>>
    suspend fun resolveStreams(videoIdOrUrl: String): Result<TrackStreamsBundle>
    suspend fun extractPlaylist(playlistUrl: String): Result<ExtractedPlaylist>
    suspend fun hydrateVideoId(videoId: String): Result<MediaTrack>
    fun parseGoogleTakeoutCsv(csvContent: String): List<String>
}
