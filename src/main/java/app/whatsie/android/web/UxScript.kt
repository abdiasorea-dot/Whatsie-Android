package app.whatsie.android.web

/**
 * Mejoras de uso táctil en WhatsApp Web (tablet):
 *
 * 1. **Deslizar para responder**: arrastrar un mensaje hacia la derecha abre «Responder». WhatsApp Web no tiene
 *    este gesto, así que el script abre el menú del mensaje y pulsa «Responder», igual que haría el usuario.
 * 2. **Sin teclado con emojis/stickers**: al pulsar el botón de emojis/GIFs/stickers, el cuadro de texto pasa a
 *    `inputmode="none"` y se oculta el teclado; así se puede elegir un emoji sin que el teclado tape el panel.
 *    Al tocar el cuadro de texto, el teclado vuelve.
 *
 * IMPORTANTE: ambas funciones dependen de la estructura interna (DOM) de WhatsApp Web, que cambia sin aviso.
 * Si algo deja de encontrarse, no se rompe nada: el gesto avisa con un mensaje y el resto sigue funcionando.
 * El script no lee el contenido de los mensajes.
 */
object UxScript {
    fun js(swipeReply: Boolean, emojiWithoutKeyboard: Boolean): String =
        TEMPLATE.replace("__SWIPE__", swipeReply.toString()).replace("__NOKB__", emojiWithoutKeyboard.toString())

