package pl.onegeekypal.homepilot.dashboard

import kotlinx.serialization.Serializable

@Serializable
enum class DashboardSelectionMode { Fixed, HomeAssistantGroup, Live }

@Serializable
data class DashboardEntitySelection(
    val mode: DashboardSelectionMode = DashboardSelectionMode.Fixed,
    val entityIds: List<String> = emptyList(),
    val groupEntityId: String? = null,
    val areaId: String? = null,
    val deviceType: String? = null,
    val excludedEntityIds: List<String> = emptyList(),
)

@Serializable
data class DashboardDeviceOverviewDefinition(
    val deviceId: String,
    val primaryEntityId: String,
    val supportingEntityIds: List<String> = emptyList(),
    val options: CardOptions = CardOptions(),
)

@Serializable
data class DashboardEntitiesListDefinition(
    val selection: DashboardEntitySelection,
    val options: CardOptions = CardOptions(),
)

@Serializable
data class DashboardGroupControlDefinition(
    val selection: DashboardEntitySelection,
    val options: CardOptions = CardOptions(),
)

@Serializable
enum class DashboardGaugeTone { Normal, Warning, Critical }

@Serializable
data class DashboardGaugeBand(
    val from: Double,
    val tone: DashboardGaugeTone,
)

@Serializable
data class DashboardGaugeDefinition(
    val entityId: String,
    val minimum: Double,
    val maximum: Double,
    val bands: List<DashboardGaugeBand> = emptyList(),
    val options: CardOptions = CardOptions(),
)

data class DashboardDeviceCandidate(
    val id: String,
    val title: String,
    val entityIds: List<String>,
)

enum class DashboardCardSourceKind { Entity, Device, Group, Selection, Query }

/** Transient source selected by the card composer. Persisted definitions remain family-specific. */
data class DashboardCardSource(
    val kind: DashboardCardSourceKind,
    val id: String = "",
    val entityIds: List<String> = emptyList(),
    val areaId: String? = null,
    val deviceType: String? = null,
)

enum class DashboardCardArchetype(
    val title: String,
    val description: String,
) {
    Control("Control", "Operate something and see its current state"),
    Metric("Metric", "Communicate a numeric reading"),
    Summary("Summary", "Summarize one source and its supporting state"),
    Collection("Collection", "Show several related entities together"),
}

enum class DashboardCardPresentation {
    Tile,
    Value,
    Gauge,
    EntitiesList,
    DeviceOverview,
    GroupControl,
}

data class DashboardCardCapabilityProfile(
    val source: DashboardCardSource,
    val readable: Boolean,
    val numeric: Boolean,
    val controllable: Boolean,
    val secure: Boolean,
    val hasKnownRange: Boolean,
    val available: Boolean,
)

data class DashboardCardRecipe(
    val id: String,
    val title: String,
    val description: String,
    val archetype: DashboardCardArchetype,
    val presentation: DashboardCardPresentation,
    val family: DashboardCardContentType,
    val sourceKinds: List<DashboardCardSourceKind>,
    val keywords: List<String>,
)

data class DashboardCardRecommendation(
    val recipe: DashboardCardRecipe,
    val reason: String,
    /** Display metadata for the device-first picker. It never changes persisted card data. */
    val title: String = recipe.title,
    val description: String = recipe.description,
    val variant: CardVariant? = null,
    val priority: Int = 0,
    val preferredSize: DashboardCardSize = DashboardCardSize.Small,
)

