package app.whatsie.android

import app.whatsie.android.web.UserAgents
import org.junit.Assert.assertEquals
import org.junit.Test

class UserAgentsTest {
    @Test fun convertsWebViewUserAgentToDesktopChrome() {
        val ua = "Mozilla/5.0 (Linux; Android 13; Lenovo TB-J616F Build/TKQ1.221114.001; wv) " +
            "AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/130.0.6723.102 Safari/537.36"
        assertEquals(
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.6723.102 Safari/537.36",
            UserAgents.desktopFrom(ua),
        )
    }

    @Test fun removesMobileToken() {
        val ua = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        assertEquals(
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
            UserAgents.desktopFrom(ua),
        )
    }
}
