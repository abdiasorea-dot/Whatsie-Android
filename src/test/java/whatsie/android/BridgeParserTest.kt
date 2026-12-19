package app.whatsie.android

import app.whatsie.android.web.BridgeEvent
import app.whatsie.android.web.BridgeParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BridgeParserTest {
    @Test fun parsesNotification() {
        val e = BridgeParser.parse("""{"type":"notification","title":"Ana","body":"Hola","tag":"chat1"}""")
        assertEquals(BridgeEvent.Notification("Ana", "Hola", "chat1"), e)
    }

    @Test fun parsesUnreadAndClamps() {
        assertEquals(BridgeEvent.Unread(3), BridgeParser.parse("""{"type":"unread","count":3}"""))
        assertEquals(BridgeEvent.Unread(0), BridgeParser.parse("""{"type":"unread","count":-5}"""))
    }

    @Test fun truncatesLongText() {
        val long = "x".repeat(1000)
        val e = BridgeParser.parse("""{"type":"notification","title":"$long","body":"$long","tag":"$long"}""")
            as BridgeEvent.Notification
        assertEquals(120, e.title.length)
        assertEquals(400, e.body.length)
    }

    @Test fun parsesUxEvents() {
        assertEquals(BridgeEvent.Keyboard(show = false), BridgeParser.parse("""{"type":"hide_keyboard"}"""))
        assertEquals(BridgeEvent.Keyboard(show = true), BridgeParser.parse("""{"type":"show_keyboard"}"""))
        assertEquals(BridgeEvent.Haptic, BridgeParser.parse("""{"type":"haptic"}"""))
        assertEquals(BridgeEvent.ReplyFailed, BridgeParser.parse("""{"type":"reply_failed"}"""))
    }

    @Test fun rejectsGarbage() {
        assertNull(BridgeParser.parse(null))
        assertNull(BridgeParser.parse("no es json"))
        assertNull(BridgeParser.parse("""{"type":"otra-cosa"}"""))
        assertNull(BridgeParser.parse("a".repeat(30_000)))
    }
}