object DashboardCardCatalog {
    val deviceTypes = listOf("Lights", "Climate", "Covers", "Fans", "Switches", "Sensors", "Security")
    val archetypes = DashboardCardArchetype.entries
    val recipes =
        listOf(
            DashboardCardRecipe(
                "control",
                "Control Tile",
                "Quick action with current state",
                DashboardCardArchetype.Control,
                DashboardCardPresentation.Tile,
                DashboardCardContentType.Entity,
                listOf(DashboardCardSourceKind.Entity),
                listOf("control", "tile", "light", "climate", "cover", "fan", "switch", "security"),
            ),
            DashboardCardRecipe(
                "status",
                "Status Tile",
                "Compact state without a primary control",
                DashboardCardArchetype.Summary,
                DashboardCardPresentation.Tile,
                DashboardCardContentType.Entity,
                listOf(DashboardCardSourceKind.Entity),
                listOf("status", "tile", "binary sensor", "state"),
            ),
            DashboardCardRecipe(
                "value",
                "Value",
                "A prominent numeric reading",
                DashboardCardArchetype.Metric,
                DashboardCardPresentation.Value,
                DashboardCardContentType.Entity,
                listOf(DashboardCardSourceKind.Entity),
                listOf("value", "reading", "sensor", "temperature", "humidity"),
            ),
            DashboardCardRecipe(
                "gauge",
                "Gauge",
                "Numeric state against a range",
                DashboardCardArchetype.Metric,
                DashboardCardPresentation.Gauge,
                DashboardCardContentType.Gauge,
                listOf(DashboardCardSourceKind.Entity),
                listOf("gauge", "humidity", "battery", "level"),
            ),
            DashboardCardRecipe(
                "list",
                "Entity List",
                "Several readings or controls in one card",
                DashboardCardArchetype.Collection,
                DashboardCardPresentation.EntitiesList,
                DashboardCardContentType.EntitiesList,
                listOf(DashboardCardSourceKind.Selection, DashboardCardSourceKind.Group, DashboardCardSourceKind.Query),
                listOf("list", "room", "readings", "entities"),
            ),
            DashboardCardRecipe(
                "device",
                "Device Overview",
                "Primary control and related readings",
                DashboardCardArchetype.Summary,
                DashboardCardPresentation.DeviceOverview,
                DashboardCardContentType.DeviceOverview,
                listOf(DashboardCardSourceKind.Device),
                listOf("device", "battery", "power"),
            ),
            DashboardCardRecipe(
                "group",
                "Group Control",
                "Combined on/off control and member status",
                DashboardCardArchetype.Control,
                DashboardCardPresentation.GroupControl,
                DashboardCardContentType.GroupControl,
                listOf(DashboardCardSourceKind.Group, DashboardCardSourceKind.Selection, DashboardCardSourceKind.Query),
                listOf("group", "lights", "fans", "switches"),
            ),
        )
    val entries = recipes

    fun deviceType(domain: String): String =
        when (domain) {
            "light" -> "Lights"
            "climate" -> "Climate"
            "cover" -> "Covers"
            "fan" -> "Fans"
            "switch", "input_boolean" -> "Switches"
            "lock", "alarm_control_panel", "binary_sensor" -> "Security"
            else -> "Sensors"
        }

    fun newDraft(family: DashboardCardContentType): DashboardCardDraft = DashboardCardDraft(family = family)
}

/** Shared product rules used by both native card composers. */
object DashboardCardComposer {
    fun capabilities(candidate: DashboardEntityCandidate): DashboardCardCapabilityProfile {
        val sourceKind = if (candidate.isGroup) DashboardCardSourceKind.Group else DashboardCardSourceKind.Entity
        val controllable =
            candidate.canToggle ||
                candidate.domain in setOf("light", "switch", "input_boolean", "fan", "climate", "cover", "lock")
        return DashboardCardCapabilityProfile(
            source = DashboardCardSource(sourceKind, candidate.entityId, listOf(candidate.entityId)),
            readable = true,
            numeric = candidate.numeric,
            controllable = controllable,
            secure = candidate.domain in setOf("lock", "alarm_control_panel"),
            hasKnownRange = candidate.unit == "%" || candidate.deviceClass in setOf("battery", "humidity"),
            available = candidate.isAvailable,
        )
    }

    fun compatible(
        recipe: DashboardCardRecipe,
        candidate: DashboardEntityCandidate,
    ): Boolean {
        val profile = capabilities(candidate)
        if (profile.source.kind !in recipe.sourceKinds) return false
        return when (recipe.id) {
            "control" -> profile.controllable
            "status" -> profile.readable
            "value", "gauge" -> profile.numeric
            "group" -> profile.controllable
            "device" -> candidate.deviceId != null
            else -> true
        }
    }

