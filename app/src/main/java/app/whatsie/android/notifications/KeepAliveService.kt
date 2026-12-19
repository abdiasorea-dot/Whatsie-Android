package app.whatsie.android.notifications

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import app.whatsie.android.WhatsieApplication

/**
 * Servicio en primer plano opcional. Mantiene vivo el proceso (y con él el WebView con la sesión de
 * WhatsApp Web) para que las notificaciones puedan llegar con la app cerrada. Muestra una
 * notificación permanente, como exige Android.
 */
class KeepAliveService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val container = (application as WhatsieApplication).container
        val notification = container.notifications.buildServiceNotification()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        // Si el sistema reinicia el servicio sin la Activity, hay que recrear la sesión web.
        container.webEngine.ensureLoaded()
        return START_STICKY
    }

    companion object {
        private const val NOTIFICATION_ID = 2001
        private const val TAG = "KeepAliveService"

        fun start(context: Context) {
            try {
                context.startForegroundService(Intent(context, KeepAliveService::class.java))
            } catch (e: RuntimeException) {
                Log.w(TAG, "No se pudo iniciar el servicio en primer plano", e)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, KeepAliveService::class.java))
        }
    }
}
