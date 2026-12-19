package app.whatsie.android

import app.whatsie.android.web.UxScript
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UxScriptTest {
    @Test fun embedsConfiguration() {
        assertTrue(UxScript.js(true, false).contains("{ swipeReply: true, noKeyboard: false }"))
        assertTrue(UxScript.js(false, true).contains("{ swipeReply: false, noKeyboard: true }"))
    }

    @Test fun leavesNoPlaceholders() {
        val js = UxScript.js(true, true)
        assertFalse(js.contains("__SWIPE__"))
        assertFalse(js.contains("__NOKB__"))
    }
}
