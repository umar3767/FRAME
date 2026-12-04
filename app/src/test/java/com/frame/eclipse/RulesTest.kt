package com.frame.eclipse

import com.frame.eclipse.domain.Rules
import java.net.InetAddress
import org.junit.Assert.*
import org.junit.Test

class RulesTest {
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
    fun names() {
        assertEquals("FRAME", Rules.title("../"))
        val title = Rules.title("я".repeat(200))
        assertEquals(180, title.toByteArray().size)
    }

    @Test
    fun positionsAndStorage() {
        assertEquals(0, Rules.resume(999_000, 1_000_000))
        assertEquals(980_000, Rules.resume(980_000, 1_000_000))
        assertFalse(Rules.roomFor(Long.MAX_VALUE, Long.MAX_VALUE, 3))
        assertTrue(Rules.roomFor(100_000_000, 10_000_000, 3))
    }
}
