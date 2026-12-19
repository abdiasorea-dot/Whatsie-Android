package app.whatsie.android

import app.whatsie.android.web.ThemeScript
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeScriptTest {
    @Test fun embedsRequestedMode() {
        assertTrue(ThemeScript.js(true).trimEnd().endsWith("})('dark');"))
        assertTrue(ThemeScript.js(false).trimEnd().endsWith("})('light');"))
        assertTrue(ThemeScript.js(null).trimEnd().endsWith("})('system');"))
    }

    @Test fun leavesNoPlaceholder() {
        assertFalse(ThemeScript.js(true).contains("__MODE__"))
    }
}
