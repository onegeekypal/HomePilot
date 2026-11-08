package pl.onegeekypal.homepilot.dashboard

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import pl.onegeekypal.homepilot.homeassistant.ServiceCall
import pl.onegeekypal.homepilot.homeassistant.dataModels.AreaInfo
import pl.onegeekypal.homepilot.homeassistant.dataModels.DeviceRegistryEntry
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityRegistryEntry
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityState

internal data class ResolvedEntity(
    val state: EntityState,
    val registry: EntityRegistryEntry?,
    val device: DeviceRegistryEntry?,
    val area: AreaInfo?,
)

internal class DashboardEntityResolver {
    fun resolve(
        states: List<EntityState>,
        registries: List<EntityRegistryEntry>,
        devices: List<DeviceRegistryEntry>,
        areas: List<AreaInfo>,
    ): Map<String, ResolvedEntity> {
        val registryById = registries.associateBy(EntityRegistryEntry::entityId)
        val deviceById = devices.associateBy(DeviceRegistryEntry::id)
        val areaById = areas.associateBy(AreaInfo::id)
        return states.associate { state ->
            val registry = registryById[state.entityId]
            val device = registry?.deviceId?.let(deviceById::get)
            val areaId = registry?.areaId ?: device?.areaId
            state.entityId to ResolvedEntity(state, registry, device, areaId?.let(areaById::get))
        }
    }

    fun candidates(
        resolved: Map<String, ResolvedEntity>,
        includeAdvanced: Boolean = false,
    ): List<DashboardEntityCandidate> =
        resolved.values
            .asSequence()
            .filter { it.discoverable() && (includeAdvanced || !it.advanced()) }
            .map { entity ->
                DashboardEntityCandidate(
                    entityId = entity.state.entityId,
                    title = title(entity, null),
                    domain = domain(entity.state.entityId),
                    areaId = entity.area?.id,
                    areaName = entity.area?.name,
                    deviceId = entity.device?.id,
                    deviceName = entity.device?.let { it.nameByUser ?: it.name },
                    deviceType = DashboardCardCatalog.deviceType(domain(entity.state.entityId)),
                    isAdvanced = entity.advanced(),
                    isGroup = entity.groupMembers() != null || entity.registry?.platform == "group",
                    unit = entity.state.attributes.string("unit_of_measurement"),
                    numeric =
                        entity.state.state
                            .toDoubleOrNull()
                            ?.isFinite() == true ||
                            entity.state.attributes.string("unit_of_measurement") != null,
                    canToggle = domain(entity.state.entityId) in groupDomains,
                    deviceClass = entity.state.attributes.string("device_class"),
                    isAvailable = entity.available(),
                    presentationVariants =
                        DashboardEntityCardFactory(
                            this@DashboardEntityResolver,
                        ).capabilityVariants(entity.state.entityId, entity),
                    identity = entity.dynamicIdentity(),
                )
            }.sortedWith(compareBy({ it.areaName ?: "" }, DashboardEntityCandidate::title))
            .toList()

    fun title(
        entity: ResolvedEntity,
        override: String?,
    ): String =
        override?.takeIf(String::isNotBlank)
            ?: entity.state.attributes.string("friendly_name")
            ?: entity.registry?.name
            ?: entity.registry?.originalName
            ?: entity.state.entityId
}

