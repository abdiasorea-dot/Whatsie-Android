package app.whatsie.android.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.whatsie.android.data.AppSettings
import app.whatsie.android.data.OrientationMode
import app.whatsie.android.data.ThemeMode
import app.whatsie.android.security.BiometricHelper
import app.whatsie.android.security.PinPolicy
import app.whatsie.android.security.PinResult
import app.whatsie.android.ui.MainViewModel
import app.whatsie.android.ui.components.PinFormDialog
import kotlin.math.roundToInt

private enum class PinDialogKind { ENABLE, CHANGE, DISABLE }

@Composable
fun SettingsScreen(vm: MainViewModel, s: AppSettings, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val biometricAvailable = remember { BiometricHelper.isAvailable(context) }
    val versionName = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "1.0"
    }
    var pinDialog by remember { mutableStateOf<PinDialogKind?>(null) }
    var pinError by remember { mutableStateOf<String?>(null) }
    var confirmLogout by remember { mutableStateOf(false) }
    var zoom by remember(s.zoomPercent) { mutableFloatStateOf(s.zoomPercent.toFloat()) }

    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SectionTitle("Apariencia")
            Text("Tema")
            ChipRow(
                listOf(ThemeMode.SYSTEM to "Automático", ThemeMode.LIGHT to "Claro", ThemeMode.DARK to "Oscuro"),
                s.themeMode,
            ) { vm.setThemeMode(it) }
            Text(
                "El tema también se aplica a WhatsApp Web si allí está en «Predeterminado del sistema» (WhatsApp Web → Ajustes → Tema).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text("Tamaño del texto: ${zoom.roundToInt()} %", modifier = Modifier.padding(top = 8.dp))
            Slider(
                value = zoom,
                onValueChange = { zoom = it },
                onValueChangeFinished = { vm.setZoom(zoom.roundToInt()) },
                valueRange = 50f..150f,
                steps = 9,
            )
            Text("Orientación")
            ChipRow(
                listOf(
                    OrientationMode.AUTO to "Automática",
                    OrientationMode.LANDSCAPE to "Horizontal",
                    OrientationMode.PORTRAIT to "Vertical",
                ),
                s.orientation,
            ) { vm.setOrientation(it) }
            SwitchRow(
                title = "Versión de escritorio",
                subtitle = "Solicita la versión de escritorio de WhatsApp Web (necesaria para iniciar sesión).",
                checked = s.desktopMode,
            ) { vm.setDesktopMode(it) }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            SectionTitle("Conversación (tablet)")
            SwitchRow(
                title = "Deslizar para responder",
                subtitle = "Arrastra un mensaje hacia la derecha y suéltalo para responderlo. Experimental: depende de la interfaz de WhatsApp Web y puede dejar de funcionar si la cambian.",
                checked = s.swipeReply,
            ) { vm.setSwipeReply(it) }
            SwitchRow(
                title = "No abrir el teclado con emojis y stickers",
                subtitle = "Al abrir el panel de emojis, GIFs o stickers, el teclado no aparece. Toca el cuadro de texto para volver a escribir.",
                checked = s.emojiWithoutKeyboard,
            ) { vm.setEmojiWithoutKeyboard(it) }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            SectionTitle("Seguridad")
            SwitchRow(
                title = "Bloqueo con PIN",
                subtitle = "Pide un PIN de 4 a 8 dígitos para abrir la app.",
                checked = s.lockEnabled,
            ) { on ->
                pinError = null
                pinDialog = if (on) PinDialogKind.ENABLE else PinDialogKind.DISABLE
            }
            if (s.lockEnabled) {
                OutlinedButton(onClick = { pinError = null; pinDialog = PinDialogKind.CHANGE }) { Text("Cambiar PIN") }
                SwitchRow(
                    title = "Desbloqueo biométrico",
                    subtitle = if (biometricAvailable) "Huella o rostro (biometría fuerte)." else "No hay biometría configurada en este dispositivo.",
                    checked = s.biometricEnabled && biometricAvailable,
                    enabled = biometricAvailable,
                ) { vm.setBiometric(it) }
                Text("Bloquear automáticamente")
                ChipRow(
                    listOf(0 to "Al salir", 30 to "30 s", 60 to "1 min", 300 to "5 min", 900 to "15 min"),
                    s.autoLockSeconds,
                ) { vm.setAutoLockSeconds(it) }
                SwitchRow(
                    title = "Ocultar contenido en recientes",
                    subtitle = "Bloquea capturas de pantalla y oculta la vista previa en la lista de apps recientes.",
                    checked = s.secureWindow,
                ) { vm.setSecureWindow(it) }
            }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            SectionTitle("Notificaciones")
            SwitchRow(
                title = "Mostrar notificaciones de mensajes",
                subtitle = "Se muestran mientras la sesión web esté activa en el dispositivo.",
                checked = s.notificationsEnabled,
            ) { vm.setNotificationsEnabled(it) }
            SwitchRow(
                title = "Ocultar contenido de notificaciones",
                subtitle = "Solo muestra «Nuevo mensaje», sin remitente ni texto.",
                checked = s.hideNotificationContent,
            ) { vm.setHideNotificationContent(it) }
            SwitchRow(
                title = "Mantener sesión en segundo plano",
                subtitle = "Usa un servicio en primer plano con una notificación permanente para que lleguen avisos con la app cerrada. Aumenta el consumo de batería y RAM.",
                checked = s.keepAliveEnabled,
            ) { vm.setKeepAlive(it) }
            if (!vm.engine.notificationsSupported) {
                Text(
                    "El WebView de este dispositivo no admite el canal seguro de mensajes, por lo que las notificaciones no están disponibles. Actualiza «Android System WebView» o Chrome.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            OutlinedButton(onClick = {
                context.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                )
            }) { Text("Ajustes de notificaciones de Android") }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            SectionTitle("Sesión")
            OutlinedButton(onClick = vm::reload) { Text("Recargar WhatsApp Web") }
            OutlinedButton(onClick = { confirmLogout = true }) { Text("Cerrar sesión en este dispositivo") }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            SectionTitle("Acerca de")
            Text(
                "Whatsie Android $versionName. Cliente no oficial de WhatsApp Web; no está afiliado a WhatsApp ni a Meta. No guarda contraseñas ni códigos QR.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    pinDialog?.let { kind ->
        val close: () -> Unit = { pinDialog = null; pinError = null }
        fun report(r: PinResult) {
            when (r) {
                PinResult.OK -> close()
                PinResult.WRONG_PIN -> pinError = "PIN incorrecto"
                PinResult.INVALID -> pinError = "El PIN debe tener entre ${PinPolicy.MIN_LENGTH} y ${PinPolicy.MAX_LENGTH} dígitos"
                PinResult.BLOCKED -> pinError = "Demasiados intentos. Espera un momento."
            }
        }
        when (kind) {
            PinDialogKind.ENABLE -> PinFormDialog(
                title = "Crear PIN",
                labels = listOf("Nuevo PIN", "Repite el PIN"),
                confirmLabel = "Activar",
                error = pinError,
                onDismiss = close,
            ) { v ->
                when {
                    !PinPolicy.isValid(v[0]) -> report(PinResult.INVALID)
                    v[0] != v[1] -> pinError = "Los PIN no coinciden"
                    else -> vm.enableLock(v[0]) { r -> report(r) }
                }
            }
            PinDialogKind.CHANGE -> PinFormDialog(
                title = "Cambiar PIN",
                labels = listOf("PIN actual", "Nuevo PIN", "Repite el nuevo PIN"),
                confirmLabel = "Cambiar",
                error = pinError,
                onDismiss = close,
            ) { v ->
                when {
                    !PinPolicy.isValid(v[1]) -> report(PinResult.INVALID)
                    v[1] != v[2] -> pinError = "Los PIN no coinciden"
                    else -> vm.changePin(v[0], v[1]) { r -> report(r) }
                }
            }
            PinDialogKind.DISABLE -> PinFormDialog(
                title = "Desactivar bloqueo",
                labels = listOf("PIN actual"),
                confirmLabel = "Desactivar",
                error = pinError,
                onDismiss = close,
            ) { v -> vm.disableLock(v[0]) { r -> report(r) } }
        }
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("Cerrar sesión") },
            text = {
                Text("Se borrarán la sesión y los datos de WhatsApp Web de este dispositivo. Para desvincularlo también en tu teléfono, abre WhatsApp → Dispositivos vinculados.")
            },
            confirmButton = {
                TextButton(onClick = { confirmLogout = false; vm.logout() }) { Text("Cerrar sesión") }
            },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ChipRow(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) ->
            FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(label) })
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}
