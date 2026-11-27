package com.prontuario.watch.shared

class SyncQueueManager(
    initialQueue: List<PendingRecording> = emptyList()
) {
    var state: WatchUiState = WatchUiState(pendingItems = initialQueue)
        private set

    fun startSession(sessionId: String, startedAtLabel: String, epochMs: Long): WatchUiState {
        state = state.copy(
            screen = WatchScreenState.RECORDING,
            activeSessionId = sessionId,
            activeStartedAtLabel = startedAtLabel,
            activeStartedAtEpochMs = epochMs,
            elapsedSeconds = 0L,
            audioLevel = 0f,
            lastStatusMessage = null
        )
        return state
    }

    fun updateRecordingProgress(elapsedSeconds: Long, audioLevel: Float): WatchUiState {
        if (state.screen != WatchScreenState.RECORDING) {
            return state
        }
        val clampedLevel = audioLevel.coerceIn(0f, 1f)
        state = state.copy(
            elapsedSeconds = elapsedSeconds,
            audioLevel = clampedLevel
        )
        return state
    }

    fun requestStopConfirmation(): WatchUiState {
        if (state.screen != WatchScreenState.RECORDING) {
            return state
        }
        state = state.copy(screen = WatchScreenState.CONFIRM_STOP)
        return state
    }

    fun resumeRecordingFromConfirmation(): WatchUiState {
        if (state.screen != WatchScreenState.CONFIRM_STOP) {
            return state
        }
        state = state.copy(screen = WatchScreenState.RECORDING)
        return state
    }

    fun confirmFinishAndEnqueue(filePath: String, sizeBytes: Long): WatchUiState {
        val sessionId = state.activeSessionId ?: return state.copy(screen = WatchScreenState.STANDBY)
        val newItem = PendingRecording(
            id = sessionId,
            startedAtLabel = state.activeStartedAtLabel ?: "",
            startedAtEpochMs = state.activeStartedAtEpochMs,
            durationSeconds = state.elapsedSeconds,
            filePath = filePath,
            sizeBytes = sizeBytes,
            status = if (state.connection == ConnectionStatus.CONNECTED) {
                PendingItemStatus.UPLOADING
            } else {
                PendingItemStatus.WAITING_UPLOAD
            }
        )
        val statusMsg = if (state.connection == ConnectionStatus.CONNECTED) {
            "Enviando consulta..."
        } else {
            "Salvo offline (aguardando envio)"
        }
        state = state.copy(
            screen = WatchScreenState.STANDBY,
            activeSessionId = null,
            activeStartedAtLabel = null,
            activeStartedAtEpochMs = 0L,
            elapsedSeconds = 0L,
            audioLevel = 0f,
            pendingItems = state.pendingItems + newItem,
            lastStatusMessage = statusMsg
        )
        return state
    }

    fun discardRecording(): WatchUiState {
        state = state.copy(
            screen = WatchScreenState.STANDBY,
            activeSessionId = null,
            activeStartedAtLabel = null,
            activeStartedAtEpochMs = 0L,
            elapsedSeconds = 0L,
            audioLevel = 0f,
            lastStatusMessage = "Gravação descartada"
        )
        return state
    }

    fun handleSystemInterruption(filePath: String, sizeBytes: Long): WatchUiState {
        val sessionId = state.activeSessionId ?: return state
        val newItem = PendingRecording(
            id = sessionId,
            startedAtLabel = state.activeStartedAtLabel ?: "",
            startedAtEpochMs = state.activeStartedAtEpochMs,
            durationSeconds = state.elapsedSeconds,
            filePath = filePath,
            sizeBytes = sizeBytes,
            status = PendingItemStatus.WAITING_UPLOAD
        )
        state = state.copy(
            screen = WatchScreenState.STANDBY,
            activeSessionId = null,
            activeStartedAtLabel = null,
            activeStartedAtEpochMs = 0L,
            elapsedSeconds = 0L,
            audioLevel = 0f,
            pendingItems = state.pendingItems + newItem,
            lastStatusMessage = "Interrupção: trecho salvo na fila"
        )
        return state
    }

    fun openQueueDetails(): WatchUiState {
        state = state.copy(screen = WatchScreenState.QUEUE_DETAILS)
        return state
    }

    fun closeQueueDetails(): WatchUiState {
        state = state.copy(screen = WatchScreenState.STANDBY)
        return state
    }

    fun onConnectionChanged(connection: ConnectionStatus): WatchUiState {
        state = state.copy(connection = connection)
        return state
    }

    fun markUploadStarted(id: String): WatchUiState {
        state = state.copy(
            pendingItems = state.pendingItems.map {
                if (it.id == id) it.copy(status = PendingItemStatus.UPLOADING) else it
            }
        )
        return state
    }

    fun markVerifyingIntegrity(id: String): WatchUiState {
        state = state.copy(
            pendingItems = state.pendingItems.map {
                if (it.id == id) it.copy(status = PendingItemStatus.VERIFYING_INTEGRITY) else it
            }
        )
        return state
    }

    fun markUploadVerifiedAndClean(id: String): WatchUiState {
        val remaining = state.pendingItems.filterNot { it.id == id }
        val newScreen = if (state.screen == WatchScreenState.QUEUE_DETAILS && remaining.isEmpty()) {
            WatchScreenState.STANDBY
        } else {
            state.screen
        }
        state = state.copy(
            screen = newScreen,
            pendingItems = remaining,
            lastStatusMessage = "Consulta entregue e limpa"
        )
        return state
    }

    fun markUploadFailed(id: String): WatchUiState {
        state = state.copy(
            pendingItems = state.pendingItems.map {
                if (it.id == id) it.copy(status = PendingItemStatus.WAITING_UPLOAD) else it
            },
            lastStatusMessage = "Aguardando envio"
        )
        return state
    }

    fun clearStatusMessage(): WatchUiState {
        state = state.copy(lastStatusMessage = null)
        return state
    }

    fun nextItemToUpload(): PendingRecording? {
        if (state.connection != ConnectionStatus.CONNECTED) {
            return null
        }
        return state.pendingItems.firstOrNull { it.status == PendingItemStatus.WAITING_UPLOAD }
    }
}
