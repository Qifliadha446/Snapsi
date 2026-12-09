package com.snapsi.booth.server

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import androidx.core.content.ContextCompat
import com.snapsi.booth.core.qr.WifiQr
import java.net.Inet4Address
import java.net.NetworkInterface

/** Device IP and Wi-Fi name for the offline-QR flow (F18). */
class NetworkInfo(private val context: Context) {

    /** IPv4 of the Wi-Fi (or hotspot) interface; null when the device has no local network address. */
    fun localIpv4(): String? {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        runCatching {
            cm?.allNetworks?.forEach { n ->
                val caps = cm.getNetworkCapabilities(n) ?: return@forEach
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) {
                    cm.getLinkProperties(n)?.linkAddresses?.map { it.address }?.firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
                        ?.let { return it.hostAddress }
                }
            }
        }
        // Fallback (e.g. the booth is itself a hotspot): any site-local IPv4 on wlan/ap/eth interfaces.
        return runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback && (it.name.startsWith("wlan") || it.name.startsWith("ap") || it.name.startsWith("swlan") || it.name.startsWith("eth")) }
                .flatMap { it.inetAddresses.toList() }
                .firstOrNull { it is Inet4Address && it.isSiteLocalAddress }?.hostAddress
        }.getOrNull()
    }

    fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Current Wi-Fi name, or null when unavailable (no permission, location off, not on Wi-Fi). */
    @Suppress("DEPRECATION")
    fun currentSsid(): String? {
        if (!hasLocationPermission()) return null
        val wm = context.applicationContext.getSystemService(WifiManager::class.java) ?: return null
        return WifiQr.cleanSsid(runCatching { wm.connectionInfo?.ssid }.getOrNull())
    }
}
