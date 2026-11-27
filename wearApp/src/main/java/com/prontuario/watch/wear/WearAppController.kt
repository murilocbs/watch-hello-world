package com.prontuario.watch.wear

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.ContextCompat
import com.prontuario.watch.shared.ConnectionStatus
import com.prontuario.watch.shared.PendingRecording
import com.prontuario.watch.shared.SyncQueueManager
import com.prontuario.watch.shared.WatchUiState
import com.prontuario.watch.shared.generateSessionId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

class WearAppController(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val syncEngine = WearSyncEngine(context)
    private val queueManager = SyncQueueManager(syncEngine.loadQueue())

    private val _uiState = MutableStateFlow(queueManager.state)
    val uiState: StateFlow<WatchUiState> = _uiState.asStateFlow()

    private val _simulatedOffline = MutableStateFlow(false)
    val simulatedOffline: StateFlow<Boolean> = _simulatedOffline.asStateFlow()

    private var timerJob: Job? = null
    private var syncJob: Job? = null

    init {
        RecordingForegroundService.onExternalInterruption = { filePath, sizeBytes ->
            scope.launch {
                timerJob?.cancel()
                val updated = queueManager.handleSystemInterruption(filePath, sizeBytes)
                publishState(updated)
                triggerSyncIfPossible()
            }
        }
        RecordingForegroundService.onStartFailed = {
            scope.launch {
                timerJob?.cancel()
                val updated = queueManager.discardRecording()
                publishState(updated)
            }
        }
        syncEngine.startMonitoring { status ->
            scope.launch {
                val updated = queueManager.onConnectionChanged(status)
                publishState(updated)
                if (status == ConnectionStatus.CONNECTED) {
                    triggerSyncIfPossible()
                }
            }
        }
    }

    fun startRecording() {
        val now = System.currentTimeMillis()
        val sessionId = generateSessionId(now, Random.nextInt(1000, 9999))
        val label = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now))

        vibrateStart()

        val intent = Intent(context, RecordingForegroundService::class.java).apply {
            action = RecordingForegroundService.ACTION_START
            putExtra(RecordingForegroundService.EXTRA_SESSION_ID, sessionId)
        }
        ContextCompat.startForegroundService(context, intent)

        val updated = queueManager.startSession(sessionId, label, now)
        publishState(updated)

        timerJob?.cancel()
        timerJob = scope.launch {
            val startEpoch = now
            while (true) {
                delay(200L)
                val elapsed = (System.currentTimeMillis() - startEpoch) / 1000L
                val level = RecordingForegroundService.activeInstance?.readNormalizedAmplitude() ?: 0.12f
                val progressState = queueManager.updateRecordingProgress(elapsed, level)
                _uiState.value = progressState
            }
        }
    }

    fun requestStopConfirmation() {
        val updated = queueManager.requestStopConfirmation()
        publishState(updated)
    }

    fun resumeRecording() {
        val updated = queueManager.resumeRecordingFromConfirmation()
        publishState(updated)
    }

    fun finalizeAndSend() {
        timerJob?.cancel()
        RecordingForegroundService.onRecordingStopped = { filePath, sizeBytes ->
            scope.launch {
                vibrateDoubleComplete()
                val updated = queueManager.confirmFinishAndEnqueue(filePath, sizeBytes)
                publishState(updated)
                triggerSyncIfPossible()
            }
        }
        val intent = Intent(context, RecordingForegroundService::class.java).apply {
            action = RecordingForegroundService.ACTION_STOP_KEEP
        }
        context.startService(intent)
    }

    fun discardRecording() {
        timerJob?.cancel()
        val intent = Intent(context, RecordingForegroundService::class.java).apply {
            action = RecordingForegroundService.ACTION_STOP_DISCARD
        }
        context.startService(intent)
        val updated = queueManager.discardRecording()
        publishState(updated)
    }

    fun openQueueDetails() {
        val updated = queueManager.openQueueDetails()
        publishState(updated)
    }

    fun closeQueueDetails() {
        val updated = queueManager.closeQueueDetails()
        publishState(updated)
    }

    fun toggleSimulatedOffline() {
        val next = !syncEngine.simulatedOffline
        _simulatedOffline.value = next
        syncEngine.setSimulatedOffline(next)
    }

    fun retrySyncNow() {
        triggerSyncIfPossible()
    }

    private fun triggerSyncIfPossible() {
        if (syncJob?.isActive == true) return
        if (syncEngine.currentEffectiveStatus() != ConnectionStatus.CONNECTED) return

        syncJob = scope.launch {
            while (true) {
                val item: PendingRecording = queueManager.nextItemToUpload()
                    ?: _uiState.value.pendingItems.firstOrNull()
                    ?: break

                if (syncEngine.currentEffectiveStatus() != ConnectionStatus.CONNECTED) {
                    publishState(queueManager.markUploadFailed(item.id))
                    break
                }

                publishState(queueManager.markUploadStarted(item.id))
                val transferred = syncEngine.transferAndVerifyIntegrity(item)

                if (transferred) {
                    publishState(queueManager.markVerifyingIntegrity(item.id))
                    delay(350L)
                    syncEngine.deleteLocalCopy(item)
                    publishState(queueManager.markUploadVerifiedAndClean(item.id))
                } else {
                    publishState(queueManager.markUploadFailed(item.id))
                    break
                }
            }
        }
    }

    private fun publishState(newState: WatchUiState) {
        _uiState.value = newState
        syncEngine.saveQueue(newState.pendingItems)
    }

    private fun vibrateStart() {
        val vibrator = getVibrator() ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(60L, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(60L)
        }
    }

    private fun vibrateDoubleComplete() {
        val vibrator = getVibrator() ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0L, 65L, 75L, 65L), -1))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(longArrayOf(0L, 65L, 75L, 65L), -1)
        }
    }

    private fun getVibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun release() {
        timerJob?.cancel()
        syncJob?.cancel()
        syncEngine.stopMonitoring()
    }
}
