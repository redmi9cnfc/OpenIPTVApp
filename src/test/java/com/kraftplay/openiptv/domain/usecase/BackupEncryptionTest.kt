package com.kraftplay.openiptv.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.AEADBadTagException

class BackupEncryptionTest {

    @Test
    fun encryptAndDecryptBackup_roundTripsPayload() {
        val json = """{"playlists":[{"name":"Test","url":"http://example.com/p.m3u"}]}"""
        val encrypted = BackupTransferUseCase.encryptBackup(json, "strong-pass-123")

        assertTrue(BackupTransferUseCase.isEncryptedBackup(encrypted))
        assertFalse(encrypted.contains("example.com"))
        assertEquals(json, BackupTransferUseCase.decryptBackup(encrypted, "strong-pass-123"))
    }

    @Test(expected = AEADBadTagException::class)
    fun decryptBackup_throwsOnWrongPassword() {
        val encrypted = BackupTransferUseCase.encryptBackup("""{"ok":true}""", "correct")
        BackupTransferUseCase.decryptBackup(encrypted, "wrong")
    }
}
