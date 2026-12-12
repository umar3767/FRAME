package com.frame.eclipse.acquisition

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.frame.eclipse.FrameApp
import com.frame.eclipse.MainActivity
import com.frame.eclipse.R
import com.frame.eclipse.data.CompletionBatch
import com.frame.eclipse.data.Preferences
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

internal class CompletionDispatcher(private val app: FrameApp) {
    companion object { const val OPEN_COMPLETED = "com.frame.eclipse.action.OPEN_COMPLETED" }
    private val owner = UUID.randomUUID().toString()
    private val messages = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val notices = messages.asSharedFlow()

    suspend fun run() {
        val dao = app.db.catalog()
        while (currentCoroutineContext().isActive) {
            val due = dao.nextCompletion().filterNotNull().first()
            val wait = due - System.currentTimeMillis()
            if (wait in 1..30_000) delay(wait) else delay(1200)
            val batch = dao.leaseCompletions(owner, System.currentTimeMillis()) ?: continue
            val text = if (batch.events.size == 1) app.getString(R.string.completed_media, batch.events.single().title)
                else app.getString(R.string.completed_count, batch.events.size)
            try {
                post(batch, text)
            } catch (_: SecurityException) {
                // Android may revoke the drawer permission between the check and notify.
            } catch (_: RuntimeException) {
                // Leave the lease for retry. The group tag and sound-attempt marker are durable.
                continue
            }
            if (dao.finishCompletions(batch.groupId, owner) > 0) messages.emit(text)
        }
    }

    private suspend fun post(batch: CompletionBatch, text: String) {
        val notifications = NotificationManagerCompat.from(app)
        if (!notifications.areNotificationsEnabled() || (Build.VERSION.SDK_INT >= 33 &&
                app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)) return
        val manager = app.getSystemService(NotificationManager::class.java)
        val channel = "finished_transfers"
        manager.createNotificationChannel(NotificationChannel(channel, app.getString(R.string.finished),
            NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(app, 0, Intent(app, MainActivity::class.java)
            .setAction(OPEN_COMPLETED).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val sound = batch.trySound && app.prefs.values.first()[Preferences.completionSound] != false
        val notice = NotificationCompat.Builder(app, channel).setSmallIcon(R.drawable.mark)
            .setContentTitle(app.getString(R.string.download_finished)).setContentText(text)
            .setContentIntent(open).setOnlyAlertOnce(true).setAutoCancel(true).setSilent(!sound)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).build()
        notifications.notify(batch.groupId, 43, notice)
    }
}
