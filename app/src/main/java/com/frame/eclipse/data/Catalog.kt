package com.frame.eclipse.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "media")
data class Media(
    @PrimaryKey val id: String,
    val title: String,
    val fileName: String,
    val mime: String,
    val duration: Long,
    val bytes: Long,
    val height: Int,
    val created: Long,
    val position: Long = 0,
    val played: Long = 0,
    val favorite: Boolean = false,
    val sourceId: String? = null,
    val exportedUri: String? = null,
    @ColumnInfo(defaultValue = "0") val playbackComplete: Boolean = false,
) {
    val video
        get() = mime.startsWith("video/")
}

enum class TransferKind {
    ALL, LOCAL, REMOTE;

    fun accepts(row: JobRow) = this == ALL || (this == LOCAL) == row.source.startsWith("media:")
}

enum class Stage {
    QUEUED,
    RESOLVING,
    DOWNLOADING,
    PROCESSING,
    VERIFYING,
    PUBLISHING,
    COMPLETE,
    PAUSED,
    INTERRUPTED,
    WAITING_NETWORK,
    WAITING_WIFI,
    WAITING_STORAGE,
    NEEDS_SOURCE,
    FAILED,
    CANCELLED,
}

data class TrackSelection(
    val videoKey: String? = null, val audioKey: String? = null, val codedWidth: Int? = null,
    val codedHeight: Int? = null, val rotation: Int? = null,
)

@Entity(tableName = "jobs", indices = [Index(value = ["confirmationId", "ordinal"], unique = true)])
data class JobRow(
    @PrimaryKey val id: String,
    val source: String,
    val title: String,
    val kind: String,
    val quality: Int?,
    val destination: String?,
    val created: Long,
    val stage: Stage = Stage.QUEUED,
    val attempt: Int = 0,
    val bytes: Long = 0,
    val total: Long? = null,
    val speed: Long? = null,
    val problem: String? = null,
    @ColumnInfo(defaultValue = "0") val resumable: Boolean = false,
    @ColumnInfo(defaultValue = "0") val retries: Int = 0,
    val confirmationId: String? = null,
    @ColumnInfo(defaultValue = "0") val ordinal: Int = 0,
    @ColumnInfo(defaultValue = "0") val commitDecided: Boolean = false,
    @ColumnInfo(defaultValue = "0") val retryAt: Long = 0,
    val expectedDurationMs: Long? = null,
    @ColumnInfo(defaultValue = "0") val silentVideo: Boolean = false,
    @Embedded(prefix = "selected_") val selection: TrackSelection? = null,
    @ColumnInfo(defaultValue = "0") val historyHidden: Boolean = false,
)

@Entity(tableName = "transfer_tracks", primaryKeys = ["jobId", "ordinal"],
    foreignKeys = [ForeignKey(entity = JobRow::class, parentColumns = ["id"],
        childColumns = ["jobId"], onDelete = ForeignKey.CASCADE)])
data class TrackCheckpoint(val jobId: String, val ordinal: Int, val representation: String,
    val endpointHash: String, val validator: String, val total: Long, val offset: Long,
    val sha256: String? = null)

@Entity(tableName = "completion_events", indices = [Index(value = ["delivered", "created"])])
data class CompletionEvent(@PrimaryKey val id: String, val title: String, val created: Long,
    val groupId: String? = null, val leaseOwner: String? = null, val leaseUntil: Long = 0,
    val soundAttempted: Boolean = false, val delivered: Boolean = false)

data class CompletionBatch(val groupId: String, val events: List<CompletionEvent>, val trySound: Boolean)

@Entity(tableName = "pending_removals")
data class PendingRemoval(@PrimaryKey val id: String, val fileName: String)

@Entity(tableName = "publications")
data class Publication(
    @PrimaryKey val jobId: String,
    @Embedded(prefix = "m_") val media: Media,
    val stagedName: String,
    val tree: String?,
    val document: String? = null,
    val copied: Boolean = false,
    @ColumnInfo(defaultValue = "0") val creatingDocument: Boolean = false,
)

