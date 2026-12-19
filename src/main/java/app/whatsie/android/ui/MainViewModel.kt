package app.whatsie.android.ui

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.whatsie.android.WhatsieApplication
import app.whatsie.android.data.AppSettings
import app.whatsie.android.data.OrientationMode
import app.whatsie.android.data.ThemeMode
import app.whatsie.android.security.AttemptLimiter
import app.whatsie.android.security.PinPolicy
import app.whatsie.android.security.PinResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class UnlockUi(val wrongPin: Boolean = false, val blockedSeconds: Int = 0)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val container = (app as WhatsieApplication).container
    private val repo = container.settings
    private val pins = container.pinManager
    private val lock = container.lockState
    private val limiter = AttemptLimiter(clock = { SystemClock.elapsedRealtime() })

    val engine = container.webEngine
    val online: StateFlow<Boolean> = container.connection.isOnline
    val locked: StateFlow<Boolean> = lock.locked

    /** null mientras se leen las preferencias del disco. */
    val settings: StateFlow<AppSettings?> =
        repo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _unlockUi = MutableStateFlow(UnlockUi())
    val unlockUi: StateFlow<UnlockUi> = _unlockUi.asStateFlow()

    init {
        viewModelScope.launch {
            settings.filterNotNull().collect { s ->
                if (!s.lockEnabled) lock.unlock()
                engine.applySettings(s)
                engine.ensureLoaded()
            }
        }
    }

    // ------------------------------------------------------------ ciclo de vida

    fun onAppStart() {
        val s = settings.value
        lock.onStart(s?.lockEnabled ?: false, s?.autoLockSeconds ?: 60)
        container.notifications.clearMessages()
        engine.setForeground(true, s?.keepAliveEnabled ?: false)
    }

    fun onAppStop() {
        lock.onStop()
        engine.setForeground(false, settings.value?.keepAliveEnabled ?: false)
    }

    // ------------------------------------------------------------ bloqueo

    fun submitPin(pin: String) {
        viewModelScope.launch {
            val blocked = limiter.remainingBlockMs()
            if (blocked > 0) {
                _unlockUi.value = UnlockUi(wrongPin = false, blockedSeconds = ((blocked + 999) / 1000).toInt())
                return@launch
            }
            if (pins.verify(pin)) {
                limiter.reset()
                _unlockUi.value = UnlockUi()
                lock.unlock()
            } else {
                limiter.registerFailure()
                val wait = limiter.remainingBlockMs()
                _unlockUi.value = UnlockUi(wrongPin = true, blockedSeconds = ((wait + 999) / 1000).toInt())
            }
        }
    }

    fun unlockWithBiometric() {
        limiter.reset()
        _unlockUi.value = UnlockUi()
        lock.unlock()
    }

    fun lockNow() = lock.lock()

    /** "Olvidé mi PIN": borra el PIN y la sesión de WhatsApp para que nadie pueda leer los chats. */
    fun resetAll() {
        viewModelScope.launch {
            engine.clearSession()
            pins.disable()
            limiter.reset()
            _unlockUi.value = UnlockUi()
            lock.unlock()
        }
    }

    fun enableLock(pin: String, onResult: (PinResult) -> Unit) {
        if (!PinPolicy.isValid(pin)) return onResult(PinResult.INVALID)
        viewModelScope.launch {
            pins.enable(pin)
            onResult(PinResult.OK)
        }
    }

    fun changePin(oldPin: String, newPin: String, onResult: (PinResult) -> Unit) {
        if (!PinPolicy.isValid(newPin)) return onResult(PinResult.INVALID)
        viewModelScope.launch {
            onResult(checkOld(oldPin) ?: run { pins.replace(newPin); PinResult.OK })
        }
    }

    fun disableLock(pin: String, onResult: (PinResult) -> Unit) {
        viewModelScope.launch {
            onResult(checkOld(pin) ?: run { pins.disable(); PinResult.OK })
        }
    }

    /** null si el PIN es correcto; si no, el motivo. */
    private suspend fun checkOld(pin: String): PinResult? {
        if (limiter.remainingBlockMs() > 0) return PinResult.BLOCKED
        if (pins.verify(pin)) {
            limiter.reset()
            return null
        }
        limiter.registerFailure()
        return if (limiter.remainingBlockMs() > 0) PinResult.BLOCKED else PinResult.WRONG_PIN
    }

    // ------------------------------------------------------------ ajustes

    fun setThemeMode(v: ThemeMode) = launch { repo.setThemeMode(v) }
    fun setZoom(v: Int) = launch { repo.setZoom(v) }
    fun setOrientation(v: OrientationMode) = launch { repo.setOrientation(v) }
    fun setDesktopMode(v: Boolean) = launch { repo.setDesktopMode(v) }
    fun setSwipeReply(v: Boolean) = launch { repo.setSwipeReply(v) }
    fun setEmojiWithoutKeyboard(v: Boolean) = launch { repo.setEmojiWithoutKeyboard(v) }
    fun setBiometric(v: Boolean) = launch { repo.setBiometric(v) }
    fun setAutoLockSeconds(v: Int) = launch { repo.setAutoLockSeconds(v) }
    fun setSecureWindow(v: Boolean) = launch { repo.setSecureWindow(v) }
    fun setHideNotificationContent(v: Boolean) = launch { repo.setHideNotificationContent(v) }
    fun setNotificationsEnabled(v: Boolean) = launch { repo.setNotificationsEnabled(v) }
    fun setKeepAlive(v: Boolean) = launch { repo.setKeepAlive(v) }
    fun markNotificationPermissionAsked() = launch { repo.setNotificationPermissionAsked(true) }

    // ------------------------------------------------------------ sesión web

    fun reload() = engine.reload()

    fun logout() = engine.clearSession()

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
