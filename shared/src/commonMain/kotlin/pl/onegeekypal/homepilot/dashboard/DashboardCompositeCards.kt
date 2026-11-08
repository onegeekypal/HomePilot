package pl.onegeekypal.homepilot.dashboard

import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.serialization.json.*
import pl.onegeekypal.homepilot.homeassistant.ServiceCall

/** Members are entity projections, not nested persisted dashboard items. */
data class DashboardCompositeCardUiState(
    val members: List<DashboardCard>,
    val primaryEntityId: String? = null,
    val groupEntityId: String? = null,
    val canControlGroup: Boolean = false,
    val isLive: Boolean = false,
    val results: List<DashboardCommandResult> = emptyList(),
)

data class DashboardGaugeUiState(
    val value: Double?,
    val minimum: Double,
    val maximum: Double,
    val unit: String?,
    val tone: DashboardGaugeTone,
) {
    val fraction: Double get() = value?.let { ((it - minimum) / (maximum - minimum)).coerceIn(0.0, 1.0) } ?: 0.0
}

enum class DashboardCommandStatus { Accepted, Failed, Uncertain, Skipped }

data class DashboardCommandResult(
    val entityId: String,
    val status: DashboardCommandStatus,
    val message: String,
)

internal val groupDomains = setOf("light", "switch", "input_boolean", "fan")

internal fun ResolvedEntity.available(): Boolean =
    (state.state != "unavailable" && (state.state != "unknown" || state.entityId.startsWith("lock."))) &&
        registry?.disabled != true &&
        registry?.disabledBy == null &&
        device?.disabledBy == null &&
        device?.disabled != true

internal fun ResolvedEntity.discoverable(): Boolean =
    registry?.disabled != true && registry?.disabledBy == null && registry?.hiddenBy == null &&
        device?.disabledBy == null &&
        device?.disabled != true

internal fun ResolvedEntity.advanced(): Boolean = registry?.entityCategory in setOf("config", "diagnostic")

internal fun ResolvedEntity.groupMembers(): List<String>? =
    (state.attributes["entity_id"] as? JsonArray)?.mapNotNull {
        (it as? JsonPrimitive)?.contentOrNull
    }

internal fun DashboardEntitySelection.resolveIds(resolved: Map<String, ResolvedEntity>): List<String> =
    when (mode) {
        DashboardSelectionMode.Fixed -> {
            entityIds.distinct()
        }

        DashboardSelectionMode.HomeAssistantGroup -> {
            resolved[groupEntityId]?.groupMembers().orEmpty().distinct()
        }

        DashboardSelectionMode.Live -> {
            resolved.values
                .filter {
                    it.discoverable() && !it.advanced() && it.groupMembers() == null &&
                        (areaId == null || it.area?.id == areaId) &&
                        (
                            deviceType == null || DashboardCardCatalog.deviceType(
                                it.state.entityId.substringBefore('.'),
                            ) == deviceType
                        ) &&
                        it.state.entityId !in excludedEntityIds
                }.sortedWith(
                    compareBy({
                        it.state.attributes["friendly_name"]
                            ?.jsonPrimitive
                            ?.contentOrNull
                            .orEmpty()
                    }, { it.state.entityId }),
                ).map { it.state.entityId }
        }
    }

internal fun DashboardCardContentDefinition.dependencyIds(resolved: Map<String, ResolvedEntity>): List<String> =
    when (type) {
        DashboardCardContentType.Entity -> {
            listOfNotNull(entity?.entityId)
        }

        DashboardCardContentType.DeviceOverview -> {
            deviceOverview
                ?.let {
                    listOf(it.primaryEntityId) + it.supportingEntityIds
                }.orEmpty()
                .distinct()
        }

        DashboardCardContentType.Gauge -> {
            listOfNotNull(gauge?.entityId)
        }

        else -> {
            selection()?.let { it.resolveIds(resolved) + listOfNotNull(it.groupEntityId) }.orEmpty().distinct()
        }
    }

