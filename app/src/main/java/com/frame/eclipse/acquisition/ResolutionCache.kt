package com.frame.eclipse.acquisition

import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

internal data class Resolution<T>(val value: T, val bytes: Int, val ttlMs: Long)

/** Process-local. A departing consumer only cancels a lookup when it owns the last reference. */
internal class ResolutionCache<T>(
    private val scope: CoroutineScope,
    private val now: () -> Long,
    private val maxEntries: Int = 128,
    private val maxBytes: Int = 4 * 1024 * 1024,
) {
    private class Flight<T>(val result: Deferred<T>, var consumers: Int = 0, var retiring: Boolean = false)
    private data class Entry<T>(val resolution: Resolution<T>, val expiresAt: Long)
    private val cache = LinkedHashMap<String, Entry<T>>(16, .75f, true)
    private val flights = mutableMapOf<String, Flight<T>>()
    private val permits = Semaphore(2)
    private var bytes = 0

    suspend fun get(key: String, load: suspend () -> Resolution<T>): T {
        while (true) {
            currentCoroutineContext().ensureActive()
            val (flight, retiring) = synchronized(this) {
                val entry = cache[key]
                if (entry != null) {
                    if (now() < entry.expiresAt) return entry.resolution.value
                    bytes -= cache.remove(key)!!.resolution.bytes
                }
                val shared = flights[key] ?: startFlight(key, load)
                if (!shared.retiring) shared.consumers++
                shared to shared.retiring
            }
            if (retiring) {
                flight.result.join()
                continue
            }
            try {
                return flight.result.await()
            } finally {
                synchronized(this) {
                    if (--flight.consumers == 0) {
                        if (flight.result.isCompleted) flights.remove(key, flight)
                        else {
                            flight.retiring = true
                            flight.result.cancel()
                        }
                    }
                }
            }
        }
    }

    private fun startFlight(key: String, load: suspend () -> Resolution<T>): Flight<T> {
        check(flights.size < 128)
        val result = scope.async(start = CoroutineStart.LAZY) {
            val resolved = permits.withPermit { load() }
            synchronized(this@ResolutionCache) {
                ensureActive()
                if (resolved.ttlMs > 0 && resolved.bytes in 1..maxBytes) {
                    val oldest = cache.entries.iterator()
                    while (cache.size >= maxEntries || bytes > maxBytes - resolved.bytes) {
                        bytes -= oldest.next().value.resolution.bytes
                        oldest.remove()
                    }
                    cache[key] = Entry(resolved, now() + resolved.ttlMs)
                    bytes += resolved.bytes
                }
            }
            resolved.value
        }
        val flight = Flight(result)
        flights[key] = flight
        result.invokeOnCompletion {
            synchronized(this) { flights.remove(key, flight) }
        }
        return flight
    }
}

/** Unknown signed-query lifetimes are usable by current waiters only. */
internal fun metadataLifetime(urls: Sequence<String>, wallTimeMs: Long): Long {
    var ttl = 600_000L
    for (url in urls) {
        val uri = try { java.net.URI(url) } catch (_: java.net.URISyntaxException) { return 0 }
        val query = uri.rawQuery ?: continue
        val expires = query.split('&').filter {
            it.substringBefore('=').lowercase(java.util.Locale.ROOT) in setOf("expire", "expires", "exp")
        }
        if (expires.isEmpty()) return 0
        for (field in expires) {
            val seconds = field.substringAfter('=', "").toLongOrNull() ?: return 0
            if (seconds !in 1..Long.MAX_VALUE / 1000) return 0
            val remaining = seconds * 1000 - wallTimeMs
            if (remaining <= 60_000) return 0
            ttl = minOf(ttl, remaining - 60_000)
        }
    }
    return ttl
}
