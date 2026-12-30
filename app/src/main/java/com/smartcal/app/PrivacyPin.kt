package com.smartcal.app

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Salted PBKDF2 hashing for the 4-digit privacy PIN. The stored value is
 * "v1:<salt hex>:<hash hex>" and never contains the PIN itself.
 */
object PrivacyPin {
    private const val ITERATIONS = 60_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16

    fun isHashed(stored: String): Boolean = stored.startsWith("v1:")

    fun hash(pin: String): String {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        return "v1:" + salt.toHex() + ":" + derive(pin, salt).toHex()
    }

    fun verify(candidate: String, stored: String): Boolean {
        if (stored.isEmpty()) return true
        if (!isHashed(stored)) {
            // Legacy plaintext value from before v2.0.1; caller migrates on success.
            return MessageDigest.isEqual(candidate.toByteArray(), stored.toByteArray())
        }
        val parts = stored.split(":")
        if (parts.size != 3) return false
        return try {
            val salt = parts[1].fromHex()
            val expected = parts[2].fromHex()
            MessageDigest.isEqual(derive(candidate, salt), expected)
        } catch (_: Exception) {
            false
        }
    }

    private fun derive(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, KEY_BITS)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun String.fromHex(): ByteArray {
        require(length % 2 == 0)
        return ByteArray(length / 2) { substring(it * 2, it * 2 + 2).toInt(16).toByte() }
    }
}
