package app.whatsie.android

import android.app.Application
import app.whatsie.android.data.SettingsRepository
import app.whatsie.android.network.ConnectionMonitor
import app.whatsie.android.notifications.NotificationHelper
import app.whatsie.android.security.KeystoreCipher
import app.whatsie.android.security.LockState
import app.whatsie.android.security.PinManager
import app.whatsie.android.web.BridgeEvent
import app.whatsie.android.web.WebEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Contenedor de dependencias de proceso (sin framework de inyección, para mantener el proyecto ligero). */
class AppContainer(app: Application) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val settings = SettingsRepository(app)
    val connection = ConnectionMonitor(app)
    val notifications = NotificationHelper(app)
    val lockState = LockState()
    val pinManager = PinManager(settings, KeystoreCipher())
    val webEngine = WebEngine(app, connection, scope) { handleNotification(it) }

    private fun handleNotification(n: BridgeEvent.Notification) {
        scope.launch {
            val s = settings.settings.first()
            if (!s.notificationsEnabled) return@launch
            val locked = lockState.contentShouldBeHidden(s.lockEnabled, s.autoLockSeconds)
            // Si el usuario está usando la app y no está bloqueada, ya ve el mensaje en pantalla.
            if (lockState.foreground && !locked) return@launch
            notifications.showMessage(n.title, n.body, n.tag, hideContent = s.hideNotificationContent || locked)
        }
    }
}
