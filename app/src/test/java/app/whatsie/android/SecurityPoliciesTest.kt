package app.whatsie.android

import app.whatsie.android.security.AttemptLimiter
import app.whatsie.android.security.AutoLockPolicy
import app.whatsie.android.security.PinPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityPoliciesTest {
    @Test fun pinFormat() {
        assertTrue(PinPolicy.isValid("1234"))
        assertTrue(PinPolicy.isValid("12345678"))
        assertFalse(PinPolicy.isValid("123"))
        assertFalse(PinPolicy.isValid("123456789"))
        assertFalse(PinPolicy.isValid("12a4"))
        assertFalse(PinPolicy.isValid("12 4"))
        assertFalse(PinPolicy.isValid(""))
    }

    @Test fun autoLock() {
        assertFalse(AutoLockPolicy.shouldLock(false, 0L, 999_999L, 0))
        assertFalse(AutoLockPolicy.shouldLock(true, null, 999_999L, 0))
        assertFalse(AutoLockPolicy.shouldLock(true, 1_000L, 30_999L, 30))
        assertTrue(AutoLockPolicy.shouldLock(true, 1_000L, 31_000L, 30))
        assertTrue(AutoLockPolicy.shouldLock(true, 5_000L, 5_000L, 0))
    }

    @Test fun limiterBlocksAfterFiveFailuresAndGrows() {
        var now = 0L
        val limiter = AttemptLimiter(clock = { now })
        repeat(4) { limiter.registerFailure() }
        assertEquals(0L, limiter.remainingBlockMs())
        limiter.registerFailure()
        assertEquals(30_000L, limiter.remainingBlockMs())
        now += 30_000L
        assertEquals(0L, limiter.remainingBlockMs())
        limiter.registerFailure()
        assertEquals(60_000L, limiter.remainingBlockMs())
        limiter.reset()
        assertEquals(0L, limiter.remainingBlockMs())
    }

    @Test fun limiterWaitIsCapped() {
        val limiter = AttemptLimiter(clock = { 0L })
        repeat(40) { limiter.registerFailure() }
        assertEquals(15 * 60_000L, limiter.remainingBlockMs())
    }
}
