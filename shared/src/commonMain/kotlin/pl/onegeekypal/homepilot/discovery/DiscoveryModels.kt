package pl.onegeekypal.homepilot.discovery

data class DiscoveredServer(
    val id: String,
    val name: String?,
    val host: String,
    val port: Int,
    val addresses: List<String>,
    val isSecure: Boolean,
)
