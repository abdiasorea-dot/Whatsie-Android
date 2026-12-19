package app.whatsie.android.web

/**
 * Script que se inyecta en web.whatsapp.com. WebView no soporta Web Push, pero WhatsApp Web crea sus avisos
 * con `new Notification(...)` mientras la página está activa. Este script intercepta esas llamadas y las envía
 * a la app (canal WhatsieNative, restringido al origen https://web.whatsapp.com) para mostrarlas como
 * notificaciones nativas. Además vigila el contador "(N)" del título para saber los chats sin leer.
 * No lee mensajes del DOM ni credenciales.
 */
object NotificationScript {
    const val BRIDGE_NAME = "WhatsieNative"
    const val ORIGIN = "https://web.whatsapp.com"

    val JS: String = """
(function () {
  if (window.__whatsieReady) return;
  window.__whatsieReady = true;
  function send(o) { try { WhatsieNative.postMessage(JSON.stringify(o)); } catch (e) {} }
  function WhatsieNotification(title, options) {
    options = options || {};
    send({ type: 'notification', title: String(title == null ? '' : title), body: String(options.body || ''), tag: String(options.tag || '') });
    this.title = title; this.body = options.body || '';
    this.close = function () {};
    this.addEventListener = function () {};
    this.removeEventListener = function () {};
  }
  WhatsieNotification.permission = 'granted';
  WhatsieNotification.requestPermission = function (cb) {
    if (typeof cb === 'function') cb('granted');
    return Promise.resolve('granted');
  };
  try {
    Object.defineProperty(window, 'Notification', { value: WhatsieNotification, configurable: true, writable: true });
  } catch (e) {}
  var last = -1;
  function checkTitle() {
    var m = /^\((\d+)\)/.exec(document.title || '');
    var n = m ? parseInt(m[1], 10) : 0;
    if (n !== last) { last = n; send({ type: 'unread', count: n }); }
  }
  setInterval(checkTitle, 2000);
})();
""".trimIndent()
}
