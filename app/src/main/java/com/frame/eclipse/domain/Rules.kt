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

    fun resume(position: Long, duration: Long): Long {
        if (duration <= 0) return 0
        return if (duration - position <= minOf(duration / 50, 10_000L)) 0
        else position.coerceIn(0, duration)
    }

    fun roomFor(free: Long, bytes: Long, copies: Int): Boolean =
        copies > 0 &&
            bytes >= 0 &&
            free > 16L * 1024 * 1024 &&
            bytes <= (free - 16L * 1024 * 1024) / copies
}
