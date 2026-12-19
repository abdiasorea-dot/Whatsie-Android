# Whatsie Android

Cliente no oficial de **WhatsApp Web** para tablets y teléfonos Android, inspirado en Whatsie de escritorio.
Kotlin + Jetpack Compose + Material 3 + Android WebView. Sin root. `minSdk 26` (Android 8.0), `targetSdk 35`.

> No está afiliado a WhatsApp ni a Meta. No usa APIs privadas, no extrae credenciales y no elude mecanismos de seguridad:
> simplemente muestra https://web.whatsapp.com en un WebView endurecido.

## Estado de verificación (léelo primero)

| Comprobación | Resultado |
|---|---|
| Estructura, Gradle, Manifest y XML de recursos revisados | Hecho (XML bien formado) |
| Compilación con `kotlinc` 2.0.21 contra `android.jar` (API 34) de: `UrlPolicy`, `UserAgents`, `BridgeParser`, `NotificationScript`, `PinPolicy`, `AttemptLimiter`, `LockState`, `KeystoreCipher`, `ConnectionMonitor`, `NotificationHelper`, `WebEngine` | Sin errores (`WebEngine` con un stub mínimo de `androidx.webkit`) |
| 13 pruebas unitarias (URLs permitidas, User-Agent, formato de PIN, bloqueo automático, límite de intentos, parser del puente JS) | 13/13 correctas. Se ejecutaron con un *runner* mínimo propio, no con JUnit real |
| Compilación completa con Gradle (AGP, Compose, DataStore, Biometric) y generación del APK | **No realizada**: el entorno de desarrollo no tenía acceso a Google Maven ni al SDK de Android |
| Archivos de Compose, ViewModel, DataStore, Biometric y MainActivity | Escritos con cuidado, pero **sin compilar ni ejecutar**. Pueden requerir pequeños ajustes |
| Ejecución en dispositivo (WebView, QR, notificaciones, biometría, rotación) | **No probada** |

Por eso el proyecto incluye un workflow de GitHub Actions que ejecuta las pruebas y compila el APK en cuanto lo subas a un repositorio.

## Cómo obtener el APK

### Opción A: GitHub Actions (sin instalar nada)
1. Crea un repositorio y sube el contenido de esta carpeta (incluida `.github/`).
2. Se ejecuta *Compilar APK* (también desde la pestaña **Actions → Run workflow**).
3. Descarga `app-debug.apk` desde el artefacto `whatsie-debug-apk` o desde **Releases → latest-debug**.
4. Cópialo a la tablet y ábrelo (permite «instalar apps de fuentes desconocidas»).

### Opción B: Android Studio
1. *File → Open* y elige esta carpeta (Android Studio Ladybug o posterior, JDK 17).
2. Espera a que sincronice Gradle y pulsa **Run**, o usa *Build → Build APK(s)*.

### Opción C: línea de comandos
```
./gradlew testDebugUnitTest assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```
Requiere JDK 17 y el SDK de Android (plataforma 35). El APK sale firmado con la clave de depuración.

## Arquitectura

```
app/src/main/java/app/whatsie/android/
├─ MainActivity.kt          Activity única (orientación, FLAG_SECURE, permisos, servicio)
├─ WhatsieApplication.kt    Crea el AppContainer
├─ AppContainer.kt          Dependencias de proceso y reglas de notificación
├─ data/                    AppSettings + SettingsRepository (DataStore)
├─ security/                PIN (PBKDF2 + Keystore), biometría, límite de intentos, auto-bloqueo
├─ web/                     WebEngine (WebView singleton), política de URLs, User-Agent, puente JS
├─ notifications/           NotificationHelper + KeepAliveService (opcional)
├─ network/                 ConnectionMonitor
└─ ui/                      MainViewModel, WhatsieRoot, pantallas (WhatsApp, Ajustes, Bloqueo), tema
```

Decisiones clave:
- **El WebView vive en `WebEngine`**, no en la Activity: sobrevive a rotaciones y a la navegación Chats/Ajustes sin recargar la sesión, y evita pérdidas de memoria (el contexto se suelta al desacoplarlo).
- Si el proceso de renderizado de Chromium muere, el motor lo detecta (`onRenderProcessGone`), recrea el WebView y muestra un error con «Reintentar».
- Al volver la conexión tras un error de carga, se recarga automáticamente.
- Interfaz adaptable: carril de navegación lateral en pantallas anchas (≥ 600 dp) y barra inferior en estrechas.

## Seguridad

