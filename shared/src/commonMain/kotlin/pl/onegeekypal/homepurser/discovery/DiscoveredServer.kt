package pl.onegeekypal.homepurser.discovery

data class DiscoveredServer(
    val id: String,
    val name: String?,
    val host: String,
    val port: Int,
    val addresses: List<String>,
    val isSecure: Boolean,
    /** Home Assistant's advertised instance UUID, when discovery supplies it. */
    val instanceUuid: String? = null,
)
