package pl.onegeekypal.homepurser.dashboard

import pl.onegeekypal.homepurser.homeassistant.dataModels.AreaInfo

/**
 * Builds the Home, Room, Category and custom pages from live Home Assistant state and the
 * user's [HomeLayout]. Pure and deterministic: the same inputs always give the same page.
 *
 * Runs on every state change, so work stays linear in the number of entities.
 */
internal class DashboardPagesComposer(
    private val factory: DashboardEntityCardFactory,
    private val resolver: DashboardEntityResolver,
) {
    private val projector = DashboardCardProjector(factory)

    /** Items behind the widgets of the last composed page, so commands can find them. */
    var items: List<DashboardItem> = emptyList()
        private set

    data class Input(
        val resolved: Map<String, ResolvedEntity>,
        val areas: List<AreaInfo>,
        val layout: HomeLayout,
        val route: DashboardRoute,
        val actions: Map<String, CardActionState>,
        val isEditing: Boolean,
        val canUndo: Boolean,
        val isLoading: Boolean,
        /** Loaded 24-hour histories by entity ID, for widgets that draw them. */
        val histories: Map<String, WidgetHistory> = emptyMap(),
    )

    fun compose(input: Input): DashboardPageUiState {
        val entities = eligibleEntities(input.resolved)
        // Anything the user placed (pins, custom sections, added devices, room buttons) resolves
        // against every device the Add sheet can offer, not only the ones generated pages pick.
        val byIdentity = HashMap<String, ResolvedEntity>(input.resolved.size * 2)
        val byEntityId = HashMap<String, ResolvedEntity>(input.resolved.size * 2)
        input.resolved.values.forEach {
            if (it.discoverable() && factory.canRender(it.state.entityId)) {
                byIdentity[it.dynamicIdentity()] = it
                byEntityId[it.state.entityId] = it
            }
        }
        val areaById = input.areas.associateBy { it.id }
        val roomEntities =
            entities
                .filter {
                    it.area != null &&
                        areaById.containsKey(
                            it.area.id,
                        )
                }.groupBy { it.area!!.id }
        val context = Context(input, entities, byIdentity, byEntityId, areaById, roomEntities)
        val sections = mutableListOf<PendingSection>()
        var title = "Home"
        var missing = false
        when (input.route.kind) {
            DashboardRouteKind.Home -> {
                sections += favouritesSection(context)
            }

            DashboardRouteKind.Room -> {
                val area = input.route.id?.let(areaById::get)
                if (area == null) {
                    missing = true
                } else {
                    title = area.name
                    sections += roomSection(context, area)
                }
            }

            DashboardRouteKind.Category -> {
                val category = DashboardCategory.entries.firstOrNull { it.name == input.route.id }
                if (category == null) {
                    missing = true
                } else {
                    title = category.title
                    sections += categorySections(context, category)
                }
            }

            DashboardRouteKind.Custom -> {
                val dashboard = input.layout.dashboards.firstOrNull { it.id == input.route.id }
                if (dashboard == null) {
                    missing = true
                } else {
                    title = dashboard.name
                    sections += dashboard.sections.map { section -> customSection(context, dashboard, section) }
                }
            }
        }
        val home = input.route.kind == DashboardRouteKind.Home
        val roomPlans = if (home) roomPlans(context) else emptyList()
        // Project every widget's card in one pass so the projector cache stays per page.
        items =
            sections.flatMap { section -> section.widgets.map { it.item } } +
            roomPlans.flatMap { plan -> plan.buttons.mapNotNull { it.widget?.item } }
        val cards = projector.project(items, input.resolved, input.actions).associateBy { it.itemId }
        val pinned = homeIdentities(context)
        val sectionStates =
            sections.map { section ->
                DashboardPageSectionUiState(
                    id = section.id,
                    title = section.title,
                    subtitle = section.subtitle,
                    widgets =
                        section.widgets.mapNotNull { widget ->
                            val card = cards[widget.item.id] ?: return@mapNotNull null
                            widgetState(widget, card, pinned, input.histories)
                        },
                    bulkAction = section.bulkAction,
                    isUserSection = section.isUserSection,
                )
            }
        val roomStates = roomPlans.map { roomState(it, cards, pinned, input.histories) }
        return DashboardPageUiState(
            route = input.route,
            title = title,
            chips = if (home) chips(context) else roomChips(context),
            attention = if (home) attention(context) else emptyList(),
            scenes = if (home) scenes(context) else emptyList(),
            sections = sectionStates,
            rooms = roomStates.filterNot { it.second }.map { it.first },
            hiddenRooms = roomStates.filter { it.second }.map { it.first },
            navigation = navigation(context),
            isEditing = input.isEditing,
            canUndo = input.canUndo,
            isLoading = input.isLoading,
            isMissing = missing,
        )
    }

    private fun widgetState(
        widget: PendingWidget,
        card: DashboardCard,
        pinned: Set<String>,
        histories: Map<String, WidgetHistory>,
    ): DashboardWidgetUiState {
        val spec = WidgetSpecs.spec(card)
        val size =
            WidgetSpecs.fit(
                card,
                widget.requestedSize ?: if (widget.generated) WidgetSpecs.generatedPageDefault(card) else null,
            )
        val content = WidgetSpecs.content(card, size)
        return DashboardWidgetUiState(
            id = widget.identity,
            card = card,
            size = size,
            supportedSizes = spec.supportedSizes,
            isOnHome = widget.identity in pinned,
            roomName = widget.roomName,
            content = content,
            history = if (content.needsHistory) histories[card.entityId] else null,
        )
    }

    // MARK: - Eligibility

    private class Context(
        val input: Input,
        val entities: List<ResolvedEntity>,
        val byIdentity: Map<String, ResolvedEntity>,
        val byEntityId: Map<String, ResolvedEntity>,
        val areaById: Map<String, AreaInfo>,
        val roomEntities: Map<String, List<ResolvedEntity>>,
    ) {
        fun resolve(
            identity: String,
            entityId: String,
        ): ResolvedEntity? = byIdentity[identity] ?: byEntityId[entityId]
    }

    private class PendingWidget(
        val identity: String,
        val item: DashboardItem,
        val requestedSize: WidgetSize?,
        /** Generated Room and Category pages show readings Wide by default. */
        val generated: Boolean = false,
        val roomName: String? = null,
    )

    private class PendingSection(
        val id: String,
        val title: String?,
        val subtitle: String?,
        val widgets: List<PendingWidget>,
        val bulkAction: DashboardBulkActionUiState? = null,
        val isUserSection: Boolean = false,
    )

    /** A room's own lights, as its room card counts them. */
    fun roomLights(
        resolved: Map<String, ResolvedEntity>,
        areaId: String,
    ): List<ResolvedEntity> =
        eligibleEntities(resolved).filter { it.area?.id == areaId && domain(it.state.entityId) == "light" }

    /** Devices worth a widget: renderable, not hidden or disabled, not diagnostic. */
    private fun eligibleEntities(resolved: Map<String, ResolvedEntity>): List<ResolvedEntity> =
        resolved.values
            .filter { entity ->
                entity.discoverable() && !entity.advanced() && factory.canRender(entity.state.entityId) &&
                    DashboardEntityRelevancePolicy.classify(entity).let {
                        it == DashboardEntityRelevance.Primary ||
                            (it == DashboardEntityRelevance.Secondary && entity.isUsefulReading())
                    }
            }.sortedWith(compareBy({ kindOrder(it) }, { displayName(it, null) }))

    private fun ResolvedEntity.isUsefulReading(): Boolean {
        val deviceClass = state.attributes.text("device_class")
        return when (domain(state.entityId)) {
            "sensor" -> {
                deviceClass in
                    setOf("temperature", "humidity", "illuminance", "power", "carbon_dioxide", "pm25")
            }

            "binary_sensor" -> {
                deviceClass in
                    setOf("door", "window", "garage_door", "opening", "motion", "occupancy", "presence")
            }

            else -> {
                false
            }
        }
    }

    private fun kindOrder(entity: ResolvedEntity): Int =
        when (domain(entity.state.entityId)) {
            "light" -> 0
            "climate" -> 1
            "cover" -> 2
            "switch", "input_boolean", "fan" -> 3
            "lock" -> 4
            "binary_sensor" -> 5
            else -> 6
        }

    /** Friendly name without a leading room name: "Living Room Pendant" reads "Pendant" in its room. */
    private fun displayName(
        entity: ResolvedEntity,
        roomName: String?,
    ): String {
        val name = resolver.title(entity, null)
        val room = roomName ?: return name
        if (name.length > room.length + 1 && name.startsWith(room, ignoreCase = true)) {
            return name.substring(room.length).trimStart(' ', '-', '·', ':').replaceFirstChar { it.uppercase() }
        }
        return name
    }

    private fun widget(
        routeKey: String,
        entity: ResolvedEntity,
        roomName: String?,
        requestedSize: WidgetSize?,
        generated: Boolean = false,
    ): PendingWidget {
        val identity = entity.dynamicIdentity()
        val entityId = entity.state.entityId
        // The room is always visible (page title or room line), so it is never repeated in the name.
        val title = displayName(entity, roomName ?: entity.area?.name)
        return PendingWidget(
            identity = identity,
            item =
                DashboardItem(
                    id = "page:$routeKey:$identity",
                    entityId = entityId,
                    variant = factory.richestVariant(entityId, entity),
                    rank = 0,
                    options = CardOptions(titleOverride = title),
                ),
            requestedSize = requestedSize,
            generated = generated,
            // Off its room page, a widget says which room it is in ("Mirror light · Bathroom").
            roomName = entity.area?.name?.takeIf { roomName == null },
        )
    }

    // MARK: - Sections

    private fun favouritesSection(context: Context): PendingSection {
        val pinned = context.input.layout.favourites
        val widgets =
            if (pinned != null) {
                pinned.mapNotNull { pin ->
                    context.resolve(pin.identity, pin.entityId)?.let { widget("home", it, null, pin.size) }
                }
            } else {
                suggestedFavourites(context).map { widget("home", it, null, null) }
            }
        return PendingSection("favourites", "Favourites", null, widgets)
    }

    /**
     * Until the user arranges Home: the first light of each room, the first thermostat and the
     * first lock. Deterministic, so the suggestion never shuffles between launches.
     */
    private fun suggestedFavourites(context: Context): List<ResolvedEntity> {
        val result = mutableListOf<ResolvedEntity>()
        context.entities.firstOrNull { domain(it.state.entityId) == "climate" }?.let(result::add)
        context.roomEntities.entries
            .sortedBy { context.areaById[it.key]?.name }
            .mapNotNullTo(result) { (_, entities) -> entities.firstOrNull { domain(it.state.entityId) == "light" } }
        context.entities.firstOrNull { domain(it.state.entityId) == "lock" }?.let(result::add)
        return result.distinct().take(8)
    }

    private fun roomSection(
        context: Context,
        area: AreaInfo,
    ): PendingSection {
        val overrides = context.input.layout.rooms[area.id] ?: PageOverrides()
        val members = withAdded(context, context.roomEntities[area.id].orEmpty(), overrides) { true }
        val widgets =
            applyOverrides(members, overrides).map { entity ->
                widget(
                    "room:${area.id}",
                    entity,
                    area.name,
                    overrides.sizes[entity.dynamicIdentity()],
                    generated = true,
                )
            }
        // The room's own lights, hidden ones included; not lights added from other rooms.
        val lights = context.roomEntities[area.id].orEmpty().filter { domain(it.state.entityId) == "light" }
        return PendingSection(
            id = "room:${area.id}",
            title = null,
            subtitle = null,
            widgets = widgets,
            bulkAction = lightsOffAction(lights),
        )
    }

    /**
     * One grid for the whole category, ordered by room. Each widget names its room, so the page
     * stays dense instead of one sparse section per room.
     */
    private fun categorySections(
        context: Context,
        category: DashboardCategory,
    ): List<PendingSection> {
        val overrides = context.input.layout.categories[category] ?: PageOverrides()
        val members =
            context.entities
                .filter { category.includes(it) }
                .withIndex()
                .sortedWith(
                    compareBy({
                        it.value.area
                            ?.id
                            ?.let(context.areaById::get)
                            ?.name ?: "\uffff"
                    }, { it.index }),
                ).map { it.value }
        val widgets =
            applyOverrides(withAdded(context, members, overrides) { category.includes(it) }, overrides).map { entity ->
                widget(
                    "category:${category.name}",
                    entity,
                    null,
                    overrides.sizes[entity.dynamicIdentity()],
                    generated = true,
                )
            }
        if (widgets.isEmpty()) return emptyList()
        return listOf(
            PendingSection(
                id = "category:${category.name}",
                title = null,
                subtitle = null,
                widgets = widgets,
                bulkAction = if (category == DashboardCategory.Lights) lightsOffAction(members) else null,
            ),
        )
    }

    private fun customSection(
        context: Context,
        dashboard: CustomDashboard,
        section: CustomSection,
    ): PendingSection =
        PendingSection(
            id = section.id,
            title = section.title,
            subtitle = null,
            widgets =
                section.widgets.mapNotNull { pin ->
                    context.resolve(pin.identity, pin.entityId)?.let {
                        widget("custom:${dashboard.id}:${section.id}", it, null, pin.size)
                    }
                },
            isUserSection = true,
        )

    /** Generated members plus devices the user added to the page, each once, added ones last. */
    private fun withAdded(
        context: Context,
        members: List<ResolvedEntity>,
        overrides: PageOverrides,
        accepts: (ResolvedEntity) -> Boolean,
    ): List<ResolvedEntity> {
        if (overrides.added.isEmpty()) return members
        val present = members.mapTo(HashSet()) { it.dynamicIdentity() }
        val added =
            overrides.added.mapNotNull { identity ->
                context.byIdentity[identity]?.takeIf { identity !in present && accepts(it) }
            }
        return members + added.distinct()
    }

    /**
     * Overrides on top of generated order: listed identities first in their saved order, the rest
     * in generated order. Hidden devices are left out; the Add sheet brings them back.
     */
    private fun applyOverrides(
        entities: List<ResolvedEntity>,
        overrides: PageOverrides,
    ): List<ResolvedEntity> {
        val position = overrides.order.withIndex().associate { (index, identity) -> identity to index }
        val hidden = overrides.hidden.toHashSet()
        return entities
            .withIndex()
            .filter { it.value.dynamicIdentity() !in hidden }
            .sortedWith(compareBy({ position[it.value.dynamicIdentity()] ?: Int.MAX_VALUE }, { it.index }))
            .map { it.value }
    }

    private fun lightsOffAction(lights: List<ResolvedEntity>): DashboardBulkActionUiState? {
        val on = lights.filter { domain(it.state.entityId) == "light" && it.state.state == "on" }
        if (on.isEmpty()) return null
        return DashboardBulkActionUiState(
            if (on.size ==
                1
            ) {
                "Turn off light"
            } else {
                "Turn off ${on.size} lights"
            },
            on.map { it.state.entityId },
            false,
        )
    }

    private fun homeIdentities(context: Context): Set<String> =
        context.input.layout.favourites
            ?.map { it.identity }
            ?.toSet()
            ?: suggestedFavourites(context).map { it.dynamicIdentity() }.toSet()

    // MARK: - Home summary

    private fun chips(context: Context): List<DashboardStatusChipUiState> = statusChips(context.entities)

    private fun roomChips(context: Context): List<DashboardStatusChipUiState> {
        if (context.input.route.kind != DashboardRouteKind.Room) return emptyList()
        return statusChips(context.roomEntities[context.input.route.id].orEmpty())
            .filter { it.category != DashboardCategory.Security || it.isActive }
    }

    private fun statusChips(entities: List<ResolvedEntity>): List<DashboardStatusChipUiState> =
        DashboardCategory.entries.mapNotNull { category ->
            val members = entities.filter { category.includes(it) && it.available() }
            if (members.isEmpty()) return@mapNotNull null
            when (category) {
                DashboardCategory.Lights -> {
                    val on = members.count { it.state.state == "on" }
                    DashboardStatusChipUiState(category, "Lights", if (on == 0) "All off" else "$on on", on > 0)
                }

                DashboardCategory.Climate -> {
                    // Indoor rooms only: an outdoor sensor would drag the home's average down.
                    val temperatures =
                        members.filter { it.area != null }.mapNotNull { entity ->
                            when (domain(entity.state.entityId)) {
                                "sensor" -> {
                                    entity.state.state.toDoubleOrNull()?.takeIf {
                                        entity.state.attributes.text("device_class") ==
                                            "temperature"
                                    }
                                }

                                "climate" -> {
                                    entity.state.attributes.number("current_temperature")
                                }

                                else -> {
                                    null
                                }
                            }
                        }
                    val active =
                        members.any {
                            domain(it.state.entityId) == "climate" &&
                                it.state.attributes.text("hvac_action") in setOf("heating", "cooling")
                        }
                    val average =
                        temperatures.takeIf { it.isNotEmpty() }?.average()?.let {
                            kotlin.math.round(it * 10) /
                                10
                        }
                    val value = average?.let { "${formatNumber(it)}°" } ?: if (active) "Running" else "Idle"
                    DashboardStatusChipUiState(category, "Climate", value, active, average)
                }

                DashboardCategory.Blinds -> {
                    val open = members.count { it.state.state in setOf("open", "opening") }
                    DashboardStatusChipUiState(category, "Blinds", if (open == 0) "Closed" else "$open open", open > 0)
                }

                DashboardCategory.Security -> {
                    val lockStates = members.filter { domain(it.state.entityId) == "lock" }.map { it.state.state }
                    val unlocked = lockStates.count { it != "locked" }
                    val open =
                        members.count {
                            domain(it.state.entityId) == "binary_sensor" && it.state.state == "on" &&
                                it.isOpening()
                        }
                    val value =
                        when {
                            unlocked > 0 && open > 0 -> "$unlocked unlocked · $open open"
                            unlocked > 0 -> "$unlocked unlocked"
                            open > 0 -> "$open open"
                            members.any { domain(it.state.entityId) == "lock" } -> "Locked"
                            else -> "All closed"
                        }
                    DashboardStatusChipUiState(
                        category,
                        "Security",
                        value,
                        unlocked > 0 || open > 0,
                        tone = securityChipTone(lockStates, open),
                    )
                }

                DashboardCategory.Switches -> {
                    val on = members.count { it.state.state == "on" }
                    DashboardStatusChipUiState(category, "Switches", if (on == 0) "All off" else "$on on", on > 0)
                }
            }
        }

    private fun attention(context: Context): List<DashboardOverviewIssue> {
        val issues = mutableListOf<DashboardOverviewIssue>()
        context.input.resolved.values.forEach { entity ->
            if (!entity.discoverable() || !entity.available()) return@forEach
            val deviceClass = entity.state.attributes.text("device_class")
            when (domain(entity.state.entityId)) {
                "binary_sensor" -> {
                    if (entity.state.state == "on") {
                        val category =
                            when (deviceClass) {
                                "smoke" -> DashboardAttentionCategory.Smoke
                                "gas" -> DashboardAttentionCategory.Gas
                                "moisture" -> DashboardAttentionCategory.Moisture
                                "safety" -> DashboardAttentionCategory.Safety
                                else -> null
                            }
                        category?.let {
                            issues +=
                                DashboardOverviewIssue(entity.state.entityId, resolver.title(entity, null), it)
                        }
                    }
                }

                "sensor" -> {
                    if (deviceClass == "battery" &&
                        (entity.state.state.toDoubleOrNull() ?: 100.0) < LOW_BATTERY_PERCENT
                    ) {
                        issues +=
                            DashboardOverviewIssue(
                                entity.state.entityId,
                                resolver.title(entity, null),
                                DashboardAttentionCategory.LowBattery,
                            )
                    }
                }
            }
        }
        // Safety first, then batteries; stable by name within each.
        return issues.sortedWith(compareBy({ it.category == DashboardAttentionCategory.LowBattery }, { it.title }))
    }

    private fun scenes(context: Context): List<DashboardSceneUiState> {
        val all =
            context.input.resolved.values
                .filter { it.discoverable() && domain(it.state.entityId) in setOf("scene", "script") }
                .associateBy { it.dynamicIdentity() }
        val chosen =
            context.input.layout.scenes
                ?.mapNotNull(all::get)
                ?: all.values
                    .filter {
                        domain(it.state.entityId) == "scene"
                    }.sortedBy { resolver.title(it, null) }
                    .take(DEFAULT_SCENE_COUNT)
        return chosen.map {
            val action = context.input.actions[sceneActionKey(it.dynamicIdentity())]
            DashboardSceneUiState(
                identity = it.dynamicIdentity(),
                entityId = it.state.entityId,
                title = resolver.title(it, null),
                isScript = domain(it.state.entityId) == "script",
                isAvailable = it.state.state != "unavailable",
                isPending = action?.status == CardActionStatus.Pending,
                error = action?.message?.takeIf { action.status == CardActionStatus.Failed },
            )
        }
    }

    private class RoomButtonPlan(
        val id: String,
        val isRoomLights: Boolean,
        val widget: PendingWidget?,
    )

    private class RoomPlan(
        val areaId: String,
        val title: String,
        val members: List<ResolvedEntity>,
        val options: RoomCardOptions,
        val isHidden: Boolean,
        val buttons: List<RoomButtonPlan>,
        val alert: String?,
    )

    /** Every room with devices, in the user's order, then alphabetically. */
    private fun orderedRooms(context: Context): List<Pair<AreaInfo, List<ResolvedEntity>>> {
        val order =
            context.input.layout.roomOrder
                .withIndex()
                .associate { (index, id) -> id to index }
        return context.roomEntities.entries
            .filter { it.value.isNotEmpty() }
            .mapNotNull { (areaId, members) -> context.areaById[areaId]?.let { it to members } }
            .sortedWith(compareBy({ order[it.first.id] ?: Int.MAX_VALUE }, { it.first.name }))
    }

    private fun roomPlans(context: Context): List<RoomPlan> {
        val hidden =
            context.input.layout.hiddenRooms
                .toHashSet()
        // One pass for every room's safety alert, instead of a scan per room.
        val alerts = HashMap<String, String>()
        context.input.resolved.values.forEach { entity ->
            val areaId = entity.area?.id ?: return@forEach
            if (areaId !in alerts && domain(entity.state.entityId) == "binary_sensor" && entity.state.state == "on" &&
                entity.state.attributes.text("device_class") in setOf("smoke", "gas", "moisture", "safety")
            ) {
                alerts[areaId] = resolver.title(entity, null)
            }
        }
        return orderedRooms(context).map { (area, members) ->
            val options = context.input.layout.roomCards[area.id] ?: RoomCardOptions()
            val hasLights = members.any { domain(it.state.entityId) == "light" }
            val buttons =
                (options.quickButtons ?: listOf(ROOM_LIGHTS_BUTTON))
                    .mapNotNull { id ->
                        if (id == ROOM_LIGHTS_BUTTON) {
                            RoomButtonPlan(id, true, null).takeIf { hasLights }
                        } else {
                            context.byIdentity[id]?.let { entity ->
                                RoomButtonPlan(
                                    id,
                                    false,
                                    widget("roomcard:${area.id}", entity, area.name, WidgetSize.Mini),
                                )
                            }
                        }
                    }.take(MAX_ROOM_BUTTONS)
            RoomPlan(area.id, area.name, members, options, area.id in hidden, buttons, alerts[area.id])
        }
    }

    /** A room card's state; the flag says whether the room is hidden from Home. */
    private fun roomState(
        plan: RoomPlan,
        cards: Map<String, DashboardCard>,
        pinned: Set<String>,
        histories: Map<String, WidgetHistory>,
    ): Pair<DashboardRoomUiState, Boolean> {
        val members = plan.members
        val options = plan.options
        val lights = members.filter { domain(it.state.entityId) == "light" }

        fun chosen(identity: String?) = identity?.let { id -> members.firstOrNull { it.dynamicIdentity() == id } }

        fun reading(
            deviceClass: String,
            climateAttribute: String,
        ): Double? =
            members.firstNotNullOfOrNull { entity ->
                entity.state.state.toDoubleOrNull()?.takeIf {
                    domain(entity.state.entityId) == "sensor" &&
                        entity.state.attributes.text("device_class") == deviceClass
                }
            } ?: members.firstNotNullOfOrNull { entity ->
                entity.state.attributes
                    .number(climateAttribute)
                    ?.takeIf { domain(entity.state.entityId) == "climate" }
            }
        val temperature =
            chosen(options.temperatureSensor)?.state?.state?.toDoubleOrNull()
                ?: reading("temperature", "current_temperature")
        val humidity =
            chosen(options.humiditySensor)?.state?.state?.toDoubleOrNull()
                ?: reading("humidity", "current_humidity")
        val area = members.firstNotNullOfOrNull { it.area }
        val state =
            DashboardRoomUiState(
                areaId = plan.areaId,
                title = plan.title,
                icon = options.icon ?: area?.icon,
                temperature = temperature,
                activeLightCount = lights.count { it.state.state == "on" },
                lightCount = lights.size,
                deviceCount = members.size,
                alert = plan.alert,
                size = options.size?.takeIf { it in ROOM_CARD_SIZES } ?: WidgetSize.Large,
                accent = options.accent,
                humidity = humidity,
                openCount =
                    members.count {
                        domain(it.state.entityId) == "binary_sensor" && it.state.state == "on" && it.isOpening()
                    },
                buttons =
                    plan.buttons.mapNotNull { button ->
                        val widget = button.widget
                        if (widget == null) {
                            DashboardRoomButtonUiState(button.id, true)
                        } else {
                            val card = cards[widget.item.id] ?: return@mapNotNull null
                            DashboardRoomButtonUiState(button.id, false, widgetState(widget, card, pinned, histories))
                        }
                    },
            )
        return state to plan.isHidden
    }

    private fun navigation(context: Context): List<DashboardNavigationEntryUiState> {
        val entries = mutableListOf(DashboardNavigationEntryUiState(DashboardRoute.home, "Home", "house"))
        // Hidden rooms leave Home but stay reachable from the title menu.
        orderedRooms(context).forEach { (area, _) ->
            val icon =
                context.input.layout.roomCards[area.id]
                    ?.icon ?: area.icon
            entries += DashboardNavigationEntryUiState(DashboardRoute.room(area.id), area.name, icon)
        }
        DashboardCategory.entries
            .filter { category -> context.entities.any { category.includes(it) } }
            .forEach { entries += DashboardNavigationEntryUiState(DashboardRoute.category(it), it.title, null) }
        context.input.layout.dashboards.forEach {
            entries += DashboardNavigationEntryUiState(DashboardRoute.custom(it.id), it.name, it.icon)
        }
        return entries
    }

    private fun formatNumber(value: Double): String {
        val rounded = kotlin.math.round(value * 10) / 10
        return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
    }

    companion object {
        const val LOW_BATTERY_PERCENT = 20.0
        const val DEFAULT_SCENE_COUNT = 6
        const val MAX_ROOM_BUTTONS = 4
        val ROOM_CARD_SIZES = listOf(WidgetSize.Small, WidgetSize.Wide, WidgetSize.Large)
    }
}

val DashboardCategory.title: String
    get() =
        when (this) {
            DashboardCategory.Lights -> "Lights"
            DashboardCategory.Climate -> "Climate"
            DashboardCategory.Blinds -> "Blinds"
            DashboardCategory.Security -> "Security"
            DashboardCategory.Switches -> "Switches"
        }

internal fun DashboardCategory.includes(entity: ResolvedEntity): Boolean {
    val domain = domain(entity.state.entityId)
    val deviceClass = entity.state.attributes.text("device_class")
    return when (this) {
        DashboardCategory.Lights -> {
            domain == "light"
        }

        DashboardCategory.Climate -> {
            domain == "climate" ||
                (domain == "sensor" && deviceClass in setOf("temperature", "humidity"))
        }

        DashboardCategory.Blinds -> {
            domain == "cover"
        }

        DashboardCategory.Security -> {
            domain == "lock" || (domain == "binary_sensor" && entity.isOpening())
        }

        DashboardCategory.Switches -> {
            domain in setOf("switch", "input_boolean", "fan")
        }
    }
}

private fun ResolvedEntity.isOpening(): Boolean =
    state.attributes.text("device_class") in setOf("door", "window", "garage_door", "opening")