private const val TRANSFER_KIND_FILTER =
    "(:kind='ALL' OR (:kind='LOCAL' AND source LIKE 'media:%') OR (:kind='REMOTE' AND source NOT LIKE 'media:%'))"

@Dao
interface Catalog {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addCompletion(event: CompletionEvent)

    @Query("SELECT MIN(leaseUntil) FROM completion_events WHERE delivered=0")
    fun nextCompletion(): Flow<Long?>

    @Query("SELECT * FROM completion_events WHERE delivered=0 AND (leaseUntil<=:now OR leaseUntil>:now+30000) ORDER BY created,id LIMIT 1")
    suspend fun firstCompletion(now: Long): CompletionEvent?

    @Query("SELECT * FROM completion_events WHERE delivered=0 AND groupId=:group ORDER BY created,id")
    suspend fun completionGroup(group: String): List<CompletionEvent>

    @Query("SELECT * FROM completion_events WHERE delivered=0 AND groupId IS NULL AND created<=:cutoff ORDER BY created,id LIMIT 64")
    suspend fun ungroupedCompletions(cutoff: Long): List<CompletionEvent>

    @Query("UPDATE completion_events SET groupId=:group,leaseOwner=:owner,leaseUntil=:until,soundAttempted=1 WHERE id IN (:ids) AND delivered=0")
    suspend fun markCompletionLease(ids: List<String>, group: String, owner: String, until: Long)

    @Transaction
    suspend fun leaseCompletions(owner: String, now: Long): CompletionBatch? {
        val first = firstCompletion(now) ?: return null
        val group = first.groupId ?: first.id
        val events = if (first.groupId == null) ungroupedCompletions(first.created + 1500) else completionGroup(group)
        if (events.isEmpty()) return null
        markCompletionLease(events.map { it.id }, group, owner, now + 30_000)
        return CompletionBatch(group, events, events.none { it.soundAttempted })
    }

    @Query("UPDATE completion_events SET delivered=1,leaseOwner=NULL,title='' WHERE groupId=:group AND leaseOwner=:owner AND delivered=0")
    suspend fun finishCompletions(group: String, owner: String): Int

    @Query("SELECT * FROM transfer_tracks WHERE jobId=:id AND ordinal=:ordinal")
    suspend fun track(id: String, ordinal: Int): TrackCheckpoint?

    @Upsert suspend fun upsertTrack(record: TrackCheckpoint)

    @Transaction
    suspend fun saveTrack(record: TrackCheckpoint, attempt: Int): Boolean {
        val owner = job(record.jobId) ?: return false
        if (owner.attempt != attempt || owner.stage !in listOf(Stage.DOWNLOADING, Stage.PAUSED,
                Stage.INTERRUPTED, Stage.WAITING_WIFI, Stage.WAITING_NETWORK, Stage.QUEUED)) return false
        upsertTrack(record)
        return true
    }

    @Query("DELETE FROM transfer_tracks WHERE jobId=:id AND ordinal=:ordinal")
    suspend fun forgetTrack(id: String, ordinal: Int)

    @Query("DELETE FROM transfer_tracks WHERE jobId=:id")
    suspend fun forgetTracks(id: String)

    @Insert suspend fun prepareRemoval(removal: PendingRemoval)

    @Query("SELECT * FROM pending_removals") suspend fun pendingRemovals(): List<PendingRemoval>

    @Query("DELETE FROM pending_removals WHERE id=:id") suspend fun finishRemoval(id: String)

    @Insert suspend fun prepare(entry: Publication)

    @Update suspend fun update(entry: Publication)

    @Query("SELECT * FROM publications ORDER BY jobId") suspend fun pending(): List<Publication>

    @Query("SELECT * FROM publications WHERE jobId=:id")
    suspend fun pending(id: String): Publication?

    @Query("""
        SELECT j.id FROM jobs j JOIN publications p ON p.jobId=j.id
        WHERE p.tree IS NOT NULL AND j.commitDecided=0 AND j.stage IN ('FAILED','INTERRUPTED','WAITING_STORAGE')
    """)
    fun relocatable(): Flow<List<String>>

