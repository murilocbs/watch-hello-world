package com.prontuario.watch.wear

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import java.io.File

class RecordingForegroundService : Service() {

    private var mediaRecorder: MediaRecorder? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var audioManager: AudioManager? = null
    private var focusRequest: AudioFocusRequest? = null
    private var currentFilePath: String? = null
    private var isRecordingActive: Boolean = false

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        if (!isRecordingActive) return@OnAudioFocusChangeListener
        if (focusChange == AudioManager.AUDIOFOCUS_LOSS ||
            focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
        ) {
            val saved = stopRecorderAndKeepFile()
            onExternalInterruption?.invoke(saved.first, saved.second)
            stopSelf()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val sessionId = intent.getStringExtra(EXTRA_SESSION_ID) ?: return START_NOT_STICKY
                startForegroundWithNotification()
                startAudioCapture(sessionId)
            }
            ACTION_STOP_KEEP -> {
                val result = stopRecorderAndKeepFile()
                onRecordingStopped?.invoke(result.first, result.second)
                stopSelf()
            }
            ACTION_STOP_DISCARD -> {
                stopRecorderAndDeleteFile()
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundWithNotification() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Gravação de Consulta",
                NotificationManager.IMPORTANCE_LOW
            )
            manager.createNotificationChannel(channel)
        }
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Prontuário Voice")
            .setContentText("Consulta em gravação contínua")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startAudioCapture(sessionId: String) {
        if (isRecordingActive) return

        val dir = File(filesDir, "recordings")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        val outputFile = File(dir, "$sessionId.m4a")
        currentFilePath = outputFile.absolutePath

        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ProntuarioVoice::MicWakeLock")
        wakeLock?.acquire(4 * 60 * 60 * 1000L)

        requestAudioFocus()

        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(this)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        try {
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            recorder.setAudioSamplingRate(16000)
            recorder.setAudioEncodingBitRate(64000)
            recorder.setOutputFile(outputFile.absolutePath)
            recorder.prepare()
            recorder.start()
            mediaRecorder = recorder
            isRecordingActive = true
            activeInstance = this
        } catch (_: Exception) {
            recorder.release()
            releaseResources()
            onStartFailed?.invoke()
            stopSelf()
        }
    }

    private fun requestAudioFocus() {
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager = am
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
            .setAudioAttributes(attrs)
            .setOnAudioFocusChangeListener(focusChangeListener)
            .build()
        focusRequest = request
        am.requestAudioFocus(request)
    }

    fun readNormalizedAmplitude(): Float {
        if (!isRecordingActive) return 0f
        return try {
            val maxAmp = mediaRecorder?.maxAmplitude ?: 0
            (maxAmp / 16000f).coerceIn(0.08f, 1f)
        } catch (_: Exception) {
            0.1f
        }
    }

    private fun stopRecorderAndKeepFile(): Pair<String, Long> {
        isRecordingActive = false
        try {
            mediaRecorder?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaRecorder?.release()
        } catch (_: Exception) {
        }
        mediaRecorder = null
        releaseResources()

        val path = currentFilePath ?: ""
        val size = if (path.isNotEmpty()) File(path).length() else 0L
        return Pair(path, size)
    }

    private fun stopRecorderAndDeleteFile() {
        val result = stopRecorderAndKeepFile()
        if (result.first.isNotEmpty()) {
            File(result.first).delete()
        }
    }

    private fun releaseResources() {
        activeInstance = null
        focusRequest?.let { audioManager?.abandonAudioFocusRequest(it) }
        focusRequest = null
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Exception) {
        }
        wakeLock = null
    }

    override fun onDestroy() {
        if (isRecordingActive) {
            val saved = stopRecorderAndKeepFile()
            onExternalInterruption?.invoke(saved.first, saved.second)
        } else {
            releaseResources()
        }
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "recording_channel"
        private const val NOTIFICATION_ID = 1001
        const val ACTION_START = "com.prontuario.watch.wear.ACTION_START"
        const val ACTION_STOP_KEEP = "com.prontuario.watch.wear.ACTION_STOP_KEEP"
        const val ACTION_STOP_DISCARD = "com.prontuario.watch.wear.ACTION_STOP_DISCARD"
        const val EXTRA_SESSION_ID = "extra_session_id"

        @Volatile
        var activeInstance: RecordingForegroundService? = null

        var onRecordingStopped: ((String, Long) -> Unit)? = null
        var onExternalInterruption: ((String, Long) -> Unit)? = null
        var onStartFailed: (() -> Unit)? = null
    }
}
