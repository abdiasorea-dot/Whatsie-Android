package app.whatsie.android.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "whatsie_settings")

/**
 * Persistencia de preferencias con DataStore.
 * El registro del PIN se guarda ya cifrado con Android Keystore (ver [app.whatsie.android.security.PinManager]).
 */
class SettingsRepository(context: Context) {
    private val store = context.applicationContext.settingsStore

    private object K {
        val THEME = stringPreferencesKey("theme")
        val ZOOM = intPreferencesKey("zoom")
        val ORIENTATION = stringPreferencesKey("orientation")
        val DESKTOP = booleanPreferencesKey("desktop_mode")
        val SWIPE_REPLY = booleanPreferencesKey("swipe_reply")
        val EMOJI_NO_KB = booleanPreferencesKey("emoji_without_keyboard")
        val LOCK = booleanPreferencesKey("lock_enabled")
        val BIOMETRIC = booleanPreferencesKey("biometric")
        val AUTOLOCK = intPreferencesKey("autolock_seconds")
        val SECURE = booleanPreferencesKey("secure_window")
        val HIDE = booleanPreferencesKey("hide_notification_content")
        val NOTIF = booleanPreferencesKey("notifications")
        val KEEP_ALIVE = booleanPreferencesKey("keep_alive")
        val PERM_ASKED = booleanPreferencesKey("notif_permission_asked")
        val PIN_RECORD = stringPreferencesKey("pin_record")
    }

    val settings: Flow<AppSettings> = store.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p ->
            AppSettings(
                themeMode = p[K.THEME].toEnum(ThemeMode.SYSTEM),
                zoomPercent = (p[K.ZOOM] ?: 100).coerceIn(50, 150),
                orientation = p[K.ORIENTATION].toEnum(OrientationMode.AUTO),
                desktopMode = p[K.DESKTOP] ?: true,
                swipeReply = p[K.SWIPE_REPLY] ?: true,
                emojiWithoutKeyboard = p[K.EMOJI_NO_KB] ?: true,
                lockEnabled = p[K.LOCK] ?: false,
                hasPin = p[K.PIN_RECORD] != null,
                biometricEnabled = p[K.BIOMETRIC] ?: false,
                autoLockSeconds = p[K.AUTOLOCK] ?: 60,
                secureWindow = p[K.SECURE] ?: true,
                hideNotificationContent = p[K.HIDE] ?: false,
                notificationsEnabled = p[K.NOTIF] ?: true,
                keepAliveEnabled = p[K.KEEP_ALIVE] ?: false,
                notificationPermissionAsked = p[K.PERM_ASKED] ?: false,
            )
        }

    suspend fun setThemeMode(v: ThemeMode) = store.edit { it[K.THEME] = v.name }
    suspend fun setZoom(v: Int) = store.edit { it[K.ZOOM] = v.coerceIn(50, 150) }
    suspend fun setOrientation(v: OrientationMode) = store.edit { it[K.ORIENTATION] = v.name }
    suspend fun setDesktopMode(v: Boolean) = store.edit { it[K.DESKTOP] = v }
    suspend fun setSwipeReply(v: Boolean) = store.edit { it[K.SWIPE_REPLY] = v }
    suspend fun setEmojiWithoutKeyboard(v: Boolean) = store.edit { it[K.EMOJI_NO_KB] = v }
    suspend fun setLockEnabled(v: Boolean) = store.edit { it[K.LOCK] = v }
    suspend fun setBiometric(v: Boolean) = store.edit { it[K.BIOMETRIC] = v }
    suspend fun setAutoLockSeconds(v: Int) = store.edit { it[K.AUTOLOCK] = v.coerceAtLeast(0) }
    suspend fun setSecureWindow(v: Boolean) = store.edit { it[K.SECURE] = v }
    suspend fun setHideNotificationContent(v: Boolean) = store.edit { it[K.HIDE] = v }
    suspend fun setNotificationsEnabled(v: Boolean) = store.edit { it[K.NOTIF] = v }
    suspend fun setKeepAlive(v: Boolean) = store.edit { it[K.KEEP_ALIVE] = v }
    suspend fun setNotificationPermissionAsked(v: Boolean) = store.edit { it[K.PERM_ASKED] = v }

    suspend fun pinRecord(): String? = store.data.first()[K.PIN_RECORD]

    suspend fun setPinRecord(record: String?) = store.edit {
        if (record == null) it.remove(K.PIN_RECORD) else it[K.PIN_RECORD] = record
    }

    /** Activa el bloqueo guardando el PIN y la bandera en una sola transacción. */
    suspend fun enableLock(record: String) = store.edit {
        it[K.PIN_RECORD] = record
        it[K.LOCK] = true
    }

    /** Desactiva el bloqueo y borra todo rastro del PIN. */
    suspend fun disableLock() = store.edit {
        it.remove(K.PIN_RECORD)
        it[K.LOCK] = false
        it[K.BIOMETRIC] = false
    }
}

private inline fun <reified E : Enum<E>> String?.toEnum(default: E): E =
    enumValues<E>().firstOrNull { it.name == this } ?: default
