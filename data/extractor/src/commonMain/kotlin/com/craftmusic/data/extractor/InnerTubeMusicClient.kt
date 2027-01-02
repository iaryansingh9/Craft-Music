package com.craftmusic.data.extractor

import com.craftmusic.core.model.LyricLine
import com.craftmusic.core.model.MediaKind
import com.craftmusic.core.model.MediaTrack
import com.craftmusic.core.model.SearchFilterTab
import com.craftmusic.core.model.StreamCandidate
import com.craftmusic.core.model.TrackStreamsBundle
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Direct keyless InnerTube client using:
 * - WEB_REMIX (`music.youtube.com/youtubei/v1/browse`, `search`, `next`) for Home, Search, Radio Up Next Queue, and Lyrics
 * - ANDROID_VR (`1.60.19`) / ANDROID_MUSIC (`7.29.52`) / desktop `yt-dlp` for fast stream URL resolution
 */
internal class InnerTubeMusicClient {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    fun fetchHomeFeed(limit: Int = 22): List<MediaTrack> = runCatching {
        val out = LinkedHashMap<String, MediaTrack>()

        // 1. Primary: FEmusic_home shelves
        val homePayload = buildJsonObject {
            put("context", webRemixContext())
            put("browseId", "FEmusic_home")
        }
        postInnerTube(MUSIC_HOST, "browse", homePayload, OkHttpNewPipeDownloader.DEFAULT_USER_AGENT)?.let { root ->
            extractTracksFromTree(root, defaultKind = MediaKind.AUDIO).forEach { track ->
                out.putIfAbsent(track.id, track)
            }
        }

        // 2. Supplement with crisp music hits if FEmusic_home mostly returned unplayable mix cards
        if (out.size < 12) {
            val trendingSongs = search(
                query = "global trending songs hits",
                filter = SearchFilterTab.SONGS,
                limit = limit,
            )
            trendingSongs.forEach { tr ->
                if (out.size < limit) out.putIfAbsent(tr.id, tr)
            }
        }

        deduplicateByCoreTitle(out.values.toList()).take(limit)
    }.getOrDefault(emptyList())

    fun search(
        query: String,
        filter: SearchFilterTab,
        limit: Int = 24,
    ): List<MediaTrack> = runCatching {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return emptyList()

        val collected = LinkedHashMap<String, MediaTrack>()

        if (filter == SearchFilterTab.VIDEOS) {
            // Query YouTube WEB search for dedicated music videos + remixes
            val webPayload = buildJsonObject {
                put("context", webContext())
                put("query", cleanQuery)
            }
            postInnerTube(WEB_HOST, "search", webPayload, OkHttpNewPipeDownloader.DEFAULT_USER_AGENT)?.let { root ->
                extractWebVideoRenderers(root).forEach { tr ->
                    if (collected.size < limit) collected.putIfAbsent(tr.id, tr)
                }
            }
        }

        // Query WEB_REMIX search (omitting invalid encoded params so InnerTube always returns items)
        val musicPayload = buildJsonObject {
            put("context", webRemixContext())
            put("query", cleanQuery)
            if (filter == SearchFilterTab.SONGS) {
                put("params", PARAMS_SONGS)
            } else if (filter == SearchFilterTab.VIDEOS) {
                put("params", PARAMS_VIDEOS)
            }
        }

        val defaultKind = if (filter == SearchFilterTab.VIDEOS) MediaKind.VIDEO else MediaKind.AUDIO
        val remixed = postInnerTube(MUSIC_HOST, "search", musicPayload, OkHttpNewPipeDownloader.DEFAULT_USER_AGENT)
            ?.let { extractTracksFromTree(it, defaultKind) }
            .orEmpty()

        // If filtered params yielded 0 items, retry cleanly without params
        val finalRemix = if (remixed.isEmpty() && (filter == SearchFilterTab.SONGS || filter == SearchFilterTab.VIDEOS)) {
            val fallbackPayload = buildJsonObject {
                put("context", webRemixContext())
                put("query", cleanQuery)
            }
            postInnerTube(MUSIC_HOST, "search", fallbackPayload, OkHttpNewPipeDownloader.DEFAULT_USER_AGENT)
                ?.let { extractTracksFromTree(it, defaultKind) }
                .orEmpty()
        } else {
            remixed
        }

        finalRemix.forEach { tr ->
            if (collected.size < limit) collected.putIfAbsent(tr.id, tr)
        }

        deduplicateByCoreTitle(collected.values.toList()).take(limit)
    }.getOrDefault(emptyList())

