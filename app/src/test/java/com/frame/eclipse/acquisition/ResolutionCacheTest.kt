package com.frame.eclipse.acquisition

import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class ResolutionCacheTest {
    @Test fun concurrentConsumersShareProducerAndCancelIndependently() = runBlocking {
        val cache = ResolutionCache<Int>(this, { 0L })
        val gate = CompletableDeferred<Unit>()
        val calls = AtomicInteger()
        val load: suspend () -> Resolution<Int> = {
            calls.incrementAndGet()
            gate.await()
            Resolution(42, 8, 100)
        }
        val first = async(start = CoroutineStart.UNDISPATCHED) { cache.get("a", load) }
        val second = async(start = CoroutineStart.UNDISPATCHED) { cache.get("a", load) }
        first.cancelAndJoin()
        gate.complete(Unit)
        assertEquals(42, second.await())
        assertEquals(42, cache.get("a") { error("expected cached result") })
        assertEquals(1, calls.get())
    }

    @Test fun abandonedProducerStopsBeforeReplacementAndFailuresAreRetried() = runBlocking { supervisorScope {
        val cache = ResolutionCache<Int>(this, { 0L })
        val started = CompletableDeferred<Unit>()
        val stopped = CompletableDeferred<Unit>()
        val caller = launch {
            cache.get("a") {
                try {
                    started.complete(Unit)
                    awaitCancellation()
                } finally { stopped.complete(Unit) }
            }
        }
        started.await()
        caller.cancelAndJoin()
        assertTrue(runCatching { cache.get("a") { error("unavailable") } }.isFailure)
        assertEquals(1, cache.get("a") { check(stopped.isCompleted); Resolution(1, 8, 100) })
    } }

    @Test fun earliestSignedExpiryUsesSafetyMarginAndUnknownExpiryIsNotCached() {
        fun ttl(vararg queries: String) =
            metadataLifetime(queries.asSequence().map { "https://media.example.org/video$it" }, 100_000)
        assertEquals(600_000L, ttl(""))
        assertEquals(40_000L, ttl("?expire=200&sig=a", "?expires=400"))
        assertEquals(0L, ttl("?expire=159"))
        assertEquals(0L, ttl("?sig=private"))
        assertEquals(0L, ttl("?expires=9223372036854775807"))
    }

    @Test fun expiryAndLruRespectBothBudgets() = runBlocking {
        var now = 7L
        var loads = 0
        val cache = ResolutionCache<Int>(this, { now }, maxEntries = 2, maxBytes = 10)
        suspend fun read(key: String, size: Int = 4, ttl: Long = 20) =
            cache.get(key) { Resolution(++loads, size, ttl) }
        assertEquals(1, read("a"))
        assertEquals(2, read("b"))
        assertEquals(1, read("a"))
        assertEquals(3, read("c"))
        assertEquals(4, read("b"))
        now += 20
        assertEquals(5, read("b"))
        assertEquals(6, read("d", 8))
        assertEquals(7, read("b"))
        assertEquals(8, read("expired", ttl = 0))
        assertEquals(9, read("expired", ttl = 0))
    }
}