internal fun DashboardEntityCardFactory.createComposite(
    item: DashboardItem,
    resolved: Map<String, ResolvedEntity>,
    action: CardActionState,
): DashboardCard {
    val content = requireNotNull(item.content)
    val options = content.options()
    val selection = content.selection()
    val group = selection?.groupEntityId?.let(resolved::get)
    val ids = if (selection != null) selection.resolveIds(resolved) else content.dependencyIds(resolved)
    val members =
        ids.map { id ->
            create(
                DashboardItem(item.id, id, richestVariant(id, resolved[id]), 0),
                resolved[id],
                action.members[id] ?: CardActionState(),
            )
        }
    val defaultTitle =
        when (content.type) {
            DashboardCardContentType.DeviceOverview -> {
                resolved[content.deviceOverview?.primaryEntityId]?.device?.let {
                    it.nameByUser
                        ?: it.name
                }
                    ?: "Device Overview"
            }

            DashboardCardContentType.EntitiesList -> {
                "Entities List"
            }

            DashboardCardContentType.GroupControl -> {
                group
                    ?.state
                    ?.attributes
                    ?.get("friendly_name")
                    ?.jsonPrimitive
                    ?.contentOrNull
                    ?: "Group Control"
            }

            DashboardCardContentType.Gauge -> {
                members.firstOrNull()?.semanticTitle ?: "Gauge"
            }

            else -> {
                "Card"
            }
        }
    val title = options.titleOverride ?: defaultTitle
    val unavailable = ids.count { resolved[it]?.available() != true }
    val summary =
        when {
            content.gauge != null -> {
                members.firstOrNull()?.displayState ?: "Unavailable"
            }

            selection?.mode == DashboardSelectionMode.HomeAssistantGroup -> {
                group?.state?.state ?: "Unavailable"
            }

            ids.isEmpty() -> {
                "No matching entities"
            }

            content.type == DashboardCardContentType.GroupControl -> {
                "${ids.count { resolved[it]?.state?.state == "on" }} of ${ids.size} on" +
                    if (unavailable > 0) " · $unavailable unavailable" else ""
            }

            else -> {
                "${ids.size} entities" + if (unavailable > 0) " · $unavailable unavailable" else ""
            }
        }
    val gauge =
        content.gauge?.let { definition ->
            val value =
                resolved[definition.entityId]
                    ?.state
                    ?.state
                    ?.toDoubleOrNull()
                    ?.takeIf { it.isFinite() }
            DashboardGaugeUiState(
                value,
                definition.minimum,
                definition.maximum,
                resolved[definition.entityId]
                    ?.state
                    ?.attributes
                    ?.get("unit_of_measurement")
                    ?.jsonPrimitive
                    ?.contentOrNull,
                definition.bands
                    .sortedBy { it.from }
                    .lastOrNull { value != null && value >= it.from }
                    ?.tone
                    ?: DashboardGaugeTone.Normal,
            )
        }
    val canGroup =
        content.groupControl != null &&
            if (selection?.mode == DashboardSelectionMode.HomeAssistantGroup) {
                ids.isNotEmpty() && group?.available() == true &&
                    selection.groupEntityId.substringBefore('.') in groupDomains
            } else {
                ids.isNotEmpty() && ids.all { it.substringBefore('.') in groupDomains } &&
                    ids.any { resolved[it]?.available() == true }
            }
    return DashboardCard(
        itemId = item.id,
        contentType = content.type,
        title = if (options.showName) title else "",
        displayState = if (options.showState) summary else "",
        semanticTitle = title,
        semanticState = summary,
        composite =
            if (gauge ==
                null
            ) {
                DashboardCompositeCardUiState(
                    members,
                    content.deviceOverview?.primaryEntityId,
                    selection?.groupEntityId,
                    canGroup,
                    selection?.mode == DashboardSelectionMode.Live,
                    action.results,
                )
            } else {
                null
            },
        gaugeState = gauge,
        isActive = members.any { it.isActive },
        actionStatus = action.status,
        actionError = action.message,
    )
}

internal fun DashboardEntityCardFactory.richestVariant(
    id: String,
    entity: ResolvedEntity?,
): CardVariant = capabilityVariants(id, entity).lastOrNull() ?: CardVariant.Status

internal fun DashboardEntityCardFactory.capabilityVariants(
    id: String,
    entity: ResolvedEntity?,
): List<CardVariant> {
    val attributes = entity?.state?.attributes.orEmpty()
    val features = (attributes["supported_features"] as? JsonPrimitive)?.intOrNull ?: 0

    fun feature(mask: Int) = features and mask != 0
    return supportedVariants(id).filter { variant ->
        when (variant) {
            CardVariant.Brightness -> {
                attributes.strings("supported_color_modes").any { it !in setOf("onoff", "unknown") } ||
                    attributes.number("brightness") != null
            }

            CardVariant.Speed -> {
                feature(1) || attributes["percentage"] != null
            }

            CardVariant.Position -> {
                feature(4) || attributes["current_position"] != null
            }

            CardVariant.Thermostat -> {
                feature(1) || feature(2) || attributes["temperature"] != null || attributes["target_temp_low"] != null
            }

            else -> {
                true
            }
        }
    }
}

