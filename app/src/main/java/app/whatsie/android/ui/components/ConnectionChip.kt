package app.whatsie.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.whatsie.android.web.WebState

enum class ConnectionStatus(val label: String) {
    ONLINE("Conectado"),
    CONNECTING("Cargando…"),
    OFFLINE("Sin conexión"),
    ERROR("Error"),
}

fun connectionStatus(online: Boolean, web: WebState): ConnectionStatus = when {
    !online -> ConnectionStatus.OFFLINE
    web is WebState.Error -> ConnectionStatus.ERROR
    web is WebState.Loading || web is WebState.Idle -> ConnectionStatus.CONNECTING
    else -> ConnectionStatus.ONLINE
}

@Composable
fun ConnectionChip(status: ConnectionStatus, modifier: Modifier = Modifier) {
    val dot = when (status) {
        ConnectionStatus.ONLINE -> Color(0xFF25D366)
        ConnectionStatus.CONNECTING -> Color(0xFFFFB300)
        ConnectionStatus.OFFLINE, ConnectionStatus.ERROR -> MaterialTheme.colorScheme.error
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
        Spacer(Modifier.width(6.dp))
        Text(status.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
