package pl.onegeekypal.homepilot.dashboard

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import pl.onegeekypal.homepilot.homeassistant.dataModels.AreaInfo
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityState

data class DashboardOverviewCount(
    val count: Int,
    val supported: Boolean,
    val incomplete: Boolean,
)

data class DashboardOverviewTemperature(
    val areaId: String,
    val areaName: String,
    val value: String?,
    val unit: String?,
    val sourceEntityId: String?,
    val unavailableReason: String? = null,
)

data class DashboardOverviewIssue(
    val entityId: String,
    val title: String,
    val category: DashboardAttentionCategory,
)

data class DashboardOverviewFavourite(
    val identity: String,
    val entityId: String,
    val title: String,
    val card: DashboardCard?,
    val routine: Boolean,
    val available: Boolean,
    val feedback: String? = null,
    val pending: Boolean = false,
)

data class DashboardOverviewProjection(
    val lights: DashboardOverviewCount,
    val openings: DashboardOverviewCount,
    val temperatures: List<DashboardOverviewTemperature>,
    val issues: List<DashboardOverviewIssue>,
    val attentionSupported: Boolean,
    val attentionIncomplete: Boolean,
    val alertsExcluded: Boolean,
    val stale: Boolean,
    val loading: Boolean,
) {
    val hideAttention: Boolean get() =
        !stale && !loading && attentionSupported && !attentionIncomplete &&
            !alertsExcluded && issues.isEmpty()
}

/** Takes already area-scoped entities; projection does not mutate stored selections. */
internal fun projectDashboardOverview(
    entities: Collection<ResolvedEntity>,
    preferences: DashboardOverviewPreferences,
    stale: Boolean,
    loading: Boolean,
    allEntities: Collection<ResolvedEntity> = entities,
    areas: List<AreaInfo> = entities.mapNotNull { it.area }.distinctBy { it.id },
    areaScoped: Boolean = false,
    systemTemperatureUnit: String? = null,
): DashboardOverviewProjection {
    preferences.requireValid()
    val resolver = DashboardEntityResolver()
    val scoped =
        entities.filterNot {
            it.registry?.disabled == true || it.registry?.disabledBy != null ||
                it.device?.disabled == true || it.device?.disabledBy != null
        }

    fun notGroup(entity: ResolvedEntity): Boolean =
        entity.registry?.platform != "group" &&
            entity.state.attributes["entity_id"] !is JsonArray

    fun excluded(
        entity: ResolvedEntity,
        refs: List<DashboardOverviewEntityRef>,
    ) = refs.any { it.identity == entity.dynamicIdentity() }

    fun count(readings: List<OverviewReading>) =
        DashboardOverviewCount(
            readings.count { it == OverviewReading.Active },
            readings.isNotEmpty(),
            readings.any {
                it ==
                    OverviewReading.Unknown
            },
        )
    val glance = preferences.glance
    val glanceEntities = scoped.filter { notGroup(it) && !excluded(it, glance.excludedEntities) }
    val lights =
        if (DashboardGlanceCategory.Lights in glance.excludedCategories) {
            emptyList()
        } else {
            glanceEntities.filter { it.state.entityId.startsWith("light.") }.map {
                when (it.state.state) {
                    "on" -> OverviewReading.Active
                    "off" -> OverviewReading.Clear
                    else -> OverviewReading.Unknown
                }
            }
        }
    val openingEntities =
        if (DashboardGlanceCategory.Openings in glance.excludedCategories) {
            emptyList()
        } else {
            glanceEntities.filter { overviewOpeningKind(it.state) != null }
        }
    val openingByIdentity = openingEntities.groupBy { it.dynamicIdentity() }
    val allByIdentity = allEntities.groupBy { it.dynamicIdentity() }
    val pairedIds = mutableSetOf<String>()
    val openingReadings = mutableListOf<OverviewReading>()
    for (pair in if (DashboardGlanceCategory.Openings in
        glance.excludedCategories
    ) {
        emptyList()
    } else {
        glance.openingPairs
    }) {
        val contact = openingByIdentity[pair.contact.identity]?.singleOrNull()
        val cover = openingByIdentity[pair.cover.identity]?.singleOrNull()
        if (areaScoped && contact == null && cover == null) continue
        // Excluded members are removed before aggregation; a remaining member is counted on its own.
        if (contact != null) pairedIds += pair.contact.identity
        if (cover != null) pairedIds += pair.cover.identity
        if (contact != null && cover != null) {
            openingReadings +=
                overviewPairedReading(overviewOpeningReading(contact.state), overviewOpeningReading(cover.state))
        } else if (contact != null || cover != null) {
            val absent = if (contact == null) pair.contact else pair.cover
            val remaining = contact ?: cover!!
            val excludedAbsent =
                glance.excludedEntities.any { it.identity == absent.identity } ||
                    (areaScoped && allByIdentity[absent.identity]?.singleOrNull()?.let { it !in entities } == true)
            openingReadings +=
                if (excludedAbsent) {
                    overviewOpeningReading(remaining.state)
                } else {
                    overviewPairedReading(overviewOpeningReading(remaining.state), OverviewReading.Unknown)
                }
        } else if (glance.excludedEntities.none { it.identity == pair.contact.identity } ||
            glance.excludedEntities.none { it.identity == pair.cover.identity }
        ) {
            openingReadings += OverviewReading.Unknown
        }
    }
    openingReadings +=
        openingEntities.filterNot { it.dynamicIdentity() in pairedIds }.map { overviewOpeningReading(it.state) }

    val temperatureAreas =
        areas +
            if (areaScoped) {
                emptyList()
            } else {
                glance.temperatureSourcesByArea.keys
                    .filter { id -> areas.none { it.id == id } }
                    .map { AreaInfo(it, it) }
            }
    val temperatures =
        if (DashboardGlanceCategory.Temperatures in glance.excludedCategories) {
            emptyList()
        } else {
            temperatureAreas
                .mapNotNull { area ->
                    val areaId = area.id
                    val members = glanceEntities.filter { it.area?.id == areaId }
                    val candidates =
                        members.filter {
                            isTemperatureSensor(
                                it.state,
                            ) || it.state.entityId.startsWith("climate.")
                        }
                    val override = glance.temperatureSourcesByArea[areaId]
                    if (candidates.isEmpty() && override == null) return@mapNotNull null
                    val chosen =
                        if (override !=
                            null
                        ) {
                            candidates.filter { it.dynamicIdentity() == override.identity }.singleOrNull()
                        } else {
                            candidates
                                .sortedWith(
                                    compareBy<ResolvedEntity>({
                                        if (isTemperatureSensor(it.state)) 0 else 1
                                    }, { it.dynamicIdentity() }),
                                ).firstOrNull { temperatureValue(it.state, systemTemperatureUnit) != null }
                                ?: candidates.sortedBy { it.dynamicIdentity() }.firstOrNull()
                        }
                    val value = chosen?.let { temperatureValue(it.state, systemTemperatureUnit) }
                    DashboardOverviewTemperature(
                        areaId,
                        area.name,
                        value,
                        chosen?.let { temperatureUnit(it.state, systemTemperatureUnit) },
                        chosen?.state?.entityId ?: override?.entityId,
                        if (chosen != null && value == null &&
                            temperatureUnit(chosen.state, systemTemperatureUnit) == null
                        ) {
                            "Temperature unit unknown"
                        } else {
                            null
                        },
                    )
                }.sortedBy { it.areaName.lowercase() }
        }

    var attentionSupported = false
    var attentionIncomplete = false
    val issues = mutableListOf<DashboardOverviewIssue>()
    val attention = preferences.attention
    val attentionEntities = scoped.filter { notGroup(it) && !excluded(it, attention.excludedEntities) }
    for (entity in attentionEntities) {
        val category =
            safetyCategory(entity.state)
                ?: if (overviewBatteryReading(entity.state, attention.lowBatteryThresholdPercent) != null) {
                    DashboardAttentionCategory.LowBattery
                } else {
                    null
                }
        if (category == null || category in attention.excludedCategories) continue
        attentionSupported = true
        val reading =
            if (category ==
                DashboardAttentionCategory.LowBattery
            ) {
                overviewBatteryReading(entity.state, attention.lowBatteryThresholdPercent)
            } else {
                overviewSafetyReading(entity.state)
            }
        when (reading) {
            OverviewReading.Active -> {
                issues +=
                    DashboardOverviewIssue(entity.state.entityId, resolver.title(entity, null), category)
            }

            OverviewReading.Unknown, null -> {
                attentionIncomplete = true
            }

            OverviewReading.Clear -> {
                Unit
            }
        }
    }
    return DashboardOverviewProjection(
        count(lights),
        count(openingReadings),
        temperatures,
        issues,
        attentionSupported,
        attentionIncomplete,
        attention.excludedCategories.any { it != DashboardAttentionCategory.LowBattery } ||
            attention.excludedEntities.isNotEmpty(),
        stale,
        loading,
    )
}