    /**
     * Fetches the InnerTube Radio / Up Next queue (`RDAMVM<videoId>`) so clicking Next plays
     * distinct, genuinely related tracks rather than looping duplicate uploads from raw search results.
     */
    fun fetchRadioQueue(
        seedVideoId: String,
        seedTitle: String = "",
        limit: Int = 24,
    ): List<MediaTrack> = runCatching {
        val cleanId = NewPipeYouTubeExtractor.extractVideoId(seedVideoId).ifBlank { seedVideoId.trim() }
        if (cleanId.isBlank() || cleanId.startsWith("saavn_") || cleanId.startsWith("local_")) {
            return emptyList()
        }

        val payload = buildJsonObject {
            put("context", webRemixContext())
            put("videoId", cleanId)
            put("playlistId", "RDAMVM$cleanId")
            put("isAudioOnly", true)
        }

        val root = postInnerTube(MUSIC_HOST, "next", payload, OkHttpNewPipeDownloader.DEFAULT_USER_AGENT)
            ?: return emptyList()

        val rawItems = extractPlaylistPanelTracks(root)
        val seenIds = HashSet<String>().apply { add(cleanId) }
        val seenCoreTitles = HashSet<String>()
        val normalizedSeed = normalizeCoreTitle(seedTitle)
        if (normalizedSeed.isNotBlank()) seenCoreTitles.add(normalizedSeed)

        val out = ArrayList<MediaTrack>(limit)
        for (item in rawItems) {
            if (out.size >= limit) break
            if (!seenIds.add(item.id)) continue
            val core = normalizeCoreTitle(item.title)
            if (core.isNotBlank() && !seenCoreTitles.add(core)) continue
            out.add(item)
        }
        out
    }.getOrDefault(emptyList())

