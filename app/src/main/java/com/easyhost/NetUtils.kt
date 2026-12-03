package com.easyhost

import android.content.Context
import android.net.wifi.WifiManager
import android.text.format.Formatter
import java.net.Inet4Address
import java.net.NetworkInterface

object NetUtils {
    /**
     * IPv4-адрес устройства в локальной сети.
     * Сначала пробуем Wi-Fi, затем перебираем интерфейсы (работает и в режиме точки доступа).
     */
    @Suppress("DEPRECATION")
    fun lanIp(context: Context): String? {
        try {
            val wifi = context.applicationContext
                .getSystemService(Context.WIFI_SERVICE) as WifiManager
            val ip = wifi.connectionInfo?.ipAddress ?: 0
            if (ip != 0) return Formatter.formatIpAddress(ip)
        } catch (_: Exception) { }

        return try {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback }
                .sortedBy { iface ->
                    val n = iface.name.lowercase()
                    if (n.startsWith("wlan") || n.startsWith("ap") || n.startsWith("swlan")) 0 else 1
                }
                .flatMap { it.inetAddresses.toList() }
                .firstOrNull { it is Inet4Address && it.isSiteLocalAddress }
                ?.hostAddress
        } catch (_: Exception) { null }
    }
}
