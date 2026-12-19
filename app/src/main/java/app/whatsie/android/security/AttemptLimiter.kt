package app.whatsie.android.security

/**
 * Limita los intentos de PIN: tras [freeAttempts] fallos bloquea con espera creciente
 * (30 s, 60 s, 120 s... hasta 15 min). El estado vive en memoria.
 */
class AttemptLimiter(
    private val clock: () -> Long,
    private val freeAttempts: Int = 5,
) {
    private var failures = 0
    private var blockedUntil = 0L

    fun remainingBlockMs(): Long = (blockedUntil - clock()).coerceAtLeast(0L)

    fun registerFailure() {
        failures++
        if (failures >= freeAttempts) {
            val step = (failures - freeAttempts).coerceAtMost(5)
            val wait = (BASE_WAIT_MS shl step).coerceAtMost(MAX_WAIT_MS)
            blockedUntil = clock() + wait
        }
    }

    fun reset() {
        failures = 0
        blockedUntil = 0L
    }

    private companion object {
        const val BASE_WAIT_MS = 30_000L
        const val MAX_WAIT_MS = 15 * 60_000L
    }
}
