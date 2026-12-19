package app.whatsie.android.web

/**
 * Hace que WhatsApp Web siga el tema de la app. WhatsApp Web (con su tema en «Predeterminado del sistema»)
 * consulta `matchMedia('(prefers-color-scheme: dark)')`. Este script envuelve `matchMedia` solo para esa consulta y
 * responde según el tema elegido en la app; cuando el tema cambia, avisa a la página con un evento `change`,
 * por lo que el cambio se aplica al instante sin recargar. No toca mensajes ni datos de la página.
 */
object ThemeScript {
    /** @param dark true = oscuro, false = claro, null = dejar que decida el WebView. */
    fun js(dark: Boolean?): String {
        val mode = when (dark) {
            true -> "dark"
            false -> "light"
            null -> "system"
        }
        return TEMPLATE.replace("__MODE__", mode)
    }

    private val TEMPLATE = """
(function (mode) {
  var S = window.__whatsieScheme;
  if (!S) {
    S = window.__whatsieScheme = { mode: 'system', fakes: [] };
    var orig = window.matchMedia ? window.matchMedia.bind(window) : null;
    var re = /^\s*\(\s*prefers-color-scheme\s*:\s*(dark|light)\s*\)\s*${'$'}/i;
    window.matchMedia = function (q) {
      var real = orig ? orig(q) : null;
      var m = (typeof q === 'string') ? re.exec(q) : null;
      if (!m || !real) return real;
      var wantDark = m[1].toLowerCase() === 'dark';
      var handlers = [];
      var fake = {
        media: real.media,
        onchange: null,
        get matches() { return S.mode === 'system' ? real.matches : ((S.mode === 'dark') === wantDark); },
        addEventListener: function (t, f) { if (t === 'change' && typeof f === 'function') handlers.push(f); },
        removeEventListener: function (t, f) { var i = handlers.indexOf(f); if (i >= 0) handlers.splice(i, 1); },
        addListener: function (f) { this.addEventListener('change', f); },
        removeListener: function (f) { this.removeEventListener('change', f); },
        dispatchEvent: function () { return true; }
      };
      var last = fake.matches;
      fake._refresh = function () {
        var now = fake.matches;
        if (now === last) return;
        last = now;
        var ev = { type: 'change', matches: now, media: fake.media, target: fake, currentTarget: fake };
        if (typeof fake.onchange === 'function') { try { fake.onchange(ev); } catch (e) {} }
        handlers.slice().forEach(function (h) { try { h.call(fake, ev); } catch (e) {} });
      };
      if (real.addEventListener) {
        real.addEventListener('change', function () { if (S.mode === 'system') fake._refresh(); });
      }
      S.fakes.push(fake);
      if (S.fakes.length > 50) S.fakes.shift();
      return fake;
    };
  }
  S.mode = mode;
  S.fakes.slice().forEach(function (f) { f._refresh(); });
})('__MODE__');
""".trimIndent()
}