    @Query("""
        UPDATE jobs SET destination=NULL,stage='PUBLISHING',problem=NULL
        WHERE id=:id AND attempt=:attempt AND commitDecided=0 AND stage IN ('FAILED','INTERRUPTED','WAITING_STORAGE')
          AND EXISTS (SELECT 1 FROM publications WHERE jobId=:id AND tree IS NOT NULL)
    """)
    suspend fun chooseManagedDestination(id: String, attempt: Int): Int

    @Query("DELETE FROM publications WHERE jobId=:id") suspend fun indexed(id: String)

    @Query("""
        UPDATE jobs SET commitDecided=1
        WHERE id=:id AND attempt=:attempt AND stage='PUBLISHING'
          AND EXISTS (SELECT 1 FROM publications WHERE jobId=:id AND (tree IS NULL OR copied=1))
    """)
    suspend fun decidePublication(id: String, attempt: Int): Int

    @Query(
        "UPDATE jobs SET stage='COMPLETE',problem=NULL WHERE id=:id AND stage='PUBLISHING' AND commitDecided=1"
    )
    suspend fun complete(id: String): Int

    @Query(
        "UPDATE jobs SET stage='PUBLISHING',problem=NULL WHERE id=:id AND stage NOT IN ('CANCELLED','COMPLETE') AND EXISTS (SELECT 1 FROM publications WHERE jobId=:id)"
    )
    suspend fun reclaimPublication(id: String): Int

    @Query("SELECT * FROM media ORDER BY created DESC, id") fun media(): Flow<List<Media>>

    @Query("SELECT * FROM media WHERE id = :id") suspend fun find(id: String): Media?

    @Query("SELECT * FROM media WHERE id IN (:ids)") suspend fun findMedia(ids: List<String>): List<Media>

    @Transaction
    suspend fun mediaInOrder(ids: List<String>): List<Media> {
        val found = ids.distinct().chunked(500).flatMap { findMedia(it) }.associateBy { it.id }
        return ids.mapNotNull(found::get)
    }

    @Insert suspend fun add(media: Media)

    // The migration instrumentation also runs against the previously shipped APK.
    @Query("UPDATE media SET position=:ms, played=:at WHERE id=:id")
    suspend fun position(id: String, ms: Long, at: Long)

    @Query("UPDATE media SET position=:ms, played=COALESCE(:at, played), playbackComplete=COALESCE(:complete, playbackComplete) WHERE id=:id")
    suspend fun savePlayback(id: String, ms: Long, at: Long?, complete: Boolean?)

    @Query("UPDATE media SET favorite=NOT favorite WHERE id=:id") suspend fun favorite(id: String)

    @Query("UPDATE media SET title=:title WHERE id=:id")
    suspend fun rename(id: String, title: String)

    @Query("DELETE FROM media WHERE id=:id") suspend fun remove(id: String)

    @Query("SELECT * FROM jobs ORDER BY created, rowid") fun jobs(): Flow<List<JobRow>>

    @Query("UPDATE jobs SET historyHidden=1 WHERE id=:id AND attempt=:attempt AND historyHidden=0 AND stage IN ('COMPLETE','CANCELLED')")
    suspend fun hideDownloadHistory(id: String, attempt: Int): Int

    @Insert suspend fun enqueue(jobs: List<JobRow>)

    @Query("SELECT * FROM jobs WHERE confirmationId=:id ORDER BY ordinal")
    suspend fun confirmed(id: String): List<JobRow>

    @Transaction
    suspend fun enqueueConfirmed(rows: List<JobRow>): Boolean {
        val confirmation = requireNotNull(rows.first().confirmationId)
        require(rows.withIndex().all { (index, row) -> row.confirmationId == confirmation && row.ordinal == index })
        val existing = confirmed(confirmation)
        if (existing.isEmpty()) {
            enqueue(rows)
            return true
        }
        check(existing.size == rows.size && existing.zip(rows).all { (old, new) ->
            old.id == new.id && old.source == new.source && old.kind == new.kind &&
                old.quality == new.quality && old.destination == new.destination && old.selection == new.selection
        })
        return false
    }