    fun recommendations(candidate: DashboardEntityCandidate): List<DashboardCardRecommendation> {
        val profile = capabilities(candidate)

        fun recipe(id: String) = DashboardCardCatalog.recipes.first { it.id == id }

        fun presentation(
            recipeId: String,
            title: String,
            description: String,
            variant: CardVariant,
            priority: Int,
            preferredSize: DashboardCardSize,
            reason: String,
        ) = DashboardCardRecommendation(
            recipe(recipeId),
            reason,
            title,
            description,
            variant,
            priority,
            preferredSize,
        )

        // Registry stays capability-first. Domain only supplies human names and card-family defaults;
        // rich controls are offered only when factory-derived capabilities make them valid.
        val rich =
            when (candidate.domain) {
                "light" -> CardVariant.Brightness.takeIf { it in candidate.presentationVariants }
                "fan" -> CardVariant.Speed.takeIf { it in candidate.presentationVariants }
                "cover" -> CardVariant.Position.takeIf { it in candidate.presentationVariants }
                "climate" -> CardVariant.Thermostat.takeIf { it in candidate.presentationVariants }
                "lock" -> CardVariant.Security.takeIf { it in candidate.presentationVariants }
                else -> null
            }
        val compact =
            when {
                candidate.numeric -> CardVariant.Value
                candidate.domain in setOf("light", "switch", "input_boolean", "fan") -> CardVariant.Toggle
                else -> CardVariant.Status
            }
        return buildList {
            if (rich != null) {
                add(
                    presentation(
                        "control",
                        "${presentationName(candidate.domain)} Control",
                        "Quick controls and current state",
                        rich,
                        100,
                        DashboardCardSize.Medium,
                        "Best match for its available controls",
                    ),
                )
            }
            add(
                presentation(
                    if (candidate.numeric) {
                        "value"
                    } else if (profile.controllable) {
                        "control"
                    } else {
                        "status"
                    },
                    if (candidate.numeric) "Compact Value" else "Compact",
                    "Current state in less space",
                    compact,
                    if (rich == null) 100 else 80,
                    DashboardCardSize.Small,
                    "Fits frequent dashboard use",
                ),
            )
            if (rich != null) {
                add(
                    presentation(
                        "control",
                        "Feature",
                        "More controls directly on the dashboard",
                        rich,
                        60,
                        DashboardCardSize.Large,
                        "Gives this device more room",
                    ),
                )
            }
            if (candidate.numeric && profile.hasKnownRange) {
                add(
                    presentation(
                        "gauge",
                        "Gauge",
                        "Current value against its range",
                        CardVariant.Value,
                        50,
                        DashboardCardSize.Medium,
                        "Uses the source's known range",
                    ),
                )
            }
            if (candidate.numeric && profile.readable) {
                add(
                    presentation(
                        "status",
                        "Status",
                        "Entity state as text",
                        CardVariant.Status,
                        40,
                        DashboardCardSize.Small,
                        "Readable state",
                    ),
                )
            }
        }.distinctBy { it.title }
            .sortedByDescending { it.priority }
    }

    fun recommended(candidate: DashboardEntityCandidate): DashboardCardRecipe =
        recommendations(candidate)
            .first()
            .recipe

    fun draftFor(
        recipe: DashboardCardRecipe,
        candidate: DashboardEntityCandidate? = null,
    ): DashboardCardDraft {
        var draft = DashboardCardCatalog.newDraft(recipe.family)
        if (candidate != null) draft = draft.choosingEntity(candidate)
        draft =
            when (recipe.id) {
                "control" -> draft.withVariant(controlVariant(requireNotNull(candidate)))
                "status" -> draft.withVariant(CardVariant.Status)
                "value" -> draft.withVariant(CardVariant.Value)
                else -> draft
            }
        val selectionFamilies =
            setOf(
                DashboardCardContentType.EntitiesList,
                DashboardCardContentType.GroupControl,
            )
        if (candidate != null && recipe.family in selectionFamilies) {
            draft = draft.toggleMember(candidate.entityId)
        }
        return draft
    }

    fun draftFor(
        recommendation: DashboardCardRecommendation,
        candidate: DashboardEntityCandidate,
    ): DashboardCardDraft =
        draftFor(recommendation.recipe, candidate).withVariant(
            recommendation.variant ?: draftFor(recommendation.recipe, candidate).variant,
        )

    private fun controlVariant(candidate: DashboardEntityCandidate): CardVariant =
        when (candidate.domain) {
            "light", "switch", "input_boolean", "fan" -> CardVariant.Toggle
            else -> CardVariant.Status
        }

