package pl.onegeekypal.homepilot.discovery

import com.appstractive.dnssd.DiscoveryEvent
import com.appstractive.dnssd.discoverServices
import com.appstractive.dnssd.key
import com.rickclephas.kmp.nativecoroutines.NativeCoroutines
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch

interface MdnsDiscoveryService {
    @NativeCoroutines
    fun discover(): Flow<DiscoveredServer>

    fun stop()
}

class MdnsDiscoveryServiceImpl : MdnsDiscoveryService {
    /**
     * Returns a cold Flow that discovers Home Assistant mDNS services on the local network.
     *
     * Only `_home-assistant._tcp` is browsed — this is the service type that Home Assistant
     * registers on the local network. The previous `_http._tcp` type was incorrect (HA does
     * not register as generic HTTP) and caused a concurrent `NSNetServiceBrowser` conflict on
     * iOS (error -72008 / NSNetServicesActivityInProgress) because two `discoverServices()`
     * calls were launched in parallel while the library serialises browser starts internally.
     *
     * The single `discoverServices` call runs as a child coroutine of the channelFlow so that
     * structured cancellation stops the underlying `NSNetServiceBrowser` / NSD manager when
     * the scan job is cancelled.
     */
    override fun discover(): Flow<DiscoveredServer> =
        channelFlow {
            launch {
                discoverServices("_home-assistant._tcp").collect { event ->
                    when (event) {
                        is DiscoveryEvent.Discovered -> {
                            event.resolve()
                        }

                        is DiscoveryEvent.Resolved -> {
                            trySend(event.service.toDiscoveredServer())
                        }

                        else -> {}
                    }
                }
            }
            awaitClose { }
        }

    /**
     * Signals that discovery should stop.
     *
     * The channelFlow collection being cancelled (by the scan job in [DiscoveryViewModel])
     * is sufficient to stop all browsing via structured concurrency. This method is kept
     * for API compatibility but is otherwise a no-op.
     */
    override fun stop() = Unit

    private fun com.appstractive.dnssd.DiscoveredService.toDiscoveredServer(): DiscoveredServer {
        val secure = type.contains("https", ignoreCase = true) || port == 443
        return DiscoveredServer(
            id = key,
            name = name,
            host = host.ifBlank { addresses.firstOrNull().orEmpty() },
            port = port,
            addresses = addresses,
            isSecure = secure,
            instanceUuid = txt["uuid"]?.decodeToString()?.trim()?.takeIf { it.isNotEmpty() },
        )
    }
}
