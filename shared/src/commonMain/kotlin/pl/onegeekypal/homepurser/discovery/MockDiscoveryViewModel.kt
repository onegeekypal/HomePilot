package pl.onegeekypal.homepurser.discovery

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

private val mockServers =
    listOf(
        DiscoveredServer(
            id = "ha_server_preview_1",
            name = "Home Assistant",
            host = "192.168.1.100",
            port = 8123,
            addresses = listOf("192.168.1.100"),
            isSecure = false,
        ),
        DiscoveredServer(
            id = "ha_server_preview_2",
            name = "Home Assistant (SSL)",
            host = "192.168.1.101",
            port = 443,
            addresses = listOf("192.168.1.101"),
            isSecure = true,
        ),
    )

class MockDiscoveryViewModel :
    DiscoveryViewModel(
        repository =
            object : DiscoveryRepository {
                override fun startDiscovery(): Flow<DiscoveredServer> =
                    flow {
                        mockServers.forEach { emit(it) }
                    }
            },
        scanDurationMillis = 0L,
    )
