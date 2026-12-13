package com.frame.eclipse.domain

import java.net.InetAddress
import java.net.URI

object Rules {
    val youtubeHosts =
        setOf("www.youtube.com", "youtube.com", "m.youtube.com", "youtu.be", "music.youtube.com")

    fun url(input: String): URI {
        val text = input.trim()
        require(text.length in 1..4096 && text.none { it.isWhitespace() || it.isISOControl() })
        val uri = URI(text)
        require(
            uri.scheme.equals("https", true) &&
                uri.rawUserInfo == null &&
                uri.port in listOf(-1, 443)
        )
        val host = requireNotNull(uri.host).lowercase()
        require(
            host.contains('.') &&
                !host.endsWith('.') &&
                !host.endsWith(".local") &&
                !host.endsWith(".localhost")
        )
        require(
            !host.all { it.isDigit() || it == '.' } &&
                ':' !in host &&
                !uri.path.split('/').any { it == ".." }
        )
        return uri
    }

    fun sourceUrl(input: String): String {
        val uri = url(input)
        val host = uri.host.lowercase()
        if (host !in youtubeHosts) return uri.toASCIIString()
        val path = uri.path.trimEnd('/')
        fun parameter(name: String): String? =
            uri.rawQuery
                .orEmpty()
                .split('&')
                .filter { it.substringBefore('=') == name }
                .singleOrNull()
                ?.substringAfter('=', "")
        if (host != "youtu.be" && path == "/playlist") {
            val id = requireNotNull(parameter("list"))
            require(id.matches(Regex("[A-Za-z0-9_-]{1,128}")))
            return "https://www.youtube.com/playlist?list=$id"
        }
        val id =
            when {
                host == "youtu.be" -> path.removePrefix("/")
                path == "/watch" -> parameter("v")
                path.substringBeforeLast('/') in setOf("/shorts", "/live", "/embed") ->
                    path.substringAfterLast('/')
                else -> null
            }
        require(id != null && id.matches(Regex("[A-Za-z0-9_-]{11}")))
        return "https://www.youtube.com/watch?v=$id"
    }

    fun publicAddress(ip: InetAddress): Boolean {
        if (
            ip.isAnyLocalAddress ||
                ip.isLoopbackAddress ||
                ip.isLinkLocalAddress ||
                ip.isSiteLocalAddress ||
                ip.isMulticastAddress
        )
            return false
        val b = ip.address.map { it.toInt() and 255 }
        return if (b.size == 16) (b[0] and 0xe0) == 0x20
        else
            b[0] in 1..223 &&
                !(b[0] == 100 && b[1] in 64..127) &&
                !(b[0] == 198 && b[1] in 18..19) &&
                !(b[0] == 192 && b[1] == 0)
    }

    fun title(input: String): String {
        val cleaned =
            input.filterNot { it.isISOControl() || it in "/\\:*?\"<>|" }.trim().trim('.').trim()
        val out = StringBuilder()
        var bytes = 0
        for (point in cleaned.codePoints().toArray()) {
            val chars = String(Character.toChars(point))
            bytes += chars.toByteArray().size
            if (bytes > 180) break
            out.append(chars)
        }
        return out.toString().trim().ifEmpty { "FRAME" }
    }

    fun nearEnd(position: Long, duration: Long): Boolean =
        duration > 0 && position >= duration - minOf(duration / 50, 10_000L)

    fun resume(position: Long, duration: Long, completed: Boolean = nearEnd(position, duration)): Long {
        if (completed) return 0
        return if (duration > 0) position.coerceIn(0, duration) else position.coerceAtLeast(0)
    }

    fun retryAfter(value: String?, now: Long): Long? {
        val text = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (text.all { it in '0'..'9' }) {
            val seconds = text.toLongOrNull() ?: return Long.MAX_VALUE
            if (seconds > (Long.MAX_VALUE - now) / 1000) return Long.MAX_VALUE
            return now + seconds * 1000
        }
        return try {
            java.time.ZonedDateTime.parse(text, java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME)
                .toInstant().toEpochMilli().coerceAtLeast(now)
        } catch (_: java.time.DateTimeException) {
            null
        }
    }

    fun totalBytes(parts: List<Long?>): Long? {
        if (parts.isEmpty()) return null
        var total = 0L
        for (size in parts) {
            if (size == null || size < 0 || size > Long.MAX_VALUE - total) return null
            total += size
        }
        return total
    }

    fun roomFor(free: Long, bytes: Long, copies: Int): Boolean =
        copies > 0 &&
            bytes >= 0 &&
            free > 16L * 1024 * 1024 &&
            bytes <= (free - 16L * 1024 * 1024) / copies
}
