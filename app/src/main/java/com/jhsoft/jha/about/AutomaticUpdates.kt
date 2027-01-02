package com.jhsoft.jha.about

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext

/** 自动下载复用更新任务；进程存活时离开前台仍继续，回来再看结果。 */
internal class AutomaticUpdates(context: Context, private val updater: ApkUpdater) {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private val prefs = context.getSharedPreferences("automatic-updates", Context.MODE_PRIVATE)
    // 默认开:有新版就在 Wi-Fi 下自动下载好,回来点一下就装(装本身仍需系统安装器确认)。
    private val _enabled = MutableStateFlow(prefs.getBoolean("enabled", true))
    val enabled = _enabled.asStateFlow()
    private val _ready = MutableStateFlow<ReleaseInfo?>(null)
    val ready = _ready.asStateFlow()
    private var dismissedUrl: String? = null
    /** 自动下失败过的地址:别再自动重下(弱网下全量包每下到一半就断,会无限循环);手动点下载不受影响。 */
    private var failedUrl: String? = null

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("enabled", enabled).apply()
        _enabled.value = enabled
        if (!enabled) _ready.value = null
    }

    fun dismiss(release: ReleaseInfo) {
        dismissedUrl = release.apkUrl
        if (_ready.value?.apkUrl == dismissedUrl) _ready.value = null
    }

    suspend fun watch(updates: StateFlow<UpdateState>) {
        combine(enabled, updates, wifiNetworks()) { on, state, wifi ->
            state.update?.takeIf { on && it.apkUrl != null } to wifi
        }.distinctUntilChanged().collectLatest { (release, wifi) ->
            if (_ready.value?.apkUrl != release?.apkUrl) _ready.value = null
            if (release == null || release.apkUrl == dismissedUrl || release.apkUrl == failedUrl) return@collectLatest
            try {
                // 开了自动更新就下:有 Wi-Fi 绑定 Wi-Fi 下,没有就走系统下载器(用户明确要自动,别静默等不到)。
                withContext(Dispatchers.IO) { updater.download(release, wifi) }
                while (true) {
                    when (withContext(Dispatchers.IO) { updater.state(release).phase }) {
                        DownloadPhase.Ready -> {
                            failedUrl = null
                            if (enabled.value && release.apkUrl != dismissedUrl) _ready.value = release
                            break
                        }
                        DownloadPhase.Downloading, DownloadPhase.Paused -> delay(1000)
                        DownloadPhase.Idle, DownloadPhase.Failed -> {
                            // 别马上重试同一地址:每收到一次新状态就重下全量包,弱网下永远下不完。
                            failedUrl = release.apkUrl
                            break
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failedUrl = release.apkUrl
                Log.w("MikaAutoUpdate", "Could not download update ${release.version}", e)
            }
        }
    }

    private fun wifiNetworks() = callbackFlow<Network?> {
        fun activeWifi(): Network? = connectivity.activeNetwork?.takeIf {
            connectivity.getNetworkCapabilities(it)?.isPhysicalWifi() == true
        }
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                trySend(network.takeIf { capabilities.isPhysicalWifi() })
            }

            override fun onLost(network: Network) {
                trySend(activeWifi())
            }
        }
        connectivity.registerDefaultNetworkCallback(callback)
        trySend(activeWifi())
        awaitClose { connectivity.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()

    private fun NetworkCapabilities.isPhysicalWifi(): Boolean =
        hasTransport(NetworkCapabilities.TRANSPORT_WIFI) && hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
}