    private fun recommendationReason(
        recipe: DashboardCardRecipe,
        profile: DashboardCardCapabilityProfile,
    ): String =
        when (recipe.id) {
            "control" -> {
                if (profile.secure) {
                    "Keeps the security action explicit"
                } else {
                    "Best match for its available controls"
                }
            }

            "group" -> {
                "Controls compatible members together"
            }

            "value" -> {
                "Puts the current numeric reading first"
            }

            "gauge" -> {
                "Uses the source's known range"
            }

            else -> {
                "Shows the current state without adding controls"
            }
        }

    private fun presentationName(domain: String): String =
        when (domain) {
            "light" -> "Light"
            "switch", "input_boolean" -> "Switch"
            "climate" -> "Climate"
            "cover" -> "Cover"
            "lock" -> "Lock"
            "fan" -> "Fan"
            else -> "Device"
        }
}

/** Transient, immutable configuration shared by both native editors. Never persisted. */
data class DashboardCardDraft(
    val family: DashboardCardContentType,
    val entityId: String = "",
    val deviceId: String = "",
    val memberIds: List<String> = emptyList(),
    val mode: DashboardSelectionMode = DashboardSelectionMode.Fixed,
    val areaId: String = "",
    val deviceType: String = "",
    val excludedIds: List<String> = emptyList(),
    val title: String = "",
    val showName: Boolean = true,
    val showState: Boolean = true,
    val variant: CardVariant = CardVariant.Status,
    val minimum: String = "",
    val maximum: String = "",
    val warning: String = "",
    val critical: String = "",
) {
    val source: DashboardCardSource
        get() =
            when (family) {
                DashboardCardContentType.Entity, DashboardCardContentType.Gauge -> {
                    DashboardCardSource(
                        DashboardCardSourceKind.Entity,
                        entityId,
                        listOfNotNull(entityId.takeIf(String::isNotBlank)),
                    )
                }

                DashboardCardContentType.DeviceOverview -> {
                    DashboardCardSource(DashboardCardSourceKind.Device, deviceId, listOf(entityId) + memberIds)
                }

                DashboardCardContentType.EntitiesList, DashboardCardContentType.GroupControl -> {
                    when (mode) {
                        DashboardSelectionMode.Fixed -> {
                            DashboardCardSource(
                                DashboardCardSourceKind.Selection,
                                entityIds = memberIds,
                            )
                        }

                        DashboardSelectionMode.HomeAssistantGroup -> {
                            DashboardCardSource(
                                DashboardCardSourceKind.Group,
                                entityId,
                                listOfNotNull(entityId.takeIf(String::isNotBlank)),
                            )
                        }

                        DashboardSelectionMode.Live -> {
                            DashboardCardSource(
                                DashboardCardSourceKind.Query,
                                areaId = areaId.takeIf(String::isNotBlank),
                                deviceType = deviceType.takeIf(String::isNotBlank),
                            )
                        }
                    }
                }
            }

    fun withTitle(value: String) = copy(title = value)

    fun withShowName(value: Boolean) = copy(showName = value)

    fun withShowState(value: Boolean) = copy(showState = value)

    fun withVariant(value: CardVariant) = copy(variant = value)

    fun withMode(value: DashboardSelectionMode) = copy(mode = value)

    fun withArea(value: String) = copy(areaId = value)

    fun withDeviceType(value: String) = copy(deviceType = value)

    fun withMinimum(value: String) = copy(minimum = value)

    fun withMaximum(value: String) = copy(maximum = value)

    fun withWarning(value: String) = copy(warning = value)

    fun withCritical(value: String) = copy(critical = value)

    fun toggleMember(id: String) = copy(memberIds = if (id in memberIds) memberIds - id else memberIds + id)

    fun toggleExclusion(id: String) = copy(excludedIds = if (id in excludedIds) excludedIds - id else excludedIds + id)

    fun moveMember(
        id: String,
        earlier: Boolean,
    ): DashboardCardDraft {
        val list = memberIds.toMutableList()
        val index = list.indexOf(id)
        val target = index + if (earlier) -1 else 1
        if (index < 0 || target !in list.indices) return this
        list.removeAt(index)
        list.add(target, id)
        return copy(memberIds = list)
    }

    fun choosingEntity(candidate: DashboardEntityCandidate): DashboardCardDraft =
        copy(
            entityId = candidate.entityId,
            deviceId = candidate.deviceId.orEmpty(),
            variant =
                when (candidate.domain) {
                    "light", "switch", "input_boolean", "fan" -> CardVariant.Toggle
                    "sensor" -> CardVariant.Value
                    else -> CardVariant.Status
                },
            minimum = if (candidate.unit == "%") "0" else "",
            maximum = if (candidate.unit == "%") "100" else "",
        )

    fun choosingDevice(
        device: DashboardDeviceCandidate,
        candidates: List<DashboardEntityCandidate>,
    ): DashboardCardDraft {
        val members = candidates.filter { it.entityId in device.entityIds }
        val controls =
            members.filter {
                it.domain in
                    setOf("light", "switch", "input_boolean", "fan", "climate", "cover", "lock") &&
                    !it.isAdvanced
            }
        val primary = controls.singleOrNull() ?: members.singleOrNull()
        return copy(
            deviceId = device.id,
            entityId = primary?.entityId.orEmpty(),
            memberIds =
                members
                    .filter {
                        it.domain in setOf("sensor", "binary_sensor") &&
                            it.entityId != primary?.entityId
                    }.map { it.entityId },
        )
    }

    fun content(): DashboardCardContentDefinition {
        val options = CardOptions(title.trim().takeIf { it.isNotEmpty() }, showName, showState)
        val selection =
            when (mode) {
                DashboardSelectionMode.Fixed -> {
                    DashboardEntitySelection(entityIds = memberIds.distinct())
                }

                DashboardSelectionMode.HomeAssistantGroup -> {
                    DashboardEntitySelection(mode, groupEntityId = entityId)
                }

                DashboardSelectionMode.Live -> {
                    DashboardEntitySelection(
                        mode,
                        areaId =
                            areaId.takeIf {
                                it.isNotEmpty()
                            },
                        deviceType = deviceType.takeIf { it.isNotEmpty() },
                        excludedEntityIds = excludedIds.distinct(),
                    )
                }
            }
        return when (family) {
            DashboardCardContentType.Entity -> {
                DashboardCardContentDefinition.entity(entityId, variant, options)
            }

            DashboardCardContentType.DeviceOverview -> {
                DashboardCardContentDefinition(
                    family,
                    deviceOverview =
                        DashboardDeviceOverviewDefinition(
                            deviceId,
                            entityId,
                            memberIds.distinct().filter {
                                it !=
                                    entityId
                            },
                            options,
                        ),
                )
            }

            DashboardCardContentType.EntitiesList -> {
                DashboardCardContentDefinition(
                    family,
                    entitiesList = DashboardEntitiesListDefinition(selection, options),
                )
            }

            DashboardCardContentType.GroupControl -> {
                DashboardCardContentDefinition(
                    family,
                    groupControl = DashboardGroupControlDefinition(selection, options),
                )
            }

            DashboardCardContentType.Gauge -> {
                DashboardCardContentDefinition(
                    family,
                    gauge =
                        DashboardGaugeDefinition(
                            entityId,
                            requireNotNull(minimum.toDoubleOrNull()) {
                                "Enter a numeric minimum"
                            },
                            requireNotNull(maximum.toDoubleOrNull()) { "Enter a numeric maximum" },
                            listOfNotNull(
                                warning
                                    .takeIf {
                                        it.isNotBlank()
                                    }?.let {
                                        DashboardGaugeBand(
                                            requireNotNull(it.toDoubleOrNull()) {
                                                "Enter a numeric warning threshold"
                                            },
                                            DashboardGaugeTone.Warning,
                                        )
                                    },
                                critical
                                    .takeIf {
                                        it.isNotBlank()
                                    }?.let {
                                        DashboardGaugeBand(
                                            requireNotNull(it.toDoubleOrNull()) {
                                                "Enter a numeric critical threshold"
                                            },
                                            DashboardGaugeTone.Critical,
                                        )
                                    },
                            ).sortedBy { it.from },
                            options,
                        ),
                )
            }
        }.also { it.requireValidContent() }
    }
}