private fun kotlinx.serialization.json.JsonObject.textValue(key: String): String? =
    (this[key] as? JsonPrimitive)?.content

private fun isTemperatureSensor(state: EntityState): Boolean =
    state.entityId.startsWith("sensor.") &&
        state.attributes.textValue("device_class") == "temperature"

private fun temperatureUnit(
    state: EntityState,
    systemUnit: String?,
): String? {
    if (isTemperatureSensor(state)) {
        val unit = state.attributes["unit_of_measurement"] as? JsonPrimitive ?: return null
        return unit.takeIf { it.isString && it.content in setOf("°C", "°F", "K") }?.content
    }
    val explicit = state.attributes["temperature_unit"]
    if (explicit == null) return systemUnit?.takeIf { it in setOf("°C", "°F") }
    val unit = explicit as? JsonPrimitive ?: return null
    return unit.takeIf { it.isString && it.content in setOf("°C", "°F") }?.content
}

private fun temperatureValue(
    state: EntityState,
    systemUnit: String?,
): String? {
    if (state.state in setOf("unknown", "unavailable")) return null
    if (temperatureUnit(state, systemUnit) == null) return null
    val raw =
        if (isTemperatureSensor(state)) {
            state.state
        } else {
            state.attributes.textValue("current_temperature")
                ?: return null
        }
    return raw.takeIf { it.toDoubleOrNull()?.isFinite() == true }
}

private fun safetyCategory(state: EntityState): DashboardAttentionCategory? =
    if (state.entityId.startsWith("binary_sensor.")) {
        when (state.attributes.textValue("device_class")) {
            "smoke" -> DashboardAttentionCategory.Smoke
            "gas" -> DashboardAttentionCategory.Gas
            "moisture" -> DashboardAttentionCategory.Moisture
            "safety" -> DashboardAttentionCategory.Safety
            else -> null
        }
    } else {
        null
    }
