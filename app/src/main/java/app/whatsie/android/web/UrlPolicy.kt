package app.whatsie.android.web

import java.net.URI
import java.net.URISyntaxException

/** Decide qué URLs se cargan dentro del WebView y cuáles se delegan al sistema. */
object UrlPolicy {
    const val HOME = "https://web.whatsapp.com"
    private const val HOST = "web.whatsapp.com"
    private val externalSchemes = setOf("http", "https", "mailto", "tel", "sms")

    /** Solo la navegación principal a https://web.whatsapp.com se queda dentro de la app. */
    fun isInternal(url: String): Boolean = try {
        val uri = URI(url)
        uri.scheme.equals("https", ignoreCase = true) && uri.host?.lowercase() == HOST
    } catch (e: URISyntaxException) {
        false
    }

    fun canOpenExternally(url: String): Boolean = try {
        URI(url).scheme?.lowercase() in externalSchemes
    } catch (e: URISyntaxException) {
        false
    }
}
