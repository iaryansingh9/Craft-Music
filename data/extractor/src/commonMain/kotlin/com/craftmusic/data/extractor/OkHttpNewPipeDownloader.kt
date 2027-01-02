package com.craftmusic.data.extractor

import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.io.IOException
import java.util.concurrent.TimeUnit

class OkHttpNewPipeDownloader(
    private val client: OkHttpClient = sharedOkHttpClient,
) : Downloader() {

    @Throws(IOException::class, ReCaptchaException::class)
    override fun execute(request: Request): Response {
        val httpMethod = request.httpMethod()
        val url = request.url()
        val headers = request.headers()
        val dataToSend = request.dataToSend()

        val reqBuilder = okhttp3.Request.Builder().url(url)

        var hasUserAgent = false
        for ((headerName, headerValueList) in headers) {
            if (headerName.equals(USER_AGENT_HEADER, ignoreCase = true)) {
                hasUserAgent = true
            }
            for (headerValue in headerValueList) {
                reqBuilder.addHeader(headerName, headerValue)
            }
        }
        if (!hasUserAgent) {
            reqBuilder.header(USER_AGENT_HEADER, DEFAULT_USER_AGENT)
        }

        val requestBody = when {
            dataToSend != null -> dataToSend.toRequestBody(null)
            httpMethod.equals("POST", ignoreCase = true) ||
                httpMethod.equals("PUT", ignoreCase = true) ||
                httpMethod.equals("PATCH", ignoreCase = true) -> {
                ByteArray(0).toRequestBody(null)
            }
            else -> null
        }

        reqBuilder.method(httpMethod, requestBody)

        client.newCall(reqBuilder.build()).execute().use { response ->
            if (response.code == 429) {
                throw ReCaptchaException("reCaptcha Challenge requested", url)
            }
            val bodyString = response.body?.string().orEmpty()
            val responseHeaders = response.headers.toMultimap()
            val latestUrl = response.request.url.toString()
            return Response(
                response.code,
                response.message,
                responseHeaders,
                bodyString,
                latestUrl,
            )
        }
    }

    companion object {
        private const val USER_AGENT_HEADER = "User-Agent"
        const val DEFAULT_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

        const val IOS_STREAM_USER_AGENT =
            "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"
        const val ANDROID_VR_STREAM_USER_AGENT =
            "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
        const val ANDROID_MUSIC_STREAM_USER_AGENT =
            "com.google.android.apps.youtube.music/7.29.52 (Linux; U; Android 14; en_US) gzip"
        const val ANDROID_STREAM_USER_AGENT =
            "com.google.android.youtube/19.28.35 (Linux; U; Android 14; en_US) gzip"

        val sharedOkHttpClient: OkHttpClient by lazy { defaultOkHttpClient() }

        fun streamUserAgentForUrl(url: String): String = when {
            url.contains("c=IOS", ignoreCase = true) -> IOS_STREAM_USER_AGENT
            url.contains("c=ANDROID_VR", ignoreCase = true) -> ANDROID_VR_STREAM_USER_AGENT
            url.contains("c=ANDROID_MUSIC", ignoreCase = true) -> ANDROID_MUSIC_STREAM_USER_AGENT
            url.contains("c=ANDROID", ignoreCase = true) -> ANDROID_STREAM_USER_AGENT
            else -> DEFAULT_USER_AGENT
        }

        fun defaultOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }
}
