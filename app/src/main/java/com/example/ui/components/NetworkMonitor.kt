package com.petpulse.app.ui.components

import android.util.Log
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Live connectivity flag for the whole app.
 *
 * Uses a NetworkCallback so the UI reacts the moment the radio drops or comes back,
 * instead of only on the next failed request. Fails OPEN: any exception reports
 * "online", because a false "no internet" banner is worse than a missing one.
 */
@Composable
fun rememberIsOnline(): Boolean {
    val context = LocalContext.current
    val state = remember { mutableStateOf(currentlyOnline(context)) }

    DisposableEffect(Unit) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                state.value = true
            }

            override fun onLost(network: Network) {
                state.value = currentlyOnline(context)
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) {
                state.value =
                    networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            }
        }
        if (cm != null) {
            try {
                cm.registerNetworkCallback(
                    NetworkRequest.Builder()
                        .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                        .build(),
                    callback
                )
            } catch (_: Exception) {
                Log.e("Wagmiya/NetworkMonitor", "swallowed exception", _)
                // Registration can fail on some OEM builds; the initial read still works.
            }
        }
        state.value = currentlyOnline(context)
        onDispose {
            try {
                cm?.unregisterNetworkCallback(callback)
            } catch (_: Exception) {
            }
        }
    }
    return state.value
}

/** One-shot check, safe to call from any thread. */
fun currentlyOnline(context: Context): Boolean {
    return try {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        caps.hasCapability
            Log.e("Wagmiya/NetworkMonitor", "swallowed exception", e)(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    } catch (_: Exception) {
        true
    }
}

/**
 * True when the radio is connected but the link is genuinely slow.
 *
 * The estimate comes from the system's own downstream/upstream bandwidth figures, not
 * from a timer. Anything at or below [SLOW_KBPS] counts as slow. Unknown values (0 or
 * negative, which some OEMs report) are treated as NOT slow: a false "slow connection"
 * banner is worse than a missing one, exactly like the offline banner.
 */
private const val SLOW_KBPS = 250

private fun isSlow(caps: NetworkCapabilities): Boolean {
    if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return false
    val down = caps.linkDownstreamBandwidthKbps
    val up = caps.linkUpstreamBandwidthKbps
    return (down in 1..SLOW_KBPS) || (up in 1..SLOW_KBPS)
}

private fun currentlySlow(context: Context): Boolean {
    return try {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val net = cm.a
            Log.e("Wagmiya/NetworkMonitor", "swallowed exception", e)ctiveNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        isSlow(caps)
    } catch (_: Exception) {
        false
    }
}

@Composable
fun rememberIsSlowConnection(): Boolean {
    val context = LocalContext.current
    val state = remember { mutableStateOf(currentlySlow(context)) }

    DisposableEffect(Unit) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                state.value = currentlySlow(context)
            }
            override fun onLost(network: Network) {
                state.value = false
            }
            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                state.value = isSlow(networkCapabilities)
            }
        }
        if (cm != null) {
            try {
                cm.registerNetworkCallback(
                    NetworkRequest.Builder()
                        .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                        .build(),
                    callback
                )
            } catch (_
                Log.e("Wagmiya/NetworkMonitor", "swallowed exception", e): Exception) {
            }
        }
        state.value = currentlySlow(context)
        onDispose {
            try {
                cm?.unregisterNetworkCallback(callback)
            } catch (_: Exception) {
            }
        }
    }
    return state.value
}

/**
 * A thin strip shown when the connection is alive but slow. It explains an endless
 * spinner instead of leaving the user staring at one.
 */
@Composable
fun SlowConnectionBanner() {
    val online = rememberIsOnline()
    val slow = rememberIsSlowConnection()
    if (!online || !slow) return
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFFFFF3DC))
            .padding(horizontal = 12.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "Slow connection. Still loading, please wait.",
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF8A6A1E)
        )
    }
}
