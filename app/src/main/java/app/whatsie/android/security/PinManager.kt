package app.whatsie.android.security

import app.whatsie.android.data.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Gestiona el PIN. Nunca se guarda en claro: se deriva con PBKDF2-HMAC-SHA256 (sal aleatoria)
 * y el resultado (sal + hash) se cifra con una clave del Android Keystore antes de persistirlo.
 */
class PinManager(
    private val repo: SettingsRepository,
    private val cipher: KeystoreCipher,
) {
    private fun buildRecord(pin: String): String {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        return cipher.encrypt(salt + derive(pin, salt))
    }

    /** Guarda el PIN y activa el bloqueo. */
    suspend fun enable(pin: String) {
        require(PinPolicy.isValid(pin)) { "PIN inválido" }
        val record = withContext(Dispatchers.Default) { buildRecord(pin) }
        repo.enableLock(record)
    }

    /** Sustituye el PIN sin tocar el resto de ajustes. */
    suspend fun replace(pin: String) {
        require(PinPolicy.isValid(pin)) { "PIN inválido" }
        val record = withContext(Dispatchers.Default) { buildRecord(pin) }
        repo.setPinRecord(record)
    }

    suspend fun disable() = repo.disableLock()

    suspend fun verify(pin: String): Boolean {
        val record = repo.pinRecord() ?: return false
        return withContext(Dispatchers.Default) {
            val raw = cipher.decrypt(record) ?: return@withContext false
            if (raw.size != SALT_BYTES + HASH_BYTES) return@withContext false
            val salt = raw.copyOfRange(0, SALT_BYTES)
            val expected = raw.copyOfRange(SALT_BYTES, raw.size)
            MessageDigest.isEqual(expected, derive(pin, salt))
        }
    }

    private fun derive(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, HASH_BYTES * 8)
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private companion object {
        const val SALT_BYTES = 16
        const val HASH_BYTES = 32
        const val ITERATIONS = 120_000
    }
}
