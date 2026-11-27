package com.prontuario.watch.wear

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import com.prontuario.watch.shared.ConnectionStatus
import com.prontuario.watch.shared.PendingItemStatus
import com.prontuario.watch.shared.WatchScreenState
import com.prontuario.watch.shared.WatchUiState
import com.prontuario.watch.shared.formatDurationMmSs

private val BgDark = Color(0xFF0A0F14)
private val CardDark = Color(0xFF161F28)
private val EmeraldAccent = Color(0xFF00E5A3)
private val RecordRed = Color(0xFFFF4D5A)
private val OfflineAmber = Color(0xFFFFB020)
private val TextPrimary = Color(0xFFF3F7FA)
private val TextMuted = Color(0xFF8C9BA8)

@Composable
fun WearMainScreen(
    state: WatchUiState,
    simulatedOffline: Boolean,
    onStartClick: () -> Unit,
    onRequestStop: () -> Unit,
    onConfirmFinish: () -> Unit,
    onDiscard: () -> Unit,
    onOpenQueue: () -> Unit,
    onCloseQueue: () -> Unit,
    onToggleOfflineSim: () -> Unit,
    onRetrySync: () -> Unit
) {
    MaterialTheme {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .background(BgDark),
            timeText = {
                if (state.screen == WatchScreenState.STANDBY) {
                    TimeText()
                }
            }
        ) {
            when (state.screen) {
                WatchScreenState.STANDBY -> StandbyScreen(
                    state = state,
                    onStartClick = onStartClick,
                    onOpenQueue = onOpenQueue,
                    onToggleOfflineSim = onToggleOfflineSim
                )
                WatchScreenState.RECORDING -> RecordingScreen(
                    state = state,
                    onRequestStop = onRequestStop
                )
                WatchScreenState.CONFIRM_STOP -> ConfirmStopScreen(
                    elapsedSeconds = state.elapsedSeconds,
                    onConfirmFinish = onConfirmFinish,
                    onDiscard = onDiscard
                )
                WatchScreenState.QUEUE_DETAILS -> QueueDetailsScreen(
                    state = state,
                    simulatedOffline = simulatedOffline,
                    onToggleOfflineSim = onToggleOfflineSim,
                    onRetrySync = onRetrySync,
                    onBack = onCloseQueue
                )
            }
        }
    }
}

