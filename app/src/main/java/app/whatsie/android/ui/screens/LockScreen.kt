package app.whatsie.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.whatsie.android.security.BiometricHelper
import app.whatsie.android.security.PinPolicy
import app.whatsie.android.security.findFragmentActivity
import app.whatsie.android.ui.UnlockUi

@Composable
fun LockScreen(
    biometricEnabled: Boolean,
    unlock: UnlockUi,
    onSubmit: (String) -> Unit,
    onBiometricSuccess: () -> Unit,
    onForgotPin: () -> Unit,
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val biometricAvailable = remember { BiometricHelper.isAvailable(context) }
    val useBiometric = biometricEnabled && biometricAvailable
    var pin by remember { mutableStateOf("") }
    var prompting by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }

    fun promptBiometric() {
        val activity = context.findFragmentActivity() ?: return
        if (prompting) return
        prompting = true
        BiometricHelper.prompt(
            activity = activity,
            title = "Desbloquear Whatsie",
            negativeText = "Usar PIN",
            onSuccess = onBiometricSuccess,
            onFinished = { prompting = false },
        )
    }

    DisposableEffect(owner, useBiometric) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && useBiometric) promptBiometric()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
            Text("Whatsie está bloqueado", style = MaterialTheme.typography.titleLarge)

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.height(20.dp)) {
                repeat(maxOf(PinPolicy.MIN_LENGTH, pin.length)) { i ->
                    Box(
                        Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(if (i < pin.length) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    )
                }
            }

            val message = when {
                unlock.blockedSeconds > 0 -> "Demasiados intentos. Espera ${unlock.blockedSeconds} s."
                unlock.wrongPin -> "PIN incorrecto"
                else -> " "
            }
            Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)

            listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "⌫", "0", "OK").chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    row.forEach { key ->
                        FilledTonalButton(
                            onClick = {
                                when (key) {
                                    "⌫" -> pin = pin.dropLast(1)
                                    "OK" -> if (pin.length >= PinPolicy.MIN_LENGTH) {
                                        onSubmit(pin)
                                        pin = ""
                                    }
                                    else -> if (pin.length < PinPolicy.MAX_LENGTH) pin += key
                                }
                            },
                            modifier = Modifier.size(72.dp),
                            shape = CircleShape,
                            contentPadding = PaddingValues(0.dp),
                        ) { Text(key, style = MaterialTheme.typography.titleLarge) }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            if (useBiometric) TextButton(onClick = { promptBiometric() }) { Text("Usar biometría") }
            TextButton(onClick = { confirmReset = true }) { Text("¿Olvidaste tu PIN?") }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Restablecer Whatsie") },
            text = {
                Text("Se borrará el PIN y se cerrará la sesión de WhatsApp en este dispositivo para proteger tus chats. Tendrás que volver a escanear el código QR.")
            },
            confirmButton = {
                TextButton(onClick = { confirmReset = false; onForgotPin() }) { Text("Borrar y restablecer") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancelar") } },
        )
    }
}
