package com.frame.eclipse.acquisition

import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.frame.eclipse.FrameApp
import com.frame.eclipse.R
import com.frame.eclipse.data.Preferences
import com.frame.eclipse.domain.Rules
import java.io.IOException
import java.net.Proxy
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import okhttp3.*

internal fun permitsWifiTransfer(wifi: Boolean, vpn: Boolean, cellular: Boolean) =
    wifi && !vpn && !cellular

internal fun NetworkCapabilities?.permitsWifiTransfer(): Boolean =
    this != null && permitsWifiTransfer(hasTransport(NetworkCapabilities.TRANSPORT_WIFI),
        hasTransport(NetworkCapabilities.TRANSPORT_VPN), hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR))

/** One application-scoped pool for the current Android network. DNS and sockets use the same route. */
internal class NetworkCalls(private val app: FrameApp) : Call.Factory {
    private val connectivity = app.getSystemService(ConnectivityManager::class.java)
    private val active = mutableSetOf<Call>()
    private var route: Network? = null
    private var client: OkHttpClient? = null
    private var wifiOnly = true

    init {
        connectivity.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onLost(network: Network) = invalidate(network)
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                synchronized(this@NetworkCalls) {
                    val current = route ?: return
                    if (current != connectivity.activeNetwork ||
                        (network == current && wifiOnly && !caps.permitsWifiTransfer())) invalidate(current)
                }
            }
        })
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            app.prefs.values.map { it[Preferences.wifi] == true }.distinctUntilChanged().collect { only ->
                synchronized(this@NetworkCalls) {
                    wifiOnly = only
                    val current = route
                    if (only && current != null && !connectivity.getNetworkCapabilities(current).permitsWifiTransfer())
                        invalidate(current)
                }
            }
        }
    }

    @Synchronized
    private fun invalidate(network: Network) {
        if (network != route) return
        val calls = active.toList()
        active.clear()
        route = null
        client?.connectionPool?.evictAll()
        client = null
        calls.forEach(Call::cancel)
    }

    override fun newCall(request: Request): Call {
        // HttpMedia is a blocking adapter, used only from the IO dispatcher or media reader.
        val only = runBlocking { app.prefs.values.first()[Preferences.wifi] == true }
        synchronized(this) {
            wifiOnly = only
            val network = connectivity.activeNetwork ?: throw IOException(app.getString(R.string.waiting_network))
            if (only && !connectivity.getNetworkCapabilities(network).permitsWifiTransfer())
                throw SourceUnavailable(R.string.waiting_wifi, app)
            if (network != route) {
                route?.let(::invalidate)
                route = network
                client = buildClient(network)
            }
            return requireNotNull(client).newCall(request)
        }
    }

    private fun buildClient(network: Network): OkHttpClient =
        OkHttpClient.Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .proxy(Proxy.NO_PROXY)
            .socketFactory(network.socketFactory)
            .dns(object : Dns {
                override fun lookup(hostname: String) = network.getAllByName(hostname).toList().also { addresses ->
                    if (addresses.isEmpty() || addresses.any { !Rules.publicAddress(it) })
                        throw UnknownHostException(app.getString(R.string.address_unavailable))
                }
            })
            .eventListener(object : EventListener() {
                override fun callStart(call: Call) {
                    synchronized(this@NetworkCalls) {
                        if (route != network || connectivity.activeNetwork != network ||
                            (wifiOnly && !connectivity.getNetworkCapabilities(network).permitsWifiTransfer()))
                            call.cancel()
                        else active.add(call)
                    }
                }
                override fun callEnd(call: Call) { synchronized(this@NetworkCalls) { active.remove(call) } }
                override fun callFailed(call: Call, ioe: IOException) = callEnd(call)
            })
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
}
