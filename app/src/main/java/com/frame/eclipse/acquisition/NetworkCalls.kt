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

/** Keep independent pools for the job-assigned network and other active routes. DNS and sockets use the same route. */
internal class NetworkCalls(private val app: FrameApp) : Call.Factory {
    private val connectivity = app.getSystemService(ConnectivityManager::class.java)
    private val clients = mutableMapOf<Network, OkHttpClient>()
    private val active = mutableMapOf<Call, Network>()
    private var wifiOnly = true

    init {
        val networks = android.net.NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build()
        connectivity.registerNetworkCallback(networks, object : ConnectivityManager.NetworkCallback() {
            override fun onLost(network: Network) = invalidate(network)
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                synchronized(this@NetworkCalls) {
                    if (wifiOnly && !caps.permitsWifiTransfer()) invalidate(network)
                }
            }
        })
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            app.prefs.values.map { it[Preferences.wifi] == true }.distinctUntilChanged().collect { only ->
                synchronized(this@NetworkCalls) {
                    wifiOnly = only
                    if (only) clients.keys.toList().filter {
                        !connectivity.getNetworkCapabilities(it).permitsWifiTransfer()
                    }.forEach(::invalidate)
                }
            }
        }
    }

    @Synchronized
    private fun invalidate(network: Network) {
        clients.remove(network)?.connectionPool?.evictAll()
        active.filterValues { it == network }.keys.toList().forEach { call ->
            active.remove(call)
            call.cancel()
        }
    }

    override fun newCall(request: Request): Call {
        // HttpMedia is a blocking adapter, used only from the IO dispatcher or media reader.
        val only = runBlocking { app.prefs.values.first()[Preferences.wifi] == true }
        synchronized(this) {
            wifiOnly = only
            val network = request.tag(Network::class.java) ?: connectivity.activeNetwork ?: throw IOException(app.getString(R.string.waiting_network))
            if (only && !connectivity.getNetworkCapabilities(network).permitsWifiTransfer())
                throw SourceUnavailable(R.string.waiting_wifi, app)
            return clients.getOrPut(network) { buildClient(network) }.newCall(request)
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
                        val caps = connectivity.getNetworkCapabilities(network)
                        val needsDefault = call.request().tag(Network::class.java) == null
                        if (caps == null || (needsDefault && connectivity.activeNetwork != network) ||
                            (wifiOnly && !caps.permitsWifiTransfer()))
                            call.cancel()
                        else active[call] = network
                    }
                }
                override fun callEnd(call: Call) { synchronized(this@NetworkCalls) { active.remove(call) } }
                override fun callFailed(call: Call, ioe: IOException) = callEnd(call)
            })
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
}