internal fun DashboardCardContentDefinition.selection(): DashboardEntitySelection? =
    entitiesList?.selection ?: groupControl?.selection

internal fun DashboardCardContentDefinition.options(): CardOptions =
    entity?.options ?: deviceOverview?.options ?: entitiesList?.options ?: groupControl?.options ?: gauge?.options
        ?: CardOptions()

internal fun DashboardCardContentDefinition.requireValidContent() {
    require(listOfNotNull(entity, deviceOverview, entitiesList, groupControl, gauge).size == 1) {
        "A card requires exactly one content payload"
    }
    when (type) {
        DashboardCardContentType.Entity -> {
            require(!requireNotNull(entity).entityId.isBlank()) { "Choose an entity" }
        }

        DashboardCardContentType.DeviceOverview -> {
            requireNotNull(deviceOverview).let {
                require(
                    it.deviceId.isNotBlank() && it.primaryEntityId.isNotBlank(),
                ) { "Choose a device and primary entity" }
                require(it.supportingEntityIds.none(String::isBlank)) { "Invalid supporting entity" }
            }
        }

        DashboardCardContentType.EntitiesList -> {
            requireNotNull(entitiesList)
        }

        DashboardCardContentType.GroupControl -> {
            requireNotNull(groupControl)
        }

        DashboardCardContentType.Gauge -> {
            requireNotNull(gauge).let {
                require(it.entityId.isNotBlank()) { "Choose a numeric entity" }
                require(it.minimum.isFinite() && it.maximum.isFinite() && it.minimum < it.maximum) {
                    "Minimum must be smaller than maximum"
                }
                require(
                    it.bands.all { band ->
                        band.from.isFinite() && band.from in it.minimum..it.maximum
                    },
                ) { "Thresholds must be inside the gauge range" }
                require(
                    it.bands
                        .map { it.from }
                        .distinct()
                        .size == it.bands.size,
                ) { "Thresholds must be distinct" }
            }
        }
    }
    require((options().titleOverride?.length ?: 0) <= 100) { "Card title must contain at most 100 characters" }
    selection()?.let {
        when (it.mode) {
            DashboardSelectionMode.Fixed -> {
                require(
                    it.entityIds.isNotEmpty() && it.entityIds.none(String::isBlank),
                ) { "Choose at least one member" }
            }

            DashboardSelectionMode.HomeAssistantGroup -> {
                require(!it.groupEntityId.isNullOrBlank()) { "Choose a Home Assistant group" }
            }

            DashboardSelectionMode.Live -> {
                require(
                    it.areaId != null || it.deviceType != null,
                ) { "Choose an area or device type for live selection" }
                require(
                    it.deviceType == null || it.deviceType in DashboardCardCatalog.deviceTypes,
                ) { "Unknown device type" }
            }
        }
    }
}

