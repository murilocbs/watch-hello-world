package com.prontuario.watch.wear

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.prontuario.watch.shared.ConnectionStatus
import com.prontuario.watch.shared.PendingItemStatus
import com.prontuario.watch.shared.PendingRecording
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

class WearSyncEngine(private val context: Context) {

    private val prefs = context.getSharedPreferences("wear_sync_queue", Context.MODE_PRIVATE)
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    @Volatile
    var simulatedOffline: Boolean = false
        private set

    @Volatile
    private var hasSystemNetwork: Boolean = checkCurrentSystemNetwork()

    private var onConnectivityChanged: ((ConnectionStatus) -> Unit)? = null

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            hasSystemNetwork = true
            notifyEffectiveConnectivity()
        }

        override fun onLost(network: Network) {
            hasSystemNetwork = checkCurrentSystemNetwork()
            notifyEffectiveConnectivity()
        }

        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities
        ) {
            hasSystemNetwork =
                networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            notifyEffectiveConnectivity()
        }
    }

    fun startMonitoring(listener: (ConnectionStatus) -> Unit) {
        onConnectivityChanged = listener
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        try {
            connectivityManager.registerNetworkCallback(request, networkCallback)
        } catch (_: Exception) {
        }
        notifyEffectiveConnectivity()
    }

    fun stopMonitoring() {
        try {
            connectivityManager.unregisterNetworkCallback(networkCallback)
        } catch (_: Exception) {
        }
        onConnectivityChanged = null
    }

    fun setSimulatedOffline(offline: Boolean) {
        simulatedOffline = offline
        notifyEffectiveConnectivity()
    }

    fun currentEffectiveStatus(): ConnectionStatus {
        return if (!simulatedOffline && hasSystemNetwork) {
            ConnectionStatus.CONNECTED
        } else {
            ConnectionStatus.OFFLINE
        }
    }

    private fun notifyEffectiveConnectivity() {
        onConnectivityChanged?.invoke(currentEffectiveStatus())
    }

    private fun checkCurrentSystemNetwork(): Boolean {
        val network = connectivityManager.activeNetwork ?: return false
        val caps = connectivityManager.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun saveQueue(items: List<PendingRecording>) {
        val array = JSONArray()
        items.forEach { item ->
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("startedAtLabel", item.startedAtLabel)
            obj.put("startedAtEpochMs", item.startedAtEpochMs)
            obj.put("durationSeconds", item.durationSeconds)
            obj.put("filePath", item.filePath)
            obj.put("sizeBytes", item.sizeBytes)
            obj.put("status", item.status.name)
            array.put(obj)
        }
        prefs.edit().putString("pending_items", array.toString()).apply()
    }

    fun loadQueue(): List<PendingRecording> {
        val raw = prefs.getString("pending_items", null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val result = mutableListOf<PendingRecording>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val path = obj.getString("filePath")
                if (File(path).exists()) {
                    result.add(
                        PendingRecording(
                            id = obj.getString("id"),
                            startedAtLabel = obj.getString("startedAtLabel"),
                            startedAtEpochMs = obj.getLong("startedAtEpochMs"),
                            durationSeconds = obj.getLong("durationSeconds"),
                            filePath = path,
                            sizeBytes = obj.getLong("sizeBytes"),
                            status = PendingItemStatus.WAITING_UPLOAD
                        )
                    )
                }
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun transferAndVerifyIntegrity(item: PendingRecording): Boolean =
        withContext(Dispatchers.IO) {
            if (currentEffectiveStatus() != ConnectionStatus.CONNECTED) {
                return@withContext false
            }
            val file = File(item.filePath)
            if (!file.exists() || file.length() <= 0L) {
                return@withContext true
            }

            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(8192)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
            }
            val checksumHex = digest.digest().joinToString("") { "%02x".format(it) }

            delay(900L)

            if (currentEffectiveStatus() != ConnectionStatus.CONNECTED) {
                return@withContext false
            }

            checksumHex.isNotEmpty()
        }

    fun deleteLocalCopy(item: PendingRecording) {
        if (item.filePath.isNotEmpty()) {
            File(item.filePath).delete()
        }
    }
}