- **PIN** de 4 a 8 dígitos: nunca se guarda en claro. Se deriva con PBKDF2-HMAC-SHA256 (120 000 iteraciones, sal aleatoria) y el resultado se cifra con AES-256-GCM usando una clave del **Android Keystore**.
- **Biometría** (huella/rostro, `BIOMETRIC_STRONG`) opcional. Es un desbloqueo de comodidad, sin clave criptográfica asociada.
- **Límite de intentos**: tras 5 fallos, esperas de 30 s que se duplican hasta 15 min (en memoria: se reinicia si el proceso muere).
- **Bloqueo automático** configurable (al salir, 30 s, 1, 5 o 15 min).
- **FLAG_SECURE** (opcional): bloquea capturas y oculta la vista previa en recientes mientras el bloqueo esté activo.
- **¿Olvidaste el PIN?** Borra el PIN **y la sesión de WhatsApp** del dispositivo, para que nadie lea tus chats.
- WebView endurecido: sin acceso a archivos/contenido, sin contenido mixto, certificados inválidos rechazados, ventanas emergentes desactivadas, y solo `https://web.whatsapp.com` se abre dentro de la app (el resto, en el navegador del sistema; solo esquemas http/https/mailto/tel/sms).
- El puente JavaScript → app usa `addWebMessageListener` restringido al origen `https://web.whatsapp.com`, solo acepta mensajes del marco principal y valida/limita su tamaño.
- `allowBackup=false`, tráfico en claro desactivado. No se guardan contraseñas ni códigos QR.

## Notificaciones: qué es viable y qué no

**El problema:** WhatsApp Web envía avisos con la API Web Push / Service Worker, que Android WebView **no soporta**. Además, un WebView no se ejecuta cuando Android mata el proceso. No existe una forma legítima de recibir mensajes sin tener la sesión web abierta.

**Lo implementado** (solo lo que la plataforma permite):
1. Un script inyectado al cargar la página intercepta `new Notification(...)` que WhatsApp Web usa **mientras la página está activa**, y reenvía título y texto a la app, que muestra una **notificación nativa** (con canal propio, toque para abrir la app y opción de ocultar contenido).
2. Lee el contador «(N)» del título de la página para mostrar el número de chats sin leer en la barra de navegación.
3. **Opcional: «Mantener sesión en segundo plano»**: un servicio en primer plano (con notificación permanente) mantiene vivo el proceso y la sesión para que los avisos lleguen con la app cerrada.

**Límites (importante):**
- Sin el servicio, los avisos solo llegan mientras el proceso siga vivo; Android puede cerrarlo para ahorrar batería.
- Con el servicio, la fiabilidad depende del fabricante (ahorro de batería de Lenovo/ZUI). Si fallan, excluye Whatsie de la optimización de batería. Esto **no se ha podido probar** en un dispositivo real, y no se garantiza que Chromium no limite la actividad de un WebView en segundo plano.
- Si el contenido de un mensaje no llega a través de `Notification`, no se mostrará: la app no lee mensajes del DOM.
- Con el bloqueo activo y la app bloqueada, el contenido de las notificaciones se oculta automáticamente.
- Los avisos del mismo chat se reemplazan entre sí en lugar de apilarse.
- El servicio solo se inicia al abrir la app (no hay arranque automático al encender la tablet).

## Gestos y teclado (tablet)

Dos ajustes en *Ajustes → Conversación (tablet)*, activados por defecto:

- **Deslizar para responder**: arrastra un mensaje hacia la derecha y suéltalo (más de ~72 px) para responderlo. Vibra al llegar al umbral. WhatsApp Web no ofrece este gesto, así que el script abre el menú del mensaje y pulsa «Responder» (reconoce el texto en español, inglés, portugués, francés, alemán, italiano y otros idiomas). Si no encuentra los botones, muestra un aviso y puedes responder con el menú normal.
- **No abrir el teclado con emojis y stickers**: al pulsar el botón de emojis/GIFs/stickers, el cuadro de texto pasa a `inputmode="none"` y se oculta el teclado; al tocar el cuadro de texto, el teclado vuelve.

**Importante:** ambas funciones dependen de la estructura interna de WhatsApp Web (botones y menús), que WhatsApp cambia sin avisar. Se probaron con una página simulada, **no** con WhatsApp Web real ni en un dispositivo. Si alguna deja de funcionar, desactívala en Ajustes; el resto de la app no se ve afectado.

## Limitaciones conocidas de esta versión

- **No hay mensajes de voz, llamadas ni videollamadas**: los permisos de cámara y micrófono se deniegan.
- **No se pueden descargar archivos** desde el chat (se muestra un aviso). Sí se pueden **adjuntar** archivos.
- **Tema:** el modo claro/oscuro de Whatsie también se aplica a WhatsApp Web, siempre que en WhatsApp Web (*Ajustes → Tema*) esté en «Predeterminado del sistema». Si allí eliges «Claro» u «Oscuro» fijo, ese ajuste tiene prioridad. El cambio es inmediato, sin recargar.
- «Tamaño del texto» usa el zoom de texto del WebView (50–150 %), no el zoom de página.
- Si WhatsApp exige un navegador más reciente, actualiza «Android System WebView».
- Textos de la interfaz solo en español.

## Pruebas

`app/src/test/` contiene pruebas unitarias JUnit 4 de: política de URLs, conversión de User-Agent, formato del PIN, bloqueo automático, límite de intentos y parser de mensajes del puente. Ejecución: `./gradlew testDebugUnitTest`.
