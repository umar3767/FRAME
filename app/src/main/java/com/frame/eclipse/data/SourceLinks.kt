package com.frame.eclipse.data

import androidx.room.migration.AutoMigrationSpec
import androidx.sqlite.SQLiteConnection
import com.frame.eclipse.domain.Rules
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/** Signed direct URLs are capabilities. Persist only a fingerprint, scoped in memory by job. */
internal class SourceLinks {
    private val links = ConcurrentHashMap<String, String>()

    fun prepare(row: JobRow): JobRow {
        if (row.source.startsWith("media:")) return row
        val url = Rules.sourceUrl(row.source)
        val key = descriptor(url)
        if (key.startsWith("link:")) links[row.id] = url
        return row.copy(source = key)
    }

    fun resolve(row: JobRow): String? =
        if (row.source.startsWith("link:")) links[row.id] else row.source

    fun supply(row: JobRow, input: String): Boolean {
        val url = runCatching { Rules.sourceUrl(input) }.getOrNull() ?: return false
        if (!row.source.startsWith("link:") || descriptor(url) != row.source) return false
        links[row.id] = url
        return true
    }

    fun forget(id: String) { links.remove(id) }

    companion object {
        fun descriptor(input: String): String {
            if ('?' !in input && '#' !in input) return input
            val canonical = runCatching { Rules.sourceUrl(input) }.getOrNull()
            if (canonical != null && Rules.url(canonical).host.lowercase() in Rules.youtubeHosts)
                return canonical
            val hash = MessageDigest.getInstance("SHA-256").digest((canonical ?: input).toByteArray())
            return "link:" + hash.joinToString("") { "%02x".format(it) }
        }
    }
}

/** Preserve job IDs, state and files when upgrading jobs written by earlier versions. */
class ProtectSourceLinks : AutoMigrationSpec {
    override fun onPostMigrate(connection: SQLiteConnection) {
        var lastRow = Long.MIN_VALUE
        connection.prepare("UPDATE jobs SET source=? WHERE rowid=?").use { update ->
            while (true) {
                val batch = buildList {
                    connection.prepare("""
                        SELECT rowid, source FROM jobs WHERE rowid > ? AND
                        (instr(source, '?') > 0 OR instr(source, '#') > 0) ORDER BY rowid LIMIT 128
                    """).use { rows ->
                        rows.bindLong(1, lastRow)
                        while (rows.step()) add(rows.getLong(0) to rows.getText(1))
                    }
                }
                if (batch.isEmpty()) return
                for ((id, source) in batch) {
                    update.bindText(1, SourceLinks.descriptor(source))
                    update.bindLong(2, id)
                    update.step()
                    update.reset()
                    lastRow = id
                }
            }
        }
    }
}
