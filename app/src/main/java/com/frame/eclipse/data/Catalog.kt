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
) {
    val video
        get() = mime.startsWith("video/")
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
    FAILED,
    CANCELLED,
}

@Entity(tableName = "jobs")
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
    val expectedDurationMs: Long? = null,
    @ColumnInfo(defaultValue = "0") val silentVideo: Boolean = false,
)

@Entity(tableName = "publications")
data class Publication(
    @PrimaryKey val jobId: String,
    @Embedded(prefix = "m_") val media: Media,
    val stagedName: String,
    val tree: String?,
    val document: String? = null,
    val copied: Boolean = false,
)

@Dao
interface Catalog {
    @Insert suspend fun prepare(entry: Publication)

    @Update suspend fun update(entry: Publication)

    @Query("SELECT * FROM publications ORDER BY jobId") suspend fun pending(): List<Publication>

    @Query("SELECT * FROM publications WHERE jobId=:id")
    suspend fun pending(id: String): Publication?

    @Query("DELETE FROM publications WHERE jobId=:id") suspend fun indexed(id: String)

    @Query(
        "UPDATE jobs SET stage='COMPLETE',problem=NULL WHERE id=:id AND stage NOT IN ('CANCELLED','COMPLETE')"
    )
    suspend fun complete(id: String)

    @Query(
        "UPDATE jobs SET stage='PUBLISHING',problem=NULL WHERE id=:id AND stage NOT IN ('CANCELLED','COMPLETE') AND EXISTS (SELECT 1 FROM publications WHERE jobId=:id)"
    )
    suspend fun reclaimPublication(id: String): Int

    @Query("SELECT * FROM media ORDER BY created DESC, id") fun media(): Flow<List<Media>>

    @Query("SELECT * FROM media WHERE id = :id") suspend fun find(id: String): Media?

    @Insert suspend fun add(media: Media)

    @Query("UPDATE media SET position=:ms, played=:at WHERE id=:id")
    suspend fun position(id: String, ms: Long, at: Long)

    @Query("UPDATE media SET favorite=NOT favorite WHERE id=:id") suspend fun favorite(id: String)

    @Query("UPDATE media SET title=:title WHERE id=:id")
    suspend fun rename(id: String, title: String)

    @Query("DELETE FROM media WHERE id=:id") suspend fun remove(id: String)

    @Query("SELECT * FROM jobs ORDER BY created, rowid") fun jobs(): Flow<List<JobRow>>

    @Insert suspend fun enqueue(jobs: List<JobRow>)

    @Query("SELECT * FROM jobs WHERE stage='QUEUED' ORDER BY created, rowid LIMIT 1")
    suspend fun next(): JobRow?

    @Query("SELECT * FROM jobs WHERE id=:id") suspend fun job(id: String): JobRow?

    @Query(
        "UPDATE jobs SET stage='RESOLVING',attempt=attempt+1,resumable=0,bytes=0,speed=NULL,total=NULL,problem=NULL WHERE id=:id AND stage='QUEUED'"
    )
    suspend fun claim(id: String): Int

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
                Stage.DOWNLOADING -> listOf(Stage.RESOLVING)
                Stage.PROCESSING,
                Stage.WAITING_WIFI,
                Stage.WAITING_NETWORK -> listOf(Stage.RESOLVING, Stage.DOWNLOADING)
                Stage.VERIFYING -> listOf(Stage.PROCESSING)
                Stage.PUBLISHING -> listOf(Stage.VERIFYING)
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

    @Query("UPDATE jobs SET stage='PAUSED' WHERE id=:id AND stage='DOWNLOADING' AND resumable=1")
    suspend fun pause(id: String): Int

    @Query(
        "UPDATE jobs SET stage='QUEUED',retries=retries+1 WHERE id=:id AND attempt=:attempt AND stage='FAILED' AND retries<3"
    )
    suspend fun transientRetry(id: String, attempt: Int): Int

    @Query(
        "UPDATE jobs SET stage='CANCELLED' WHERE id=:id AND stage NOT IN ('PUBLISHING','COMPLETE','CANCELLED')"
    )
    suspend fun cancel(id: String): Int

    @Query(
        "UPDATE jobs SET stage='QUEUED',problem=NULL,retries=0 WHERE id=:id AND stage IN ('PAUSED','INTERRUPTED','FAILED','WAITING_NETWORK','WAITING_WIFI','CANCELLED')"
    )
    suspend fun restart(id: String)

    @Query(
        "UPDATE jobs SET stage='INTERRUPTED' WHERE stage IN ('RESOLVING','DOWNLOADING','PROCESSING','VERIFYING','PUBLISHING')"
    )
    suspend fun interrupt()

    @Query(
        "UPDATE jobs SET stage='INTERRUPTED' WHERE id=:id AND attempt=:attempt AND stage IN ('RESOLVING','DOWNLOADING','PROCESSING','VERIFYING','PUBLISHING')"
    )
    suspend fun interruptAttempt(id: String, attempt: Int): Int

    @Query("UPDATE jobs SET stage='QUEUED' WHERE stage='WAITING_WIFI'") suspend fun wakeWifi(): Int

    @Query("UPDATE jobs SET stage='QUEUED' WHERE stage='WAITING_NETWORK'")
    suspend fun wakeNetwork(): Int
}

@Database(
    entities = [Media::class, JobRow::class, Publication::class],
    version = 3,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
    exportSchema = true,
)
abstract class FrameDb : RoomDatabase() {
    abstract fun catalog(): Catalog
}
