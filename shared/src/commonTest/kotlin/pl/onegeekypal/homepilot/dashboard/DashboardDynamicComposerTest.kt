package pl.onegeekypal.homepilot.dashboard

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import pl.onegeekypal.homepilot.homeassistant.dataModels.AreaInfo
import pl.onegeekypal.homepilot.homeassistant.dataModels.DeviceRegistryEntry
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityRegistryEntry
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class DashboardDynamicComposerTest {
    private val resolver = DashboardEntityResolver()
    private val factory = DashboardEntityCardFactory(resolver)
    private val composer = DashboardDynamicComposer(factory, resolver)
    private val living = AreaInfo("living", "Living Room")
    private val kitchen = AreaInfo("kitchen", "Kitchen")
    private val areas = listOf(living, kitchen)
    private val room =
        DashboardDynamicBlockDefinition(DashboardDynamicSource(DashboardDynamicSourceKind.Room, living.id))

    private fun entity(
        id: String,
        uniqueId: String = id,
        area: AreaInfo = living,
        state: String = "off",
        category: String? = null,
    ): ResolvedEntity =
        ResolvedEntity(
            EntityState(id, state, JsonObject(emptyMap())),
            EntityRegistryEntry(
                id,
                uniqueId,
                "test",
                configEntryId = "integration",
                deviceId = "device",
                entityCategory = category,
            ),
            DeviceRegistryEntry("device", areaId = area.id),
            area,
        )

    @Test
    fun changingRoomDesignPreservesConfigurationAndReusesMembership() {
        val light = entity("light.ceiling")
        composer.update(mapOf(light.state.entityId to light), areas, false)
        val configured =
            DashboardDynamicBlockDefinition(
                DashboardDynamicSource(DashboardDynamicSourceKind.Rooms),
                DashboardDynamicPresentation.ExpandedRooms,
            ).withDeviceLayout(DashboardDynamicLayout.List)
                .withRoomsCollapsible(true)
                .withFavorite("light.ceiling", true)
                .withRoomOrder(listOf(kitchen.id, living.id))
                .withRoomDesignOverride(kitchen.id, DashboardRoomDesign.DeviceGrid)
        val before = composer.compose("rooms", configured)
        val changed = configured.withRoomDesign(DashboardRoomDesign.Ledger)
        val after = composer.compose("rooms", changed)
        assertSame(before.groups, after.groups)
        assertSame(before.roomStructures, after.roomStructures)
        assertEquals(configured.overrides, changed.overrides)
        assertEquals(configured.resolvedDeviceLayout(), changed.resolvedDeviceLayout())
        assertEquals(configured.resolvedRoomLayout(), changed.resolvedRoomLayout())
        assertEquals(DashboardRoomDesign.Ledger, changed.roomOptions(living.id).roomDesign)
        assertEquals(DashboardRoomDesign.DeviceGrid, changed.roomOptions(kitchen.id).roomDesign)
        assertEquals(
            DashboardRoomDesign.Ledger,
            changed.resetRoomOptions(kitchen.id).roomOptions(kitchen.id).roomDesign,
        )
        val resolved = mapOf(light.state.entityId to light)
        val cards = DashboardCardProjector(factory).project(after.items, resolved, emptyMap()).associateBy { it.itemId }
        val state = composer.present(after, cards, resolved, false, DashboardCardSize.Small)
        assertEquals(
            DashboardRoomDesign.Ledger,
            state.roomCompositions
                .first { it.areaId == living.id }
                .section.roomDesign,
        )
        assertEquals(
            DashboardRoomDesign.DeviceGrid,
            state.roomCompositions
                .first {
                    it.areaId == kitchen.id
                }.section.roomDesign,
        )
    }

    @Test
    fun roomDesignDefaultsKeepLegacyPanelsAndRoundTripOverrides() {
        val legacy =
            """{"schemaVersion":15,"instances":{"server":{"activeDashboardId":"dashboard","dashboards":[{"id":"dashboard","name":"Home","rank":0,"containers":[{"id":"rooms","rank":0,"dynamicDefinition":{"source":{"kind":"Rooms"},"presentation":"ExpandedRooms","deviceLayout":{"phone":{"flow":"Stack","itemsAcross":1}}}}]}]}}}"""
        val document = Json.decodeFromString<DashboardStoreDocument>(legacy)
        val definition =
            document.instances
                .getValue(
                    "server",
                ).dashboards
                .single()
                .containers
                .single { it.id == "rooms" }
                .dynamicDefinition!!
        assertEquals(DashboardRoomDesign.Panels, definition.roomDesign)
        assertEquals(DashboardLayoutFlow.Stack, definition.resolvedDeviceLayout().phone.flow)
        assertEquals(DASHBOARD_SCHEMA_VERSION, document.schemaVersion)
        val configured =
            definition
                .withRoomDesign(DashboardRoomDesign.Ledger)
                .withRoomDesignOverride(kitchen.id, DashboardRoomDesign.DeviceGrid)
        assertEquals(
            configured,
            Json.decodeFromString<DashboardDynamicBlockDefinition>(Json.encodeToString(configured)),
        )
    }

    @Test
    fun roomSummariesClarifyInventoryAndDoNotClaimUnavailableLightsAreOff() {
        assertEquals("No devices assigned", dynamicSummary(emptyList()))
        assertEquals("All lights off · 1 entity", dynamicSummary(listOf(entity("light.ceiling"))))
        assertEquals("1 light on · 1 entity", dynamicSummary(listOf(entity("light.ceiling", state = "on"))))
        val summary = dynamicSummary(listOf(entity("light.ceiling"), entity("light.lamp", state = "unavailable")))
        assertFalse(summary.contains("All lights off"))
        assertTrue(summary.contains("1 unavailable"))
        assertTrue(summary.endsWith("2 entities"))
    }

    @Test
    fun roomControlsLimitActionableCardsFavorFavoritesAndKeepFullDetails() {
        val entities = (1..6).map { entity("light.$it") } + entity("sensor.reading")
        composer.update(entities.associateBy { it.state.entityId }, areas, false)
        val definition =
            DashboardDynamicBlockDefinition(
                DashboardDynamicSource(DashboardDynamicSourceKind.Rooms),
                DashboardDynamicPresentation.RoomControls,
                roomPresentation = DashboardDynamicPresentation.Detailed,
            ).withFavorite("light.6", true)
        val structure = composer.compose("controls", definition)
        val controlGroup =
            structure.roomStructures
                .single { it.areaId == living.id }
                .groups
                .single()
        assertEquals(4, controlGroup.visible.size)
        assertEquals("light.6", controlGroup.visible.first().entityId)
        assertTrue(controlGroup.visible.all { it.variant !in listOf(CardVariant.Status, CardVariant.Value) })
        assertEquals(7, controlGroup.all.size)

        val twoLights = entities.take(2).associateBy { it.state.entityId }
        composer.update(twoLights, areas, false)
        val less =
            composer
                .compose("few", definition)
                .roomStructures
                .single { it.areaId == living.id }
                .groups
                .single()
        assertEquals(2, less.visible.size)
    }

    @Test
    fun expandedRoomsUseStableDomainBucketNamesAndOrder() {
        val values =
            listOf(entity("fan.ceiling"), entity("cover.blind"), entity("climate.room"), entity("light.ceiling"))
        composer.update(values.associateBy { it.state.entityId }, areas, false)
        val definition =
            DashboardDynamicBlockDefinition(
                DashboardDynamicSource(DashboardDynamicSourceKind.Rooms),
                DashboardDynamicPresentation.ExpandedRooms,
            )
        val resolved = values.associateBy { it.state.entityId }
        val structure = composer.compose("expanded", definition)
        val cards =
            DashboardCardProjector(
                factory,
            ).project(structure.items, resolved, emptyMap()).associateBy { it.itemId }
        val state = composer.present(structure, cards, resolved, false, DashboardCardSize.Small)
        assertEquals(
            listOf("Lights", "Climate", "Covers", "Other"),
            state.roomCompositions
                .single {
                    it.areaId ==
                        living.id
                }.section.children
                .map { it.title },
        )
    }

    @Test
    fun roomRuntimeNeverReportsUnknownLightsAsOffAndCountsOnlyAvailableAlerts() {
        val unknownLight = entity("light.unknown", state = "unknown")
        val unavailableLight = entity("light.unavailable", state = "unavailable")
        val alertOff =
            entity("binary_sensor.smoke_off", state = "off").copy(
                state =
                    EntityState(
                        "binary_sensor.smoke_off",
                        "off",
                        JsonObject(
                            mapOf("device_class" to kotlinx.serialization.json.JsonPrimitive("smoke")),
                        ),
                    ),
            )
        val alertUnavailable =
            entity("binary_sensor.gas_unavailable", state = "unavailable").copy(
                state =
                    EntityState(
                        "binary_sensor.gas_unavailable",
                        "unavailable",
                        JsonObject(
                            mapOf("device_class" to kotlinx.serialization.json.JsonPrimitive("gas")),
                        ),
                    ),
            )
        val members = listOf(unknownLight, unavailableLight, alertOff, alertUnavailable)
        composer.update(members.associateBy { it.state.entityId }, areas, false)
        val definition =
            DashboardDynamicBlockDefinition(
                DashboardDynamicSource(DashboardDynamicSourceKind.Rooms),
                DashboardDynamicPresentation.RoomSummaries,
            )

        fun roomState() =
            composer
                .present(
                    composer.compose("runtime", definition),
                    emptyMap(),
                    members.associateBy {
                        it.state.entityId
                    },
                    false,
                    DashboardCardSize.Small,
                ).roomCompositions
                .single {
                    it.areaId ==
                        living.id
                }
        assertNull(roomState().activeLightCount)
        assertNull(roomState().alert)
        // Unknown light, unavailable light, and unavailable gas sensor are unavailable; smoke-off remains available.
        assertEquals(3, roomState().unavailableCount)

        composer.update(mapOf(alertOff.state.entityId to alertOff), areas, false)
        val noLights =
            composer
                .present(
                    composer.compose("no-lights", definition),
                    emptyMap(),
                    mapOf(alertOff.state.entityId to alertOff),
                    false,
                    DashboardCardSize.Small,
                ).roomCompositions
                .single {
                    it.areaId ==
                        living.id
                }
        assertNull(noLights.activeLightCount)
    }

    @Test
    fun newRoomCollectionsDefaultToStackThenTwoAndThreeColumnWraps() {
        val layout = defaultDynamicRoomLayout()
        assertEquals(DashboardBreakpointLayout(DashboardLayoutFlow.Stack, 1), layout.phone)
        assertEquals(DashboardBreakpointOverride(DashboardLayoutFlow.Wrap, 2), layout.smallTablet)
        assertEquals(DashboardBreakpointOverride(DashboardLayoutFlow.Wrap, 3), layout.largeTablet)
    }

    @Test
    fun schemaSixteenRetainsRoomLayoutsAndSchemaSeventeenRoundTripsRoomControls() {
        val old =
            """{"schemaVersion":16,"instances":{"server":{"activeDashboardId":"dashboard","dashboards":[{"id":"dashboard","name":"Home","rank":0,"containers":[{"id":"rooms","rank":0,"dynamicDefinition":{"source":{"kind":"Rooms"},"presentation":"ExpandedRooms","roomLayout":{"phone":{"flow":"Stack","itemsAcross":1}}}}]}]}}}"""
        val decoded = Json.decodeFromString<DashboardStoreDocument>(old)
        val oldDefinition =
            decoded.instances
                .getValue(
                    "server",
                ).dashboards
                .single()
                .containers
                .single { it.id == "rooms" }
                .dynamicDefinition!!
        assertEquals(DashboardDynamicPresentation.ExpandedRooms, oldDefinition.presentation)
        assertEquals(DashboardLayoutFlow.Stack, oldDefinition.resolvedRoomLayout().phone.flow)
        assertEquals(16, decoded.migratedFromVersion)
        val controls = oldDefinition.copy(presentation = DashboardDynamicPresentation.RoomControls)
        val document =
            decoded.copy(
                schemaVersion = 17,
                instances =
                    decoded.instances.mapValues { (_, instance) ->
                        instance.copy(
                            dashboards =
                                instance.dashboards.map { dashboard ->
                                    dashboard.copy(
                                        containers =
                                            dashboard.containers.map {
                                                if (it.id == "rooms") it.copy(dynamicDefinition = controls) else it
                                            },
                                    )
                                },
                        )
                    },
            )
        val roundTrip = Json.decodeFromString<DashboardStoreDocument>(Json.encodeToString(document))
        assertEquals(DASHBOARD_SCHEMA_VERSION, roundTrip.schemaVersion)
        assertEquals(
            controls,
            roundTrip.instances
                .getValue("server")
                .dashboards
                .single()
                .containers
                .single { it.id == "rooms" }
                .dynamicDefinition,
        )
    }

    @Test
    fun ordinaryStateUpdatesReuseStructureWhileRegistryChangesDiscoverMembers() {
        val first = entity("light.ceiling")
        composer.update(mapOf(first.state.entityId to first), areas, false)
        val structure = composer.compose("block", room)
        val on = first.copy(state = first.state.copy(state = "on"))
        composer.update(mapOf(on.state.entityId to on), areas, false)
        assertSame(structure, composer.compose("block", room))
        val lamp = entity("light.lamp")
        composer.update(mapOf(on.state.entityId to on, lamp.state.entityId to lamp), areas, false)
        assertEquals(
            setOf("light.ceiling", "light.lamp"),
            composer
                .compose("block", room)
                .items
                .map { it.entityId }
                .toSet(),
        )
    }

    @Test
    fun favoritesHiddenAndVariantsSurviveRegistryRenameAndDiscovery() {
        val ceiling = entity("light.ceiling", "stable-ceiling")
        val lamp = entity("light.lamp", "stable-lamp")
        val definition =
            room
                .withFavorite(ceiling.dynamicIdentity(), true)
                .withHidden(lamp.dynamicIdentity(), true)
                .withEntityPresentation(ceiling.dynamicIdentity(), CardVariant.Thermostat)
        composer.update(mapOf(ceiling.state.entityId to ceiling, lamp.state.entityId to lamp), areas, false)
        val renamedCeiling = entity("light.main", "stable-ceiling")
        val renamedLamp = entity("light.floor", "stable-lamp")
        val added = entity("light.new")
        composer.update(listOf(renamedCeiling, renamedLamp, added).associateBy { it.state.entityId }, areas, false)
        val result = composer.compose("block", definition)
        assertTrue(result.entities.first { it.entityId == "light.main" }.favorite)
        assertTrue(result.entities.first { it.entityId == "light.floor" }.hidden)
        assertFalse(result.items.any { it.entityId == "light.floor" })
        assertFalse(result.entities.first { it.entityId == "light.new" }.favorite)
        assertEquals(CardVariant.Toggle, result.items.first { it.entityId == "light.main" }.variant)
        assertEquals(listOf(lamp.dynamicIdentity()), definition.overrides.hiddenEntities)
    }

    @Test
    fun diagnosticsStayInDetailsUnlessFavoritedAndHiddenAlwaysWins() {
        val control = entity("light.ceiling")
        val diagnostic = entity("sensor.diagnostic", category = "diagnostic")
        composer.update(listOf(control, diagnostic).associateBy { it.state.entityId }, areas, false)
        val result = composer.compose("block", room)
        assertEquals(listOf("light.ceiling"), result.groups.flatMap { it.visible }.map { it.entityId })
        assertTrue(result.items.any { it.entityId == "sensor.diagnostic" })
        val customized =
            room
                .withFavorite(
                    diagnostic.dynamicIdentity(),
                    true,
                ).withHidden(diagnostic.dynamicIdentity(), true)
        assertFalse(composer.compose("block", customized).items.any { it.entityId == "sensor.diagnostic" })
        assertTrue(
            composer
                .compose("block", customized.withHidden(diagnostic.dynamicIdentity(), false))
                .groups
                .flatMap {
                    it.visible
                }.any {
                    it.entityId ==
                        "sensor.diagnostic"
                },
        )
    }

    @Test
    fun roomSourcesUseEntityThenDeviceAreaAndIncludeEmptyRegistryAreas() {
        val state = EntityState("light.ceiling", "off", JsonObject(emptyMap()))
        val registry = EntityRegistryEntry(state.entityId, "stable", "test", areaId = kitchen.id, deviceId = "device")
        val resolved =
            resolver.resolve(
                listOf(state),
                listOf(registry),
                listOf(DeviceRegistryEntry("device", areaId = living.id)),
                areas,
            )
        composer.update(resolved, areas, false)
        assertTrue(composer.compose("room", room).items.isEmpty())
        val rooms =
            DashboardDynamicBlockDefinition(
                DashboardDynamicSource(DashboardDynamicSourceKind.Rooms),
                DashboardDynamicPresentation.RoomSummaries,
            )
        val result = composer.compose("rooms", rooms.withRoomOrder(listOf(kitchen.id, living.id)))
        assertEquals(listOf(kitchen.id, living.id), result.groups.map { it.areaId })
        assertTrue(
            result.groups
                .last()
                .all
                .isEmpty(),
        )
        assertEquals(
            listOf(kitchen.id),
            composer.compose("rooms", rooms.withRoomHidden(living.id, true)).groups.map {
                it.areaId
            },
        )
    }

    @Test
    fun initialRegistryLoadingDoesNotExposeEntitiesWithoutStableOverrides() {
        val entity = entity("light.hidden")
        val definition = room.withHidden(entity.dynamicIdentity(), true)
        composer.update(mapOf(entity.state.entityId to entity.copy(registry = null)), areas, true)
        assertTrue(composer.compose("block", definition).items.isEmpty())
        composer.update(mapOf(entity.state.entityId to entity), areas, false)
        assertTrue(composer.compose("block", definition).items.isEmpty())
    }

    @Test
    fun sourceChangeResetsOverridesAndPersistenceStoresIntentNotGeneratedCards() {
        val configured = room.withFavorite("stable", true).withHidden("other", true).canonicalized()
        assertTrue(
            configured
                .withSource(DashboardDynamicSourceKind.Room, kitchen.id)
                .overrides.favoriteEntities
                .isEmpty(),
        )
        val block = DashboardContainerDefinition("block", rank = 0, dynamicDefinition = configured)
        val document =
            DashboardStoreDocument(
                instances =
                    mapOf(
                        "server" to
                            InstanceDashboards(
                                "dashboard",
                                listOf(DashboardDefinition("dashboard", "Home", rank = 0, containers = listOf(block))),
                            ),
                    ),
            )
        val encoded = Json.encodeToString(document)
        assertFalse(encoded.contains("dynamic:block:"))
        assertEquals(document.instances, Json.decodeFromString<DashboardStoreDocument>(encoded).instances)
        val legacyBlock = block.copy(dynamicDefinition = null)
        val legacyDocument =
            document.copy(
                instances =
                    mapOf(
                        "server" to
                            InstanceDashboards(
                                "dashboard",
                                listOf(
                                    DashboardDefinition(
                                        "dashboard",
                                        "Home",
                                        rank = 0,
                                        containers = listOf(legacyBlock),
                                    ),
                                ),
                            ),
                    ),
            )
        val legacy =
            Json
                .encodeToString(
                    legacyDocument,
                ).replace("\"schemaVersion\":$DASHBOARD_SCHEMA_VERSION", "\"schemaVersion\":13")
        val migratedLegacy = Json.decodeFromString<DashboardStoreDocument>(legacy)
        assertEquals(
            legacyBlock.copy(rank = 3 * DASHBOARD_RANK_STEP),
            migratedLegacy.instances
                .getValue(
                    "server",
                ).dashboards
                .single()
                .containers
                .single { it.id == legacyBlock.id },
        )
    }

    @Test
    fun layoutsAndCollapseReuseMembershipAndRoomIdentityAcrossDiscovery() {
        val light = entity("light.ceiling")
        composer.update(mapOf(light.state.entityId to light), areas, false)
        val definition =
            DashboardDynamicBlockDefinition(
                DashboardDynamicSource(DashboardDynamicSourceKind.Rooms),
                DashboardDynamicPresentation.ExpandedRooms,
            )
        val before = composer.compose("rooms", definition)
        val changed =
            definition
                .withRoomLayout(DashboardDynamicLayout.HorizontalScroll)
                .withDeviceLayout(DashboardDynamicLayout.Grid)
                .withRoomsCollapsible(true)
        val after = composer.compose("rooms", changed)
        assertSame(before.groups, after.groups)
        assertSame(before.roomStructures, after.roomStructures)
        val resolved = mapOf(light.state.entityId to light)
        val cards = DashboardCardProjector(factory).project(after.items, resolved, emptyMap()).associateBy { it.itemId }
        val state = composer.present(after, cards, resolved, false, DashboardCardSize.Small)
        assertEquals(
            ContainerFlow.Horizontal,
            state.roomsContainer!!
                .responsiveLayouts.narrow.flow,
        )
        assertTrue(state.roomCompositions.all { it.section.isCollapsible })
        assertEquals(
            ContainerFlow.Wrap,
            state.roomCompositions
                .first {
                    it.areaId == living.id
                }.section.children
                .first()
                .responsiveLayouts.narrow.flow,
        )
        val ids = state.roomCompositions.associate { it.areaId to it.id }
        val lamp = entity("light.lamp")
        composer.update(
            listOf(light, lamp).associateBy { it.state.entityId },
            areas + AreaInfo("office", "Office"),
            false,
        )
        val discovered = composer.compose("rooms", changed)
        assertEquals(ids[living.id], discovered.roomStructures.first { it.areaId == living.id }.id)
        assertEquals(ids[kitchen.id], discovered.roomStructures.first { it.areaId == kitchen.id }.id)
        assertFalse(composer.compose("copy", changed).roomStructures.any { it.id in ids.values })
    }

    @Test
    fun perRoomOptionsInheritDefaultsUntilOverriddenAndReset() {
        val rooms =
            DashboardDynamicBlockDefinition(
                DashboardDynamicSource(DashboardDynamicSourceKind.Rooms),
                DashboardDynamicPresentation.ExpandedRooms,
            ).withRoomsCollapsible(true)
                .withDeviceLayout(DashboardDynamicLayout.Grid)
                .withRoomDeviceLayout(kitchen.id, DashboardDynamicLayout.List)
                .withRoomCollapsible(kitchen.id, false)
                .withRoomContentPresentation(kitchen.id, DashboardDynamicPresentation.Detailed)
        assertEquals(
            DashboardLayoutFlow.Stack,
            rooms
                .roomOptions(kitchen.id)
                .deviceLayout.phone.flow,
        )
        assertFalse(rooms.roomOptions(kitchen.id).collapsible)
        assertTrue(rooms.roomOptions(living.id).collapsible)
        assertEquals(
            DashboardLayoutFlow.Wrap,
            rooms
                .roomOptions(living.id)
                .deviceLayout.phone.flow,
        )
        assertEquals(rooms.roomOptions(living.id), rooms.resetRoomOptions(kitchen.id).roomOptions(kitchen.id))
    }

    @Test
    fun standardDoesNotTruncatePrimaryDevicesAndDetailedIncludesSecondaryNotDiagnostics() {
        val lights = (1..15).map { entity("light.$it") }
        val temperature = entity("sensor.temperature")
        val diagnostic = entity("sensor.diagnostic", category = "diagnostic")
        composer.update((lights + temperature + diagnostic).associateBy { it.state.entityId }, areas, false)
        assertEquals(15, composer.compose("block", room).groups.sumOf { it.visible.size })
        assertEquals(
            16,
            composer
                .compose(
                    "block",
                    room.withPresentation(DashboardDynamicPresentation.Detailed),
                ).groups
                .sumOf {
                    it.visible.size
                },
        )
        assertEquals(
            3,
            composer
                .compose(
                    "block",
                    room.withPresentation(DashboardDynamicPresentation.Compact),
                ).groups
                .sumOf {
                    it.visible.size
                },
        )
    }

    @Test
    fun rejectsCompetingHorizontalLayoutsIncludingPerRoomAndAncestorSections() {
        val rooms =
            DashboardDynamicBlockDefinition(
                DashboardDynamicSource(DashboardDynamicSourceKind.Rooms),
                DashboardDynamicPresentation.ExpandedRooms,
            ).withRoomLayout(DashboardDynamicLayout.HorizontalScroll)
        assertNull(rooms.validationError())
        assertFailsWith<IllegalArgumentException> {
            rooms.withDeviceLayout(DashboardDynamicLayout.HorizontalScroll).requireValid()
        }
        assertFailsWith<IllegalArgumentException> {
            rooms.withRoomDeviceLayout(kitchen.id, DashboardDynamicLayout.HorizontalScroll).requireValid()
        }
        val parent =
            DashboardContainerDefinition(
                "parent",
                rank = 0,
                blockType = DashboardBlockType.HorizontalSection,
                responsiveLayout = dynamicLayout(DashboardDynamicLayout.HorizontalScroll),
                children = listOf(DashboardContainerDefinition("rooms", rank = 0, dynamicDefinition = rooms)),
            )
        assertFailsWith<IllegalArgumentException> {
            DashboardDefinition(
                "dashboard",
                "Home",
                rank = 0,
                containers = listOf(parent),
            ).requireValidDynamicLayoutNesting()
        }
    }

    @Test
    fun migratesV14LayoutsByPreviousBehaviorAndDropsShowAllWithoutLosingOverrides() {
        fun legacy(presentation: String): String =
            """
            {"schemaVersion":14,"instances":{"server":{"activeDashboardId":"dashboard","dashboards":[
              {"id":"dashboard","name":"Home","rank":0,"containers":[{"id":"rooms","rank":0,
                "dynamicDefinition":{"source":{"kind":"Rooms"},"presentation":"$presentation",
                  "layout":"HorizontalScroll","showAll":true,"overrides":{"favoriteEntities":["stable"],"hiddenRooms":["garage"]}}}]}]}}}
            """.trimIndent()
        val summaries = Json.decodeFromString<DashboardStoreDocument>(legacy("RoomSummaries"))
        val expanded = Json.decodeFromString<DashboardStoreDocument>(legacy("ExpandedRooms"))

        fun definition(document: DashboardStoreDocument) =
            document.instances
                .getValue("server")
                .dashboards
                .single()
                .containers
                .single { it.id == "rooms" }
                .dynamicDefinition!!
        assertEquals(DashboardLayoutFlow.HorizontalScroll, definition(summaries).resolvedRoomLayout().phone.flow)
        assertEquals(DashboardLayoutFlow.Wrap, definition(summaries).resolvedDeviceLayout().phone.flow)
        assertEquals(DashboardLayoutFlow.Stack, definition(expanded).resolvedRoomLayout().phone.flow)
        assertEquals(DashboardLayoutFlow.HorizontalScroll, definition(expanded).resolvedDeviceLayout().phone.flow)
        assertNull(definition(expanded).showAll)
        assertNull(definition(expanded).layout)
        assertEquals(listOf("stable"), definition(expanded).overrides.favoriteEntities)
        assertEquals(listOf("garage"), definition(expanded).overrides.hiddenRooms)
        val encoded = Json.encodeToString(expanded)
        assertFalse(encoded.contains("\"showAll\""))
        assertFalse(encoded.contains("\"layout\":"))
        assertEquals(DASHBOARD_SCHEMA_VERSION, expanded.schemaVersion)
    }
}
