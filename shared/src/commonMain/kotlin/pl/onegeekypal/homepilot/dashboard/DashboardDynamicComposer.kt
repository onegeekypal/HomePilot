package pl.onegeekypal.homepilot.dashboard

import pl.onegeekypal.homepilot.homeassistant.dataModels.AreaInfo

/** Central relevance policy. Registry intent wins over domain recommendations. */
internal object DashboardEntityRelevancePolicy {
    fun classify(entity: ResolvedEntity): DashboardEntityRelevance {
        val registry = entity.registry
        if (registry?.disabled == true || registry?.disabledBy != null || registry?.hiddenBy != null ||
            entity.device?.disabled == true || entity.device?.disabledBy != null
        ) {
            return DashboardEntityRelevance.Hidden
        }
        if (registry?.entityCategory in setOf("diagnostic", "config")) return DashboardEntityRelevance.Diagnostic
        return when (domain(entity.state.entityId)) {
            "light", "switch", "input_boolean", "climate", "cover", "lock",
            "fan", "media_player", "vacuum", "camera",
            -> {
                DashboardEntityRelevance.Primary
            }

            "binary_sensor" -> {
                if (entity.state.attributes.text("device_class") in
                    setOf("smoke", "gas", "moisture", "safety")
                ) {
                    DashboardEntityRelevance.Primary
                } else {
                    DashboardEntityRelevance.Secondary
                }
            }

            else -> {
                DashboardEntityRelevance.Secondary
            }
        }
    }
}

/** Registry unique_id is integration-scoped. Length prefixes prevent separator collisions. */
internal fun ResolvedEntity.dynamicIdentity(): String =
    registry?.takeIf { it.uniqueId.isNotBlank() }?.let {
        "registry:" +
            listOf(
                domain(state.entityId),
                it.platform,
                it.configEntryId.orEmpty(),
                it.uniqueId,
            ).joinToString("") { part -> "${part.length}:$part" }
    } ?: "entity:${state.entityId}"

internal data class DynamicEntityStructure(
    val identity: String,
    val entityId: String,
    val title: String,
    val areaId: String?,
    val relevance: DashboardEntityRelevance,
    val variants: List<CardVariant>,
)

internal data class DynamicGroupStructure(
    val id: String,
    val title: String,
    val areaId: String?,
    val visible: List<DashboardItem>,
    val all: List<DashboardItem>,
)

internal data class DynamicBlockStructure(
    val blockId: String,
    val definition: DashboardDynamicBlockDefinition,
    val title: String,
    val groups: List<DynamicGroupStructure>,
    val entities: List<DashboardDynamicEntityOption>,
    val rooms: List<DashboardDynamicRoomOption>,
    val roomStructures: List<DynamicRoomStructure> = emptyList(),
) {
    val items: List<DashboardItem> = groups.flatMap { it.all }.distinctBy { it.id }
}

internal data class DynamicRoomStructure(
    val id: String,
    val areaId: String,
    val title: String,
    val groups: List<DynamicGroupStructure>,
)

