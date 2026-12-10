package com.frame.eclipse

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.frame.eclipse.acquisition.HttpMedia
import com.frame.eclipse.acquisition.SourceUnavailable
import java.io.IOException
import kotlinx.coroutines.launch
import okhttp3.*
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HttpMediaTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val url = "https://media.example.org/owned.mp4"

    private fun adapter(reply: (Request) -> Response): HttpMedia {
        val client = OkHttpClient.Builder().addInterceptor { reply(it.request()) }.build()
        return HttpMedia(instrumentation.targetContext, client)
    }

    private fun response(request: Request, code: Int, bytes: ByteArray = byteArrayOf()) =
        Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("Fixture")
            .body(bytes.toResponseBody())

    @Test
    fun metadataMatchesOwnedFileWithAndWithoutRangeSupport() {
        val bytes = instrumentation.context.assets.open("owned.mp4").use { it.readBytes() }
        for (supportsRange in listOf(true, false)) {
            var requests = 0
            val source =
                adapter { request ->
                        requests++
                        assertEquals("identity", request.header("Accept-Encoding"))
                        val range =
                            requireNotNull(request.header("Range"))
                                .removePrefix("bytes=")
                                .split('-')
                        val from = range[0].toInt()
                        val to = minOf(range[1].toInt(), bytes.lastIndex)
                        if (supportsRange)
                            response(request, 206, bytes.copyOfRange(from, to + 1))
                                .header("Content-Range", "bytes $from-$to/${bytes.size}")
                                .build()
                        else response(request, 200, bytes).build()
                    }
                    .inspect(url)
            assertTrue(requests > 1)
            assertEquals(180, source.choices.single().height)
            assertEquals(bytes.size.toLong(), source.choices.single().bytes)
            assertTrue(source.audio)
            assertTrue(requireNotNull(source.duration) in 1900L..2100L)
        }
    }

    @Test
    fun cancellingDuringAResponseCancelsTheOwningCall() = kotlinx.coroutines.runBlocking {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            response(chain.request(), 200, byteArrayOf(1)).build()
        }.build()
        val started = kotlinx.coroutines.CompletableDeferred<Call>()
        val media = HttpMedia(instrumentation.targetContext, object : Call.Factory {
            override fun newCall(request: Request): Call = client.newCall(request).also { started.complete(it) }
        })
        val request = launch(kotlinx.coroutines.Dispatchers.IO) {
            media.cancellable { it.open(url).use { kotlinx.coroutines.awaitCancellation() } }
        }
        val call = started.await()
        request.cancel()
        kotlinx.coroutines.withTimeout(3000) { request.join() }
        assertTrue(call.isCanceled())
    }

    @Test
    fun rateLimitCarriesServerDeadlineAcrossRedirects() {
        val server = adapter { request ->
            if (request.url.encodedPath == "/owned.mp4")
                response(request, 302).header("Location", "/limited").build()
            else response(request, 429).header("Retry-After", "120").build()
        }
        val earliest = System.currentTimeMillis() + 120000
        val failure = assertThrows(SourceUnavailable::class.java) { server.open(url) }
        assertEquals(R.string.source_rate_limited, failure.resource)
        assertTrue(requireNotNull(failure.retryAt) >= earliest)
    }

    @Test
    fun wifiOnlyRequiresUnambiguousWifiTransport() {
        for (wifi in listOf(false, true))
            for (vpn in listOf(false, true))
                for (cellular in listOf(false, true))
                    assertEquals(wifi && !vpn && !cellular,
                        com.frame.eclipse.acquisition.permitsWifiTransfer(wifi, vpn, cellular))
    }

    @Test
    fun rejectsIncompleteOrUnsolicitedPartialResponses() {
        fun partial(header: String?, bytes: ByteArray = byteArrayOf(5)) = adapter { request ->
            response(request, 206, bytes).apply {
                if (header != null) header("Content-Range", header)
            }.build()
        }
        assertThrows(IOException::class.java) {
            partial("bytes 0-0/21").open(url).close()
        }
        for (header in listOf(null, "bytes 19-19/21", "bytes 20-20/20",
                "bytes 20-20/22", "bytes 20-20/*", "bytes 20-21/22")) {
            assertThrows(IOException::class.java) {
                partial(header).open(url, "bytes=20-").close()
            }
        }
        partial("bytes 20-20/21").open(url, "bytes=20-").use {
            assertEquals(1L, HttpMedia.responseBytes(it))
        }
        assertThrows(IOException::class.java) {
            partial("bytes 0-1/21", byteArrayOf(1, 2)).open(url, "bytes=0-0").close()
        }
        partial("bytes 0-0/21").open(url, "bytes=0-0").use {
            assertEquals(1L, HttpMedia.responseBytes(it))
        }
    }

    @Test
    fun redirectPolicyAndErrorClassification() {
        val attempted = mutableListOf<String>()
        val redirects = adapter { request ->
            attempted += request.url.encodedPath
            if (attempted.size == 1) response(request, 302).header("Location", "/final").build()
            else {
                assertEquals("bytes=20-", request.header("Range"))
                assertEquals("\"version1\"", request.header("If-Range"))
                response(request, 206, byteArrayOf(5))
                    .header("Content-Range", "bytes 20-20/21")
                    .build()
            }
        }
        redirects.open(url, "bytes=20-", "\"version1\"").use { assertEquals(206, it.code) }
        assertEquals(listOf("/owned.mp4", "/final"), attempted)

        var count = 0
        val loop = adapter { request ->
            count++
            response(request, 307).header("Location", "/loop").build()
        }
        assertThrows(IllegalStateException::class.java) { loop.open(url) }
        assertEquals(5, count)
        for (code in listOf(401, 403, 404, 410, 429, 451, 408, 500, 503)) {
            val server = adapter { response(it, code).build() }
            if (code == 408 || code >= 500)
                assertThrows(IOException::class.java) { server.open(url) }
            else {
                val failure = assertThrows(SourceUnavailable::class.java) { server.open(url) }
                assertEquals(
                    when (code) {
                        404, 410 -> R.string.source_missing
                        429 -> R.string.source_rate_limited
                        else -> R.string.source_restricted
                    },
                    failure.resource,
                )
            }
        }
    }
}