internal class DashboardEntityCardFactory(
    private val resolver: DashboardEntityResolver,
) {
    fun canRender(entityId: String): Boolean =
        domain(entityId) in
            setOf(
                "light",
                "switch",
                "input_boolean",
                "fan",
                "cover",
                "climate",
                "lock",
                "sensor",
                "binary_sensor",
            )

    fun create(
        item: DashboardItem,
        entity: ResolvedEntity?,
        action: CardActionState,
    ): DashboardCard {
        if (entity == null || !entity.available()) {
            val semanticTitle = item.options.titleOverride?.takeIf(String::isNotBlank) ?: item.entityId
            return DashboardCard(
                itemId = item.id,
                entityId = item.entityId,
                kind = DashboardCardKind.Unavailable,
                title = if (item.options.showName) semanticTitle else "",
                displayState = if (item.options.showState) "Unavailable" else "",
                variant = item.variant,
                actionStatus = action.status,
                actionError = action.message,
                semanticTitle = semanticTitle,
                semanticState = "Unavailable",
            ).let {
                it.copy(
                    entityCard =
                        it.entityCard?.copy(
                            commandPhase = action.phase,
                            reportedState =
                                entity?.state?.state ?: "unavailable",
                        ),
                )
            }
        }
        val domain = domain(item.entityId)
        val state = entity.state
        val title = resolver.title(entity, item.options.titleOverride)
        val common =
            CommonCard(
                item = item,
                entityId = item.entityId,
                title = if (item.options.showName) title else "",
                displayState = if (item.options.showState) state.state else "",
                semanticTitle = title,
                semanticState = state.state,
                action = action,
            )
        return when (domain) {
            "light" -> {
                common.card(
                    kind = DashboardCardKind.Light,
                    isOn = state.state == "on",
                    percentage = state.attributes.int("brightness")?.let { (it * 100 / 255).coerceIn(0, 100) },
                )
            }

            "switch", "input_boolean" -> {
                common.card(DashboardCardKind.Toggle, isOn = state.state == "on")
            }

            "fan" -> {
                common.card(
                    DashboardCardKind.Fan,
                    isOn = state.state == "on",
                    percentage = state.attributes.int("percentage")?.coerceIn(0, 100),
                )
            }

            "cover" -> {
                common.card(
                    DashboardCardKind.Cover,
                    isOn = state.state == "open" || state.state == "opening",
                    percentage = state.attributes.int("current_position")?.coerceIn(0, 100),
                )
            }

            "climate" -> {
                common.card(
                    DashboardCardKind.Climate,
                    value = state.attributes.double("temperature"),
                    unit = state.attributes.string("temperature_unit") ?: "°",
                    modes = state.attributes.stringList("hvac_modes"),
                    selectedMode = state.state,
                )
            }

            "lock" -> {
                common.card(DashboardCardKind.Lock, isOn = state.state == "locked")
            }

            "sensor" -> {
                common.card(
                    DashboardCardKind.Sensor,
                    value = state.state.toDoubleOrNull()?.takeIf { it.isFinite() },
                    unit = state.attributes.string("unit_of_measurement"),
                )
            }

            "binary_sensor" -> {
                common.card(DashboardCardKind.BinarySensor, isOn = state.state == "on")
            }

            else -> {
                common.card(DashboardCardKind.Unsupported)
            }
        }.let { card ->
            val features = state.attributes.int("supported_features")
            val variants = capabilityVariants(item.entityId, entity)
            card.copy(
                entityCard =
                    card.entityCard?.copy(
                        variant = item.variant.takeIf { it in variants } ?: defaultVariant(item.entityId),
                        light = if (domain == "light") entity.lightState() else null,
                        climate = if (domain == "climate") entity.climateState() else null,
                        speedStep = state.attributes.number("percentage_step")?.takeIf { it > 0 && it <= 100 } ?: 1.0,
                        deviceClass = state.attributes.text("device_class"),
                        reportedState = state.state,
                        commandPhase = action.phase,
                        canRetry = action.canRetry,
                        canOpen = features == null || features and 1 != 0,
                        canClose = features == null || features and 2 != 0,
                        canStop = features == null || features and 8 != 0,
                    ),
            )
        }
    }

    fun defaultVariant(entityId: String): CardVariant =
        when (domain(entityId)) {
            "light" -> CardVariant.Toggle
            "switch", "input_boolean", "fan" -> CardVariant.Toggle
            "sensor" -> CardVariant.Value
            else -> CardVariant.Status
        }

    fun supports(
        entityId: String,
        variant: CardVariant,
    ): Boolean = variant in supportedVariants(entityId)

    fun supportedVariants(entityId: String): Set<CardVariant> =
        when (domain(entityId)) {
            "light" -> setOf(CardVariant.Toggle, CardVariant.Brightness)
            "switch", "input_boolean" -> setOf(CardVariant.Toggle)
            "fan" -> setOf(CardVariant.Toggle, CardVariant.Speed)
            "cover" -> setOf(CardVariant.Status, CardVariant.Position)
            "climate" -> setOf(CardVariant.Status, CardVariant.Thermostat)
            "lock" -> setOf(CardVariant.Status, CardVariant.Security)
            "sensor" -> setOf(CardVariant.Value)
            "binary_sensor" -> setOf(CardVariant.Status)
            else -> setOf(CardVariant.Status)
        }
}