    @Query("SELECT * FROM jobs WHERE " + TRANSFER_KIND_FILTER + " AND stage='QUEUED' AND retryAt<=:now ORDER BY created, rowid LIMIT 1")
    suspend fun next(now: Long = System.currentTimeMillis(), kind: TransferKind = TransferKind.ALL): JobRow?

    @Query("SELECT EXISTS(SELECT 1 FROM jobs WHERE " + TRANSFER_KIND_FILTER + " AND stage IN ('QUEUED','WAITING_WIFI','WAITING_NETWORK'))")
    suspend fun needsScheduler(kind: TransferKind = TransferKind.ALL): Boolean

    @Query("SELECT MIN(retryAt) FROM jobs WHERE " + TRANSFER_KIND_FILTER + " AND stage='QUEUED'")
    suspend fun earliestQueued(kind: TransferKind = TransferKind.ALL): Long?

    @Query("SELECT * FROM jobs WHERE id=:id") suspend fun job(id: String): JobRow?

    @Query(
        "UPDATE jobs SET stage='RESOLVING',retryAt=0,attempt=attempt+1,resumable=0,bytes=0,speed=NULL,total=NULL,problem=NULL WHERE id=:id AND stage='QUEUED' AND retryAt<=:now"
    )
    suspend fun claim(id: String, now: Long = System.currentTimeMillis()): Int

    @Transaction
    suspend fun claimNext(kind: TransferKind = TransferKind.ALL): JobRow? {
        val row = next(kind = kind) ?: return null
        return if (claim(row.id) == 1) job(row.id) else null
    }

    @Query(
        "UPDATE jobs SET stage=:stage, problem=:problem WHERE id=:id AND attempt=:attempt AND stage IN (:previous)"
    )
    suspend fun advance(
        id: String,
        attempt: Int,
        previous: List<Stage>,
        stage: Stage,
        problem: String?,
    ): Int

    suspend fun stage(id: String, attempt: Int, stage: Stage, problem: String? = null): Int {
        val allowed =
            when (stage) {
                Stage.NEEDS_SOURCE,
                Stage.DOWNLOADING -> listOf(Stage.RESOLVING)
                Stage.PROCESSING,
                Stage.WAITING_WIFI,
                Stage.WAITING_NETWORK -> listOf(Stage.RESOLVING, Stage.DOWNLOADING)
                Stage.VERIFYING -> listOf(Stage.PROCESSING)
                Stage.PUBLISHING -> listOf(Stage.VERIFYING)
                Stage.WAITING_STORAGE,
                Stage.FAILED ->
                    listOf(
                        Stage.RESOLVING,
                        Stage.DOWNLOADING,
                        Stage.PROCESSING,
                        Stage.VERIFYING,
                        Stage.PUBLISHING,
                    )
                else -> return 0
            }
        return advance(id, attempt, allowed, stage, problem)
    }

    @Query(
        "UPDATE jobs SET bytes=:bytes,total=:total,speed=:speed WHERE id=:id AND attempt=:attempt AND stage='DOWNLOADING' AND bytes<=:bytes"
    )
    suspend fun progress(id: String, attempt: Int, bytes: Long, total: Long?, speed: Long?)

    @Query(
        "UPDATE jobs SET resumable=:supported WHERE id=:id AND attempt=:attempt AND stage='DOWNLOADING'"
    )
    suspend fun canResume(id: String, attempt: Int, supported: Boolean)

    @Query("UPDATE jobs SET stage='PAUSED' WHERE id=:id AND attempt=:attempt AND stage='DOWNLOADING' AND resumable=1")
    suspend fun pause(id: String, attempt: Int): Int

    @Query(
        "UPDATE jobs SET stage='QUEUED',retryAt=:retryAt,retries=retries+1 WHERE id=:id AND attempt=:attempt AND stage='FAILED' AND retries<3"
    )
    suspend fun transientRetry(id: String, attempt: Int, retryAt: Long = 0): Int

