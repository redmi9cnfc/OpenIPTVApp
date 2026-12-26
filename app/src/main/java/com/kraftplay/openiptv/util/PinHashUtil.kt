package com.kraftplay.openiptv.util

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * PBKDF2-HMAC-SHA256 helper for storing and verifying parental control PINs without plaintext storage.
 * Supports verifying legacy plaintext PINs so existing users can be migrated transparently.
 */
object PinHashUtil {
    private const val PREFIX = "pbkdf2$"
    private const val ITERATIONS = 10_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16

    fun isHashed(storedValue: String): Boolean = storedValue.startsWith(PREFIX)

    fun hash(pin: String): String {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val derived = deriveKey(pin, salt)
        val encoder = Base64.getEncoder()
        return "$PREFIX${encoder.encodeToString(salt)}$${encoder.encodeToString(derived)}"
    }

    fun verify(pin: String, storedValue: String): Boolean {
        if (storedValue.isEmpty()) return true
        if (!isHashed(storedValue)) {
            return MessageDigest.isEqual(
                pin.toByteArray(Charsets.UTF_8),
                storedValue.toByteArray(Charsets.UTF_8)
            )
        }
        val parts = storedValue.removePrefix(PREFIX).split('$')
        if (parts.size != 2) return false
        val decoder = Base64.getDecoder()
        val salt = runCatching { decoder.decode(parts[0]) }.getOrNull() ?: return false
        val expected = runCatching { decoder.decode(parts[1]) }.getOrNull() ?: return false
        val actual = deriveKey(pin, salt)
        return MessageDigest.isEqual(actual, expected)
    }

    private fun deriveKey(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