internal class DashboardCardProjector(
    private val entityFactory: DashboardEntityCardFactory,
) {
    private val cache = mutableMapOf<String, CachedCard>()

    fun project(
        items: List<DashboardItem>,
        resolved: Map<String, ResolvedEntity>,
        actions: Map<String, CardActionState>,
    ): List<DashboardCard> {
        val activeIds = items.mapTo(mutableSetOf(), DashboardItem::id)
        cache.keys.retainAll(activeIds)
        return items.sortedBy { it.rank }.map { item ->
            val fingerprint =
                CardFingerprint(
                    item,
                    (item.content ?: item.canonicalizedContent().content)?.dependencyIds(resolved).orEmpty().map {
                        it to
                            resolved[it]
                    },
                    if (item.contentType == DashboardCardContentType.Entity) {
                        actions["entity:${item.entityId}"] ?: actions[item.id] ?: CardActionState()
                    } else {
                        (actions[item.id] ?: CardActionState()).copy(
                            members =
                                item.content?.dependencyIds(resolved).orEmpty().associateWith {
                                    actions["entity:$it"]
                                        ?: CardActionState()
                                },
                        )
                    },
                )
            val cached = cache[item.id]
            if (cached?.fingerprint == fingerprint) {
                cached.card
            } else {
                projectCard(fingerprint).also {
                    cache[item.id] = CachedCard(fingerprint, it)
                }
            }
        }
    }

    private fun projectCard(fingerprint: CardFingerprint): DashboardCard =
        when (fingerprint.item.contentType) {
            DashboardCardContentType.Entity -> {
                entityFactory.create(
                    fingerprint.item,
                    fingerprint.dependencies.firstOrNull()?.second,
                    fingerprint.action,
                )
            }

            else -> {
                entityFactory.createComposite(
                    fingerprint.item,
                    fingerprint.dependencies
                        .mapNotNull { (id, entity) ->
                            entity?.let {
                                id to
                                    it
                            }
                        }.toMap(),
                    fingerprint.action,
                )
            }
        }

    private data class CardFingerprint(
        val item: DashboardItem,
        val dependencies: List<Pair<String, ResolvedEntity?>>,
        val action: CardActionState,
    )

    private data class CachedCard(
        val fingerprint: CardFingerprint,
        val card: DashboardCard,
    )
}

internal sealed interface DashboardAction {
    data object Primary : DashboardAction

    data class SetPower(
        val on: Boolean,
    ) : DashboardAction

    data class SetLightColor(
        val hue: Double,
        val saturation: Double,
    ) : DashboardAction

    data class SetLightTemperature(
        val kelvin: Double,
    ) : DashboardAction

    data class SetTemperatureRange(
        val low: Double,
        val high: Double,
    ) : DashboardAction

    data class SetPercentage(
        val value: Int,
    ) : DashboardAction

    data class SetTemperature(
        val value: Double,
    ) : DashboardAction

    data class SetHvacMode(
        val mode: String,
    ) : DashboardAction

    data object Open : DashboardAction

    data object Close : DashboardAction

    data object Stop : DashboardAction
}

internal class DashboardActionDispatcher {
    fun serviceCall(
        entityId: String,
        action: DashboardHeaderActionType,
    ): ServiceCall {
        val domain = domain(entityId)
        val service =
            when (action) {
                DashboardHeaderActionType.Toggle -> "toggle"
                DashboardHeaderActionType.TurnOn -> "turn_on"
                DashboardHeaderActionType.TurnOff -> "turn_off"
                DashboardHeaderActionType.Open -> "open_cover"
                DashboardHeaderActionType.Close -> "close_cover"
                DashboardHeaderActionType.Stop -> "stop_cover"
                DashboardHeaderActionType.Lock -> "lock"
                DashboardHeaderActionType.Unlock -> "unlock"
            }
        return ServiceCall(domain, service, buildJsonObject { put("entity_id", entityId) })
    }

