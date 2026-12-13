package com.example.data.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Pure-JVM & Android API 24+ safe PBKDF2WithHmacSHA256 password and token hashing utility.
 */
object PasswordHasher {
  private const val ITERATIONS = 12_000
  private const val KEY_LENGTH_BITS = 256
  private val secureRandom = SecureRandom()

  fun hashPassword(password: String): String {
    val salt = ByteArray(16)
    secureRandom.nextBytes(salt)
    val hash = pbkdf2(password.toCharArray(), salt)
    return "pbkdf2_sha256\$$ITERATIONS\$${toHex(salt)}\$${toHex(hash)}"
  }

  fun verifyPassword(password: String, stored: String): Boolean {
    val parts = stored.split('$')
    if (parts.size != 4 || parts[0] != "pbkdf2_sha256") return false
    val salt = fromHex(parts[2]) ?: return false
    val expectedHash = fromHex(parts[3]) ?: return false
    val actualHash = pbkdf2(password.toCharArray(), salt)
    return MessageDigest.isEqual(actualHash, expectedHash)
  }

  fun sha256Hex(raw: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
    return toHex(digest)
  }

  fun generateToken(): String {
    val bytes = ByteArray(32)
    secureRandom.nextBytes(bytes)
    return toHex(bytes)
  }

  private fun pbkdf2(chars: CharArray, salt: ByteArray): ByteArray {
    val spec = PBEKeySpec(chars, salt, ITERATIONS, KEY_LENGTH_BITS)
    return try {
      SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    } finally {
      spec.clearPassword()
    }
  }

  private fun toHex(bytes: ByteArray): String =
    bytes.joinToString("") { "%02x".format(it) }

  private fun fromHex(hex: String): ByteArray? {
    if (hex.length % 2 != 0) return null
    return runCatching {
      ByteArray(hex.length / 2) { idx ->
        hex.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
      }
    }.getOrNull()
  }
}