/** One structural index per HA snapshot. Ordinary state changes never rebuild groups or descriptors. */
internal class DashboardDynamicComposer(
    private val factory: DashboardEntityCardFactory,
    private val resolver: DashboardEntityResolver,
) {
    private var index: List<DynamicEntityStructure> = emptyList()
    private var areas: List<AreaInfo> = emptyList()
    private var revision = 0L
    private val cache = mutableMapOf<String, Pair<CacheKey, DynamicBlockStructure>>()

    fun clear() {
        index = emptyList()
        areas = emptyList()
        cache.clear()
        revision++
    }

    fun update(
        resolved: Map<String, ResolvedEntity>,
        currentAreas: List<AreaInfo>,
        registryLoading: Boolean,
    ) {
        // Avoid half-applied entity/device/area registry refreshes.
        if (registryLoading) return
        val next =
            resolved.values.map { entity ->
                DynamicEntityStructure(
                    entity.dynamicIdentity(),
                    entity.state.entityId,
                    resolver.title(entity, null),
                    entity.area?.id,
                    DashboardEntityRelevancePolicy.classify(entity),
                    factory.capabilityVariants(entity.state.entityId, entity),
                )
            }
        if (index != next || areas != currentAreas) {
            index = next
            areas = currentAreas
            revision++
        }
    }

    fun retain(blockIds: Set<String>) {
        cache.keys.removeAll { key ->
            key !in blockIds && !key.startsWith("preview:") && blockIds.none { key.startsWith("details:$it:") }
        }
    }

    fun compose(
        blockId: String,
        definition: DashboardDynamicBlockDefinition,
    ): DynamicBlockStructure {
        val canonical = definition.canonicalized()
        val key =
            CacheKey(
                revision,
                canonical.copy(
                    roomLayout = null,
                    deviceLayout = null,
                    roomsCollapsible = false,
                    roomDesign = DashboardRoomDesign.Panels,
                    overrides =
                        canonical.overrides.copy(
                            roomOverrides =
                                canonical.overrides.roomOverrides
                                    .mapValues { (_, override) ->
                                        override.copy(deviceLayout = null, collapsible = null, roomDesign = null)
                                    }.filterValues { it.presentation != null || it.cardPresentation != null },
                        ),
                ),
            )
        cache[blockId]?.takeIf { it.first == key }?.let {
            if (it.second.definition == definition) return it.second
            return it.second.copy(definition = definition).also { changed -> cache[blockId] = key to changed }
        }
        val source = definition.source
        val overrides = definition.overrides
        val matches =
            index.filter { entity ->
                entity.relevance != DashboardEntityRelevance.Hidden &&
                    when (source.kind) {
                        DashboardDynamicSourceKind.Room -> {
                            source.areaId != null && entity.areaId == source.areaId
                        }

                        DashboardDynamicSourceKind.Rooms -> {
                            entity.areaId != null
                        }

                        DashboardDynamicSourceKind.Category -> {
                            domain(entity.entityId) == source.domain
                        }

                        DashboardDynamicSourceKind.Unassigned -> {
                            entity.areaId == null &&
                                domain(entity.entityId) != "light" && factory.canRender(entity.entityId) &&
                                entity.relevance != DashboardEntityRelevance.Diagnostic
                        }
                    }
            }
        val favorites = overrides.favoriteEntities.toSet()
        val hidden = overrides.hiddenEntities.toSet()
        val order = overrides.entityOrder.withIndex().associate { it.value to it.index }

        fun favorite(entity: DynamicEntityStructure) = entity.identity in favorites || entity.entityId in favorites

        fun hidden(entity: DynamicEntityStructure) =
            if (source.kind == DashboardDynamicSourceKind.Unassigned) {
                !definition.unassignedSelection.includes(entity.identity)
            } else {
                entity.identity in hidden || entity.entityId in hidden
            }
        val sorted =
            matches.sortedWith(
                compareBy<DynamicEntityStructure>(
                    {
                        !favorite(it)
                    },
                    {
                        order[it.identity] ?: order[it.entityId] ?: Int.MAX_VALUE
                    },
                    { it.relevance.ordinal },
                    { it.title.lowercase() },
                    { it.entityId },
                ),
            )
        val entityOptions =
            sorted.map {
                DashboardDynamicEntityOption(
                    it.identity,
                    it.entityId,
                    it.title,
                    it.relevance,
                    favorite(it),
                    hidden(it),
                    it.variants,
                )
            }
        val roomOrder = overrides.roomOrder.withIndex().associate { it.value to it.index }
        val roomOptions =
            areas.sortedWith(compareBy({ roomOrder[it.id] ?: Int.MAX_VALUE }, { it.name.lowercase() }, { it.id })).map {
                DashboardDynamicRoomOption(it.id, it.name, it.id in overrides.hiddenRooms)
            }
        val visible =
            sorted.filterNot {
                hidden(it) ||
                    (source.kind == DashboardDynamicSourceKind.Rooms && it.areaId in overrides.hiddenRooms)
            }

        fun item(
            entity: DynamicEntityStructure,
            rank: Int,
        ): DashboardItem {
            val requested =
                overrides.presentationOverrides[entity.identity] ?: overrides.presentationOverrides[entity.entityId]
            val options = definition.roomOptions(entity.areaId.orEmpty())
            val control =
                options.cardPresentation in
                    listOf(DashboardDynamicCardPresentation.Control, DashboardDynamicCardPresentation.Detailed) ||
                    (
                        options.cardPresentation == DashboardDynamicCardPresentation.Automatic &&
                            options.presentation == DashboardDynamicPresentation.Detailed
                    )
            val recommended = if (control) entity.variants.lastOrNull() else factory.defaultVariant(entity.entityId)
            val variant =
                requested?.takeIf { it in entity.variants } ?: recommended?.takeIf { it in entity.variants }
                    ?: entity.variants.firstOrNull()
                    ?: CardVariant.Status
            return DashboardItem(
                "dynamic:$blockId:${entity.identity}",
                entity.entityId,
                variant,
                rank * DASHBOARD_RANK_STEP,
                CardOptions(titleOverride = entity.title),
            )
        }
        val descriptors = visible.mapIndexed { rank, entity -> entity.entityId to item(entity, rank) }.toMap()

        fun group(
            id: String,
            title: String,
            areaId: String?,
            entities: List<DynamicEntityStructure>,
            selected: Set<String>,
        ): DynamicGroupStructure =
            DynamicGroupStructure(
                "$blockId:$id",
                title,
                areaId,
                entities
                    .filter {
                        it.entityId in selected
                    }.map { descriptors.getValue(it.entityId) },
                entities.map { descriptors.getValue(it.entityId) },
            )

        fun curated(
            entities: List<DynamicEntityStructure>,
            presentation: DashboardDynamicPresentation,
        ): Set<String> {
            val selected =
                if (source.kind == DashboardDynamicSourceKind.Category ||
                    source.kind == DashboardDynamicSourceKind.Unassigned
                ) {
                    entities
                } else {
                    entities
                        .filter {
                            favorite(it) || it.relevance == DashboardEntityRelevance.Primary ||
                                (
                                    presentation == DashboardDynamicPresentation.Detailed &&
                                        it.relevance == DashboardEntityRelevance.Secondary
                                )
                        }.let { if (presentation == DashboardDynamicPresentation.Compact) it.take(3) else it }
                }
            return selected.mapTo(mutableSetOf()) { it.entityId }
        }

        fun roomGroups(
            id: String,
            areaId: String,
            members: List<DynamicEntityStructure>,
            presentation: DashboardDynamicPresentation,
        ): List<DynamicGroupStructure> {
            if (definition.presentation == DashboardDynamicPresentation.RoomControls) {
                val controls =
                    members
                        .filter { entity ->
                            entity.variants.any { it != CardVariant.Status && it != CardVariant.Value } &&
                                descriptors.getValue(entity.entityId).variant !in
                                listOf(CardVariant.Status, CardVariant.Value)
                        }.take(4)
                        .mapTo(mutableSetOf()) { it.entityId }
                return listOf(group("$id:controls", "", areaId, members, controls))
            }
            val selected = curated(members, presentation)
            if (presentation ==
                DashboardDynamicPresentation.Compact
            ) {
                return listOf(group("$id:content", "", areaId, members, selected))
            }
            val buckets =
                members.groupBy { entity ->
                    when (domain(entity.entityId)) {
                        "light" -> "light"
                        "climate" -> "climate"
                        "cover" -> "cover"
                        else -> "other"
                    }
                }
            return listOf("light", "climate", "cover", "other").mapNotNull { key ->
                buckets[key]?.let { entities -> group("$id:$key", dynamicDomainTitle(key), areaId, entities, selected) }
            }
        }
        val title =
            when (source.kind) {
                DashboardDynamicSourceKind.Room -> {
                    areas.firstOrNull { it.id == source.areaId }?.name
                        ?: "Room unavailable"
                }

                DashboardDynamicSourceKind.Rooms -> {
                    "Rooms"
                }

                DashboardDynamicSourceKind.Category -> {
                    dynamicDomainTitle(source.domain)
                }

                DashboardDynamicSourceKind.Unassigned -> {
                    "Unassigned devices"
                }
            }
        val groups =
            when {
                source.kind == DashboardDynamicSourceKind.Rooms -> {
                    roomOptions.filterNot { it.hidden }.map { room ->
                        val members = visible.filter { it.areaId == room.areaId }
                        group(
                            room.areaId,
                            room.title,
                            room.areaId,
                            members,
                            curated(members, definition.roomOptions(room.areaId).presentation),
                        )
                    }
                }

                source.kind == DashboardDynamicSourceKind.Category && definition.groupByRoom -> {
                    val selected = curated(visible, definition.presentation)
                    visible
                        .groupBy { it.areaId }
                        .entries
                        .sortedBy { entry ->
                            areas.firstOrNull { it.id == entry.key }?.name
                                ?: "\uffff"
                        }.map { (area, members) ->
                            group(
                                area ?: "unassigned",
                                areas.firstOrNull { it.id == area }?.name ?: "No room",
                                area,
                                members,
                                selected,
                            )
                        }
                }

                source.kind == DashboardDynamicSourceKind.Room &&
                    definition.presentation != DashboardDynamicPresentation.Compact -> {
                    roomGroups("content", source.areaId.orEmpty(), visible, definition.presentation)
                }

                else -> {
                    listOf(group("content", "", source.areaId, visible, curated(visible, definition.presentation)))
                }
            }
        val roomStructures =
            if (source.kind ==
                DashboardDynamicSourceKind.Rooms
            ) {
                roomOptions.filterNot { it.hidden }.map { room ->
                    DynamicRoomStructure(
                        "dynamic-room:$blockId:${room.areaId.length}:${room.areaId}",
                        room.areaId,
                        room.title,
                        roomGroups(
                            "room:${room.areaId.length}:${room.areaId}",
                            room.areaId,
                            visible.filter {
                                it.areaId ==
                                    room.areaId
                            },
                            definition.roomOptions(room.areaId).presentation,
                        ),
                    )
                }
            } else {
                emptyList()
            }
        return DynamicBlockStructure(
            blockId,
            definition,
            title,
            groups,
            entityOptions,
            roomOptions,
            roomStructures,
        ).also {
            cache[blockId] =
                key to it
        }
    }

    fun present(
        structure: DynamicBlockStructure,
        cards: Map<String, DashboardCard>,
        resolved: Map<String, ResolvedEntity>,
        stale: Boolean,
        cardSize: DashboardCardSize,
    ): DashboardDynamicBlockUiState {
        val definition = structure.definition

        fun container(
            id: String,
            items: List<DashboardItem>,
            options: DashboardDynamicRoomOptions,
        ): DashboardContainerUiState {
            val flow = options.deviceLayout.phone.flow
            val size =
                if (options.cardPresentation in
                    listOf(DashboardDynamicCardPresentation.Control, DashboardDynamicCardPresentation.Detailed) ||
                    options.presentation == DashboardDynamicPresentation.Detailed
                ) {
                    DashboardCardSize.Medium
                } else {
                    cardSize
                }
            val block =
                DashboardContainerDefinition(
                    id = id,
                    rank = 0,
                    cardSize = size,
                    collectionFlow =
                        if (flow ==
                            DashboardLayoutFlow.HorizontalScroll
                        ) {
                            DashboardCollectionFlow.HorizontalScroll
                        } else {
                            DashboardCollectionFlow.Expand
                        },
                    responsiveLayout = options.deviceLayout,
                )
            return DashboardContainerUiState(
                id,
                null,
                0,
                block.layoutPreset,
                block.effectiveFragmentType(),
                DashboardResponsiveResolver.resolve(block),
                responsiveLayout = block.effectiveResponsiveLayout(),
                cards =
                    items.mapNotNull {
                        cards[it.id]
                    },
                cardSize = size,
                collectionFlow = block.collectionFlow,
                roomDesign =
                    options.roomDesign.takeIf {
                        definition.source.kind in
                            listOf(DashboardDynamicSourceKind.Room, DashboardDynamicSourceKind.Rooms)
                    },
            )
        }

        fun section(
            id: String,
            title: String?,
            layout: DashboardResponsiveLayout,
            children: List<DashboardContainerUiState>,
            collapsible: Boolean = false,
            areaId: String? = null,
            summary: String? = null,
        ): DashboardContainerUiState {
            val block =
                DashboardContainerDefinition(
                    id = id,
                    title = title,
                    rank = 0,
                    blockType = DashboardBlockType.VerticalSection,
                    responsiveLayout = layout,
                    isCollapsible = collapsible,
                )
            return DashboardContainerUiState(
                id,
                title,
                0,
                block.layoutPreset,
                block.effectiveFragmentType(),
                DashboardResponsiveResolver.resolve(block),
                responsiveLayout = layout,
                cards = emptyList(),
                blockType = block.blockType,
                subtitle = summary,
                isCollapsible = collapsible,
                children = children,
                roomAreaId = areaId,
                dynamicOwnerBlockId = if (areaId != null) structure.blockId else null,
                roomDesign = areaId?.let { definition.roomOptions(it).roomDesign },
            )
        }
        val roomStates =
            structure.roomStructures.map { room ->
                val options = definition.roomOptions(room.areaId)
                val members = room.groups.flatMap { it.all }.distinctBy { it.id }
                val entities = members.mapNotNull { resolved[it.entityId] }
                val available = if (stale) emptyList() else entities.filter { it.available() }
                val summary = if (stale && members.isNotEmpty()) "Unavailable" else dynamicSummary(entities)
                val lights = entities.filter { domain(it.state.entityId) == "light" }
                val activeLightCount =
                    if (stale || lights.isEmpty() ||
                        lights.any { !it.available() || it.state.state !in listOf("on", "off") }
                    ) {
                        null
                    } else {
                        lights.count { it.state.state == "on" }
                    }
                val temperatureSensor =
                    available.firstOrNull {
                        it.state.attributes.text("device_class") == "temperature" &&
                            it.state.state
                                .toDoubleOrNull()
                                ?.isFinite() == true
                    }
                val climate =
                    available.firstOrNull {
                        domain(it.state.entityId) == "climate" &&
                            it.state.attributes
                                .number("current_temperature")
                                ?.isFinite() == true
                    }
                val temperature =
                    temperatureSensor?.let { it.state.state + (it.state.attributes.text("unit_of_measurement") ?: "°") }
                        ?: climate?.let {
                            it.state.attributes
                                .number("current_temperature")
                                .toString() +
                                (it.state.attributes.text("temperature_unit") ?: "°")
                        }
                val alert =
                    listOf("smoke", "gas", "moisture", "safety")
                        .firstNotNullOfOrNull { deviceClass ->
                            available.firstOrNull {
                                domain(it.state.entityId) == "binary_sensor" && it.state.state == "on" &&
                                    it.state.attributes.text("device_class") == deviceClass
                            }
                        }?.let {
                            when (it.state.attributes.text("device_class")) {
                                "smoke" -> "Smoke detected"
                                "gas" -> "Gas detected"
                                "moisture" -> "Leak detected"
                                else -> "Safety alert"
                            }
                        }
                val visibleGroups = room.groups.filter { it.visible.isNotEmpty() }
                DashboardDynamicRoomUiState(
                    room.id,
                    room.areaId,
                    room.title,
                    summary,
                    options,
                    section(
                        room.id,
                        room.title,
                        dynamicLayout(DashboardDynamicLayout.List),
                        visibleGroups.map { group ->
                            container(
                                group.id,
                                group.visible,
                                options,
                            ).copy(title = group.title.takeIf { it.isNotBlank() })
                        },
                        options.collapsible,
                        room.areaId,
                        summary,
                    ),
                    icon = areas.firstOrNull { it.id == room.areaId }?.icon,
                    temperature = temperature,
                    activeLightCount = activeLightCount,
                    alert = alert,
                    unavailableCount = if (stale) members.size else members.size - available.size,
                )
            }
        val allEntities = structure.items.mapNotNull { resolved[it.entityId] }
        return DashboardDynamicBlockUiState(
            structure.blockId,
            definition,
            structure.title,
            dynamicSummary(allEntities),
            definition.source.areaId,
            structure.groups.map { group ->
                DashboardDynamicGroupUiState(
                    group.id,
                    group.title,
                    group.areaId,
                    dynamicSummary(group.all.mapNotNull { resolved[it.entityId] }),
                    container(group.id, group.visible, definition.roomOptions(group.areaId.orEmpty())),
                    container("${group.id}:all", group.all, definition.roomOptions(group.areaId.orEmpty())),
                    group.all.size,
                )
            },
            structure.entities,
            structure.rooms,
            structure.items.size,
            definition.aggregateActions && definition.source.kind == DashboardDynamicSourceKind.Category &&
                definition.source.domain == "light" &&
                !stale &&
                allEntities.any { it.available() && it.state.state == "on" },
            stale,
            roomStates,
            if (definition.source.kind == DashboardDynamicSourceKind.Rooms) {
                section(
                    "dynamic-rooms:${structure.blockId}",
                    null,
                    definition.resolvedRoomLayout(),
                    roomStates.map { it.section },
                )
            } else {
                null
            },
        )
    }

    private data class CacheKey(
        val revision: Long,
        val definition: DashboardDynamicBlockDefinition,
    )
}