    fun serviceCall(
        card: DashboardCard,
        action: DashboardAction,
    ): ServiceCall {
        val entityCard = requireNotNull(card.entityCard) { "This card family does not dispatch entity actions" }
        val domain = domain(entityCard.entityId)
        val payload =
            buildJsonObject {
                put("entity_id", entityCard.entityId)
                when (action) {
                    is DashboardAction.SetPercentage -> {
                        val key =
                            if (domain ==
                                "light"
                            ) {
                                "brightness_pct"
                            } else if (domain == "cover") {
                                "position"
                            } else {
                                "percentage"
                            }
                        if (domain != "light" || action.value != 0) put(key, action.value.coerceIn(0, 100))
                    }

                    is DashboardAction.SetTemperature -> {
                        put("temperature", action.value)
                    }

                    is DashboardAction.SetTemperatureRange -> {
                        put("target_temp_low", action.low)
                        put("target_temp_high", action.high)
                    }

                    is DashboardAction.SetLightColor -> {
                        put(
                            "hs_color",
                            kotlinx.serialization.json.JsonArray(
                                listOf(JsonPrimitive(action.hue), JsonPrimitive(action.saturation)),
                            ),
                        )
                    }

                    is DashboardAction.SetLightTemperature -> {
                        put("color_temp_kelvin", action.kelvin.toInt())
                    }

                    is DashboardAction.SetHvacMode -> {
                        put("hvac_mode", action.mode)
                    }

                    else -> {}
                }
            }
        val service =
            when (action) {
                DashboardAction.Primary -> {
                    if (entityCard.isOn == true) offService(domain) else onService(domain)
                }

                is DashboardAction.SetPower -> {
                    if (action.on) onService(domain) else offService(domain)
                }

                is DashboardAction.SetLightColor, is DashboardAction.SetLightTemperature -> {
                    "turn_on"
                }

                is DashboardAction.SetTemperatureRange -> {
                    "set_temperature"
                }

                is DashboardAction.SetPercentage -> {
                    when (domain) {
                        "light" -> if (action.value == 0) "turn_off" else "turn_on"
                        "cover" -> "set_cover_position"
                        else -> "set_percentage"
                    }
                }

                is DashboardAction.SetTemperature -> {
                    "set_temperature"
                }

                is DashboardAction.SetHvacMode -> {
                    "set_hvac_mode"
                }

                DashboardAction.Open -> {
                    "open_cover"
                }

                DashboardAction.Close -> {
                    "close_cover"
                }

                DashboardAction.Stop -> {
                    "stop_cover"
                }
            }
        return ServiceCall(domain, service, payload)
    }

    private fun onService(domain: String): String =
        when (domain) {
            "lock" -> "lock"
            "cover" -> "open_cover"
            else -> "turn_on"
        }

    private fun offService(domain: String): String =
        when (domain) {
            "lock" -> "unlock"
            "cover" -> "close_cover"
            else -> "turn_off"
        }
}

private data class CommonCard(
    val item: DashboardItem,
    val entityId: String,
    val title: String,
    val displayState: String,
    val semanticTitle: String,
    val semanticState: String,
    val action: CardActionState,
) {
    fun card(
        kind: DashboardCardKind,
        isOn: Boolean? = null,
        value: Double? = null,
        unit: String? = null,
        percentage: Int? = null,
        modes: List<String> = emptyList(),
        selectedMode: String? = null,
    ) = DashboardCard(
        itemId = item.id,
        entityId = entityId,
        kind = kind,
        title = title,
        displayState = displayState,
        variant = item.variant,
        isOn = isOn,
        value = value,
        unit = unit,
        percentage = percentage,
        modes = modes,
        selectedMode = selectedMode,
        actionStatus = action.status,
        actionError = action.message,
        semanticTitle = semanticTitle,
        semanticState = semanticState,
    )
}

internal fun domain(entityId: String): String = entityId.substringBefore('.', missingDelimiterValue = "")

private fun Map<String, JsonElement>.string(key: String): String? = (get(key) as? JsonPrimitive)?.contentOrNull

private fun Map<String, JsonElement>.stringList(key: String): List<String> =
    (get(key) as? JsonArray)
        ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
        .orEmpty()

private fun Map<String, JsonElement>.int(key: String): Int? = (get(key) as? JsonPrimitive)?.intOrNull

private fun Map<String, JsonElement>.double(key: String): Double? = (get(key) as? JsonPrimitive)?.doubleOrNull