internal fun DashboardCardContentDefinition.toDraft(): DashboardCardDraft {
    val options = options()
    val selection = selection()
    return DashboardCardDraft(
        type,
        entityId =
            entity?.entityId
                ?: deviceOverview?.primaryEntityId
                ?: gauge?.entityId
                ?: selection?.groupEntityId.orEmpty(),
        deviceId = deviceOverview?.deviceId.orEmpty(),
        memberIds =
            deviceOverview?.supportingEntityIds ?: selection?.entityIds.orEmpty(),
        mode = selection?.mode ?: DashboardSelectionMode.Fixed,
        areaId = selection?.areaId.orEmpty(),
        deviceType = selection?.deviceType.orEmpty(),
        excludedIds = selection?.excludedEntityIds.orEmpty(),
        title = options.titleOverride.orEmpty(),
        showName = options.showName,
        showState = options.showState,
        variant = entity?.variant ?: CardVariant.Status,
        minimum = gauge?.minimum?.toString().orEmpty(),
        maximum = gauge?.maximum?.toString().orEmpty(),
        warning =
            gauge
                ?.bands
                ?.firstOrNull { it.tone == DashboardGaugeTone.Warning }
                ?.from
                ?.toString()
                .orEmpty(),
        critical =
            gauge
                ?.bands
                ?.firstOrNull { it.tone == DashboardGaugeTone.Critical }
                ?.from
                ?.toString()
                .orEmpty(),
    )
}
