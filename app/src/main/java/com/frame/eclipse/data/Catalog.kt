package com.frame.eclipse.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "media")
data class Media(
    @PrimaryKey val id: String, val title: String, val fileName: String, val mime: String,
    val duration: Long, val bytes: Long, val height: Int, val created: Long,
    val position: Long = 0, val played: Long = 0, val favorite: Boolean = false,
    val sourceId: String? = null, val exportedUri: String? = null
) {
    val video get() = mime.startsWith("video/")
}

enum class Stage { QUEUED, RESOLVING, DOWNLOADING, PROCESSING, VERIFYING, PUBLISHING, COMPLETE, INTERRUPTED, WAITING_WIFI, FAILED, CANCELLED }

@Entity(tableName = "jobs")
data class JobRow(
    @PrimaryKey val id: String, val source: String, val title: String, val kind: String,
    val quality: Int?, val destination: String?, val created: Long,
    val stage: Stage = Stage.QUEUED, val attempt: Int = 0, val bytes: Long = 0,
    val total: Long? = null, val speed: Long? = null, val problem: String? = null
)

@Dao
interface Catalog {
    @Query("SELECT * FROM media ORDER BY created DESC, id") fun media(): Flow<List<Media>>
    @Query("SELECT * FROM media WHERE id = :id") suspend fun find(id: String): Media?
    @Insert suspend fun add(media: Media)
    @Query("UPDATE media SET position=:ms, played=:at WHERE id=:id") suspend fun position(id: String, ms: Long, at: Long)
    @Query("UPDATE media SET favorite=NOT favorite WHERE id=:id") suspend fun favorite(id: String)
    @Query("UPDATE media SET title=:title WHERE id=:id") suspend fun rename(id: String, title: String)
    @Query("DELETE FROM media WHERE id=:id") suspend fun remove(id: String)
    @Query("SELECT * FROM jobs ORDER BY created, rowid") fun jobs(): Flow<List<JobRow>>
    @Insert suspend fun enqueue(jobs: List<JobRow>)
    @Query("SELECT * FROM jobs WHERE stage='QUEUED' ORDER BY created, rowid LIMIT 1") suspend fun next(): JobRow?
    @Query("SELECT * FROM jobs WHERE id=:id") suspend fun job(id: String): JobRow?
    @Query("UPDATE jobs SET stage='RESOLVING',attempt=attempt+1,bytes=0,speed=NULL,total=NULL,problem=NULL WHERE id=:id AND stage='QUEUED'")
    suspend fun claim(id: String): Int
    @Query("UPDATE jobs SET stage=:stage, problem=:problem WHERE id=:id AND attempt=:attempt AND stage NOT IN ('CANCELLED','COMPLETE','INTERRUPTED')")
    suspend fun stage(id: String, attempt: Int, stage: Stage, problem: String? = null): Int
    @Query("UPDATE jobs SET bytes=:bytes,total=:total,speed=:speed WHERE id=:id AND attempt=:attempt AND stage='DOWNLOADING' AND bytes<=:bytes")
    suspend fun progress(id: String, attempt: Int, bytes: Long, total: Long?, speed: Long?)
    @Query("UPDATE jobs SET stage='CANCELLED' WHERE id=:id AND stage NOT IN ('PUBLISHING','COMPLETE','CANCELLED')")
    suspend fun cancel(id: String): Int
    @Query("UPDATE jobs SET stage='QUEUED',problem=NULL WHERE id=:id AND stage IN ('INTERRUPTED','FAILED','WAITING_WIFI','CANCELLED')")
    suspend fun restart(id: String)
    @Query("UPDATE jobs SET stage='INTERRUPTED' WHERE stage IN ('RESOLVING','DOWNLOADING','PROCESSING','VERIFYING','PUBLISHING')")
    suspend fun interrupt()
    @Query("UPDATE jobs SET stage='QUEUED' WHERE stage='WAITING_WIFI'") suspend fun wakeWifi()
}

@Database(entities = [Media::class, JobRow::class], version = 1, exportSchema = true)
abstract class FrameDb : RoomDatabase() { abstract fun catalog(): Catalog }
