package com.frame.eclipse

import com.frame.eclipse.domain.Rules
import java.net.InetAddress
import org.junit.Assert.*
import org.junit.Test

class RulesTest {
    @Test
    fun extractorFailuresAreClassifiedWithoutExposingDiagnostics() {
        val cases = mapOf(
            "ERROR: Sign in to confirm" to R.string.source_restricted,
            "HTTP Error 403: Forbidden" to R.string.source_restricted,
            "HTTP Error 429: Too Many Requests" to R.string.source_rate_limited,
            "HTTP Error 404: Not Found" to R.string.source_missing,
            "HTTP Error 410: Gone" to R.string.source_missing,
            "Requested format is not available" to R.string.no_formats,
            "Connection timed out" to R.string.timeout,
            "Unexpected extractor output" to R.string.formats_failed,
        )
        for ((diagnostic, expected) in cases)
            assertEquals(expected, com.frame.eclipse.acquisition.extractorFailureResource(diagnostic))
    }

    @Test
    fun links() {
        assertEquals("youtu.be", Rules.url(" https://youtu.be/example ").host)
        for (bad in
            listOf(
                "file:///etc/test",
                "http://host.example/a",
                "https://a@host.example/x",
                "https://127.0.0.1/a",
                "https://site.example/a/%2e%2e/b",
                "https://a.example/x https://b.example/y",
                "https://test.local/x",
            )) {
            assertTrue(bad, runCatching { Rules.url(bad) }.isFailure)
        }
    }

    @Test
    fun privateSourceOnlyLivesInTheCurrentProcess() {
        val url = "https://media.example.org/file.mp4?signature=example"
        val store = com.frame.eclipse.data.SourceLinks()
        val row = com.frame.eclipse.data.JobRow("key", url, "Файл", "MP4", 720, null, 1)
        val saved = store.prepare(row)
        assertFalse(saved.source.contains("example"))
        assertEquals(url, store.resolve(saved))
        val restored = com.frame.eclipse.data.SourceLinks()
        assertNull(restored.resolve(saved))
        assertFalse(restored.supply(saved, "https://other.example.org/file.mp4?signature=example"))
        assertTrue(restored.supply(saved, url))
        assertEquals(url, restored.resolve(saved))
        restored.forget(saved.id)
        assertNull(restored.resolve(saved))
        val direct = row.copy(source = "https://media.example.org/file.mp4")
        assertEquals(direct, store.prepare(direct))
    }

    @Test
    fun canonicalMediaSources() {
        val id = "YE7VzlLtp-4"
        val expected = "https://www.youtube.com/watch?v=$id"
        for (input in
            listOf(
                "https://youtu.be/$id?t=20",
                "https://m.youtube.com/shorts/$id",
                "https://www.youtube.com/embed/$id",
                "https://music.youtube.com/watch?v=$id&feature=share",
            )) {
            assertEquals(expected, Rules.sourceUrl(input))
        }
        assertEquals(
            "https://www.youtube.com/playlist?list=PL123",
            Rules.sourceUrl("https://m.youtube.com/playlist?list=PL123&feature=share"),
        )
        val direct = "https://media.example.org/file.mp4?q=one%2Btwo"
        assertEquals(direct, Rules.sourceUrl(direct))
        for (input in
            listOf(
                "https://www.youtube.com/@channel",
                "https://youtu.be/short",
                "$expected&v=$id",
                "https://www.youtube.com/playlist?list=a%2Fb",
            )) {
            assertTrue(input, runCatching { Rules.sourceUrl(input) }.isFailure)
        }
    }

    @Test
    fun addressScope() {
        for (host in
            listOf(
                "127.0.0.1",
                "10.0.0.1",
                "169.254.169.254",
                "::1",
                "fc00::1",
                "100.64.0.1",
            )) assertFalse(Rules.publicAddress(InetAddress.getByName(host)))
        assertTrue(Rules.publicAddress(InetAddress.getByName("8.8.8.8")))
    }

    @Test
    fun retryAfterAcceptsSecondsOrHttpDateAndNeverWraps() {
        val now = java.time.Instant.parse("2026-12-10T12:00:00Z").toEpochMilli()
        assertEquals(now + 120000, Rules.retryAfter("120", now))
        assertEquals(now + 120000, Rules.retryAfter("Thu, 10 Dec 2026 12:02:00 GMT", now))
        assertEquals(now, Rules.retryAfter("Thu, 10 Dec 2026 11:59:00 GMT", now))
        assertEquals(Long.MAX_VALUE, Rules.retryAfter("999999999999999999999", now))
        assertNull(Rules.retryAfter("-1", now))
        assertNull(Rules.retryAfter(null, now))
    }

    @Test
    fun names() {
        assertEquals("FRAME", Rules.title("../"))
        val title = Rules.title("я".repeat(200))
        assertEquals(180, title.toByteArray().size)
    }

    @Test
    fun playlistSizePreservesUnknownAndOverflow() {
        assertEquals(1150L, Rules.totalBytes(listOf(1000L, 150L)))
        assertEquals(Long.MAX_VALUE, Rules.totalBytes(listOf(Long.MAX_VALUE - 1, 1L)))
        assertNull(Rules.totalBytes(listOf(Long.MAX_VALUE, 1L)))
        assertNull(Rules.totalBytes(listOf(5L, null)))
        assertNull(Rules.totalBytes(listOf(-1L, 5L)))
        assertNull(Rules.totalBytes(emptyList()))
    }

    @Test
    fun positionsAndStorage() {
        assertEquals(0, Rules.resume(999_000, 1_000_000))
        assertEquals(980_000, Rules.resume(980_000, 1_000_000))
        assertEquals(999_000, Rules.resume(999_000, 1_000_000, completed = false))
        assertEquals(0, Rules.resume(999_000, 1_000_000, completed = true))
        assertEquals(2_500, Rules.resume(2_500, 0, completed = false))
        assertFalse(Rules.roomFor(Long.MAX_VALUE, Long.MAX_VALUE, 3))
        assertTrue(Rules.roomFor(100_000_000, 10_000_000, 3))
    }
}
