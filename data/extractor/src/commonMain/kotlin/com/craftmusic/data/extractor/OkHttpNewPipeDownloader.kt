package com.craftmusic.data.extractor

import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.io.IOException
import java.util.concurrent.TimeUnit

class OkHttpNewPipeDownloader(
    private val client: OkHttpClient = defaultOkHttpClient(),
) : Downloader() {

    @Throws(IOException::class, ReCaptchaException::class)
    override fun execute(request: Request): Response {
        val httpMethod = request.httpMethod()
        val url = request.url()
        val headers = request.headers()
        val dataToSend = request.dataToSend()

        val reqBuilder = okhttp3.Request.Builder()
            .url(url)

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
        private const val DEFAULT_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

        fun defaultOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }
}
