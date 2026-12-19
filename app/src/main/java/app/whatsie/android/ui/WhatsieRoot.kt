package app.whatsie.android.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.whatsie.android.data.AppSettings
import app.whatsie.android.ui.components.ConnectionChip
import app.whatsie.android.ui.components.connectionStatus
import app.whatsie.android.ui.screens.LockScreen
import app.whatsie.android.ui.screens.SettingsScreen
import app.whatsie.android.ui.screens.WhatsAppScreen

enum class Dest { CHATS, SETTINGS }

@Composable
fun WhatsieRoot(vm: MainViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val locked by vm.locked.collectAsStateWithLifecycle()
    val s = settings
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        if (s == null) {
            Box(Modifier.fillMaxSize())
        } else if (s.lockEnabled && locked) {
            val unlock by vm.unlockUi.collectAsStateWithLifecycle()
            LockScreen(
                biometricEnabled = s.biometricEnabled,
                unlock = unlock,
                onSubmit = vm::submitPin,
                onBiometricSuccess = vm::unlockWithBiometric,
                onForgotPin = vm::resetAll,
            )
        } else {
            MainScaffold(vm, s)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScaffold(vm: MainViewModel, s: AppSettings) {
    var dest by rememberSaveable { mutableStateOf(Dest.CHATS) }
    val webState by vm.engine.state.collectAsStateWithLifecycle()
    val online by vm.online.collectAsStateWithLifecycle()
    val unread by vm.engine.unread.collectAsStateWithLifecycle()
    val wide = LocalConfiguration.current.screenWidthDp >= 600
    val status = connectionStatus(online, webState)

    val chatsIcon: @Composable () -> Unit = {
        BadgedBox(badge = {
            if (unread > 0) Badge { Text(if (unread > 99) "99+" else unread.toString()) }
        }) { Icon(Icons.Filled.Email, contentDescription = "Chats") }
    }
    val settingsIcon: @Composable () -> Unit = { Icon(Icons.Filled.Settings, contentDescription = "Ajustes") }

    val topBar: @Composable () -> Unit = {
        TopAppBar(
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (dest == Dest.CHATS) "Whatsie" else "Ajustes")
                    Spacer(Modifier.width(12.dp))
                    ConnectionChip(status)
                }
            },
            actions = {
                IconButton(onClick = vm::reload) { Icon(Icons.Filled.Refresh, contentDescription = "Recargar") }
                if (s.lockEnabled) {
                    IconButton(onClick = vm::lockNow) { Icon(Icons.Filled.Lock, contentDescription = "Bloquear ahora") }
                }
            },
        )
    }

    val content: @Composable (androidx.compose.foundation.layout.PaddingValues) -> Unit = { pad ->
        Box(Modifier.padding(pad).consumeWindowInsets(pad).imePadding().fillMaxSize()) {
            when (dest) {
                Dest.CHATS -> WhatsAppScreen(vm.engine, webState, onRetry = vm::reload)
                Dest.SETTINGS -> SettingsScreen(vm, s)
            }
        }
    }

    if (wide) {
        Row(Modifier.fillMaxSize()) {
            NavigationRail(header = { Spacer(Modifier.height(8.dp)) }) {
                NavigationRailItem(
                    selected = dest == Dest.CHATS,
                    onClick = { dest = Dest.CHATS },
                    icon = chatsIcon,
                    label = { Text("Chats") },
                )
                NavigationRailItem(
                    selected = dest == Dest.SETTINGS,
                    onClick = { dest = Dest.SETTINGS },
                    icon = settingsIcon,
                    label = { Text("Ajustes") },
                )
            }
            Scaffold(modifier = Modifier.weight(1f), topBar = topBar, content = content)
        }
    } else {
        Scaffold(
            topBar = topBar,
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(
                        selected = dest == Dest.CHATS,
                        onClick = { dest = Dest.CHATS },
                        icon = chatsIcon,
                        label = { Text("Chats") },
                    )
                    NavigationBarItem(
                        selected = dest == Dest.SETTINGS,
                        onClick = { dest = Dest.SETTINGS },
                        icon = settingsIcon,
                        label = { Text("Ajustes") },
                    )
                }
            },
            content = content,
        )
    }
}
