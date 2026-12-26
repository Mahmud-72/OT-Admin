package com.example.core

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class InternetStatus {
  CHECKING,
  CONNECTED,
  BLOCKED,
}

enum class InternetFailureReason {
  NONE,
  NO_NETWORK,
  NO_INTERNET_VALIDATION,
  CAPTIVE_PORTAL,
  PROBE_TIMEOUT_OR_DNS,
}

enum class NetworkTransportType {
  NONE,
  WIFI,
  CELLULAR,
  ETHERNET,
  VPN_OR_OTHER,
}

enum class HttpProbeOutcome {
  CONNECTED_204,
  CAPTIVE_PORTAL,
  FAILED,
}

data class InternetGateState(
  val status: InternetStatus = InternetStatus.CHECKING,
  val reason: InternetFailureReason = InternetFailureReason.NONE,
  val transport: NetworkTransportType = NetworkTransportType.NONE,
  val osValidated: Boolean = false,
  val lastCheckedMs: Long = 0L,
  val isRetrying: Boolean = false,
  val checkSeq: Long = 0L,
  val isManualRetry: Boolean = false,
)

/**
 * Pure classification helpers kept independent of Android framework for fast unit testing.
 */
object InternetProbeLogic {
  val DEFAULT_PROBE_URLS: List<String> = listOf(
    "https://connectivitycheck.gstatic.com/generate_204",
    "https://clients3.google.com/generate_204",
    "https://cp.cloudflare.com/generate_204",
  )

  fun classifyHttpStatus(code: Int): HttpProbeOutcome = when {
    code == HttpURLConnection.HTTP_NO_CONTENT -> HttpProbeOutcome.CONNECTED_204
    code == HttpURLConnection.HTTP_OK || code in 300..399 -> HttpProbeOutcome.CAPTIVE_PORTAL
    else -> HttpProbeOutcome.FAILED
  }

  /**
   * Executes probe endpoints sequentially and short-circuits on the first HTTP 204 success.
   * Falls back across all endpoints so a single ISP/CDN block does not lock out a valid connection.
   */
  fun resolveWithFallback(
    urls: List<String> = DEFAULT_PROBE_URLS,
    osValidated: Boolean,
    probe: (String) -> HttpProbeOutcome,
  ): InternetFailureReason {
    var sawCaptivePortal = false
    for (url in urls) {
      when (probe(url)) {
        HttpProbeOutcome.CONNECTED_204 -> return InternetFailureReason.NONE
        HttpProbeOutcome.CAPTIVE_PORTAL -> sawCaptivePortal = true
        HttpProbeOutcome.FAILED -> Unit
      }
    }
    return when {
      sawCaptivePortal -> InternetFailureReason.CAPTIVE_PORTAL
      !osValidated -> InternetFailureReason.NO_INTERNET_VALIDATION
      else -> InternetFailureReason.PROBE_TIMEOUT_OR_DNS
    }
  }
}

