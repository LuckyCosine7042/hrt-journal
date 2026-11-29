package org.localjournal.mobile.security

import javax.crypto.AEADBadTagException
import org.junit.Assert.*
import org.junit.Test

class BackupCipherTest {
    @Test fun portableBackupAuthenticatesPasswordAndBytes() {
        val codec = BackupCipher()
        val password = "test fixture".toCharArray()
        val plain = "日记".toByteArray()
        val blob = codec.encrypt(plain, password)
        assertArrayEquals(plain, BackupCipher().decrypt(blob, password))
        assertThrows(AEADBadTagException::class.java) { codec.decrypt(blob, "wrong".toCharArray()) }
        blob[blob.lastIndex] = (blob.last().toInt() xor 1).toByte()
        assertThrows(AEADBadTagException::class.java) { codec.decrypt(blob, password) }
    }
}
