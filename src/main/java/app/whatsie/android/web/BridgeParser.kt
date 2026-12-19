package app.whatsie.android.web

import org.json.JSONException
import org.json.JSONObject

/** Eventos que el script inyectado envía a la app. */
sealed interface BridgeEvent {
    data class Notification(val title: String, val body: String, val tag: String) : BridgeEvent
    data class Unread(val count: Int) : BridgeEvent

    /** Pedido de la página para ocultar o volver a mostrar el teclado en pantalla. */
    data class Keyboard(val show: Boolean) : BridgeEvent

    /** Vibración corta al cruzar el umbral del gesto de responder. */
    data object Haptic : BridgeEvent

    /** El gesto de responder no encontró los botones de WhatsApp Web (su interfaz cambió). */
    data object ReplyFailed : BridgeEvent
}

/** Valida y limita el tamaño de los mensajes que llegan desde la página web (entrada no confiable). */
object BridgeParser {
    private const val MAX_RAW = 20_000

    fun parse(raw: String?): BridgeEvent? {
        if (raw == null || raw.length > MAX_RAW) return null
        return try {
            val o = JSONObject(raw)
            when (o.optString("type")) {
                "notification" -> BridgeEvent.Notification(
                    title = o.optString("title").take(120),
                    body = o.optString("body").take(400),
                    tag = o.optString("tag").take(120),
                )
                "unread" -> BridgeEvent.Unread(o.optInt("count").coerceIn(0, 99_999))
                "hide_keyboard" -> BridgeEvent.Keyboard(show = false)
                "show_keyboard" -> BridgeEvent.Keyboard(show = true)
                "haptic" -> BridgeEvent.Haptic
                "reply_failed" -> BridgeEvent.ReplyFailed
                else -> null
            }
        } catch (e: JSONException) {
            null
        }
    }
}
