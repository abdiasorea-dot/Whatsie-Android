package app.whatsie.android.web

object UserAgents {
    private val platform = Regex("""\(Linux; Android[^)]*\)""")
    private val version = Regex(""" Version/\d+(\.\d+)*""")

    /**
     * Convierte el User-Agent de WebView en uno de Chrome de escritorio (Linux) conservando la versión
     * real de Chromium instalada, para que WhatsApp Web no la rechace por antigua.
     */
    fun desktopFrom(default: String): String =
        platform.replace(default, "(X11; Linux x86_64)")
            .replace(version, "")
            .replace(" Mobile", "")
}
