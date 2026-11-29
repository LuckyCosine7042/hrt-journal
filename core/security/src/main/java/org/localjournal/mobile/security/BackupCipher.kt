package org.localjournal.mobile.security

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Portable, authenticated v1 envelope. The caller owns the password and clears it after use. */
class BackupCipher {
    private val random = SecureRandom()
    private val magic = "JMLB1".toByteArray(Charsets.US_ASCII)

    fun encrypt(snapshot: ByteArray, password: CharArray): ByteArray {
        val salt = ByteArray(16).also(random::nextBytes)
        val iv = ByteArray(12).also(random::nextBytes)
        val header = magic + salt + iv
        val cipher = cipher(Cipher.ENCRYPT_MODE, password, salt, iv, header)
        return header + cipher.doFinal(snapshot)
    }

    fun decrypt(envelope: ByteArray, password: CharArray): ByteArray {
        require(envelope.size >= 49 && envelope.copyOfRange(0, 5).contentEquals(magic))
        val cipher = cipher(Cipher.DECRYPT_MODE, password, envelope.copyOfRange(5, 21),
            envelope.copyOfRange(21, 33), envelope.copyOfRange(0, 33))
        return cipher.doFinal(envelope, 33, envelope.size - 33)
    }

    private fun cipher(mode: Int, password: CharArray, salt: ByteArray, iv: ByteArray, header: ByteArray): Cipher {
        require(password.isNotEmpty())
        val spec = PBEKeySpec(password, salt, 600_000, 256)
        try {
            val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            try {
                return Cipher.getInstance("AES/GCM/NoPadding").apply {
                    init(mode, SecretKeySpec(bytes, "AES"), GCMParameterSpec(128, iv))
                    updateAAD(header)
                }
            } finally { bytes.fill(0) }
        } finally { spec.clearPassword() }
    }
}