    @Query("""
        UPDATE jobs SET stage='FAILED',problem=:problem,retryAt=:until
        WHERE id=:id AND attempt=:attempt AND stage IN ('RESOLVING','DOWNLOADING')
    """)
    suspend fun deferToServer(id: String, attempt: Int, problem: String, until: Long): Int

    @Transaction
    suspend fun scheduleRetry(id: String, attempt: Int, problem: String, retryAt: Long) {
        if (stage(id, attempt, Stage.FAILED, problem) == 1)
            transientRetry(id, attempt, retryAt)
    }

    @Query(
        "UPDATE jobs SET stage='CANCELLED' WHERE id=:id AND attempt=:attempt AND commitDecided=0 AND stage NOT IN ('COMPLETE','CANCELLED')"
    )
    suspend fun cancel(id: String, attempt: Int): Int

    @Query(
        "UPDATE jobs SET stage='QUEUED',problem=NULL,retries=0,retryAt=0 WHERE id=:id AND attempt=:attempt AND retryAt<=:now AND stage IN ('PAUSED','INTERRUPTED','FAILED','WAITING_NETWORK','WAITING_WIFI','WAITING_STORAGE','NEEDS_SOURCE')"
    )
    suspend fun restart(id: String, attempt: Int, now: Long = System.currentTimeMillis()): Int

    @Query(
        "UPDATE jobs SET stage='INTERRUPTED' WHERE commitDecided=0 AND stage IN ('RESOLVING','DOWNLOADING','PROCESSING','VERIFYING','PUBLISHING')"
    )
    suspend fun interrupt()

    @Query(
        "UPDATE jobs SET stage='INTERRUPTED' WHERE commitDecided=0 AND id=:id AND attempt=:attempt AND stage IN ('RESOLVING','DOWNLOADING','PROCESSING','VERIFYING','PUBLISHING')"
    )
    suspend fun interruptAttempt(id: String, attempt: Int): Int

    @Query("UPDATE jobs SET stage='QUEUED' WHERE id=:id AND attempt=:attempt AND stage IN ('RESOLVING','DOWNLOADING')")
    suspend fun yieldNetwork(id: String, attempt: Int): Int

    @Query("UPDATE jobs SET stage='QUEUED' WHERE id=:id AND attempt=:attempt AND stage='INTERRUPTED'")
    suspend fun resumeAfterSystemStop(id: String, attempt: Int)

    @Query("UPDATE jobs SET stage='INTERRUPTED',problem=:reason WHERE " + TRANSFER_KIND_FILTER +
        " AND stage IN ('QUEUED','WAITING_WIFI','WAITING_NETWORK')")
    suspend fun interruptQueued(kind: TransferKind, reason: String)

    @Query("UPDATE jobs SET stage=:waiting WHERE source NOT LIKE 'media:%' AND stage IN ('QUEUED','WAITING_NETWORK','WAITING_WIFI') AND stage != :waiting")
    suspend fun waitForRoute(waiting: Stage)

    @Query("UPDATE jobs SET stage='QUEUED' WHERE stage='WAITING_WIFI'") suspend fun wakeWifi(): Int

    @Query("UPDATE jobs SET stage='QUEUED' WHERE stage='WAITING_NETWORK'")
    suspend fun wakeNetwork(): Int
}

@Database(
    entities = [Media::class, JobRow::class, Publication::class, PendingRemoval::class, TrackCheckpoint::class, CompletionEvent::class],
    version = 11,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5, spec = ProtectSourceLinks::class), AutoMigration(from = 5, to = 6), AutoMigration(from = 6, to = 7),
        AutoMigration(from = 7, to = 8), AutoMigration(from = 8, to = 9), AutoMigration(from = 9, to = 10), AutoMigration(from = 10, to = 11)],
    exportSchema = true,
)
abstract class FrameDb : RoomDatabase() {
    abstract fun catalog(): Catalog
}
