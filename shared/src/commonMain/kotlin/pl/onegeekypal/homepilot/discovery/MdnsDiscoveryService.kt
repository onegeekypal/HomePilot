package pl.onegeekypal.homepilot.discovery

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.channels.awaitClose
import com.appstractive.dnssd.DiscoveryEvent
import com.appstractive.dnssd.discoverServices
import com.appstractive.dnssd.key

interface MdnsDiscoveryService {
    fun discover(): Flow<DiscoveredServer>
    fun stop()
}

class MdnsDiscoveryServiceImpl : MdnsDiscoveryService {
    private var scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val serviceTypes = listOf("_http._tcp", "_home-assistant._tcp")
    private val stopSignals = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    override fun discover(): Flow<DiscoveredServer> = channelFlow {
        val stopJob = launch {
            stopSignals.collect { close() }
        }
        serviceTypes.forEach { type ->
            scope.launch {
                discoverServices(type).collectLatest { event ->
                    when (event) {
                        is DiscoveryEvent.Discovered -> event.resolve()
                        is DiscoveryEvent.Resolved -> trySend(event.service.toDiscoveredServer())
                        else -> {}
                    }
                }
            }
        }
        awaitClose {
            stopJob.cancel()
            stopInternal()
        }
    }

    override fun stop() {
        stopSignals.tryEmit(Unit)
        stopInternal()
    }

    private fun stopInternal() {
        scope.cancel()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }

    private fun com.appstractive.dnssd.DiscoveredService.toDiscoveredServer(): DiscoveredServer {
        val secure = type.contains("https", ignoreCase = true) || port == 443
        return DiscoveredServer(
            id = key,
            name = name,
            host = host.ifBlank { addresses.firstOrNull().orEmpty() },
            port = port,
            addresses = addresses,
            isSecure = secure,
        )
    }
}