    fun fetchLyrics(videoId: String): List<LyricLine> = runCatching<List<LyricLine>> {
        val cleanId = NewPipeYouTubeExtractor.extractVideoId(videoId)
        if (cleanId.isBlank()) return emptyList()

        val nextPayload = buildJsonObject {
            put("context", webRemixContext())
            put("videoId", cleanId)
        }
        val nextRoot = postInnerTube(MUSIC_HOST, "next", nextPayload, OkHttpNewPipeDownloader.DEFAULT_USER_AGENT)
            ?: return emptyList()

        val tabs = nextRoot["contents"]?.jsonObject
            ?.get("singleColumnMusicWatchNextResultsRenderer")?.jsonObject
            ?.get("tabbedRenderer")?.jsonObject
            ?.get("watchNextTabbedResultsRenderer")?.jsonObject
            ?.get("tabs")?.jsonArray
            ?: return emptyList()

        var lyricsBrowseId: String? = null
        for (tabEl in tabs) {
            val tr = tabEl.jsonObject["tabRenderer"]?.jsonObject ?: continue
            val title = tr["title"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val browseEp = tr["endpoint"]?.jsonObject?.get("browseEndpoint")?.jsonObject ?: continue
            val bid = browseEp["browseId"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val pageType = browseEp["browseEndpointContextSupportedConfigs"]?.jsonObject
                ?.get("browseEndpointContextMusicConfig")?.jsonObject
                ?.get("pageType")?.jsonPrimitive?.contentOrNull.orEmpty()
            if (bid.isNotBlank() && (title.equals("Lyrics", ignoreCase = true) || pageType.contains("LYRICS"))) {
                lyricsBrowseId = bid
                break
            }
        }
        val resolvedBrowseId = lyricsBrowseId ?: return emptyList()

        val lyricsPayload = buildJsonObject {
            put("context", webRemixContext())
            put("browseId", resolvedBrowseId)
        }
        val lyricsRoot = postInnerTube(MUSIC_HOST, "browse", lyricsPayload, OkHttpNewPipeDownloader.DEFAULT_USER_AGENT)
            ?: return emptyList()

        val sections = lyricsRoot["contents"]?.jsonObject
            ?.get("sectionListRenderer")?.jsonObject
            ?.get("contents")?.jsonArray
            ?: return emptyList()

        // Try synced timedLyricsRenderer first
        for (sec in sections) {
            val timed = sec.jsonObject["timedLyricsRenderer"]?.jsonObject
                ?: sec.jsonObject["elementRenderer"]?.jsonObject
            val timedData = timed?.get("timedLyricsData")?.jsonArray
            if (timedData != null && timedData.isNotEmpty()) {
                val lines = timedData.mapNotNull { entry ->
                    val obj = entry.jsonObject
                    val txt = obj["lyricLine"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    val startMs = obj["cueRange"]?.jsonObject?.get("startTimeMilliseconds")?.jsonPrimitive?.longOrNull ?: 0L
                    if (txt.isBlank()) null else LyricLine((startMs / 1000L).toInt().coerceAtLeast(0), txt)
                }
                if (lines.isNotEmpty()) return lines
            }
        }

        // Fall back to plain musicDescriptionShelfRenderer lyrics lines
        for (sec in sections) {
            val shelf = sec.jsonObject["musicDescriptionShelfRenderer"]?.jsonObject ?: continue
            val rawText = runsText(shelf["description"]?.jsonObject).trim()
            if (rawText.isNotBlank()) {
                val splitLines = rawText.lines()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                if (splitLines.isNotEmpty()) {
                    return splitLines.mapIndexed { idx, line ->
                        LyricLine(idx * 4, line)
                    }
                }
            }
        }

        emptyList<LyricLine>()
    }.getOrDefault(emptyList())

    fun resolveStreams(
        videoId: String,
        trackHint: MediaTrack?,
        includeDesktopYtDlpFallback: Boolean = true,
    ): TrackStreamsBundle? {
        val cleanId = NewPipeYouTubeExtractor.extractVideoId(videoId)
        if (cleanId.isBlank()) return null

        // 1. Primary InnerTube ANDROID_VR (1.60.19) — fast, clean direct URLs
        resolveWithPlayerClient(
            videoId = cleanId,
            clientContext = androidVrContext(),
            userAgent = OkHttpNewPipeDownloader.ANDROID_VR_STREAM_USER_AGENT,
            trackHint = trackHint,
        )?.let { return it }

        // 2. Secondary InnerTube ANDROID_MUSIC (7.29.52)
        resolveWithPlayerClient(
            videoId = cleanId,
            clientContext = androidMusicContext(),
            userAgent = OkHttpNewPipeDownloader.ANDROID_MUSIC_STREAM_USER_AGENT,
            trackHint = trackHint,
        )?.let { return it }

        // 3. Desktop helper: yt-dlp (if binary is present on Windows/Linux PATH)
        if (includeDesktopYtDlpFallback && isDesktopJvm()) {
            resolveWithYtDlp(cleanId, trackHint)?.let { return it }
        }

        return null
    }

    private fun resolveWithPlayerClient(
        videoId: String,
        clientContext: JsonObject,
        userAgent: String,
        trackHint: MediaTrack?,
    ): TrackStreamsBundle? = runCatching {
        val payload = buildJsonObject {
            put("context", clientContext)
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
        }
        val root = postInnerTube(API_HOST, "player", payload, userAgent) ?: return null
        val playability = root["playabilityStatus"]?.jsonObject?.get("status")?.jsonPrimitive?.contentOrNull.orEmpty()
        if (!playability.equals("OK", ignoreCase = true) && root["streamingData"] == null) {
            return null
        }

        val streamingData = root["streamingData"]?.jsonObject ?: return null
        val adaptive = streamingData["adaptiveFormats"]?.jsonArray.orEmpty()
        val progressive = streamingData["formats"]?.jsonArray.orEmpty()

        val videoDetails = root["videoDetails"]?.jsonObject
        val title = videoDetails?.get("title")?.jsonPrimitive?.contentOrNull
            ?.ifBlank { trackHint?.title }
            ?: trackHint?.title
            ?: "Music Track"
        val artist = videoDetails?.get("author")?.jsonPrimitive?.contentOrNull
            ?.removeSuffix(" - Topic")
            ?.ifBlank { trackHint?.artist }
            ?: trackHint?.artist
            ?: "Craft Music"
        val durationSec = videoDetails?.get("lengthSeconds")?.jsonPrimitive?.intOrNull
            ?: trackHint?.durationSeconds
            ?: 210
        val thumb = videoDetails?.get("thumbnail")?.jsonObject?.get("thumbnails")?.jsonArray
            ?.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
            ?: trackHint?.thumbnailUrl
            ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

        val audioOptions = mutableListOf<StreamCandidate>()
        val videoOptions = mutableListOf<StreamCandidate>()

        for (el in adaptive) {
            val f = el.jsonObject
            val url = f["url"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: continue
            val mime = f["mimeType"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val bitrateBps = f["bitrate"]?.jsonPrimitive?.intOrNull ?: 128_000
            val kbps = (bitrateBps / 1000).coerceAtLeast(32)
            val itag = f["itag"]?.jsonPrimitive?.intOrNull?.toString() ?: "0"

            if (mime.startsWith("audio/")) {
                val isOpus = mime.contains("opus", ignoreCase = true) || mime.contains("webm", ignoreCase = true)
                val codec = if (isOpus) "opus" else "aac"
                val ext = if (isOpus) "webm" else "m4a"
                audioOptions.add(
                    StreamCandidate(
                        url = url,
                        formatId = "it_${codec}_$itag",
                        formatLabel = "${if (isOpus) "Opus" else "M4A"} (${kbps}kbps)",
                        containerExtension = ext,
                        codec = codec,
                        bitrateKbps = kbps,
                        resolutionLabel = "",
                        isVideo = false,
                        isAdaptiveOnly = true,
                    ),
                )
            } else if (mime.startsWith("video/")) {
                val height = f["height"]?.jsonPrimitive?.intOrNull ?: 360
                if (height > 1080) continue
                val res = f["qualityLabel"]?.jsonPrimitive?.contentOrNull?.ifBlank { "${height}p" } ?: "${height}p"
                val codec = when {
                    mime.contains("av01", ignoreCase = true) -> "av1"
                    mime.contains("vp9", ignoreCase = true) || mime.contains("vp09", ignoreCase = true) -> "vp9"
                    else -> "h264"
                }
                val ext = if (codec == "vp9" || mime.contains("webm", ignoreCase = true)) "webm" else "mp4"
                videoOptions.add(
                    StreamCandidate(
                        url = url,
                        formatId = "it_${codec}_${res}_$itag",
                        formatLabel = "$res • ${codec.uppercase()}",
                        containerExtension = ext,
                        codec = codec,
                        bitrateKbps = kbps,
                        resolutionLabel = res,
                        isVideo = true,
                        isAdaptiveOnly = true,
                    ),
                )
            }
        }

        for (el in progressive) {
            val f = el.jsonObject
            val url = f["url"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: continue
            val mime = f["mimeType"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val height = f["height"]?.jsonPrimitive?.intOrNull ?: 360
            val res = f["qualityLabel"]?.jsonPrimitive?.contentOrNull?.ifBlank { "${height}p" } ?: "${height}p"
            val kbps = ((f["bitrate"]?.jsonPrimitive?.intOrNull ?: 500_000) / 1000).coerceAtLeast(120)
            val itag = f["itag"]?.jsonPrimitive?.intOrNull?.toString() ?: "18"
            videoOptions.add(
                StreamCandidate(
                    url = url,
                    formatId = "it_prog_${res}_$itag",
                    formatLabel = "$res • MP4 (Direct)",
                    containerExtension = if (mime.contains("webm")) "webm" else "mp4",
                    codec = "h264",
                    bitrateKbps = kbps,
                    resolutionLabel = res,
                    isVideo = true,
                    isAdaptiveOnly = false,
                ),
            )
        }

        if (audioOptions.isEmpty() && videoOptions.isEmpty()) return null

        val sortedAudio = audioOptions.sortedWith(
            compareByDescending<StreamCandidate> { it.codec.equals("opus", ignoreCase = true) }
                .thenByDescending { it.bitrateKbps },
        )
        val sortedVideo = videoOptions.sortedWith(
            compareByDescending<StreamCandidate> { parseResolutionHeight(it.resolutionLabel) }
                .thenByDescending { codecRank(it.codec) }
                .thenByDescending { it.bitrateKbps },
        )

        val bestAudio = sortedAudio.firstOrNull()?.url ?: sortedVideo.firstOrNull { !it.isAdaptiveOnly }?.url
        val bestVideoCand = sortedVideo.firstOrNull { parseResolutionHeight(it.resolutionLabel) in 480..1080 }
            ?: sortedVideo.firstOrNull()
        val pairedAudio = sortedAudio.firstOrNull { cand ->
            val vCodec = bestVideoCand?.codec?.lowercase().orEmpty()
            if (vCodec == "vp9") cand.codec.equals("opus", true) else cand.codec.equals("aac", true)
        }?.url ?: bestAudio

        val track = MediaTrack(
            id = trackHint?.id?.ifBlank { videoId } ?: videoId,
            sourceUrl = "https://www.youtube.com/watch?v=$videoId",
            title = title,
            artist = artist,
            album = trackHint?.album?.ifBlank { "InnerTube" } ?: "InnerTube",
            durationSeconds = durationSec.coerceAtLeast(15),
            thumbnailUrl = thumb,
            kind = if (trackHint?.kind == MediaKind.VIDEO || bestAudio == null) MediaKind.VIDEO else MediaKind.AUDIO,
            codecLabel = if (sortedAudio.firstOrNull()?.codec == "opus") "OPUS" else "AAC",
            viewCountLabel = trackHint?.viewCountLabel?.ifBlank { "InnerTube HD" } ?: "InnerTube HD",
            mood = trackHint?.mood ?: "Stream",
            ambientColors = trackHint?.ambientColors ?: NewPipeYouTubeExtractor.deriveAmbientPalette(videoId),
            needsMetadataHydration = false,
            lyrics = trackHint?.lyrics.orEmpty(),
        )

        TrackStreamsBundle(
            track = track,
            bestAudioUrl = bestAudio,
            bestVideoUrl = bestVideoCand?.url,
            pairedAudioForVideoUrl = pairedAudio,
            fallbackAudioUrl = sortedAudio.getOrNull(1)?.url ?: bestAudio,
            fallbackVideoUrl = sortedVideo.firstOrNull { !it.isAdaptiveOnly }?.url ?: sortedVideo.getOrNull(1)?.url,
            audioOptions = sortedAudio,
            videoOptions = sortedVideo,
        )
    }.getOrNull()

    /**
     * Desktop-only helper using `yt-dlp -J` when `yt-dlp` binary is installed on Windows/Linux PATH.
     */
    fun resolveWithYtDlp(videoId: String, trackHint: MediaTrack?): TrackStreamsBundle? {
        val executable = findYtDlpExecutable() ?: return null
        return runCatching {
            val cleanId = NewPipeYouTubeExtractor.extractVideoId(videoId).ifBlank { videoId }
            val process = ProcessBuilder(
                executable,
                "-J",
                "--no-warnings",
                "--no-playlist",
                "https://www.youtube.com/watch?v=$cleanId",
            )
                .redirectErrorStream(true)
                .start()

            if (!process.waitFor(8, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                return null
            }
            if (process.exitValue() != 0) return null

            val rawJson = process.inputStream.bufferedReader().readText()
            val root = json.parseToJsonElement(rawJson).jsonObject
            val formats = root["formats"]?.jsonArray ?: return null

            val audioOptions = mutableListOf<StreamCandidate>()
            val videoOptions = mutableListOf<StreamCandidate>()
            for (el in formats) {
                val f = el.jsonObject
                val url = f["url"]?.jsonPrimitive?.contentOrNull?.takeIf { it.startsWith("http") } ?: continue
                val vcodec = f["vcodec"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val acodec = f["acodec"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val ext = f["ext"]?.jsonPrimitive?.contentOrNull.orEmpty().ifBlank { "mp4" }
                val formatId = f["format_id"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val kbps = (f["tbr"]?.jsonPrimitive?.intOrNull ?: f["abr"]?.jsonPrimitive?.intOrNull ?: 128).coerceAtLeast(32)

                if (vcodec == "none" && acodec != "none") {
                    val isOpus = acodec.contains("opus", ignoreCase = true) || ext == "webm"
                    audioOptions.add(
                        StreamCandidate(
                            url = url,
                            formatId = "ytdlp_$formatId",
                            formatLabel = "${if (isOpus) "Opus" else "M4A"} (${kbps}kbps)",
                            containerExtension = if (isOpus) "webm" else "m4a",
                            codec = if (isOpus) "opus" else "aac",
                            bitrateKbps = kbps,
                            resolutionLabel = "",
                            isVideo = false,
                            isAdaptiveOnly = true,
                        ),
                    )
                } else if (vcodec != "none") {
                    val height = f["height"]?.jsonPrimitive?.intOrNull ?: 360
                    if (height > 1080) continue
                    val res = "${height}p"
                    val codec = when {
                        vcodec.contains("av01", true) -> "av1"
                        vcodec.contains("vp9", true) || vcodec.contains("vp09", true) -> "vp9"
                        else -> "h264"
                    }
                    videoOptions.add(
                        StreamCandidate(
                            url = url,
                            formatId = "ytdlp_v_$formatId",
                            formatLabel = "$res • ${codec.uppercase()}",
                            containerExtension = ext,
                            codec = codec,
                            bitrateKbps = kbps,
                            resolutionLabel = res,
                            isVideo = true,
                            isAdaptiveOnly = acodec == "none",
                        ),
                    )
                }
            }

            if (audioOptions.isEmpty() && videoOptions.isEmpty()) return null

            val sortedAudio = audioOptions.sortedWith(
                compareByDescending<StreamCandidate> { it.codec.equals("opus", true) }
                    .thenByDescending { it.bitrateKbps },
            )
            val sortedVideo = videoOptions.sortedWith(
                compareByDescending<StreamCandidate> { parseResolutionHeight(it.resolutionLabel) }
                    .thenByDescending { codecRank(it.codec) },
            )

            val title = root["title"]?.jsonPrimitive?.contentOrNull ?: trackHint?.title ?: "Music Track"
            val artist = root["artist"]?.jsonPrimitive?.contentOrNull
                ?: root["uploader"]?.jsonPrimitive?.contentOrNull
                ?: trackHint?.artist
                ?: "Craft Music"
            val dur = root["duration"]?.jsonPrimitive?.intOrNull ?: trackHint?.durationSeconds ?: 210
            val thumb = root["thumbnail"]?.jsonPrimitive?.contentOrNull ?: trackHint?.thumbnailUrl.orEmpty()

            TrackStreamsBundle(
                track = (trackHint ?: MediaTrack(
                    id = cleanId,
                    sourceUrl = "https://www.youtube.com/watch?v=$cleanId",
                    title = title,
                    artist = artist,
                    album = "InnerTube",
                    durationSeconds = dur,
                    thumbnailUrl = thumb,
                    kind = MediaKind.AUDIO,
                    codecLabel = "OPUS",
                    viewCountLabel = "InnerTube Desktop",
                    mood = "Stream",
                    ambientColors = NewPipeYouTubeExtractor.deriveAmbientPalette(cleanId),
                )).copy(
                    title = title,
                    artist = artist,
                    durationSeconds = dur,
                    thumbnailUrl = thumb.ifBlank { trackHint?.thumbnailUrl.orEmpty() },
                    needsMetadataHydration = false,
                ),
                bestAudioUrl = sortedAudio.firstOrNull()?.url ?: sortedVideo.firstOrNull { !it.isAdaptiveOnly }?.url,
                bestVideoUrl = sortedVideo.firstOrNull()?.url,
                pairedAudioForVideoUrl = sortedAudio.firstOrNull()?.url,
                fallbackAudioUrl = sortedAudio.getOrNull(1)?.url ?: sortedAudio.firstOrNull()?.url,
                fallbackVideoUrl = sortedVideo.firstOrNull { !it.isAdaptiveOnly }?.url,
                audioOptions = sortedAudio,
                videoOptions = sortedVideo,
            )
        }.getOrNull()
    }

    private fun extractTracksFromTree(
        element: JsonElement,
        defaultKind: MediaKind,
    ): List<MediaTrack> {
        val out = LinkedHashMap<String, MediaTrack>()

        fun visit(node: JsonElement) {
            when (node) {
                is JsonArray -> node.forEach { visit(it) }
                is JsonObject -> {
                    node["musicResponsiveListItemRenderer"]?.jsonObject?.let { mr ->
                        parseResponsiveItem(mr, defaultKind)?.let { out.putIfAbsent(it.id, it) }
                    }
                    node["musicTwoRowItemRenderer"]?.jsonObject?.let { tr ->
                        parseTwoRowItem(tr, defaultKind)?.let { out.putIfAbsent(it.id, it) }
                    }
                    node["playlistPanelVideoRenderer"]?.jsonObject?.let { pv ->
                        parsePlaylistPanelItem(pv)?.let { out.putIfAbsent(it.id, it) }
                    }
                    node.values.forEach { child -> visit(child) }
                }
                else -> Unit
            }
        }

        visit(element)
        return out.values.toList()
    }

    private fun extractPlaylistPanelTracks(root: JsonObject): List<MediaTrack> {
        val out = mutableListOf<MediaTrack>()
        fun visit(node: JsonElement) {
            when (node) {
                is JsonArray -> node.forEach { visit(it) }
                is JsonObject -> {
                    node["playlistPanelVideoRenderer"]?.jsonObject?.let { pv ->
                        parsePlaylistPanelItem(pv)?.let { out.add(it) }
                    }
                    node.values.forEach { visit(it) }
                }
                else -> Unit
            }
        }
        visit(root)
        return out
    }

    private fun extractWebVideoRenderers(root: JsonObject): List<MediaTrack> {
        val out = mutableListOf<MediaTrack>()
        fun visit(node: JsonElement) {
            when (node) {
                is JsonArray -> node.forEach { visit(it) }
                is JsonObject -> {
                    node["videoRenderer"]?.jsonObject?.let { vr ->
                        val vid = vr["videoId"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        if (vid.length == 11) {
                            val title = runsText(vr["title"]?.jsonObject)
                                .ifBlank { vr["title"]?.jsonObject?.get("simpleText")?.jsonPrimitive?.contentOrNull.orEmpty() }
                            val owner = runsText(vr["ownerText"]?.jsonObject)
                                .ifBlank { runsText(vr["shortBylineText"]?.jsonObject) }
                                .ifBlank { "Creator" }
                            val lenText = vr["lengthText"]?.jsonObject?.get("simpleText")?.jsonPrimitive?.contentOrNull
                                ?: runsText(vr["lengthText"]?.jsonObject)
                            val durSec = parseDurationString(lenText)
                            val thumb = vr["thumbnail"]?.jsonObject?.get("thumbnails")?.jsonArray
                                ?.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
                                ?: "https://i.ytimg.com/vi/$vid/hqdefault.jpg"
                            if (title.isNotBlank() && durSec > 0) {
                                out.add(
                                    MediaTrack(
                                        id = vid,
                                        sourceUrl = "https://www.youtube.com/watch?v=$vid",
                                        title = title,
                                        artist = owner,
                                        album = "Music Video",
                                        durationSeconds = durSec,
                                        thumbnailUrl = thumb,
                                        kind = MediaKind.VIDEO,
                                        codecLabel = "AV1 / VP9",
                                        viewCountLabel = "HD Video",
                                        mood = "Video",
                                        ambientColors = NewPipeYouTubeExtractor.deriveAmbientPalette(vid),
                                        needsMetadataHydration = false,
                                    ),
                                )
                            }
                        }
                    }
                    node.values.forEach { visit(it) }
                }
                else -> Unit
            }
        }
        visit(root)
        return out
    }

    private fun parseResponsiveItem(obj: JsonObject, defaultKind: MediaKind): MediaTrack? {
        val videoId = obj["playlistItemData"]?.jsonObject?.get("videoId")?.jsonPrimitive?.contentOrNull
            ?: extractWatchVideoId(obj["overlay"])
            ?: extractWatchVideoId(obj["navigationEndpoint"])
            ?: return null
        if (videoId.length != 11) return null

        val cols = obj["flexColumns"]?.jsonArray.orEmpty()
        val col0 = cols.getOrNull(0)?.jsonObject
            ?.get("musicResponsiveListItemFlexColumnRenderer")?.jsonObject
            ?.get("text")?.jsonObject
        val col1 = cols.getOrNull(1)?.jsonObject
            ?.get("musicResponsiveListItemFlexColumnRenderer")?.jsonObject
            ?.get("text")?.jsonObject

        val title = runsText(col0).trim()
        if (title.isBlank()) return null

        val metaRuns = col1?.get("runs")?.jsonArray.orEmpty()
            .mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull?.trim() }
            .filter { it.isNotBlank() && it != "•" && it != "·" }

        val durationFromMeta = metaRuns.lastOrNull()?.let { parseDurationString(it) } ?: 0
        val artist = metaRuns
            .filterNot { isCategoryLabel(it) || parseDurationString(it) > 0 }
            .firstOrNull()
            ?: "InnerTube"
        val thumb = extractBestThumbnail(obj["thumbnail"])
            ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

        val fixedLen = obj["fixedColumns"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("musicResponsiveListItemFixedColumnRenderer")?.jsonObject
            ?.get("text")?.jsonObject
            ?.let { runsText(it) }
            ?.let { parseDurationString(it) }
            ?: 0

        val durationSec = (if (fixedLen > 0) fixedLen else durationFromMeta).coerceAtLeast(180)
        val kind = if (metaRuns.any { it.equals("Video", true) }) MediaKind.VIDEO else defaultKind

        return MediaTrack(
            id = videoId,
            sourceUrl = "https://www.youtube.com/watch?v=$videoId",
            title = title,
            artist = artist.removeSuffix(" - Topic"),
            album = "InnerTube",
            durationSeconds = durationSec,
            thumbnailUrl = upgradeThumbnailResolution(thumb),
            kind = kind,
            codecLabel = if (kind == MediaKind.VIDEO) "AV1 / VP9" else "OPUS",
            viewCountLabel = if (kind == MediaKind.VIDEO) "HD Video" else "InnerTube",
            mood = "Stream",
            ambientColors = NewPipeYouTubeExtractor.deriveAmbientPalette(videoId),
            needsMetadataHydration = false,
        )
    }

    private fun parseTwoRowItem(obj: JsonObject, defaultKind: MediaKind): MediaTrack? {
        val videoId = extractWatchVideoId(obj["navigationEndpoint"])
            ?: extractWatchVideoId(obj["thumbnailOverlay"])
            ?: return null
        if (videoId.length != 11) return null

        val title = runsText(obj["title"]?.jsonObject).trim()
        if (title.isBlank()) return null

        val subtitleParts = obj["subtitle"]?.jsonObject?.get("runs")?.jsonArray.orEmpty()
            .mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull?.trim() }
            .filter { it.isNotBlank() && it != "•" && it != "·" }
        val artist = subtitleParts
            .filterNot { isCategoryLabel(it) }
            .firstOrNull()
            ?: "InnerTube"
        val thumb = extractBestThumbnail(obj["thumbnailRenderer"] ?: obj["thumbnail"])
            ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
        val kind = if (subtitleParts.any { it.equals("Video", true) }) MediaKind.VIDEO else defaultKind

        return MediaTrack(
            id = videoId,
            sourceUrl = "https://www.youtube.com/watch?v=$videoId",
            title = title,
            artist = artist.removeSuffix(" - Topic"),
            album = "InnerTube",
            durationSeconds = 210,
            thumbnailUrl = upgradeThumbnailResolution(thumb),
            kind = kind,
            codecLabel = if (kind == MediaKind.VIDEO) "AV1 / VP9" else "OPUS",
            viewCountLabel = "InnerTube",
            mood = "Stream",
            ambientColors = NewPipeYouTubeExtractor.deriveAmbientPalette(videoId),
            needsMetadataHydration = false,
        )
    }

    private fun parsePlaylistPanelItem(obj: JsonObject): MediaTrack? {
        val videoId = obj["videoId"]?.jsonPrimitive?.contentOrNull.orEmpty()
        if (videoId.length != 11) return null

        val title = runsText(obj["title"]?.jsonObject).trim()
        if (title.isBlank()) return null

        val artistRuns = obj["shortBylineText"]?.jsonObject
            ?: obj["longBylineText"]?.jsonObject
        val artist = artistRuns?.get("runs")?.jsonArray?.firstOrNull()
            ?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull
            ?.removeSuffix(" - Topic")
            ?.trim()
            ?.ifBlank { "InnerTube" }
            ?: "InnerTube"

        val durStr = runsText(obj["lengthText"]?.jsonObject)
        val durationSec = parseDurationString(durStr).coerceAtLeast(160)
        val thumb = extractBestThumbnail(obj["thumbnail"])
            ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

        return MediaTrack(
            id = videoId,
            sourceUrl = "https://www.youtube.com/watch?v=$videoId",
            title = title,
            artist = artist,
            album = "Radio Queue",
            durationSeconds = durationSec,
            thumbnailUrl = upgradeThumbnailResolution(thumb),
            kind = MediaKind.AUDIO,
            codecLabel = "OPUS",
            viewCountLabel = "Up Next Radio",
            mood = "Radio",
            ambientColors = NewPipeYouTubeExtractor.deriveAmbientPalette(videoId),
            needsMetadataHydration = false,
        )
    }

    private fun postInnerTube(
        host: String,
        endpoint: String,
        payload: JsonObject,
        userAgent: String,
    ): JsonObject? {
        val url = "https://$host/youtubei/v1/$endpoint?prettyPrint=false"
        val req = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .header("User-Agent", userAgent)
            .header("Content-Type", "application/json")
            .header("Origin", "https://$host")
            .header("Referer", "https://$host/")
            .build()
        return OkHttpNewPipeDownloader.sharedOkHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val body = resp.body?.string().orEmpty()
            if (body.isBlank()) return null
            json.parseToJsonElement(body).jsonObject
        }
    }

    private fun webRemixContext(): JsonObject = buildJsonObject {
        putJsonObject("client") {
            put("clientName", "WEB_REMIX")
            put("clientVersion", "1.20241218.01.00")
            put("hl", "en")
            put("gl", "IN")
        }
    }

    private fun webContext(): JsonObject = buildJsonObject {
        putJsonObject("client") {
            put("clientName", "WEB")
            put("clientVersion", "2.20241218.01.00")
            put("hl", "en")
            put("gl", "IN")
        }
    }

    private fun androidVrContext(): JsonObject = buildJsonObject {
        putJsonObject("client") {
            put("clientName", "ANDROID_VR")
            put("clientVersion", "1.60.19")
            put("deviceMake", "Oculus")
            put("deviceModel", "Quest 3")
            put("androidSdkVersion", 32)
            put("osName", "Android")
            put("osVersion", "12L")
            put("hl", "en")
            put("gl", "US")
        }
    }

    private fun androidMusicContext(): JsonObject = buildJsonObject {
        putJsonObject("client") {
            put("clientName", "ANDROID_MUSIC")
            put("clientVersion", "7.29.52")
            put("androidSdkVersion", 34)
            put("osName", "Android")
            put("osVersion", "14")
            put("hl", "en")
            put("gl", "US")
        }
    }

    private fun runsText(obj: JsonObject?): String {
        val runs = obj?.get("runs")?.jsonArray ?: return obj?.get("simpleText")?.jsonPrimitive?.contentOrNull.orEmpty()
        return runs.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }.joinToString("")
    }

    private fun extractWatchVideoId(el: JsonElement?): String? {
        var found: String? = null
        fun walk(cur: JsonElement?) {
            if (found != null || cur == null) return
            when (cur) {
                is JsonArray -> cur.forEach { walk(it) }
                is JsonObject -> {
                    val watchId = cur["watchEndpoint"]?.jsonObject?.get("videoId")?.jsonPrimitive?.contentOrNull
                    if (!watchId.isNullOrBlank()) {
                        found = watchId
                        return
                    }
                    cur.values.forEach { walk(it) }
                }
                else -> Unit
            }
        }
        walk(el)
        return found
    }

    private fun extractBestThumbnail(el: JsonElement?): String? {
        var best: String? = null
        fun walk(cur: JsonElement?) {
            if (cur == null) return
            when (cur) {
                is JsonArray -> cur.forEach { walk(it) }
                is JsonObject -> {
                    val thumbs = cur["thumbnails"]?.jsonArray
                    if (thumbs != null && thumbs.isNotEmpty()) {
                        best = thumbs.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull ?: best
                    }
                    cur.values.forEach { walk(it) }
                }
                else -> Unit
            }
        }
        walk(el)
        return best
    }

    private fun upgradeThumbnailResolution(url: String): String =
        url.replace(Regex("=w\\d+-h\\d+"), "=w544-h544")
            .replace("s120", "s544")

    private fun isCategoryLabel(label: String): Boolean {
        val lower = label.lowercase()
        return lower == "song" || lower == "video" || lower == "album" ||
            lower == "artist" || lower == "playlist" || lower == "episode" ||
            lower.endsWith("plays") || lower.endsWith("views")
    }

    private fun parseDurationString(raw: String): Int {
        val cleaned = raw.trim()
        if (!cleaned.contains(':')) return 0
        val parts = cleaned.split(':').mapNotNull { it.trim().toIntOrNull() }
        return when (parts.size) {
            2 -> parts[0] * 60 + parts[1]
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            else -> 0
        }
    }

    private fun deduplicateByCoreTitle(items: List<MediaTrack>): List<MediaTrack> {
        val seenTitles = HashSet<String>()
        val out = ArrayList<MediaTrack>(items.size)
        for (item in items) {
            val core = normalizeCoreTitle(item.title)
            if (core.isBlank() || seenTitles.add(core)) {
                out.add(item)
            }
        }
        return out
    }

    private fun normalizeCoreTitle(title: String): String = title
        .lowercase()
        .replace(Regex("\\([^)]*\\)|\\[[^]]*]"), " ")
        .replace(Regex("\\b(official|video|audio|lyrics|lyrical|full song|hd|4k|remix)\\b"), " ")
        .replace(Regex("[^a-z0-9 ]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun parseResolutionHeight(label: String): Int =
        Regex("(\\d{3,4})p").find(label)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 360

    private fun codecRank(codec: String): Int = when (codec.lowercase()) {
        "av1" -> 3
        "vp9" -> 2
        else -> 1
    }

    private fun isDesktopJvm(): Boolean = !System.getProperty("java.vendor").orEmpty().contains("Android", ignoreCase = true)

    companion object {
        private const val MUSIC_HOST = "music.youtube.com"
        private const val WEB_HOST = "www.youtube.com"
        private const val API_HOST = "youtubei.googleapis.com"

        private const val PARAMS_SONGS = "EgWKAQIIAWoMEAMQBBAJEAoQBRAV"
        private const val PARAMS_VIDEOS = "EgWKAQIQAWoMEAMQBBAJEAoQBRAV"

        fun findYtDlpExecutable(): String? {
            val names = listOf("yt-dlp", "yt-dlp.exe")
            val pathDirs = System.getenv("PATH").orEmpty().split(File.pathSeparator)
            for (dir in pathDirs) {
                for (name in names) {
                    val f = File(dir, name)
                    if (f.exists() && f.canExecute()) return f.absolutePath
                }
            }
            return null
        }

        fun normalizeTitleStatic(title: String): String = title
            .lowercase()
            .replace(Regex("\\([^)]*\\)|\\[[^]]*]"), " ")
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
