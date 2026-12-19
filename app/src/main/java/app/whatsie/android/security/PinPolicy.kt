package app.whatsie.android.security

/** Reglas de formato del PIN: entre 4 y 8 dígitos. */
object PinPolicy {
    const val MIN_LENGTH = 4
    const val MAX_LENGTH = 8

    fun isValid(pin: String): Boolean =
        pin.length in MIN_LENGTH..MAX_LENGTH && pin.all { it in '0'..'9' }
}

enum class PinResult { OK, WRONG_PIN, INVALID, BLOCKED }
