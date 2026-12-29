package com.craftmusic.data.extractor

import com.craftmusic.core.model.AmbientColors
import com.craftmusic.core.model.ExtractedPlaylist
import com.craftmusic.core.model.LyricLine
import com.craftmusic.core.model.MediaKind
import com.craftmusic.core.model.MediaTrack
import com.craftmusic.core.model.SearchFilterTab
import com.craftmusic.core.model.StreamCandidate
import com.craftmusic.core.model.TrackStreamsBundle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.kiosk.KioskInfo
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.VideoStream
import kotlin.math.abs

class NewPipeYouTubeExtractor(
    private val downloader: OkHttpNewPipeDownloader = OkHttpNewPipeDownloader(),
) : StreamExtractorRepository {

    init {
        ensureInitialized(downloader)
    }

    override suspend fun getHomeFeed(): Result<List<MediaTrack>> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInitialized(downloader)
            val service = ServiceList.YouTube
            val kioskUrl = runCatching {
                service.kioskList.defaultKioskExtractor.url
            }.getOrDefault("https://www.youtube.com/feed/trending")

            val kioskInfo = KioskInfo.getInfo(service, kioskUrl)
            kioskInfo.relatedItems
                .filterIsInstance<StreamInfoItem>()
                .take(24)
                .mapIndexed { idx, item -> item.toMediaTrack(MediaKind.AUDIO, idx) }
        }
    }

    override suspend fun search(
        query: String,
        filter: SearchFilterTab,
    ): Result<List<MediaTrack>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanedQuery = query.trim()
            if (cleanedQuery.isEmpty()) return@runCatching emptyList()
            ensureInitialized(downloader)

            val service = ServiceList.YouTube
            val contentFilters = when (filter) {
                SearchFilterTab.ALL -> emptyList()
                SearchFilterTab.SONGS -> listOf("music_songs")
                SearchFilterTab.VIDEOS -> listOf("videos")
                SearchFilterTab.ALBUMS -> listOf("music_albums")
                SearchFilterTab.ARTISTS -> listOf("music_artists")
                SearchFilterTab.PLAYLISTS -> listOf("playlists")
            }

            val qh = service.searchQHFactory.fromQuery(cleanedQuery, contentFilters, "")
            val searchInfo = SearchInfo.getInfo(service, qh)
            val defaultKind = if (filter == SearchFilterTab.VIDEOS) MediaKind.VIDEO else MediaKind.AUDIO

            searchInfo.relatedItems
                .filterIsInstance<StreamInfoItem>()
                .take(30)
                .mapIndexed { idx, item -> item.toMediaTrack(defaultKind, idx) }
        }
    }

    override suspend fun resolveStreams(videoIdOrUrl: String): Result<TrackStreamsBundle> =
        withContext(Dispatchers.IO) {
            runCatching {
                ensureInitialized(downloader)
                val targetUrl = normalizeVideoUrl(videoIdOrUrl)
                val info = StreamInfo.getInfo(ServiceList.YouTube, targetUrl)
                val trackId = extractVideoId(info.url).ifBlank { extractVideoId(targetUrl) }

                val audioCandidates = info.audioStreams
                    .mapNotNull { it.toStreamCandidate() }
                    .sortedWith(
                        compareByDescending<StreamCandidate> {
                            it.codec.contains("OPUS", ignoreCase = true)
                        }.thenByDescending { it.bitrateKbps }
                    )

                val progressiveVideoCandidates = info.videoStreams
                    .mapNotNull { it.toStreamCandidate(isVideoOnly = false) }
                val adaptiveVideoCandidates = info.videoOnlyStreams
                    .mapNotNull { it.toStreamCandidate(isVideoOnly = true) }

                val allVideoCandidates = (adaptiveVideoCandidates + progressiveVideoCandidates)
                    .sortedWith(
                        compareByDescending<StreamCandidate> { parseHeight(it.resolutionLabel) }
                            .thenByDescending {
                                it.codec.contains("AV1", ignoreCase = true) ||
                                    it.codec.contains("VP9", ignoreCase = true)
                            }
                            .thenByDescending { it.bitrateKbps }
                    )

                val bestAudio = audioCandidates.firstOrNull()
                val bestAdaptive720Or1080 = adaptiveVideoCandidates
                    .filter { parseHeight(it.resolutionLabel) in 360..1080 }
                    .sortedWith(
                        compareByDescending<StreamCandidate> {
                            val h = parseHeight(it.resolutionLabel)
                            h == 720 || h == 1080
                        }
                            .thenByDescending { parseHeight(it.resolutionLabel) }
                            .thenByDescending {
                                it.codec.contains("AV1", ignoreCase = true) ||
                                    it.codec.contains("VP9", ignoreCase = true)
                            }
                    )
                    .firstOrNull()
                val bestProgressive = progressiveVideoCandidates
                    .sortedByDescending { parseHeight(it.resolutionLabel) }
                    .firstOrNull()

                val chosenVideoUrl = bestProgressive?.url ?: bestAdaptive720Or1080?.url
                val pairedAudioUrl = if (bestProgressive == null && bestAdaptive720Or1080 != null) {
                    bestAudio?.url
                } else {
                    null
                }

                val track = MediaTrack(
                    id = trackId,
                    sourceUrl = info.url.ifBlank { targetUrl },
                    title = info.name.orEmpty().ifBlank { "Untitled Track" },
                    artist = info.uploaderName.orEmpty().ifBlank { "Unknown Artist" },
                    album = info.category.orEmpty().ifBlank { "YouTube" },
                    durationSeconds = info.duration.coerceAtLeast(0L).toInt(),
                    thumbnailUrl = pickBestThumbnail(info.thumbnails, trackId),
                    kind = MediaKind.AUDIO,
                    codecLabel = bestAudio?.codec ?: "OPUS",
                    viewCountLabel = formatViewCount(info.viewCount),
                    ambientColors = deriveAmbientPalette(trackId),
                    needsMetadataHydration = false,
                )

                TrackStreamsBundle(
                    track = track,
                    bestAudioUrl = bestAudio?.url,
                    bestVideoUrl = chosenVideoUrl,
                    pairedAudioForVideoUrl = pairedAudioUrl,
                    audioOptions = audioCandidates,
                    videoOptions = allVideoCandidates,
                    captions = emptyList<LyricLine>(),
                )
            }
        }

    override suspend fun extractPlaylist(playlistUrl: String): Result<ExtractedPlaylist> =
        withContext(Dispatchers.IO) {
            runCatching {
                ensureInitialized(downloader)
                val info = PlaylistInfo.getInfo(ServiceList.YouTube, playlistUrl.trim())
                val tracks = info.relatedItems
                    .filterIsInstance<StreamInfoItem>()
                    .mapIndexed { idx, item -> item.toMediaTrack(MediaKind.AUDIO, idx) }

                ExtractedPlaylist(
                    sourceUrl = playlistUrl.trim(),
                    title = info.name.orEmpty().ifBlank { "Imported YouTube Playlist" },
                    curator = info.uploaderName.orEmpty().ifBlank { "YouTube" },
                    tracks = tracks,
                )
            }
        }

    override suspend fun hydrateVideoId(videoId: String): Result<MediaTrack> =
        resolveStreams(videoId).map { it.track }

    override fun parseGoogleTakeoutCsv(csvContent: String): List<String> {
        val rawLines = csvContent
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
        if (rawLines.isEmpty()) return emptyList()

        val result = LinkedHashSet<String>()
        val headerCols = splitCsvRow(rawLines.first())
        val videoIdColumnIdx = headerCols.indexOfFirst { col ->
            val norm = col.trim().lowercase()
            norm == "video id" || norm == "video_id" || norm == "videoid"
        }

        val startIndex = if (videoIdColumnIdx >= 0 ||
            rawLines.first().lowercase().contains("playlist") ||
            rawLines.first().lowercase().contains("timestamp")
        ) {
            1
        } else {
            0
        }

        for (i in startIndex until rawLines.size) {
            val cols = splitCsvRow(rawLines[i])
            if (cols.isEmpty()) continue
            val candidate = if (videoIdColumnIdx in cols.indices) {
                cols[videoIdColumnIdx]
            } else {
                cols.first()
            }
            val extracted = extractVideoId(candidate)
            if (YOUTUBE_ID_REGEX.matches(extracted)) {
                result.add(extracted)
            }
        }
        return result.toList()
    }

    private fun StreamInfoItem.toMediaTrack(defaultKind: MediaKind, index: Int): MediaTrack {
        val vid = extractVideoId(url).ifBlank { "yt_$index" }
        return MediaTrack(
            id = vid,
            sourceUrl = url,
            title = name.orEmpty().ifBlank { "Untitled Track" },
            artist = uploaderName.orEmpty().ifBlank { "YouTube" },
            album = if (defaultKind == MediaKind.VIDEO) "YouTube Video" else "YouTube Music",
            durationSeconds = duration.coerceAtLeast(0L).toInt(),
            thumbnailUrl = pickBestThumbnail(thumbnails, vid),
            kind = defaultKind,
            codecLabel = if (defaultKind == MediaKind.VIDEO) "AV1 / VP9" else "OPUS",
            viewCountLabel = formatViewCount(viewCount),
            mood = if (defaultKind == MediaKind.VIDEO) "Video" else "Stream",
            ambientColors = deriveAmbientPalette(vid),
            needsMetadataHydration = false,
        )
    }

    private fun AudioStream.toStreamCandidate(): StreamCandidate? {
        val streamUrl = content.orEmpty()
        if (streamUrl.isBlank()) return null
        val fmt = format
        val codecName = when (fmt) {
            MediaFormat.WEBMA_OPUS -> "OPUS"
            MediaFormat.M4A -> "M4A"
            MediaFormat.MP3 -> "MP3"
            else -> fmt?.name ?: "AUDIO"
        }
        val ext = fmt?.suffix ?: if (codecName == "OPUS") "opus" else "m4a"
        val kbps = averageBitrate.coerceAtLeast(0)
        return StreamCandidate(
            url = streamUrl,
            formatId = fmt?.id?.toString() ?: codecName,
            formatLabel = "$codecName ($kbps kbps)",
            containerExtension = ext,
            codec = codecName,
            bitrateKbps = kbps,
            resolutionLabel = "",
            isVideo = false,
            isAdaptiveOnly = true,
            estimatedSizeBytes = 0L,
        )
    }

    private fun VideoStream.toStreamCandidate(isVideoOnly: Boolean): StreamCandidate? {
        val streamUrl = content.orEmpty()
        if (streamUrl.isBlank()) return null
        val fmt = format
        val rawCodec = codec.orEmpty().uppercase()
        val friendlyCodec = when {
            rawCodec.contains("AV01") || rawCodec.contains("AV1") -> "AV1"
            rawCodec.contains("VP9") || fmt == MediaFormat.WEBM -> "VP9"
            rawCodec.contains("AVC") || fmt == MediaFormat.MPEG_4 -> "H.264"
            else -> fmt?.name ?: "VIDEO"
        }
        val ext = fmt?.suffix ?: if (friendlyCodec == "H.264") "mp4" else "webm"
        val resLabel = resolution.orEmpty().ifBlank { "720p" }
        val kbps = bitrate.coerceAtLeast(0) / 1000
        return StreamCandidate(
            url = streamUrl,
            formatId = fmt?.id?.toString() ?: "${friendlyCodec}_$resLabel",
            formatLabel = "$resLabel • $friendlyCodec",
            containerExtension = ext,
            codec = friendlyCodec,
            bitrateKbps = kbps,
            resolutionLabel = resLabel,
            isVideo = true,
            isAdaptiveOnly = isVideoOnly,
            estimatedSizeBytes = 0L,
        )
    }

    private fun parseHeight(resolutionLabel: String): Int =
        resolutionLabel.takeWhile { it.isDigit() }.toIntOrNull() ?: 0

    private fun pickBestThumbnail(thumbnails: List<Image>?, videoId: String): String {
        val bestUrl = thumbnails
            ?.sortedByDescending { (it.width.coerceAtLeast(0)) * (it.height.coerceAtLeast(0)) }
            ?.firstOrNull { it.url.isNotBlank() }
            ?.url
        return bestUrl ?: if (YOUTUBE_ID_REGEX.matches(videoId)) {
            "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
        } else {
            ""
        }
    }

    companion object {
        private val YOUTUBE_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")
        private val WATCH_PARAM_REGEX = Regex("[?&]v=([A-Za-z0-9_-]{11})")
        private val SHORT_PATH_REGEX = Regex("(?:youtu\\.be/|shorts/|embed/|live/)([A-Za-z0-9_-]{11})")

        @Volatile
        private var newPipeInitialized = false

        private val initLock = Any()

        fun ensureInitialized(downloader: OkHttpNewPipeDownloader) {
            if (newPipeInitialized) return
            synchronized(initLock) {
                if (!newPipeInitialized) {
                    NewPipe.init(downloader, Localization.DEFAULT)
                    newPipeInitialized = true
                }
            }
        }

        fun normalizeVideoUrl(idOrUrl: String): String {
            val trimmed = idOrUrl.trim()
            return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                trimmed
            } else {
                val vid = extractVideoId(trimmed)
                "https://www.youtube.com/watch?v=$vid"
            }
        }

        fun extractVideoId(raw: String): String {
            val cleaned = raw.trim()
            if (YOUTUBE_ID_REGEX.matches(cleaned)) return cleaned
            WATCH_PARAM_REGEX.find(cleaned)?.groupValues?.getOrNull(1)?.let { return it }
            SHORT_PATH_REGEX.find(cleaned)?.groupValues?.getOrNull(1)?.let { return it }
            return cleaned.takeIf { it.isNotBlank() } ?: ""
        }

        fun splitCsvRow(line: String): List<String> {
            val cells = mutableListOf<String>()
            val sb = StringBuilder()
            var inQuotes = false
            var i = 0
            while (i < line.length) {
                val ch = line[i]
                when {
                    ch == '"' -> {
                        if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                            sb.append('"')
                            i++
                        } else {
                            inQuotes = !inQuotes
                        }
                    }
                    ch == ',' && !inQuotes -> {
                        cells.add(sb.toString().trim())
                        sb.clear()
                    }
                    else -> sb.append(ch)
                }
                i++
            }
            cells.add(sb.toString().trim())
            return cells
        }

        fun formatViewCount(count: Long): String {
            return when {
                count <= 0L -> ""
                count >= 1_000_000_000L -> "${(count / 100_000_000L) / 10.0}B plays"
                count >= 1_000_000L -> "${(count / 100_000L) / 10.0}M plays"
                count >= 1_000L -> "${count / 1_000L}K plays"
                else -> "$count plays"
            }
        }

        fun deriveAmbientPalette(seed: String): AmbientColors {
            val presets = listOf(
                AmbientColors(0xFFE04848, 0xFFF28B50, 0xFF340C0C),
                AmbientColors(0xFF4F6DF5, 0xFF2ED3B7, 0xFF0A1432),
                AmbientColors(0xFF9E5CF7, 0xFFEA5C98, 0xFF1F0D36),
                AmbientColors(0xFF3B9A6E, 0xFF8BE0B0, 0xFF0C2419),
                AmbientColors(0xFFD67D3E, 0xFFF6C26B, 0xFF2B180B),
                AmbientColors(0xFF1FA2B8, 0xFF7BE8D8, 0xFF08222B),
            )
            val idx = abs(seed.hashCode()) % presets.size
            return presets[idx]
        }
    }
}
