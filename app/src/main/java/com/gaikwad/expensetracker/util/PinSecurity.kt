package com.gaikwad.expensetracker.util

import java.security.MessageDigest
import java.security.NoSuchAlgorithmException
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

sealed class PinVerifyResult {
    data object Success : PinVerifyResult()
    data class InvalidPin(
        val failedAttempts: Int,
        val attemptsRemainingBeforeLockout: Int
    ) : PinVerifyResult()
    data class LockedOut(val remainingMillis: Long) : PinVerifyResult()
    data object NoPinConfigured : PinVerifyResult()
}

object PinSecurity {
    const val MAX_ATTEMPTS_BEFORE_LOCKOUT = 5
    private const val PBKDF2_ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val PREFIX_SHA256 = "pbkdf2_sha256"
    private const val PREFIX_SHA1 = "pbkdf2_sha1"

    fun isValidPinFormat(pin: String): Boolean {
        return pin.length == 4 && pin.all { it.isDigit() }
    }

    fun generateSalt(): String {
        val random = SecureRandom()
        val saltBytes = ByteArray(16)
        random.nextBytes(saltBytes)
        return saltBytes.toHex()
    }

    fun hashPin(pin: String, saltHex: String): String {
        require(isValidPinFormat(pin)) { "PIN must be 4 digits" }
        require(saltHex.isNotBlank()) { "Salt is required" }

        val saltBytes = saltHex.hexToBytes()
        return try {
            val derived = pbkdf2("PBKDF2WithHmacSHA256", pin, saltBytes, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
            "$PREFIX_SHA256:$PBKDF2_ITERATIONS:${derived.toHex()}"
        } catch (_: NoSuchAlgorithmException) {
            val derived = pbkdf2("PBKDF2WithHmacSHA1", pin, saltBytes, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
            "$PREFIX_SHA1:$PBKDF2_ITERATIONS:${derived.toHex()}"
        }
    }

    fun verifyHash(pin: String, saltHex: String, storedHash: String): Boolean {
        if (!isValidPinFormat(pin) || saltHex.isBlank() || storedHash.isBlank()) {
            return false
        }

        val parts = storedHash.split(":")
        return if (parts.size == 3 && (parts[0] == PREFIX_SHA256 || parts[0] == PREFIX_SHA1)) {
            val algorithm = if (parts[0] == PREFIX_SHA256) "PBKDF2WithHmacSHA256" else "PBKDF2WithHmacSHA1"
            val iterations = parts[1].toIntOrNull() ?: return false
            val expectedBytes = parts[2].hexToBytesOrNull() ?: return false
            val saltBytes = saltHex.hexToBytes()
            val actualBytes = pbkdf2(algorithm, pin, saltBytes, iterations, expectedBytes.size * 8)
            MessageDigest.isEqual(expectedBytes, actualBytes)
        } else {
            // Legacy SHA-256 fallback so existing PINs still unlock and can be upgraded
            val expectedBytes = storedHash.hexToBytesOrNull() ?: return false
            val legacyInput = "gaikwad_pin_v1:$saltHex:$pin"
            val actualBytes = MessageDigest.getInstance("SHA-256")
                .digest(legacyInput.toByteArray(Charsets.UTF_8))
            MessageDigest.isEqual(expectedBytes, actualBytes)
        }
    }

    fun needsRehash(storedHash: String): Boolean {
        return !storedHash.startsWith("$PREFIX_SHA256:$PBKDF2_ITERATIONS:")
    }

    fun computeLockoutDurationMillis(failedAttempts: Int): Long {
        if (failedAttempts < MAX_ATTEMPTS_BEFORE_LOCKOUT) return 0L
        return when (failedAttempts - MAX_ATTEMPTS_BEFORE_LOCKOUT) {
            0 -> 30_000L
            1 -> 60_000L
            2 -> 120_000L
            else -> 300_000L
        }
    }

    private fun pbkdf2(
        algorithm: String,
        pin: String,
        salt: ByteArray,
        iterations: Int,
        keyLengthBits: Int
    ): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, keyLengthBits)
        return try {
            val factory = SecretKeyFactory.getInstance(algorithm)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun String.hexToBytes(): ByteArray {
        return hexToBytesOrNull() ?: toByteArray(Charsets.UTF_8)
    }

    private fun String.hexToBytesOrNull(): ByteArray? {
        if (length % 2 != 0) return null
        return try {
            ByteArray(length / 2) { i ->
                substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        } catch (_: NumberFormatException) {
            null
        }
    }
}
