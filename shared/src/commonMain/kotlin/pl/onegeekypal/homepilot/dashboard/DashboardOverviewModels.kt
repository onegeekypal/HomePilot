package pl.onegeekypal.homepilot.dashboard

import kotlinx.serialization.Serializable

@Serializable
enum class DashboardOverviewKind { HomeAtAGlance, NeedsAttention, Favourites }

@Serializable
data class DashboardOverviewDefinition(
    val kind: DashboardOverviewKind,
)

@Serializable
data class DashboardOverviewEntityRef(
    val identity: String,
    val entityId: String,
)

@Serializable
enum class DashboardGlanceCategory { Lights, Openings, Temperatures }

@Serializable
enum class DashboardAttentionCategory { Smoke, Gas, Moisture, Safety, LowBattery }

@Serializable
data class DashboardOpeningPair(
    val id: String,
    val contact: DashboardOverviewEntityRef,
    val cover: DashboardOverviewEntityRef,
)

@Serializable
data class DashboardGlancePreferences(
    val excludedCategories: List<DashboardGlanceCategory> = emptyList(),
    val excludedEntities: List<DashboardOverviewEntityRef> = emptyList(),
    val temperatureSourcesByArea: Map<String, DashboardOverviewEntityRef> = emptyMap(),
    val openingPairs: List<DashboardOpeningPair> = emptyList(),
)

@Serializable
data class DashboardAttentionPreferences(
    val excludedCategories: List<DashboardAttentionCategory> = emptyList(),
    val excludedEntities: List<DashboardOverviewEntityRef> = emptyList(),
    val lowBatteryThresholdPercent: Double = 20.0,
)

@Serializable
data class DashboardOverviewPreferences(
    val glance: DashboardGlancePreferences = DashboardGlancePreferences(),
    val attention: DashboardAttentionPreferences = DashboardAttentionPreferences(),
    val favourites: List<DashboardOverviewEntityRef> = emptyList(),
)

internal fun DashboardOverviewPreferences.requireValid() {
    fun validateRef(ref: DashboardOverviewEntityRef) {
        require(ref.entityId.substringBefore('.', "").isNotBlank() && ref.entityId.substringAfter('.', "").isNotBlank())
        require(
            validOverviewRegistryIdentity(ref.identity, ref.entityId.substringBefore('.')) ||
                ref.identity == "entity:${ref.entityId}",
        ) { "Invalid overview entity identity" }
    }

    fun validateRefs(refs: List<DashboardOverviewEntityRef>) {
        refs.forEach(::validateRef)
        require(refs.map { it.identity }.distinct().size == refs.size) { "Duplicate overview entity identity" }
    }
    validateRefs(favourites)
    validateRefs(glance.excludedEntities)
    validateRefs(attention.excludedEntities)
    require(glance.excludedCategories.distinct().size == glance.excludedCategories.size)
    require(attention.excludedCategories.distinct().size == attention.excludedCategories.size)
    require(attention.lowBatteryThresholdPercent.isFinite() && attention.lowBatteryThresholdPercent in 0.0..100.0)
    glance.temperatureSourcesByArea.forEach { (area, ref) ->
        require(area.isNotBlank())
        validateRef(ref)
    }
    require(glance.openingPairs.map { it.id }.all { it.isNotBlank() })
    require(
        glance.openingPairs
            .map { it.id }
            .distinct()
            .size == glance.openingPairs.size,
    )
    val members = glance.openingPairs.flatMap { listOf(it.contact, it.cover) }
    validateRefs(members)
}

private fun validOverviewRegistryIdentity(
    identity: String,
    domain: String,
): Boolean {
    if (!identity.startsWith("registry:")) return false
    val encoded = identity.removePrefix("registry:")
    var offset = 0
    val parts = mutableListOf<String>()
    repeat(4) {
        val colon = encoded.indexOf(':', offset)
        if (colon < 0) return false
        val length = encoded.substring(offset, colon).toIntOrNull() ?: return false
        if (length < 0 || length > encoded.length - colon - 1) return false
        val start = colon + 1
        parts += encoded.substring(start, start + length)
        offset = start + length
    }
    return offset == encoded.length && parts[0] == domain && parts[1].isNotBlank() && parts[3].isNotBlank()
}

internal fun DashboardContainerDefinition.requireValidOverviewContent() {
    if (overviewDefinition == null) return
    require(
        blockType == DashboardBlockType.CardCollection && items.isEmpty() && children.isEmpty() &&
            dynamicDefinition == null && fragmentType == null,
    ) { "Overview blocks contain generated content only" }
}
