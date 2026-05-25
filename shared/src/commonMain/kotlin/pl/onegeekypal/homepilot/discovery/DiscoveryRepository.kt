package pl.onegeekypal.homepilot.discovery

import com.rickclephas.kmp.nativecoroutines.NativeCoroutines
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

interface DiscoveryRepository {
    @NativeCoroutines
    fun startDiscovery(): Flow<DiscoveredServer>

    fun stopDiscovery()
}

class DiscoveryRepositoryImpl(
    private val service: MdnsDiscoveryService,
) : DiscoveryRepository {
    override fun startDiscovery(): Flow<DiscoveredServer> =
        flow {
            val seen = mutableSetOf<String>()
            service.discover().collect { server ->
                val key = "${server.host}:${server.port}"
                if (seen.add(key)) emit(server)
            }
        }

    override fun stopDiscovery() {
        service.stop()
    }
}
