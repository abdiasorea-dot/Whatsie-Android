package app.whatsie.android.notifications

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import app.whatsie.android.MainActivity
import app.whatsie.android.R

/** Crea canales y muestra las notificaciones nativas de Android. */
class NotificationHelper(private val app: Application) {
    private val nm = app.getSystemService(NotificationManager::class.java)
    private val posted = LinkedHashSet<String>()

    init {
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_MESSAGES, app.getString(R.string.channel_messages), NotificationManager.IMPORTANCE_HIGH).apply {
                description = app.getString(R.string.channel_messages_desc)
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_SERVICE, app.getString(R.string.channel_service), NotificationManager.IMPORTANCE_LOW).apply {
                description = app.getString(R.string.channel_service_desc)
            },
        )
    }

    private fun canPost(): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        app,
        0,
        Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun builder(channel: String, title: String, text: String): Notification.Builder =
        Notification.Builder(app, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openAppIntent())

    /** Muestra un mensaje. Notificaciones del mismo chat (misma etiqueta) se reemplazan entre sí. */
    fun showMessage(title: String, body: String, tag: String, hideContent: Boolean) {
        if (!canPost()) return
        val key = tag.ifEmpty { title }.ifEmpty { "chat" }
        val publicVersion = builder(
            CHANNEL_MESSAGES,
            app.getString(R.string.generic_title),
            app.getString(R.string.generic_text),
        ).setAutoCancel(true).build()
        val notification = if (hideContent) {
            publicVersion
        } else {
            builder(CHANNEL_MESSAGES, title.ifEmpty { app.getString(R.string.generic_title) }, body)
                .setStyle(Notification.BigTextStyle().bigText(body))
                .setCategory(Notification.CATEGORY_MESSAGE)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setPublicVersion(publicVersion)
                .setAutoCancel(true)
                .build()
        }
        nm.notify(key, MESSAGE_ID, notification)
        posted.remove(key)
        posted.add(key)
        while (posted.size > MAX_TRACKED) {
            val oldest = posted.first()
            nm.cancel(oldest, MESSAGE_ID)
            posted.remove(oldest)
        }
    }

    /** Retira los avisos de mensajes (no toca la notificación del servicio). */
    fun clearMessages() {
        posted.forEach { nm.cancel(it, MESSAGE_ID) }
        posted.clear()
    }

    fun buildServiceNotification(): Notification =
        builder(CHANNEL_SERVICE, app.getString(R.string.service_title), app.getString(R.string.service_text))
            .setOngoing(true)
            .build()

    companion object {
        const val CHANNEL_MESSAGES = "messages"
        const val CHANNEL_SERVICE = "service"
        private const val MESSAGE_ID = 1001
        private const val MAX_TRACKED = 30
    }
}
