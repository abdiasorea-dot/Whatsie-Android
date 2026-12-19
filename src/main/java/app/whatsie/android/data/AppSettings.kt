package app.whatsie.android.data

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class OrientationMode { AUTO, LANDSCAPE, PORTRAIT }

/** Preferencias de la app. El PIN nunca se expone aquí: solo se indica si existe ([hasPin]). */
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val zoomPercent: Int = 100,
    val orientation: OrientationMode = OrientationMode.AUTO,
    val desktopMode: Boolean = true,
    val swipeReply: Boolean = true,
    val emojiWithoutKeyboard: Boolean = true,
    val lockEnabled: Boolean = false,
    val hasPin: Boolean = false,
    val biometricEnabled: Boolean = false,
    val autoLockSeconds: Int = 60,
    val secureWindow: Boolean = true,
    val hideNotificationContent: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val keepAliveEnabled: Boolean = false,
    val notificationPermissionAsked: Boolean = false,
)
