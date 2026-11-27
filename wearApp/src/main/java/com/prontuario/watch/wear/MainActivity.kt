package com.prontuario.watch.wear

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {

    private lateinit var controller: WearAppController

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            controller.startRecording()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        controller = WearAppController(applicationContext)

        setContent {
            val state by controller.uiState.collectAsState()
            val simulatedOffline by controller.simulatedOffline.collectAsState()

            WearMainScreen(
                state = state,
                simulatedOffline = simulatedOffline,
                onStartClick = { handleStartWithPermission() },
                onRequestStop = { controller.requestStopConfirmation() },
                onConfirmFinish = { controller.finalizeAndSend() },
                onDiscard = { controller.discardRecording() },
                onOpenQueue = { controller.openQueueDetails() },
                onCloseQueue = { controller.closeQueueDetails() },
                onToggleOfflineSim = { controller.toggleSimulatedOffline() },
                onRetrySync = { controller.retrySyncNow() }
            )
        }
    }

    private fun handleStartWithPermission() {
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (granted) {
            controller.startRecording()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    override fun onDestroy() {
        controller.release()
        super.onDestroy()
    }
}
