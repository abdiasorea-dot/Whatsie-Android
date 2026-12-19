package app.whatsie.android.web

import android.annotation.SuppressLint
import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.MutableContextWrapper
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.net.http.SslError
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.webkit.ScriptHandler
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import app.whatsie.android.data.AppSettings
import app.whatsie.android.network.ConnectionMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Motor de WhatsApp Web. Es un singleton de proceso: el WebView sobrevive a la Activity (rotaciones,
 * cambio de pestaña dentro de la app, servicio en segundo plano) para no recargar la sesión ni gastar RAM.
 * Todos los métodos deben llamarse desde el hilo principal.
 */
class WebEngine(
    private val app: Application,
    connection: ConnectionMonitor,
    scope: CoroutineScope,
    private val onNotification: (BridgeEvent.Notification) -> Unit,
) {
    private val wrapper = MutableContextWrapper(app)
    private var webViewInstance: WebView? = null
    private var settings = AppSettings()
    private var defaultUserAgent = ""
    private var pendingChooser: ValueCallback<Array<Uri>>? = null
    private var darkTheme: Boolean? = null
    private var scriptHandler: ScriptHandler? = null
    private var lastReplyToast = 0L

    private val _state = MutableStateFlow<WebState>(WebState.Idle)
    val state: StateFlow<WebState> = _state.asStateFlow()

    private val _unread = MutableStateFlow(0)
    val unread: StateFlow<Int> = _unread.asStateFlow()

    /** Se incrementa si el proceso de renderizado murió y hay que volver a enlazar un WebView nuevo. */
    private val _generation = MutableStateFlow(0)
    val generation: StateFlow<Int> = _generation.asStateFlow()

    /** La Activity registra aquí cómo lanzar el selector de archivos (adjuntos). */
    var fileChooserLauncher: ((Intent) -> Unit)? = null

    /** false si el WebView del dispositivo no soporta el canal seguro de mensajes (sin notificaciones). */
    var notificationsSupported: Boolean = false
        private set

    init {
        // Reintento automático cuando vuelve la conexión.
        scope.launch {
            connection.isOnline.collect { online ->
                if (online && _state.value is WebState.Error && webViewInstance != null) reload()
            }
        }
    }

    fun webView(): WebView = webViewInstance ?: createWebView().also { webViewInstance = it }

    /** Entrega el WebView para insertarlo en la jerarquía de vistas de [context]. */
    fun obtain(context: Context): WebView {
        wrapper.baseContext = context
        val wv = webView()
        (wv.parent as? ViewGroup)?.removeView(wv)
        return wv
    }

    /** Separa el WebView de [container] (si sigue ahí) y suelta la referencia a la Activity. */
    fun release(container: ViewGroup) {
        webViewInstance?.let { if (it.parent === container) container.removeView(it) }
        wrapper.baseContext = app
    }

    fun ensureLoaded() {
        val wv = webView()
        if (wv.url == null) {
            _state.value = WebState.Loading(0)
            wv.loadUrl(UrlPolicy.HOME)
        }
    }

    fun reload() {
        val wv = webView()
        _state.value = WebState.Loading(0)
        if (wv.url == null || wv.url == "about:blank") wv.loadUrl(UrlPolicy.HOME) else wv.reload()
    }

    fun applySettings(new: AppSettings) {
        val desktopChanged = new.desktopMode != settings.desktopMode
        val uxChanged = new.swipeReply != settings.swipeReply ||
            new.emojiWithoutKeyboard != settings.emojiWithoutKeyboard
        settings = new
        webViewInstance?.let { wv ->
            applyTo(wv)
            if (desktopChanged && wv.url != null) {
                wv.reload()
            } else if (uxChanged) {
                installStartScript(wv)
                if (UrlPolicy.isInternal(wv.url ?: "")) {
                    wv.evaluateJavascript(UxScript.js(settings.swipeReply, settings.emojiWithoutKeyboard), null)
                }
            }
        }
    }

    /** Evita pausar el WebView si se quiere mantener la sesión viva con la app en segundo plano. */
    fun setForeground(foreground: Boolean, keepRunning: Boolean) {
        val wv = webViewInstance ?: return
        if (foreground || keepRunning) {
            wv.onResume()
            wv.resumeTimers()
        } else {
            wv.onPause()
            wv.pauseTimers()
        }
    }

    /** Cierra la sesión localmente: borra cookies, almacenamiento (IndexedDB incluido) y caché. */
    fun clearSession() {
        val wv = webView()
        wv.stopLoading()
        wv.loadUrl("about:blank")
        _unread.value = 0
        wv.postDelayed({
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
            WebStorage.getInstance().deleteAllData()
            wv.clearCache(true)
            wv.clearHistory()
            wv.clearFormData()
            _state.value = WebState.Loading(0)
            wv.loadUrl(UrlPolicy.HOME)
        }, 300)
    }

    fun onFileChooserResult(resultCode: Int, data: Intent?) {
        pendingChooser?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultCode, data))
        pendingChooser = null
    }

    // ------------------------------------------------------------------ creación

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(): WebView {
        if ((app.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            WebView.setWebContentsDebuggingEnabled(true)
        }
        val wv = WebView(wrapper)
        defaultUserAgent = wv.settings.userAgentString
        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            setSupportZoom(false)
            builtInZoomControls = false
            useWideViewPort = false
            loadWithOverviewMode = false
        }
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(wv, true)
        }
        wv.setBackgroundColor(0)
        wv.webViewClient = Client()
        wv.webChromeClient = Chrome()
        wv.setDownloadListener { _, _, _, _, _ ->
            Toast.makeText(app, "La descarga de archivos aún no está disponible en esta versión", Toast.LENGTH_LONG).show()
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            // El tema lo decide WhatsApp Web (guiado por la app); el WebView no debe oscurecer por su cuenta.
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(wv.settings, false)
        }
        installBridge(wv)
        installStartScript(wv)
        applyTo(wv)
        return wv
    }

    private fun applyTo(wv: WebView) {
        wv.settings.textZoom = settings.zoomPercent
        wv.settings.userAgentString =
            if (settings.desktopMode) UserAgents.desktopFrom(defaultUserAgent) else defaultUserAgent
    }

    /** Tema efectivo de la app (ya resuelto: claro u oscuro). Se propaga a la página al instante. */
    fun setDarkTheme(dark: Boolean) {
        if (darkTheme == dark) return
        darkTheme = dark
        val wv = webViewInstance ?: return
        installStartScript(wv)
        if (UrlPolicy.isInternal(wv.url ?: "")) wv.evaluateJavascript(ThemeScript.js(dark), null)
    }

    private fun pageScript(): String = buildString {
        if (notificationsSupported) appendLine(NotificationScript.JS)
        appendLine(ThemeScript.js(darkTheme))
        append(UxScript.js(settings.swipeReply, settings.emojiWithoutKeyboard))
    }

    /** Registra el script para que se ejecute al inicio de cada documento de web.whatsapp.com. */
    private fun installStartScript(wv: WebView) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
        scriptHandler?.remove()
        scriptHandler = WebViewCompat.addDocumentStartJavaScript(wv, pageScript(), setOf(NotificationScript.ORIGIN))
    }

    private fun installBridge(wv: WebView) {
        notificationsSupported = false
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) return
        val origins = setOf(NotificationScript.ORIGIN)
        WebViewCompat.addWebMessageListener(
            wv,
            NotificationScript.BRIDGE_NAME,
            origins,
            WebViewCompat.WebMessageListener { view, message, _, isMainFrame, _ ->
                if (!isMainFrame) return@WebMessageListener
                when (val event = BridgeParser.parse(message.data)) {
                    is BridgeEvent.Notification -> onNotification(event)
                    is BridgeEvent.Unread -> _unread.value = event.count
                    is BridgeEvent.Keyboard -> setKeyboardVisible(view, event.show)
                    BridgeEvent.Haptic -> view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    BridgeEvent.ReplyFailed -> notifyReplyFailed()
                    null -> Unit
                }
            },
        )
        notificationsSupported = true
    }

    /**
     * Inyecta los scripts de notificaciones y tema. Son idempotentes (comprueban banderas en window), por lo que
     * puede llamarse varias veces durante la carga. Solo se inyecta en https://web.whatsapp.com.
     */
    private fun injectScript(view: WebView, url: String?) {
        if (url != null && UrlPolicy.isInternal(url)) {
            view.evaluateJavascript(pageScript(), null)
        }
    }

    private fun setKeyboardVisible(view: WebView, show: Boolean) {
        val imm = app.getSystemService(InputMethodManager::class.java) ?: return
        if (show) {
            view.requestFocus()
            imm.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT)
        } else {
            view.windowToken?.let { imm.hideSoftInputFromWindow(it, 0) }
        }
    }

    /** Avisa (como mucho cada 15 s) de que el gesto no pudo usar la interfaz de WhatsApp Web. */
    private fun notifyReplyFailed() {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastReplyToast < 15_000) return
        lastReplyToast = now
        Toast.makeText(app, "No se pudo responder con el gesto: WhatsApp Web cambió su interfaz. Usa el menú del mensaje.", Toast.LENGTH_LONG).show()
    }

    private fun openExternally(uri: Uri) {
        if (!UrlPolicy.canOpenExternally(uri.toString())) return
        try {
            app.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(app, "No hay ninguna app para abrir este enlace", Toast.LENGTH_SHORT).show()
        }
    }

    private fun describe(errorCode: Int): String = when (errorCode) {
        WebViewClient.ERROR_HOST_LOOKUP, WebViewClient.ERROR_CONNECT, WebViewClient.ERROR_IO ->
            "No se pudo conectar con WhatsApp Web. Revisa tu conexión a Internet."
        WebViewClient.ERROR_TIMEOUT -> "WhatsApp Web tardó demasiado en responder."
        WebViewClient.ERROR_FAILED_SSL_HANDSHAKE -> "No se pudo establecer una conexión segura."
        else -> "No se pudo cargar WhatsApp Web (código $errorCode)."
    }

    private inner class Client : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            if (UrlPolicy.isInternal(request.url.toString())) return false
            openExternally(request.url)
            return true
        }

        override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
            _state.value = WebState.Loading(0)
            injectScript(view, url)
        }

        override fun onPageCommitVisible(view: WebView, url: String?) {
            injectScript(view, url)
        }

        override fun onPageFinished(view: WebView, url: String?) {
            injectScript(view, url)
            if (_state.value !is WebState.Error) _state.value = WebState.Ready
            CookieManager.getInstance().flush()
        }

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (!request.isForMainFrame) return
            val offline = error.errorCode == ERROR_HOST_LOOKUP || error.errorCode == ERROR_CONNECT
            _state.value = WebState.Error(describe(error.errorCode), offline)
        }

        override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, errorResponse: WebResourceResponse) {
            if (request.isForMainFrame && errorResponse.statusCode >= 500) {
                _state.value = WebState.Error("WhatsApp Web no está disponible (HTTP ${errorResponse.statusCode}).", false)
            }
        }

        override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
            handler.cancel() // Nunca se aceptan certificados inválidos.
            _state.value = WebState.Error("Se bloqueó una conexión insegura (certificado no válido).", false)
        }

        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            (view.parent as? ViewGroup)?.removeView(view)
            view.destroy()
            webViewInstance = null
            scriptHandler = null
            _state.value = WebState.Error("El motor web se detuvo y se reinició. Pulsa Reintentar.", false)
            _generation.value += 1
            return true
        }
    }

    private inner class Chrome : WebChromeClient() {
        override fun onProgressChanged(view: WebView, newProgress: Int) {
            if (_state.value is WebState.Loading) _state.value = WebState.Loading(newProgress)
        }

        override fun onPermissionRequest(request: PermissionRequest) {
            request.deny() // Cámara y micrófono no están soportados en esta versión.
        }

        override fun onShowFileChooser(
            webView: WebView,
            filePathCallback: ValueCallback<Array<Uri>>,
            params: FileChooserParams,
        ): Boolean {
            val launcher = fileChooserLauncher
            if (launcher == null) {
                filePathCallback.onReceiveValue(null)
                return true
            }
            pendingChooser?.onReceiveValue(null)
            pendingChooser = filePathCallback
            try {
                launcher(params.createIntent())
            } catch (e: ActivityNotFoundException) {
                pendingChooser = null
                filePathCallback.onReceiveValue(null)
            }
            return true
        }
    }
}