internal fun DashboardEntityCardFactory.requireActionSupported(
    id: String,
    entity: ResolvedEntity?,
    action: DashboardAction,
) {
    require(entity?.available() == true) { "Entity is unavailable" }
    val domain = id.substringBefore('.')
    val variants = capabilityVariants(id, entity)
    val features =
        (entity.state.attributes["supported_features"] as? JsonPrimitive)?.intOrNull
    when (action) {
        is DashboardAction.SetPower -> {
            require(domain in groupDomains || domain == "lock") { "Power action is unsupported" }
        }

        is DashboardAction.SetLightColor -> {
            require(
                domain == "light" && entity.lightState().supportsColor && action.hue.isFinite() &&
                    action.hue in 0.0..360.0 &&
                    action.saturation.isFinite() &&
                    action.saturation in 0.0..100.0,
            ) { "Color is unsupported or invalid" }
        }

        is DashboardAction.SetLightTemperature -> {
            val light = entity.lightState()
            require(
                domain == "light" && light.supportsTemperature && action.kelvin.isFinite() &&
                    action.kelvin >= light.minimumKelvin!! &&
                    action.kelvin <= light.maximumKelvin!!,
            ) { "White temperature is unsupported or out of range" }
        }

        is DashboardAction.SetTemperatureRange -> {
            val climate = entity.climateState()
            require(
                domain == "climate" && climate.supportsRange && action.low.isFinite() && action.high.isFinite() &&
                    action.low < action.high &&
                    (climate.minimum == null || action.low >= climate.minimum) &&
                    (climate.maximum == null || action.high <= climate.maximum),
            ) { "Temperature range is unsupported or invalid" }
        }

        DashboardAction.Primary -> {
            require(domain in groupDomains || domain == "lock" || domain == "cover") { "No primary control" }
            if (domain == "cover") {
                val mask = if (entity.state.state in setOf("open", "opening")) 2 else 1
                require(features == null || features and mask != 0) { "Cover command is unsupported" }
            }
        }

        is DashboardAction.SetPercentage -> {
            require(
                variants.any { it in setOf(CardVariant.Brightness, CardVariant.Speed, CardVariant.Position) } &&
                    action.value in 0..100,
            ) { "Percentage control is unsupported" }
        }

        is DashboardAction.SetTemperature -> {
            require(
                domain == "climate" && entity.climateState().supportsTarget && action.value.isFinite(),
            ) { "Temperature control is unsupported" }
            val min =
                entity.state.attributes["min_temp"]
                    ?.jsonPrimitive
                    ?.doubleOrNull
            val max =
                entity.state.attributes["max_temp"]
                    ?.jsonPrimitive
                    ?.doubleOrNull
            require((min == null || action.value >= min) && (max == null || action.value <= max)) {
                "Temperature outside supported range"
            }
        }

        is DashboardAction.SetHvacMode -> {
            require(
                (entity.state.attributes["hvac_modes"] as? JsonArray)?.any {
                    (it as? JsonPrimitive)?.contentOrNull == action.mode
                } ==
                    true,
            ) { "HVAC mode is unsupported" }
        }

        DashboardAction.Open, DashboardAction.Close, DashboardAction.Stop -> {
            val mask =
                when (action) {
                    DashboardAction.Open -> 1
                    DashboardAction.Close -> 2
                    else -> 8
                }
            require(
                domain == "cover" && (features == null || features and mask != 0),
            ) { "Cover command is unsupported" }
        }
    }
}

/** Sequential dispatch bounds concurrency and preserves individual command outcomes. */
internal suspend fun runGroupCommands(
    ids: List<String>,
    turnOn: Boolean,
    eligible: (String) -> Boolean,
    execute: suspend (ServiceCall) -> Unit,
    onResult: (DashboardCommandResult) -> Unit,
) {
    for (id in ids.distinct()) {
        val result =
            if (!eligible(id)) {
                DashboardCommandResult(id, DashboardCommandStatus.Skipped, "Unavailable or unsupported")
            } else {
                try {
                    execute(
                        ServiceCall(
                            id.substringBefore('.'),
                            if (turnOn) "turn_on" else "turn_off",
                            buildJsonObject {
                                put("entity_id", id)
                            },
                        ),
                    )
                    DashboardCommandResult(id, DashboardCommandStatus.Accepted, "Command accepted")
                } catch (error: TimeoutCancellationException) {
                    DashboardCommandResult(id, DashboardCommandStatus.Uncertain, "Timed out; outcome unknown")
                } catch (error: HttpRequestTimeoutException) {
                    DashboardCommandResult(id, DashboardCommandStatus.Uncertain, "Timed out; outcome unknown")
                } catch (error: SocketTimeoutException) {
                    DashboardCommandResult(id, DashboardCommandStatus.Uncertain, "Timed out; outcome unknown")
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    DashboardCommandResult(id, DashboardCommandStatus.Failed, error.message ?: "Command failed")
                }
            }
        onResult(result)
    }
}