@Composable
private fun StandbyScreen(
    state: WatchUiState,
    onStartClick: () -> Unit,
    onOpenQueue: () -> Unit,
    onToggleOfflineSim: () -> Unit
) {
    val isConnected = state.connection == ConnectionStatus.CONNECTED
    val dotColor = if (isConnected) EmeraldAccent else OfflineAmber
    val statusLabel = if (isConnected) "Conectado" else "Offline"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(CardDark)
                .clickable { onToggleOfflineSim() }
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = statusLabel,
                color = TextPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Button(
                onClick = onStartClick,
                modifier = Modifier.size(76.dp),
                colors = ButtonDefaults.buttonColors(
                    backgroundColor = EmeraldAccent,
                    contentColor = BgDark
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = "Iniciar Gravação",
                    modifier = Modifier.size(34.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Iniciar Gravação",
                color = TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (state.pendingItems.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(OfflineAmber.copy(alpha = 0.2f))
                    .clickable { onOpenQueue() }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Sync,
                    contentDescription = "Fila",
                    tint = OfflineAmber,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "${state.pendingItems.size} na fila",
                    color = OfflineAmber,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        } else {
            Text(
                text = state.lastStatusMessage ?: "Pronto para consulta",
                color = TextMuted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RecordingScreen(
    state: WatchUiState,
    onRequestStop: () -> Unit
) {
    val pulse = rememberInfiniteTransition(label = "rec_pulse")
    val scale by pulse.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot_scale"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .scale(scale)
                    .clip(CircleShape)
                    .background(RecordRed)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "GRAVANDO",
                color = RecordRed,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = formatDurationMmSs(state.elapsedSeconds),
                color = TextPrimary,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            AudioLevelBars(level = state.audioLevel)
        }

        Button(
            onClick = onRequestStop,
            modifier = Modifier
                .fillMaxWidth(0.75f)
                .height(42.dp),
            colors = ButtonDefaults.buttonColors(
                backgroundColor = RecordRed,
                contentColor = Color.White
            )
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Stop,
                    contentDescription = "Encerrar",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Encerrar",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun AudioLevelBars(level: Float) {
    val factors = listOf(0.4f, 0.75f, 1.0f, 0.7f, 0.45f)
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(18.dp)
    ) {
        factors.forEach { factor ->
            val barHeight = (4f + (14f * level * factor)).dp
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(barHeight)
                    .clip(RoundedCornerShape(2.dp))
                    .background(EmeraldAccent)
            )
        }
    }
}

@Composable
private fun ConfirmStopScreen(
    elapsedSeconds: Long,
    onConfirmFinish: () -> Unit,
    onDiscard: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        Text(
            text = "Consulta ${formatDurationMmSs(elapsedSeconds)}",
            color = TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )

        Chip(
            onClick = onConfirmFinish,
            modifier = Modifier.fillMaxWidth(),
            colors = ChipDefaults.chipColors(
                backgroundColor = EmeraldAccent,
                contentColor = BgDark
            ),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Finalizar e Enviar",
                    modifier = Modifier.size(18.dp)
                )
            },
            label = {
                Text(
                    text = "Finalizar e Enviar",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        )

        Chip(
            onClick = onDiscard,
            modifier = Modifier.fillMaxWidth(),
            colors = ChipDefaults.chipColors(
                backgroundColor = CardDark,
                contentColor = RecordRed
            ),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "Descartar",
                    modifier = Modifier.size(18.dp)
                )
            },
            label = {
                Text(
                    text = "Descartar",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        )
    }
}

@Composable
private fun QueueDetailsScreen(
    state: WatchUiState,
    simulatedOffline: Boolean,
    onToggleOfflineSim: () -> Unit,
    onRetrySync: () -> Unit,
    onBack: () -> Unit
) {
    ScalingLazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Text(
                text = "Fila de Envio",
                color = TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
            )
        }

        item {
            Chip(
                onClick = onToggleOfflineSim,
                modifier = Modifier.fillMaxWidth(),
                colors = ChipDefaults.chipColors(
                    backgroundColor = CardDark,
                    contentColor = if (simulatedOffline) OfflineAmber else EmeraldAccent
                ),
                icon = {
                    Icon(
                        imageVector = if (simulatedOffline) Icons.Rounded.CloudOff else Icons.Rounded.CloudDone,
                        contentDescription = "Rede",
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = {
                    Text(
                        text = if (simulatedOffline) "Modo Offline (Teste)" else "Rede Ativa",
                        fontSize = 11.sp
                    )
                }
            )
        }

        items(state.pendingItems) { item ->
            val statusText = when (item.status) {
                PendingItemStatus.WAITING_UPLOAD -> "Aguardando envio"
                PendingItemStatus.UPLOADING -> "Enviando..."
                PendingItemStatus.VERIFYING_INTEGRITY -> "Validando..."
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(CardDark)
                    .padding(10.dp)
            ) {
                Text(
                    text = "${item.startedAtLabel} • ${formatDurationMmSs(item.durationSeconds)}",
                    color = TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = statusText,
                    color = OfflineAmber,
                    fontSize = 11.sp
                )
            }
        }

        if (state.connection == ConnectionStatus.CONNECTED && state.pendingItems.isNotEmpty()) {
            item {
                Chip(
                    onClick = onRetrySync,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ChipDefaults.chipColors(
                        backgroundColor = EmeraldAccent,
                        contentColor = BgDark
                    ),
                    label = {
                        Text(
                            text = "Enviar Agora",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                )
            }
        }

        item {
            Chip(
                onClick = onBack,
                modifier = Modifier.fillMaxWidth(),
                colors = ChipDefaults.chipColors(
                    backgroundColor = CardDark,
                    contentColor = TextPrimary
                ),
                label = {
                    Text(
                        text = "Voltar",
                        fontSize = 12.sp
                    )
                }
            )
        }
    }
}
