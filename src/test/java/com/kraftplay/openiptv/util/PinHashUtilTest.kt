package com.kraftplay.openiptv.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinHashUtilTest {

    @Test
    fun hashAndVerify_usesSaltedPbkdf2AndVerifiesCorrectly() {
        val hash1 = PinHashUtil.hash("1234")
        val hash2 = PinHashUtil.hash("1234")

        assertTrue(PinHashUtil.isHashed(hash1))
        assertNotEquals(hash1, hash2)
        assertTrue(PinHashUtil.verify("1234", hash1))
        assertFalse(PinHashUtil.verify("9999", hash1))
    }

    @Test
    fun verify_supportsLegacyPlaintextAndEmptyPin() {
        assertFalse(PinHashUtil.isHashed("4321"))
        assertTrue(PinHashUtil.verify("4321", "4321"))
        assertFalse(PinHashUtil.verify("0000", "4321"))
        assertTrue(PinHashUtil.verify("anything", ""))
    }
}
