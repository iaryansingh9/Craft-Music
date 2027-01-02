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
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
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
import org.schabi.newpipe.extractor.stream.StreamType
import org.schabi.newpipe.extractor.stream.VideoStream
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

private data class CachedStreamEntry(
    val bundle: TrackStreamsBundle,
    val fetchedAtMs: Long,
)

class NewPipeYouTubeExtractor(
    private val downloader: OkHttpNewPipeDownloader = OkHttpNewPipeDownloader(),
) : StreamExtractorRepository {

    private val streamCache = ConcurrentHashMap<String, CachedStreamEntry>()
    private val lyricsCache = ConcurrentHashMap<String, List<LyricLine>>()
    private val jsonParser = Json { ignoreUnknownKeys = true; isLenient = true }

    override fun prewarm() {
        runCatching { ensureInitialized(downloader) }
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
                .filter { it.duration > 0 && it.streamType != StreamType.LIVE_STREAM }
                .take(24)
                .mapIndexed { idx, item -> item.toMediaTrack(MediaKind.AUDIO, idx) }
        }
    }

    private val innerTube = InnerTubeMusicClient()

    override suspend fun getHomeFeed(
        source: com.craftmusic.core.model.StreamingSource,
    ): Result<List<MediaTrack>> = withContext(Dispatchers.IO) {
        runCatching {
            when (source) {
                com.craftmusic.core.model.StreamingSource.MYSTIFY -> {
                    val queries = listOf(
                        "trending english hits",
                        "arijit singh top songs",
                        "synthwave chill mix",
                    )
                    val combined = LinkedHashMap<String, MediaTrack>()
                    coroutineScope {
                        val jobs = queries.map { q ->
                            async { searchSaavnTracks(q, limit = 8) }
                        }
                        for (job in jobs) {
                            job.await().forEach { tr -> combined.putIfAbsent(tr.id, tr) }
                        }
                    }
                    if (combined.size < 8) {
                        innerTube.fetchHomeFeed(limit = 16).forEach { tr -> combined.putIfAbsent(tr.id, tr) }
                    }
                    combined.values.take(22)
                }

                com.craftmusic.core.model.StreamingSource.INNERTUBE -> {
                    val itHome = innerTube.fetchHomeFeed(limit = 22)
                    if (itHome.size >= 8) {
                        itHome
                    } else {
                        val legacy = getHomeFeed().getOrDefault(emptyList())
                        (itHome + legacy).distinctBy { it.id }.take(22)
                    }
                }
            }
        }
    }

    override suspend fun search(
        query: String,
        filter: SearchFilterTab,
    ): Result<List<MediaTrack>> = search(
        query = query,
        filter = filter,
        source = com.craftmusic.core.model.StreamingSource.INNERTUBE,
    )

    override suspend fun search(
        query: String,
        filter: SearchFilterTab,
        source: com.craftmusic.core.model.StreamingSource,
    ): Result<List<MediaTrack>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanedQuery = query.trim()
            if (cleanedQuery.isEmpty()) return@runCatching emptyList()
            ensureInitialized(downloader)

            if (source == com.craftmusic.core.model.StreamingSource.MYSTIFY &&
                filter != SearchFilterTab.VIDEOS &&
                filter != SearchFilterTab.PLAYLISTS
            ) {
                val fastMusic = searchSaavnTracks(cleanedQuery, limit = 18)
                if (fastMusic.size >= 6) return@runCatching fastMusic
                val supplement = innerTube.search(cleanedQuery, filter, limit = 12)
                return@runCatching (fastMusic + supplement).distinctBy { it.id }
            }

            // Primary: Fast InnerTube WEB_REMIX / WEB search
            val innerTubeResults = innerTube.search(cleanedQuery, filter, limit = 24)
            if (innerTubeResults.size >= 6) {
                return@runCatching innerTubeResults
            }

            // Secondary fallback: NewPipe Extractor
            val service = ServiceList.YouTube
            val contentFilters = when (filter) {
                SearchFilterTab.ALL -> emptyList()
                SearchFilterTab.SONGS -> listOf("music_songs")
                SearchFilterTab.VIDEOS -> listOf("videos")
                SearchFilterTab.ALBUMS -> listOf("music_albums")
                SearchFilterTab.ARTISTS -> listOf("music_artists")
                SearchFilterTab.PLAYLISTS -> listOf("playlists")
            }

            val defaultKind = if (filter == SearchFilterTab.VIDEOS) MediaKind.VIDEO else MediaKind.AUDIO
            val ytResults = runCatching {
                val qh = service.searchQHFactory.fromQuery(cleanedQuery, contentFilters, "")
                val searchInfo = SearchInfo.getInfo(service, qh)
                searchInfo.relatedItems
                    .filterIsInstance<StreamInfoItem>()
                    .filter { it.duration > 0 && it.streamType != StreamType.LIVE_STREAM }
                    .take(24)
                    .mapIndexed { idx, item -> item.toMediaTrack(defaultKind, idx) }
            }.getOrDefault(emptyList())

            val merged = (innerTubeResults + ytResults).distinctBy { it.id }
            val needsFastRescue = filter != SearchFilterTab.VIDEOS &&
                filter != SearchFilterTab.PLAYLISTS &&
                merged.size < 6
            if (needsFastRescue) {
                val fastMusic = searchSaavnTracks(cleanedQuery, limit = 10)
                (merged + fastMusic).distinctBy { it.id }
            } else {
                merged
            }
        }
    }

    override suspend fun getRadioQueue(
        track: MediaTrack,
        source: com.craftmusic.core.model.StreamingSource,
    ): Result<List<MediaTrack>> = withContext(Dispatchers.IO) {
        runCatching {
            val seedCore = InnerTubeMusicClient.normalizeTitleStatic(track.title)
            val radioItems = if (track.id.startsWith(SAAVN_PREFIX) || source == com.craftmusic.core.model.StreamingSource.MYSTIFY) {
                val artistQuery = track.artist
                    .split(",", "&")
                    .firstOrNull()
                    ?.trim()
                    ?.takeIf { it.isNotBlank() && !it.equals("Unknown Artist", true) }
                    ?: "trending mix"
                val mixBatch = searchSaavnTracks("$artistQuery mix", limit = 16)
                val ytRadio = if (!track.id.startsWith(SAAVN_PREFIX)) {
                    innerTube.fetchRadioQueue(track.id, track.title, limit = 16)
                } else emptyList()
                (mixBatch + ytRadio)
            } else {
                innerTube.fetchRadioQueue(track.id, track.title, limit = 24)
            }

            val seenIds = HashSet<String>().apply { add(track.id) }
            val seenTitles = HashSet<String>().apply { if (seedCore.isNotBlank()) add(seedCore) }
            val filtered = mutableListOf<MediaTrack>()
            for (candidate in radioItems) {
                if (!seenIds.add(candidate.id)) continue
                val core = InnerTubeMusicClient.normalizeTitleStatic(candidate.title)
                if (core.isNotBlank() && !seenTitles.add(core)) continue
                filtered.add(candidate)
            }

            if (filtered.isEmpty()) {
                // Final diverse discovery fallback if Radio returned nothing
                getHomeFeed(source).getOrDefault(emptyList())
                    .filter { it.id != track.id && InnerTubeMusicClient.normalizeTitleStatic(it.title) != seedCore }
            } else {
                filtered
            }
        }
    }

    override suspend fun resolveStreams(videoIdOrUrl: String): Result<TrackStreamsBundle> =
        resolveTrackStreamsInternal(
            trackHint = null,
            videoIdOrUrl = videoIdOrUrl,
            source = com.craftmusic.core.model.StreamingSource.INNERTUBE,
        )

    override suspend fun resolveTrackStreams(
        track: MediaTrack,
        source: com.craftmusic.core.model.StreamingSource,
    ): Result<TrackStreamsBundle> =
        resolveTrackStreamsInternal(
            trackHint = track,
            videoIdOrUrl = track.sourceUrl.ifBlank { track.id },
            source = source,
        )

    private suspend fun resolveTrackStreamsInternal(
        trackHint: MediaTrack?,
        videoIdOrUrl: String,
        source: com.craftmusic.core.model.StreamingSource = com.craftmusic.core.model.StreamingSource.INNERTUBE,
    ): Result<TrackStreamsBundle> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInitialized(downloader)
            val cleanInput = videoIdOrUrl.trim()
            val cacheKey = trackHint?.id?.takeIf { it.isNotBlank() }
                ?: extractVideoId(cleanInput).ifBlank { cleanInput }
            val scopedCacheKey = "${source.name}:$cacheKey"

            val cached = streamCache[scopedCacheKey] ?: streamCache[cacheKey]
            if (cached != null && (System.currentTimeMillis() - cached.fetchedAtMs) < CACHE_TTL_MS) {
                return@runCatching cached.bundle
            }

            // Direct fast-path for Mystify/Saavn CDN music tracks
            if (cacheKey.startsWith(SAAVN_PREFIX) || cleanInput.startsWith(SAAVN_PREFIX)) {
                val saavnId = cacheKey.removePrefix(SAAVN_PREFIX)
                val saavnBundle = fetchSaavnSongById(saavnId, trackHint)
                    ?: error("Music CDN stream unavailable")
                streamCache[saavnBundle.track.id] = CachedStreamEntry(saavnBundle, System.currentTimeMillis())
                streamCache[scopedCacheKey] = CachedStreamEntry(saavnBundle, System.currentTimeMillis())
                return@runCatching saavnBundle
            }

            val targetUrl = normalizeVideoUrl(cleanInput)
            val ytId = extractVideoId(targetUrl).ifBlank { cacheKey }

            coroutineScope {
                val ytDeferred = async {
                    runCatching {
                        innerTube.resolveStreams(ytId, trackHint)
                            ?: resolveViaNewPipe(targetUrl, ytId, trackHint)
                    }
                }
                val saavnFallbackDeferred = async {
                    val q = buildSearchQueryFromHint(trackHint)
                    if (q.isNotBlank()) {
                        withTimeoutOrNull(2800L) { fetchFirstSaavnAudio(q) }
                    } else null
                }
                val lyricsDeferred = async {
                    val title = trackHint?.title.orEmpty()
                    val artist = trackHint?.artist.orEmpty()
                    val synced = if (title.isNotBlank() && !title.startsWith("YouTube Track")) {
                        withTimeoutOrNull(2400L) { fetchSyncedLyrics(title, artist, trackHint?.durationSeconds ?: 0) }
                            ?: emptyList()
                    } else emptyList()
                    if (synced.isNotEmpty()) {
                        synced
                    } else {
                        withTimeoutOrNull(2200L) { innerTube.fetchLyrics(ytId) } ?: emptyList()
                    }
                }

                val ytRawResult = ytDeferred.await()
                val saavnFallback = saavnFallbackDeferred.await()
                val prefetchedLyrics = lyricsDeferred.await()

                val ytResult = ytRawResult.map { rawBundle ->
                    if (source == com.craftmusic.core.model.StreamingSource.MYSTIFY &&
                        saavnFallback != null &&
                        trackHint?.kind != MediaKind.VIDEO
                    ) {
                        rawBundle.copy(
                            bestAudioUrl = saavnFallback.url,
                            audioOptions = listOf(saavnFallback) + rawBundle.audioOptions.filterNot { it.url == saavnFallback.url },
                        )
                    } else {
                        rawBundle
                    }
                }

                val ytBundle = ytResult.getOrNull()
                if (ytBundle != null && (!ytBundle.bestAudioUrl.isNullOrBlank() || !ytBundle.bestVideoUrl.isNullOrBlank())) {
                    val finalLyrics = when {
                        ytBundle.captions.isNotEmpty() -> ytBundle.captions
                        prefetchedLyrics.isNotEmpty() -> prefetchedLyrics
                        ytBundle.track.lyrics.isNotEmpty() -> ytBundle.track.lyrics
                        else -> fetchSyncedLyrics(
                            ytBundle.track.title,
                            ytBundle.track.artist,
                            ytBundle.track.durationSeconds,
                        )
                    }
                    val audioFallbacks = ytBundle.audioOptions.toMutableList()
                    if (saavnFallback != null) {
                        audioFallbacks.add(saavnFallback)
                    }
                    val enrichedTrack = ytBundle.track.copy(
                        lyrics = finalLyrics.ifEmpty { ytBundle.track.lyrics },
                    )
                    val finalBundle = ytBundle.copy(
                        track = enrichedTrack,
                        fallbackAudioUrl = saavnFallback?.url ?: ytBundle.fallbackAudioUrl,
                        audioOptions = audioFallbacks.distinctBy { it.url },
                        captions = finalLyrics,
                    )
                    streamCache[ytBundle.track.id] = CachedStreamEntry(finalBundle, System.currentTimeMillis())
                    return@coroutineScope finalBundle
                }

                // Fallback rescue via Saavn fast audio CDN if YouTube extractor blocked/throttled
                val fallbackQuery = buildSearchQueryFromHint(trackHint).ifBlank { ytId }
                val rescueBundle = searchSaavnTracks(fallbackQuery, limit = 1)
                    .firstOrNull()
                    ?.let { rescuedTrack -> streamCache[rescuedTrack.id]?.bundle }
                    ?: saavnFallback?.let { cand ->
                        val fallbackTrack = (trackHint ?: MediaTrack(
                            id = ytId,
                            sourceUrl = targetUrl,
                            title = ytId,
                            artist = "Craft Music",
                            durationSeconds = 0,
                        )).copy(
                            codecLabel = cand.codec,
                            lyrics = prefetchedLyrics.ifEmpty { trackHint?.lyrics.orEmpty() },
                        )
                        TrackStreamsBundle(
                            track = fallbackTrack,
                            bestAudioUrl = cand.url,
                            bestVideoUrl = null,
                            pairedAudioForVideoUrl = null,
                            fallbackAudioUrl = cand.url,
                            audioOptions = listOf(cand),
                            videoOptions = emptyList(),
                            captions = prefetchedLyrics,
                        )
                    }

                if (rescueBundle != null) {
                    val patched = rescueBundle.copy(
                        track = (trackHint ?: rescueBundle.track).copy(
                            codecLabel = rescueBundle.audioOptions.firstOrNull()?.codec ?: "AAC 320k",
                            lyrics = prefetchedLyrics.ifEmpty { rescueBundle.track.lyrics },
                        ),
                        captions = prefetchedLyrics.ifEmpty { rescueBundle.captions },
                    )
                    streamCache[ytId] = CachedStreamEntry(patched, System.currentTimeMillis())
                    return@coroutineScope patched
                }

                throw ytResult.exceptionOrNull() ?: IllegalStateException("No playable stream found for $ytId")
            }
        }
    }

    private fun resolveViaNewPipe(
        targetUrl: String,
        fallbackId: String,
        trackHint: MediaTrack?,
    ): TrackStreamsBundle {
        val info = StreamInfo.getInfo(ServiceList.YouTube, targetUrl)
        val trackId = extractVideoId(info.url).ifBlank { fallbackId }

        val audioCandidates = info.audioStreams
            .mapNotNull { it.toStreamCandidate() }
            .sortedWith(
                compareByDescending<StreamCandidate> {
                    it.codec.contains("M4A", ignoreCase = true) || it.codec.contains("OPUS", ignoreCase = true)
                }.thenByDescending { it.bitrateKbps }
            )

        val m4aFallbackAudio = audioCandidates.firstOrNull {
            it.codec.contains("M4A", ignoreCase = true)
        } ?: audioCandidates.firstOrNull()

        val progressiveVideoCandidates = info.videoStreams
            .mapNotNull { it.toStreamCandidate(isVideoOnly = false) }
        val adaptiveVideoCandidates = info.videoOnlyStreams
            .mapNotNull { it.toStreamCandidate(isVideoOnly = true) }

        val allVideoCandidates = (progressiveVideoCandidates + adaptiveVideoCandidates)
            .distinctBy { "${it.resolutionLabel}_${it.codec}_${it.isAdaptiveOnly}" }
            .sortedWith(
                compareByDescending<StreamCandidate> { !it.isAdaptiveOnly }
                    .thenByDescending { parseHeight(it.resolutionLabel) }
                    .thenByDescending {
                        it.codec.contains("H.264", ignoreCase = true) ||
                            it.codec.contains("VP9", ignoreCase = true)
                    }
                    .thenByDescending { it.bitrateKbps }
            )

        val hlsFallback = info.hlsUrl?.takeIf { it.isNotBlank() }
        val bestAudio = audioCandidates.firstOrNull()

        // Prefer single-connection progressive MP4 (fast 0-stall start + clean seek) or HLS before dual-socket adaptive DASH
        val bestProgressive = progressiveVideoCandidates
            .filter { parseHeight(it.resolutionLabel) in 360..1080 }
            .sortedByDescending { parseHeight(it.resolutionLabel) }
            .firstOrNull()

        val bestHardwareAdaptiveVideo = adaptiveVideoCandidates
            .filter { parseHeight(it.resolutionLabel) in 360..1080 }
            .sortedWith(
                compareByDescending<StreamCandidate> { parseHeight(it.resolutionLabel) == 720 }
                    .thenByDescending { parseHeight(it.resolutionLabel) in 480..1080 }
                    .thenByDescending {
                        it.codec.contains("H.264", ignoreCase = true) ||
                            it.codec.contains("VP9", ignoreCase = true)
                    }
                    .thenByDescending { parseHeight(it.resolutionLabel) }
            )
            .firstOrNull()

        val chosenVideoUrl = bestProgressive?.url ?: hlsFallback ?: bestHardwareAdaptiveVideo?.url
        val pairedAudioUrl = if (chosenVideoUrl == bestHardwareAdaptiveVideo?.url) bestAudio?.url else null
        val fallbackVideoUrl = hlsFallback
            ?: progressiveVideoCandidates.firstOrNull { it.url != chosenVideoUrl }?.url
            ?: bestHardwareAdaptiveVideo?.url

        val relatedList = info.relatedItems
            .filterIsInstance<StreamInfoItem>()
            .filter { it.duration > 0 && it.streamType != StreamType.LIVE_STREAM }
            .take(10)
            .mapIndexed { idx, item -> item.toMediaTrack(MediaKind.AUDIO, idx) }

        val track = MediaTrack(
            id = trackId,
            sourceUrl = info.url.ifBlank { targetUrl },
            title = info.name.orEmpty().ifBlank { trackHint?.title.orEmpty().ifBlank { "Untitled Track" } },
            artist = info.uploaderName.orEmpty().ifBlank { trackHint?.artist.orEmpty().ifBlank { "Unknown Artist" } },
            album = info.category.orEmpty().ifBlank { "YouTube" },
            durationSeconds = info.duration.coerceAtLeast(0L).toInt(),
            thumbnailUrl = pickBestThumbnail(info.thumbnails, trackId),
            kind = trackHint?.kind ?: MediaKind.AUDIO,
            codecLabel = bestAudio?.codec ?: "OPUS",
            viewCountLabel = formatViewCount(info.viewCount),
            ambientColors = deriveAmbientPalette(trackId),
            lyrics = trackHint?.lyrics.orEmpty(),
            needsMetadataHydration = false,
        )

        return TrackStreamsBundle(
            track = track,
            bestAudioUrl = bestAudio?.url ?: bestProgressive?.url ?: hlsFallback,
            bestVideoUrl = chosenVideoUrl,
            pairedAudioForVideoUrl = pairedAudioUrl,
            fallbackAudioUrl = m4aFallbackAudio?.url ?: bestProgressive?.url ?: hlsFallback,
            fallbackVideoUrl = fallbackVideoUrl,
            audioOptions = audioCandidates,
            videoOptions = allVideoCandidates,
            captions = emptyList(),
            relatedTracks = relatedList,
        )
    }

    private fun buildSearchQueryFromHint(trackHint: MediaTrack?): String {
        val t = trackHint?.title.orEmpty()
            .replace(Regex("\\([^)]*\\)|\\[[^]]*]"), "")
            .replace("Official Video", "", ignoreCase = true)
            .replace("Lyrical", "", ignoreCase = true)
            .trim()
        if (t.isBlank() || t.startsWith("YouTube Track")) return ""
        val a = trackHint?.artist.orEmpty()
            .replace("Unknown Artist", "", ignoreCase = true)
            .replace("YouTube", "", ignoreCase = true)
            .trim()
        return "$t $a".trim().take(72)
    }

    private fun searchSaavnTracks(query: String, limit: Int): List<MediaTrack> = runCatching {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val req = Request.Builder()
            .url("https://saavn.sumit.co/api/search/songs?query=$encoded&limit=$limit")
            .header("User-Agent", "CraftMusic/1.0")
            .build()
        OkHttpNewPipeDownloader.sharedOkHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val body = resp.body?.string().orEmpty()
            val root = jsonParser.parseToJsonElement(body).jsonObject
            val results = root["data"]?.jsonObject?.get("results")?.jsonArray ?: return emptyList()
            results.mapNotNull { el ->
                val obj = el.jsonObject
                parseSaavnSongObject(obj)
            }
        }
    }.getOrDefault(emptyList())

    private fun fetchFirstSaavnAudio(query: String): StreamCandidate? = runCatching {
        searchSaavnTracks(query, limit = 1)
            .firstOrNull()
            ?.let { tr -> streamCache[tr.id]?.bundle?.audioOptions?.firstOrNull() }
    }.getOrNull()

    private fun fetchSaavnSongById(saavnId: String, hint: MediaTrack?): TrackStreamsBundle? = runCatching {
        val req = Request.Builder()
            .url("https://saavn.sumit.co/api/songs/$saavnId")
            .header("User-Agent", "CraftMusic/1.0")
            .build()
        OkHttpNewPipeDownloader.sharedOkHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val body = resp.body?.string().orEmpty()
            val root = jsonParser.parseToJsonElement(body).jsonObject
            val arr = root["data"]?.jsonArray ?: return null
            val obj = arr.firstOrNull()?.jsonObject ?: return null
            parseSaavnSongObject(obj, existingHint = hint)
            streamCache["$SAAVN_PREFIX$saavnId"]?.bundle
        }
    }.getOrNull()

    private fun parseSaavnSongObject(obj: JsonObject, existingHint: MediaTrack? = null): MediaTrack? {
        val rawId = obj["id"]?.jsonPrimitive?.contentOrNull ?: return null
        val dlArr = obj["downloadUrl"]?.jsonArray ?: return null
        val candidates = dlArr.mapNotNull { item ->
            val dObj = item.jsonObject
            val url = dObj["url"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val qStr = dObj["quality"]?.jsonPrimitive?.contentOrNull ?: "160kbps"
            val kbps = qStr.takeWhile { it.isDigit() }.toIntOrNull() ?: 160
            StreamCandidate(
                url = url,
                formatId = "aac_$kbps",
                formatLabel = "AAC ($kbps kbps)",
                containerExtension = "m4a",
                codec = "AAC",
                bitrateKbps = kbps,
                resolutionLabel = "",
                isVideo = false,
                isAdaptiveOnly = false,
            )
        }.sortedByDescending { it.bitrateKbps }

        if (candidates.isEmpty()) return null
        val trackId = "$SAAVN_PREFIX$rawId"
        val title = cleanHtmlEntities(obj["name"]?.jsonPrimitive?.contentOrNull ?: existingHint?.title ?: "Audio Track")
        val primaryArtists = obj["artists"]?.jsonObject?.get("primary")?.jsonArray
            ?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.contentOrNull }
            ?.joinToString(", ")
            .orEmpty()
            .ifBlank { obj["label"]?.jsonPrimitive?.contentOrNull ?: existingHint?.artist ?: "Craft Music" }
        val thumb = obj["image"]?.jsonArray
            ?.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
            ?: existingHint?.thumbnailUrl.orEmpty()
        val albumName = obj["album"]?.jsonObject?.get("name")?.jsonPrimitive?.contentOrNull ?: "Music Stream"
        val dur = obj["duration"]?.jsonPrimitive?.intOrNull ?: existingHint?.durationSeconds ?: 210

        val track = MediaTrack(
            id = trackId,
            sourceUrl = trackId,
            title = title,
            artist = cleanHtmlEntities(primaryArtists),
            album = cleanHtmlEntities(albumName),
            durationSeconds = dur.coerceAtLeast(15),
            thumbnailUrl = thumb,
            kind = MediaKind.AUDIO,
            codecLabel = "AAC 320k",
            viewCountLabel = "HD Audio",
            mood = "Stream",
            ambientColors = deriveAmbientPalette(trackId),
            needsMetadataHydration = false,
        )
        val bundle = TrackStreamsBundle(
            track = track,
            bestAudioUrl = candidates.first().url,
            bestVideoUrl = null,
            pairedAudioForVideoUrl = null,
            fallbackAudioUrl = candidates.getOrNull(1)?.url ?: candidates.first().url,
            fallbackVideoUrl = null,
            audioOptions = candidates,
            videoOptions = emptyList(),
        )
        streamCache[trackId] = CachedStreamEntry(bundle, System.currentTimeMillis())
        return track
    }

    private fun fetchSyncedLyrics(title: String, artist: String, durationSec: Int): List<LyricLine> {
        val cleanTitle = title.replace(Regex("\\([^)]*\\)|\\[[^]]*]"), "").trim()
        if (cleanTitle.length < 2) return emptyList()
        val key = "${cleanTitle.lowercase()}_${artist.lowercase()}"
        lyricsCache[key]?.let { return it }

        val parsed = runCatching {
            val encodedQ = URLEncoder.encode(
                if (artist.isNotBlank() && !artist.equals("Unknown Artist", true)) "$cleanTitle $artist" else cleanTitle,
                "UTF-8",
            )
            val req = Request.Builder()
                .url("https://lrclib.net/api/search?q=$encodedQ")
                .header("User-Agent", "CraftMusic/1.0")
                .build()
            OkHttpNewPipeDownloader.sharedOkHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val arr = jsonParser.parseToJsonElement(resp.body?.string().orEmpty()).jsonArray
                val bestMatch = arr.firstOrNull { el ->
                    !el.jsonObject["syncedLyrics"]?.jsonPrimitive?.contentOrNull.isNullOrBlank()
                } ?: arr.firstOrNull() ?: return emptyList()
                val obj = bestMatch.jsonObject
                val synced = obj["syncedLyrics"]?.jsonPrimitive?.contentOrNull
                val plain = obj["plainLyrics"]?.jsonPrimitive?.contentOrNull
                when {
                    !synced.isNullOrBlank() -> parseLrcLines(synced)
                    !plain.isNullOrBlank() -> parsePlainLines(plain, durationSec)
                    else -> emptyList()
                }
            }
        }.getOrDefault(emptyList())

        if (parsed.isNotEmpty()) {
            lyricsCache[key] = parsed
        }
        return parsed
    }

    private fun parseLrcLines(lrc: String): List<LyricLine> {
        val regex = Regex("\\[(\\d{1,2}):(\\d{2})(?:\\.\\d{1,3})?\\](.*)")
        return lrc.lineSequence().mapNotNull { line ->
            val m = regex.find(line.trim()) ?: return@mapNotNull null
            val min = m.groupValues[1].toIntOrNull() ?: 0
            val sec = m.groupValues[2].toIntOrNull() ?: 0
            val text = m.groupValues[3].trim()
            if (text.isBlank()) null else LyricLine(min * 60 + sec, text)
        }.toList()
    }

    private fun parsePlainLines(plain: String, totalSec: Int): List<LyricLine> {
        val nonBlank = plain.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.take(40).toList()
        if (nonBlank.isEmpty()) return emptyList()
        val span = if (totalSec > 30) totalSec else nonBlank.size * 5
        val step = (span / nonBlank.size).coerceAtLeast(3)
        return nonBlank.mapIndexed { idx, txt -> LyricLine(idx * step, txt) }
    }

    private fun cleanHtmlEntities(text: String): String =
        text.replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#039;", "'")
            .replace("&apos;", "'")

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
            artist = uploaderName.orEmpty().ifBlank { "Creator" },
            album = if (defaultKind == MediaKind.VIDEO) "InnerTube Video" else "InnerTube",
            durationSeconds = duration.coerceAtLeast(0L).toInt(),
            thumbnailUrl = pickBestThumbnail(thumbnails, vid),
            kind = defaultKind,
            codecLabel = if (defaultKind == MediaKind.VIDEO) "MP4 / VP9" else "OPUS",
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
        private const val CACHE_TTL_MS = 20L * 60L * 1000L
        private const val SAAVN_PREFIX = "saavn_"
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
