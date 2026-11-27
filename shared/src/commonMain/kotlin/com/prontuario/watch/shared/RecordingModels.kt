package com.prontuario.watch.shared

enum class WatchScreenState {
    STANDBY,
    RECORDING,
    CONFIRM_STOP,
    QUEUE_DETAILS
}

enum class ConnectionStatus {
    CONNECTED,
    OFFLINE
}

enum class PendingItemStatus {
    WAITING_UPLOAD,
    UPLOADING,
    VERIFYING_INTEGRITY
}

data class PendingRecording(
    val id: String,
    val startedAtLabel: String,
    val startedAtEpochMs: Long,
    val durationSeconds: Long,
    val filePath: String,
    val sizeBytes: Long,
    val status: PendingItemStatus
)

data class WatchUiState(
    val screen: WatchScreenState = WatchScreenState.STANDBY,
    val connection: ConnectionStatus = ConnectionStatus.CONNECTED,
    val activeSessionId: String? = null,
    val activeStartedAtLabel: String? = null,
    val activeStartedAtEpochMs: Long = 0L,
    val elapsedSeconds: Long = 0L,
    val audioLevel: Float = 0f,
    val pendingItems: List<PendingRecording> = emptyList(),
    val lastStatusMessage: String? = null
)

fun formatDurationMmSs(seconds: Long): String {
    val safeSeconds = if (seconds < 0L) 0L else seconds
    val minutes = safeSeconds / 60L
    val remSeconds = safeSeconds % 60L
    val minStr = if (minutes < 10L) "0$minutes" else "$minutes"
    val secStr = if (remSeconds < 10L) "0$remSeconds" else "$remSeconds"
    return "$minStr:$secStr"
}

fun generateSessionId(epochMs: Long, randomSuffix: Int): String {
    val suffix = (if (randomSuffix < 0) -randomSuffix else randomSuffix) % 10000
    val padded = suffix.toString().padStart(4, '0')
    return "rec_${epochMs}_$padded"
}