class ActiveInternetMonitor(
  context: Context,
) {
  private val appContext = context.applicationContext
  private val connectivityManager =
    appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private var probeJob: Job? = null
  private var lostDebounceJob: Job? = null
  private var isRegistered = false
  private var isForeground = false

  private val _state = MutableStateFlow(InternetGateState(status = InternetStatus.CHECKING))
  val state: StateFlow<InternetGateState> = _state.asStateFlow()

  private val networkCallback = object : ConnectivityManager.NetworkCallback() {
    override fun onAvailable(network: Network) {
      lostDebounceJob?.cancel()
      if (isForeground) {
        checkNow(isManualRetry = false, isSilentRecheck = _state.value.status == InternetStatus.CONNECTED)
      }
    }

    override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
      if (!isForeground) return
      val hasInternet = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
      val validated = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
      if (!hasInternet || !validated) {
        scheduleLostRecheck()
      } else if (_state.value.status != InternetStatus.CONNECTED) {
        lostDebounceJob?.cancel()
        checkNow(isManualRetry = false, isSilentRecheck = false)
      }
    }

    override fun onLost(network: Network) {
      if (isForeground) {
        scheduleLostRecheck()
      }
    }
  }

  private fun scheduleLostRecheck() {
    lostDebounceJob?.cancel()
    lostDebounceJob = scope.launch {
      // 1.2s grace period avoids blocking flicker during Wi-Fi <-> Mobile handoff.
      delay(LOST_DEBOUNCE_MS)
      if (isForeground) {
        checkNow(isManualRetry = false, isSilentRecheck = false)
      }
    }
  }

  fun startForegroundMonitoring() {
    isForeground = true
    val cm = connectivityManager
    if (!isRegistered && cm != null) {
      runCatching {
        val request = NetworkRequest.Builder()
          .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
          .build()
        cm.registerNetworkCallback(request, networkCallback)
        isRegistered = true
      }
    }
    checkNow(isManualRetry = false, isSilentRecheck = _state.value.status == InternetStatus.CONNECTED)
  }

  fun stopForegroundMonitoring() {
    isForeground = false
    lostDebounceJob?.cancel()
    probeJob?.cancel()
    val cm = connectivityManager
    if (isRegistered && cm != null) {
      runCatching { cm.unregisterNetworkCallback(networkCallback) }
      isRegistered = false
    }
  }

  fun dispose() {
    stopForegroundMonitoring()
    scope.cancel()
  }

  fun checkNow(isManualRetry: Boolean = false, isSilentRecheck: Boolean = false) {
    if (probeJob?.isActive == true && !isManualRetry) return
    probeJob?.cancel()

    probeJob = scope.launch {
      val snapshot = readNetworkSnapshot()
      if (!isSilentRecheck || _state.value.status == InternetStatus.CHECKING) {
        _state.update {
          it.copy(
            status = if (isManualRetry && it.status == InternetStatus.BLOCKED) InternetStatus.BLOCKED else InternetStatus.CHECKING,
            transport = snapshot.transport,
            osValidated = snapshot.osValidated,
            isRetrying = isManualRetry,
          )
        }
      }

      if (!snapshot.hasAnyNetwork || !snapshot.hasInternetCapability) {
        _state.update {
          it.copy(
            status = InternetStatus.BLOCKED,
            reason = InternetFailureReason.NO_NETWORK,
            transport = NetworkTransportType.NONE,
            osValidated = false,
            lastCheckedMs = System.currentTimeMillis(),
            isRetrying = false,
            checkSeq = it.checkSeq + 1L,
            isManualRetry = isManualRetry,
          )
        }
        return@launch
      }

      val failureReason = withContext(Dispatchers.IO) {
        InternetProbeLogic.resolveWithFallback(
          urls = InternetProbeLogic.DEFAULT_PROBE_URLS,
          osValidated = snapshot.osValidated,
          probe = ::executeSingleHttpProbe,
        )
      }

      val recheckSnap = readNetworkSnapshot()
      _state.update {
        val connected = failureReason == InternetFailureReason.NONE
        it.copy(
          status = if (connected) InternetStatus.CONNECTED else InternetStatus.BLOCKED,
          reason = if (connected) InternetFailureReason.NONE else failureReason,
          transport = recheckSnap.transport,
          osValidated = recheckSnap.osValidated,
          lastCheckedMs = System.currentTimeMillis(),
          isRetrying = false,
          checkSeq = it.checkSeq + 1L,
          isManualRetry = isManualRetry,
        )
      }
    }
  }

  private data class NetworkSnapshot(
    val hasAnyNetwork: Boolean,
    val hasInternetCapability: Boolean,
    val osValidated: Boolean,
    val transport: NetworkTransportType,
  )

  private fun readNetworkSnapshot(): NetworkSnapshot {
    val cm = connectivityManager ?: return NetworkSnapshot(false, false, false, NetworkTransportType.NONE)
    val active = cm.activeNetwork ?: return NetworkSnapshot(false, false, false, NetworkTransportType.NONE)
    val caps = cm.getNetworkCapabilities(active)
      ?: return NetworkSnapshot(false, false, false, NetworkTransportType.NONE)
    val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    val validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    val transport = when {
      caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkTransportType.WIFI
      caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkTransportType.CELLULAR
      caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkTransportType.ETHERNET
      caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> NetworkTransportType.VPN_OR_OTHER
      else -> NetworkTransportType.VPN_OR_OTHER
    }
    return NetworkSnapshot(
      hasAnyNetwork = true,
      hasInternetCapability = hasInternet,
      osValidated = validated,
      transport = transport,
    )
  }

  private fun executeSingleHttpProbe(urlString: String): HttpProbeOutcome {
    var conn: HttpURLConnection? = null
    return try {
      conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = PROBE_TIMEOUT_MS
        readTimeout = PROBE_TIMEOUT_MS
        useCaches = false
        instanceFollowRedirects = false
        setRequestProperty("Connection", "close")
      }
      val code = conn.responseCode
      InternetProbeLogic.classifyHttpStatus(code)
    } catch (_: Exception) {
      HttpProbeOutcome.FAILED
    } finally {
      conn?.disconnect()
    }
  }

  companion object {
    const val PROBE_TIMEOUT_MS = 3500
    const val LOST_DEBOUNCE_MS = 1200L
  }
}

/**
 * Prevents Android Toast queue spam by cancelling any active Toast and debouncing identical messages.
 */
object SingleToastManager {
  private val mainHandler = Handler(Looper.getMainLooper())
  private var activeToast: Toast? = null
  private var lastMessage: String? = null
  private var lastShownAtMs: Long = 0L

  fun show(
    context: Context,
    message: String,
    duration: Int = Toast.LENGTH_LONG,
    forceShow: Boolean = false,
    debounceMs: Long = 3000L,
  ) {
    if (message.isBlank()) return
    val appContext = context.applicationContext
    mainHandler.post {
      val now = System.currentTimeMillis()
      if (!forceShow && message == lastMessage && (now - lastShownAtMs) < debounceMs) {
        return@post
      }
      activeToast?.cancel()
      val toast = Toast.makeText(appContext, message, duration)
      activeToast = toast
      lastMessage = message
      lastShownAtMs = now
      toast.show()
    }
  }

  fun cancel() {
    mainHandler.post {
      activeToast?.cancel()
      activeToast = null
    }
  }
}