internal fun dynamicDomainTitle(domain: String): String =
    when (domain) {
        "favorites" -> "Favorites"
        "diagnostics" -> "Diagnostics"
        "light" -> "Lights"
        "switch", "input_boolean" -> "Switches"
        "climate" -> "Climate"
        "cover" -> "Covers"
        "lock" -> "Locks"
        "fan" -> "Fans"
        "media_player" -> "Media"
        "vacuum" -> "Vacuums"
        "camera" -> "Cameras"
        "sensor" -> "Sensors"
        "binary_sensor" -> "Status"
        else -> domain.replace('_', ' ').replaceFirstChar { it.uppercase() }
    }

internal fun dynamicSummary(entities: List<ResolvedEntity>): String {
    if (entities.isEmpty()) return "No devices assigned"
    val available = entities.filter { it.available() }
    val parts = mutableListOf<String>()
    val lights = available.filter { domain(it.state.entityId) == "light" }
    if (lights.isNotEmpty()) {
        val on = lights.count { it.state.state == "on" }
        val allLights = entities.filter { domain(it.state.entityId) == "light" }
        val allLightsKnown = allLights.all { it.available() && it.state.state in listOf("on", "off") }
        val count = "$on ${if (on == 1) "light" else "lights"} on"
        parts +=
            when {
                allLightsKnown && on == 0 -> "All lights off"
                allLightsKnown -> count
                on > 0 -> "At least $count"
                else -> "Lights unavailable"
            }
    }
    available
        .firstOrNull {
            it.state.attributes.text("device_class") == "temperature" &&
                it.state.state
                    .toDoubleOrNull()
                    ?.isFinite() == true
        }?.let {
            parts += it.state.state + (it.state.attributes.text("unit_of_measurement") ?: "°")
        }
    available
        .firstOrNull {
            it.state.attributes.text("device_class") == "humidity" &&
                it.state.state
                    .toDoubleOrNull()
                    ?.isFinite() == true
        }?.let {
            parts += "${it.state.state}% humidity"
        }
    if (available.any { domain(it.state.entityId) == "media_player" && it.state.state == "playing" }) {
        parts +=
            "Media playing"
    }
    val unavailableCount = entities.size - available.size
    if (unavailableCount > 0) parts += "$unavailableCount unavailable"
    return (parts + "${entities.size} ${if (entities.size == 1) "entity" else "entities"}").joinToString(" · ")
}