    private val TEMPLATE = """
(function (cfg) {
  var U = window.__whatsieUx;
  if (U) { U.configure(cfg); return; }
  U = window.__whatsieUx = { cfg: cfg, suppressed: false };

  function send(o) { try { WhatsieNative.postMessage(JSON.stringify(o)); } catch (e) {} }
  function visible(el) { return !!(el.offsetWidth || el.offsetHeight || (el.getClientRects && el.getClientRects().length)); }
  function fire(el, type) {
    try { el.dispatchEvent(new MouseEvent(type, { bubbles: true, cancelable: true, view: window })); } catch (e) {}
  }
  function clickLike(el) {
    ['pointerdown', 'mousedown', 'pointerup', 'mouseup'].forEach(function (t) { fire(el, t); });
    el.click();
  }

  var THRESHOLD = 72, MAXMOVE = 110, LOCK = 12;
  var REPLY = ['reply', 'responder', 'répondre', 'antworten', 'rispondi', 'beantwoorden', 'yanıtla', 'ответить', 'balas', 'odpowiedz'];
  var CHEVRON = '[data-icon="down-context"],[data-icon="ic-chevron-down-menu"],[data-icon="chevron-down-context"],[data-testid="down-context"]';
  var EMOJI = '[data-icon="expressions"],[data-icon="emoji"],[data-icon="smiley"],[data-icon="emoji-panel"],[data-icon="ic-emoji"],[data-icon="sticker"],[data-icon="ic-sticker"],[data-icon="gif"],[data-icon="ic-gif"]';
  var EMOJI_WORDS = /emoji|sticker|gif|figurinha|pegatina/i;
  var COMPOSER = 'footer [contenteditable="true"],footer [contenteditable="plaintext-only"]';
  var drag = null, icon = null;

  // ---------------------------------------------------------------- deslizar para responder
  function messageRow(t) {
    var el = t && t.closest ? t.closest('[data-id]') : null;
    if (!el || !/^(true|false)_/.test(el.getAttribute('data-id') || '')) return null;
    if (!el.closest('#main')) return null;
    if (t.closest('a[href],input,[role="slider"],audio,video')) return null;
    return el;
  }
  function makeIcon(row) {
    var r = row.getBoundingClientRect();
    var d = document.createElement('div');
    d.textContent = '\u21A9';
    d.style.cssText = 'position:fixed;width:36px;height:36px;border-radius:50%;background:rgba(0,0,0,.45);color:#fff;' +
      'font:20px/36px sans-serif;text-align:center;z-index:2147483647;pointer-events:none;opacity:0;' +
      'left:' + (r.left + 12) + 'px;top:' + (r.top + r.height / 2 - 18) + 'px;';
    document.body.appendChild(d);
    return d;
  }
  function onStart(e) {
    drag = null;
    if (!U.cfg.swipeReply || !e.touches || e.touches.length !== 1) return;
    var row = messageRow(e.target);
    if (!row) return;
    var t = e.touches[0];
    drag = { row: row, x: t.clientX, y: t.clientY, dx: 0, active: false, passed: false };
  }
  function onMove(e) {
    if (!drag) return;
    var t = e.touches[0];
    var dx = t.clientX - drag.x, dy = t.clientY - drag.y;
    if (!drag.active) {
      if (Math.abs(dy) > LOCK && Math.abs(dy) >= Math.abs(dx) * 0.7) { drag = null; return; }
      if (dx > LOCK && dx > Math.abs(dy) * 1.5) { drag.active = true; icon = makeIcon(drag.row); } else { return; }
    }
    if (e.cancelable) e.preventDefault();
    drag.dx = dx;
    var move = dx > THRESHOLD ? THRESHOLD + (dx - THRESHOLD) * 0.3 : dx;
    move = Math.max(0, Math.min(move, MAXMOVE));
    drag.row.style.transition = 'none';
    drag.row.style.transform = 'translateX(' + move + 'px)';
    if (icon) { icon.style.opacity = String(Math.min(1, dx / THRESHOLD)); icon.style.transform = dx >= THRESHOLD ? 'scale(1.15)' : 'scale(1)'; }
    if (dx >= THRESHOLD && !drag.passed) { drag.passed = true; send({ type: 'haptic' }); }
    if (dx < THRESHOLD) drag.passed = false;
  }
  function onEnd(e) {
    if (!drag) return;
    var d = drag; drag = null;
    if (!d.active) return;
    var go = e.type === 'touchend' && d.dx >= THRESHOLD;
    d.row.style.transition = 'transform 180ms ease-out';
    d.row.style.transform = '';
    if (icon) { icon.remove(); icon = null; }
    setTimeout(function () { d.row.style.transition = ''; }, 220);
    if (go) triggerReply(d.row);
  }
  function findReplyItem() {
    var nodes = document.querySelectorAll('li,[role="button"],[role="menuitem"],[aria-label]');
    for (var i = nodes.length - 1; i >= 0; i--) {
      var el = nodes[i];
      if (el.closest('[data-id]')) continue;
      var label = ((el.getAttribute('aria-label') || '') || (el.textContent || '')).trim().toLowerCase();
      if (REPLY.indexOf(label) >= 0 && visible(el)) return el;
    }
    return null;
  }
  function fail() {
    try { document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', keyCode: 27, bubbles: true })); } catch (e) {}
    send({ type: 'reply_failed' });
  }
  function triggerReply(row) {
    var bubble = row.querySelector('.message-in,.message-out') || row;
    fire(row, 'mouseover'); fire(bubble, 'mouseover');
    var chev = row.querySelector(CHEVRON);
    if (!chev) { fail(); return; }
    clickLike(chev.closest('[role="button"]') || chev);
    var tries = 0;
    (function poll() {
      var item = findReplyItem();
      if (item) { clickLike(item); return; }
      if (++tries > 16) { fail(); return; }
      setTimeout(poll, 50);
    })();
  }

  // ---------------------------------------------------------------- teclado y emojis
  function composers() { return Array.prototype.slice.call(document.querySelectorAll(COMPOSER)); }
  function hideKeyboardSoon() {
    send({ type: 'hide_keyboard' });
    setTimeout(function () { if (U.suppressed) send({ type: 'hide_keyboard' }); }, 150);
    setTimeout(function () { if (U.suppressed) send({ type: 'hide_keyboard' }); }, 500);
  }
  function suppress() {
    U.suppressed = true;
    composers().forEach(function (c) { c.setAttribute('inputmode', 'none'); });
    hideKeyboardSoon();
  }
  function restore(showNow) {
    var was = U.suppressed;
    U.suppressed = false;
    composers().forEach(function (c) { c.removeAttribute('inputmode'); });
    if (was && showNow) setTimeout(function () { send({ type: 'show_keyboard' }); }, 60);
  }
  function isPanelButton(t) {
    var b = t && t.closest ? t.closest('button,[role="button"],[data-icon]') : null;
    if (!b || !b.closest('footer')) return false;
    return b.matches(EMOJI) || !!b.querySelector(EMOJI) || EMOJI_WORDS.test(b.getAttribute('aria-label') || '');
  }
  function onPointerDown(e) {
    if (!U.cfg.noKeyboard) return;
    if (e.target && e.target.closest && e.target.closest(COMPOSER)) { restore(true); return; }
    if (isPanelButton(e.target)) suppress();
  }
  function onFocusIn(e) {
    if (U.cfg.noKeyboard && U.suppressed && e.target && e.target.matches && e.target.matches(COMPOSER)) {
      e.target.setAttribute('inputmode', 'none');
      hideKeyboardSoon();
    }
  }

  document.addEventListener('touchstart', onStart, { capture: true, passive: true });
  document.addEventListener('touchmove', onMove, { capture: true, passive: false });
  document.addEventListener('touchend', onEnd, { capture: true, passive: true });
  document.addEventListener('touchcancel', onEnd, { capture: true, passive: true });
  document.addEventListener('pointerdown', onPointerDown, true);
  document.addEventListener('focusin', onFocusIn, true);

  U.configure = function (c) {
    U.cfg = c;
    if (!c.noKeyboard && U.suppressed) restore(false);
    if (!c.swipeReply) drag = null;
  };
})({ swipeReply: __SWIPE__, noKeyboard: __NOKB__ });
""".trimIndent()
}
