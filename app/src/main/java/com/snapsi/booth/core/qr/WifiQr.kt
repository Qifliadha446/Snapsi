package com.snapsi.booth.core.qr

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class WifiSecurity(val qrValue: String) {
    @SerialName("none") NONE("nopass"),
    @SerialName("wep") WEP("WEP"),
    @SerialName("wpa") WPA("WPA"),
}

/** Wi-Fi join details for the offline-QR flow (F18). The password is stored encrypted, not in this object. */
data class WifiConfig(
    val ssid: String,
    val security: WifiSecurity,
    val password: String,
    val hidden: Boolean,
) {
    val isUsable: Boolean get() = ssid.isNotBlank() && (security == WifiSecurity.NONE || password.isNotEmpty())
}

/** Builds the standard Wi-Fi network QR payload: `WIFI:T:<type>;S:<ssid>;P:<password>;H:<true|false>;;` (F18). */
object WifiQr {
    private val SPECIAL = setOf('\\', ';', ',', ':', '"')

    fun escape(value: String): String = buildString {
        for (c in value) {
            if (c in SPECIAL) append('\\')
            append(c)
        }
    }

    fun payload(config: WifiConfig): String = buildString {
        append("WIFI:")
        append("T:").append(config.security.qrValue).append(';')
        append("S:").append(escape(config.ssid)).append(';')
        if (config.security != WifiSecurity.NONE) append("P:").append(escape(config.password)).append(';')
        if (config.hidden) append("H:true;")
        append(';')
    }

    /** Android reports an unknown SSID as this placeholder (or with quotes around a real name). */
    fun cleanSsid(raw: String?): String? {
        if (raw == null) return null
        val s = raw.trim().removeSurrounding("\"")
        if (s.isEmpty() || s == "<unknown ssid>" || s == "0x") return null
        return s
    }
}
