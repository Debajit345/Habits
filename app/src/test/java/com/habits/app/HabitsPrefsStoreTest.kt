package com.habits.app.data.prefs

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HabitsPrefsStoreTest {

    @Test
    fun unlockPinIsSaltedHashedAndVerifiedStrictly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = HabitsPrefsStore(context)

        assertFalse(prefs.hasUnlockPin())
        assertFalse(prefs.verifyUnlockPin("1234"))

        prefs.setUnlockPin("8492")
        assertTrue(prefs.hasUnlockPin())
        assertTrue(prefs.verifyUnlockPin("8492"))
        assertFalse(prefs.verifyUnlockPin("8491"))
        assertFalse(prefs.verifyUnlockPin("anything"))
    }

    @Test
    fun pinVerificationLocksOutAfterFiveFailedAttempts() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = HabitsPrefsStore(context)
        prefs.setUnlockPin("4829")

        val baseNow = 1_000_000L
        repeat(5) { idx ->
            assertFalse(prefs.verifyUnlockPin("0000", nowMs = baseNow + idx))
        }

        val lockoutMs = prefs.pinLockoutRemainingMs(nowMs = baseNow + 10L)
        assertTrue(lockoutMs >= 29_000L)
        assertFalse(prefs.verifyUnlockPin("4829", nowMs = baseNow + 1_000L))
        assertTrue(prefs.verifyUnlockPin("4829", nowMs = baseNow + 31_000L))
        assertEquals(0L, prefs.pinLockoutRemainingMs(nowMs = baseNow + 31_000L))
    }
}
