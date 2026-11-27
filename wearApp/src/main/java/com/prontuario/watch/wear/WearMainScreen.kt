package com.prontuario.watch.wear

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MedicalServices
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
import androidx.compose.ui.text.TextStyle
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

private val ClinicalBg = Color(0xFF070D12)
private val ClinicalSurface = Color(0xFF0F1B24)
private val ClinicalBorder = Color(0xFF1D3140)
private val ClinicalTeal = Color(0xFF00D2B8)
private val ClinicalRed = Color(0xFFF43F5E)
private val ClinicalAmber = Color(0xFFF59E0B)
private val ClinicalTextPrimary = Color(0xFFF1F5F9)
private val ClinicalTextMuted = Color(0xFF94A3B8)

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
                .background(ClinicalBg),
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
    val statusColor = if (isConnected) ClinicalTeal else ClinicalAmber
    val statusLabel = if (isConnected) "Online" else "Offline"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(ClinicalSurface)
                .border(1.dp, ClinicalBorder, RoundedCornerShape(14.dp))
                .clickable { onToggleOfflineSim() }
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.MedicalServices,
                contentDescription = null,
                tint = ClinicalTeal,
                modifier = Modifier.size(11.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(statusColor)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = statusLabel,
                color = ClinicalTextPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(ClinicalTeal.copy(alpha = 0.12f))
                    .border(1.dp, ClinicalTeal.copy(alpha = 0.35f), CircleShape)
            ) {
                Button(
                    onClick = onStartClick,
                    modifier = Modifier.size(68.dp),
                    colors = ButtonDefaults.buttonColors(
                        backgroundColor = ClinicalTeal,
                        contentColor = ClinicalBg
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = "Iniciar Consulta",
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Iniciar Consulta",
                color = ClinicalTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (state.pendingItems.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(ClinicalAmber.copy(alpha = 0.16f))
                    .border(1.dp, ClinicalAmber.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .clickable { onOpenQueue() }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Sync,
                    contentDescription = "Fila",
                    tint = ClinicalAmber,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "${state.pendingItems.size} na fila",
                    color = ClinicalAmber,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        } else {
            Text(
                text = state.lastStatusMessage ?: "Prontuário Voice",
                color = ClinicalTextMuted,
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
            animation = tween(700),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot_scale"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(ClinicalRed.copy(alpha = 0.14f))
                .border(1.dp, ClinicalRed.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .scale(scale)
                    .clip(CircleShape)
                    .background(ClinicalRed)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "EM CONSULTA",
                color = ClinicalRed,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = formatDurationMmSs(state.elapsedSeconds),
                style = TextStyle(
                    color = ClinicalTextPrimary,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                )
            )
            Spacer(modifier = Modifier.height(8.dp))
            AudioLevelBars(level = state.audioLevel)
        }

        Button(
            onClick = onRequestStop,
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .height(42.dp),
            colors = ButtonDefaults.buttonColors(
                backgroundColor = ClinicalRed,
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
    val factors = listOf(0.32f, 0.58f, 0.85f, 1.0f, 0.85f, 0.58f, 0.32f)
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(20.dp)
    ) {
        factors.forEach { factor ->
            val barHeight = (4f + (16f * level * factor)).dp
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height(barHeight)
                    .clip(RoundedCornerShape(2.dp))
                    .background(ClinicalTeal)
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
            .padding(horizontal = 18.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Encerrar consulta?",
                color = ClinicalTextMuted,
                fontSize = 11.sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = formatDurationMmSs(elapsedSeconds),
                style = TextStyle(
                    color = ClinicalTextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                textAlign = TextAlign.Center
            )
        }

        Chip(
            onClick = onConfirmFinish,
            modifier = Modifier.fillMaxWidth(),
            colors = ChipDefaults.chipColors(
                backgroundColor = ClinicalTeal,
                contentColor = ClinicalBg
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
            border = ChipDefaults.chipBorder(
                borderStroke = BorderStroke(1.dp, ClinicalBorder)
            ),
            colors = ChipDefaults.chipColors(
                backgroundColor = ClinicalSurface,
                contentColor = ClinicalRed
            ),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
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
            .padding(horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item {
            Text(
                text = "Fila de Envio",
                color = ClinicalTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
            )
        }

        item {
            Chip(
                onClick = onToggleOfflineSim,
                modifier = Modifier.fillMaxWidth(),
                border = ChipDefaults.chipBorder(
                    borderStroke = BorderStroke(1.dp, ClinicalBorder)
                ),
                colors = ChipDefaults.chipColors(
                    backgroundColor = ClinicalSurface,
                    contentColor = if (simulatedOffline) ClinicalAmber else ClinicalTeal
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
                        text = if (simulatedOffline) "Offline (Simulação)" else "Conexão Ativa",
                        fontSize = 11.sp
                    )
                }
            )
        }

        items(state.pendingItems) { item ->
            val statusText = when (item.status) {
                PendingItemStatus.WAITING_UPLOAD -> "Aguardando envio"
                PendingItemStatus.UPLOADING -> "Enviando áudio..."
                PendingItemStatus.VERIFYING_INTEGRITY -> "Validando entrega..."
            }
            val sizeKb = (item.sizeBytes / 1024L).coerceAtLeast(1L)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ClinicalSurface)
                    .border(1.dp, ClinicalBorder, RoundedCornerShape(12.dp))
                    .padding(10.dp)
            ) {
                Text(
                    text = "${item.startedAtLabel} • ${formatDurationMmSs(item.durationSeconds)} • ${sizeKb}KB",
                    color = ClinicalTextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = statusText,
                    color = ClinicalAmber,
                    fontSize = 10.sp
                )
            }
        }

        if (state.connection == ConnectionStatus.CONNECTED && state.pendingItems.isNotEmpty()) {
            item {
                Chip(
                    onClick = onRetrySync,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ChipDefaults.chipColors(
                        backgroundColor = ClinicalTeal,
                        contentColor = ClinicalBg
                    ),
                    label = {
                        Text(
                            text = "Sincronizar Agora",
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
                border = ChipDefaults.chipBorder(
                    borderStroke = BorderStroke(1.dp, ClinicalBorder)
                ),
                colors = ChipDefaults.chipColors(
                    backgroundColor = ClinicalSurface,
                    contentColor = ClinicalTextPrimary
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
