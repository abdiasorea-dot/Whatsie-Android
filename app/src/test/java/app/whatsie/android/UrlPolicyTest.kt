package app.whatsie.android

import app.whatsie.android.web.UrlPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlPolicyTest {
    @Test fun whatsappWebIsInternal() {
        assertTrue(UrlPolicy.isInternal("https://web.whatsapp.com/"))
        assertTrue(UrlPolicy.isInternal("https://WEB.whatsapp.com/send?phone=1"))
    }

    @Test fun otherHostsAreNotInternal() {
        assertFalse(UrlPolicy.isInternal("http://web.whatsapp.com/"))
        assertFalse(UrlPolicy.isInternal("https://evil.com/"))
        assertFalse(UrlPolicy.isInternal("https://web.whatsapp.com.evil.com/"))
        assertFalse(UrlPolicy.isInternal("https://evil.com/?u=https://web.whatsapp.com"))
        assertFalse(UrlPolicy.isInternal("javascript:alert(1)"))
        assertFalse(UrlPolicy.isInternal("file:///etc/passwd"))
        assertFalse(UrlPolicy.isInternal("not a url"))
    }

    @Test fun externalSchemesAreRestricted() {
        assertTrue(UrlPolicy.canOpenExternally("https://faq.whatsapp.com/"))
        assertTrue(UrlPolicy.canOpenExternally("mailto:a@b.com"))
        assertTrue(UrlPolicy.canOpenExternally("tel:123"))
        assertFalse(UrlPolicy.canOpenExternally("intent://scan/#Intent;end"))
        assertFalse(UrlPolicy.canOpenExternally("file:///sdcard/x"))
        assertFalse(UrlPolicy.canOpenExternally("javascript:alert(1)"))
    }
}
