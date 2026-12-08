package com.aarya.tvlauncher.ui

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.MarqueeAnimationMode
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.Text
import com.aarya.tvlauncher.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

internal enum class NetStatus { WIFI, ETHERNET, OFFLINE }

/** Top strip: logo + time + date on the left, Wi-Fi, Theme, Settings on the right. */
@Composable
fun StatusBar(
    modifier: Modifier = Modifier,
    onCycleTheme: () -> Unit = {},
    onCaptions: () -> Unit = {},
) {
    val context = LocalContext.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 36.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(R.drawable.logo),
            contentDescription = "TV logo",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .border(1.5.dp, LocalPalette.current.accent, CircleShape),
        )
        Spacer(Modifier.width(16.dp))
        ClockDate()
        Spacer(Modifier.weight(1f))
        NetworkIndicator()
        Spacer(Modifier.width(20.dp))
        Button(onClick = onCycleTheme) {
            Text("Theme")
        }
        Spacer(Modifier.width(10.dp))
        Button(onClick = {
            context.startActivity(Intent(Settings.ACTION_SETTINGS))
        }) {
            Text("Settings")
        }
        Spacer(Modifier.width(10.dp))
        Button(onClick = onCaptions) {
            Text(
                if (com.aarya.tvlauncher.overlay.CaptionService.active.value) {
                    "Captions ●"
                } else {
                    "Captions"
                },
            )
        }
        // Reserve space for the always-on-top clock+logo overlay (top-right).
        Spacer(Modifier.width(230.dp))
    }
}

@Composable
private fun ClockDate() {
    // Date only — the always-on-top overlay already shows the time.
    val date = remember {
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date())
    }
    Text(text = date, fontSize = 18.sp, color = LocalPalette.current.muted)
}

@Composable
internal fun NetworkIndicator() {
    val context = LocalContext.current
    val cm = remember {
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    }
    var status by remember { mutableStateOf(currentNetStatus(cm)) }
    var rssiDbm by remember { mutableIntStateOf(Int.MIN_VALUE) }
    var downBps by remember { mutableLongStateOf(0L) }
    var upBps by remember { mutableLongStateOf(0L) }

    DisposableEffect(cm) {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { status = currentNetStatus(cm) }
            override fun onLost(network: Network) { status = currentNetStatus(cm) }
            override fun onCapabilitiesChanged(
                network: Network,
                capabilities: NetworkCapabilities,
            ) {
                status = currentNetStatus(cm)
                rssiDbm = if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                    capabilities.signalStrength
                } else {
                    Int.MIN_VALUE
                }
            }
        }
        cm.registerDefaultNetworkCallback(callback)
        onDispose { cm.unregisterNetworkCallback(callback) }
    }

    // Poll once a second for live throughput (device-wide rx/tx byte deltas).
    LaunchedEffect(cm) {
        var lastRx = TrafficStats.getTotalRxBytes()
        var lastTx = TrafficStats.getTotalTxBytes()
        var lastT = SystemClock.elapsedRealtime()
        while (true) {
            delay(1_000)
            val now = SystemClock.elapsedRealtime()
            val rx = TrafficStats.getTotalRxBytes()
            val tx = TrafficStats.getTotalTxBytes()
            val dt = (now - lastT).coerceAtLeast(1)
            downBps = (rx - lastRx).coerceAtLeast(0) * 1000 / dt
            upBps = (tx - lastTx).coerceAtLeast(0) * 1000 / dt
            lastRx = rx; lastTx = tx; lastT = now
            status = currentNetStatus(cm)
            val caps = cm.getNetworkCapabilities(cm.activeNetwork)
            rssiDbm = if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) {
                caps.signalStrength
            } else {
                Int.MIN_VALUE
            }
        }
    }

    val accent = LocalPalette.current.accent
    val muted = LocalPalette.current.muted
    val (label, dotColor) = when (status) {
        NetStatus.WIFI -> "Wi-Fi" to accent
        NetStatus.ETHERNET -> "Ethernet" to accent
        NetStatus.OFFLINE -> "Offline" to Color(0xFFEF4444)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(dotColor, CircleShape))
        Spacer(Modifier.width(8.dp))
        Text(text = label, fontSize = 16.sp, color = muted)
        if (status == NetStatus.WIFI && rssiDbm != Int.MIN_VALUE) {
            Spacer(Modifier.width(8.dp))
            SignalBars(rssiDbm, accent, muted)
        }
        if (status != NetStatus.OFFLINE) {
            Spacer(Modifier.width(10.dp))
            Text(
                text = "↓${fmtRate(downBps)} ↑${fmtRate(upBps)}",
                fontSize = 12.sp,
                color = muted,
            )
        }
    }
}

/** 4-bar Wi-Fi signal indicator from RSSI dBm (-30 best … -90 worst). */
@Composable
private fun SignalBars(rssiDbm: Int, active: Color, inactive: Color) {
    val level = when {
        rssiDbm >= -55 -> 4
        rssiDbm >= -65 -> 3
        rssiDbm >= -75 -> 2
        rssiDbm >= -85 -> 1
        else -> 0
    }
    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        val heights = listOf(4, 7, 10, 13)
        heights.forEachIndexed { i, h ->
            Box(
                Modifier
                    .width(3.dp)
                    .height(h.dp)
                    .background(
                        if (i < level) active else inactive.copy(alpha = 0.35f),
                        RoundedCornerShape(1.dp),
                    ),
            )
        }
    }
}

private fun fmtRate(bps: Long): String {
    // Fixed 5-char width so the indicator doesn't resize/flicker as rates change.
    val s = when {
        bps >= 1_000_000 -> String.format(Locale.US, "%.1fM", bps / 1_000_000f)
        bps >= 1_000 -> String.format(Locale.US, "%.0fK", bps / 1_000f)
        else -> "0"
    }
    return s.padStart(5)
}

/** Top scrolling credit line. */
@Composable
internal fun CreditMarquee() {
    Text(
        text = "This Android is updated by Harikrishna Narukullapati     •     ".repeat(3),
        fontSize = 13.sp,
        color = LocalPalette.current.muted,
        maxLines = 1,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 36.dp, vertical = 6.dp)
            .basicMarquee(
                iterations = Int.MAX_VALUE,
                animationMode = MarqueeAnimationMode.Immediately,
            ),
    )
}

internal fun currentNetStatus(cm: ConnectivityManager): NetStatus {
    val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return NetStatus.OFFLINE
    return when {
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetStatus.WIFI
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetStatus.ETHERNET
        else -> NetStatus.OFFLINE
    }
}
