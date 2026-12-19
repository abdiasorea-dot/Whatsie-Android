package app.whatsie.android.security

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Decide cuándo corresponde bloquear tras pasar un tiempo en segundo plano. */
object AutoLockPolicy {
    fun shouldLock(
        lockEnabled: Boolean,
        backgroundedAt: Long?,
        now: Long,
        timeoutSeconds: Int,
    ): Boolean = lockEnabled && backgroundedAt != null && now - backgroundedAt >= timeoutSeconds * 1000L
}

/** Estado de bloqueo compartido entre la interfaz y el procesamiento de notificaciones. */
class LockState(private val clock: () -> Long = { SystemClock.elapsedRealtime() }) {
    private val _locked = MutableStateFlow(true)
    val locked: StateFlow<Boolean> = _locked.asStateFlow()

    @Volatile
    var foreground: Boolean = false
        private set

    @Volatile
    private var backgroundedAt: Long? = null

    fun lock() { _locked.value = true }

    fun unlock() { _locked.value = false }

    fun onStart(lockEnabled: Boolean, timeoutSeconds: Int) {
        if (AutoLockPolicy.shouldLock(lockEnabled, backgroundedAt, clock(), timeoutSeconds)) lock()
        foreground = true
        backgroundedAt = null
    }

    fun onStop() {
        foreground = false
        backgroundedAt = clock()
    }

    /** true si el contenido de las notificaciones no debe mostrarse por estar (o deber estar) bloqueada la app. */
    fun contentShouldBeHidden(lockEnabled: Boolean, timeoutSeconds: Int): Boolean =
        lockEnabled && (
            _locked.value ||
                (!foreground && AutoLockPolicy.shouldLock(true, backgroundedAt, clock(), timeoutSeconds))
            )
}
