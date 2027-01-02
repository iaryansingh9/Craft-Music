package com.craftmusic.data.extractor

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExtractorLogicTest {

    private val extractor = NewPipeYouTubeExtractor()

    @Test
    fun parsesGoogleTakeoutCsvWithQuotedHeaderAndUrls() {
        val csv = """
            Video ID,Playlist Video Creation Timestamp
            dQw4w9WgXcQ,2026-03-11T10:22:00+00:00
            "https://music.youtube.com/watch?v=9bZkp7q19f0&list=RD",2026-04-02T11:00:00+00:00
            https://youtu.be/kJQP7kiw5Fk,2026-05-05T15:30:00+00:00
            dQw4w9WgXcQ,2026-05-06T00:00:00+00:00
        """.trimIndent()

        val parsed = extractor.parseGoogleTakeoutCsv(csv)
        assertEquals(listOf("dQw4w9WgXcQ", "9bZkp7q19f0", "kJQP7kiw5Fk"), parsed)
    }

    @Test
    fun extractsVideoIdsFromVariousUrlFormats() {
        assertEquals("M7lc1UVf-VE", NewPipeYouTubeExtractor.extractVideoId("M7lc1UVf-VE"))
        assertEquals("M7lc1UVf-VE", NewPipeYouTubeExtractor.extractVideoId("https://www.youtube.com/watch?v=M7lc1UVf-VE"))
        assertEquals("M7lc1UVf-VE", NewPipeYouTubeExtractor.extractVideoId("https://music.youtube.com/watch?v=M7lc1UVf-VE&feature=share"))
        assertEquals("M7lc1UVf-VE", NewPipeYouTubeExtractor.extractVideoId("https://youtu.be/M7lc1UVf-VE"))
        assertTrue(NewPipeYouTubeExtractor.normalizeVideoUrl("M7lc1UVf-VE").endsWith("v=M7lc1UVf-VE"))
    }

    @Test
    fun matchesStreamUserAgentToInnerTubeClientTag() {
        assertEquals(
            OkHttpNewPipeDownloader.ANDROID_VR_STREAM_USER_AGENT,
            OkHttpNewPipeDownloader.streamUserAgentForUrl("https://rr1.googlevideo.com/videoplayback?c=ANDROID_VR&itag=251"),
        )
        assertEquals(
            OkHttpNewPipeDownloader.IOS_STREAM_USER_AGENT,
            OkHttpNewPipeDownloader.streamUserAgentForUrl("https://rr1.googlevideo.com/videoplayback?c=IOS&itag=140"),
        )
        assertEquals(
            OkHttpNewPipeDownloader.ANDROID_MUSIC_STREAM_USER_AGENT,
            OkHttpNewPipeDownloader.streamUserAgentForUrl("https://rr1.googlevideo.com/videoplayback?c=ANDROID_MUSIC&itag=251"),
        )
        assertEquals(
            OkHttpNewPipeDownloader.DEFAULT_USER_AGENT,
            OkHttpNewPipeDownloader.streamUserAgentForUrl("https://cdn.example/audio.mp4"),
        )
    }

    @Test
    fun normalizesTrackTitlesToPreventDuplicateNextUploads() {
        assertEquals(
            InnerTubeMusicClient.normalizeTitleStatic("Midnight Echoes (Official Music Video)"),
            InnerTubeMusicClient.normalizeTitleStatic("Midnight Echoes [Lyrics]"),
        )
    }
}
