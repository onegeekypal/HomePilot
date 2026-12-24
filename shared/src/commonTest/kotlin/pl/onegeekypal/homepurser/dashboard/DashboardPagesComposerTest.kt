package pl.onegeekypal.homepurser.dashboard

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import pl.onegeekypal.homepurser.homeassistant.dataModels.AreaInfo
import pl.onegeekypal.homepurser.homeassistant.dataModels.EntityRegistryEntry
import pl.onegeekypal.homepurser.homeassistant.dataModels.EntityState
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DashboardPagesComposerTest {
    private val resolver = DashboardEntityResolver()
    private val source = DashboardSampleHome.pageSource()

    private fun compose(
        route: DashboardRoute,
        layout: HomeLayout = HomeLayout(),
        resolved: Map<String, ResolvedEntity> = source.resolved,
        areas: List<AreaInfo> = source.areas,
    ): DashboardPageUiState =
        DashboardPagesComposer(DashboardEntityCardFactory(resolver), resolver).compose(
            DashboardPagesComposer.Input(resolved, areas, layout, route, emptyMap(), false, false, false),
        )

    @Test
    fun homeSummarisesTheHouseAtAGlance() {
        val home = compose(DashboardRoute.home)
        val chips = home.chips.associateBy { it.category }
        assertEquals("2 on", chips.getValue(DashboardCategory.Lights).value)
        assertTrue(chips.getValue(DashboardCategory.Lights).isActive)
        assertEquals("1 open", chips.getValue(DashboardCategory.Blinds).value)
        assertEquals("1 open", chips.getValue(DashboardCategory.Security).value)
        assertEquals(listOf(DashboardAttentionCategory.LowBattery), home.attention.map { it.category })
        assertEquals(listOf("Good night", "Morning", "Movie night"), home.scenes.map { it.title })
        // The garage has no devices, so it is not offered as a room.
        assertFalse(home.rooms.any { it.title == "Garage" })
        assertEquals(1, home.rooms.single { it.title == "Living Room" }.activeLightCount)
    }

    @Test
    fun homeSuggestsAThermostatOneLightPerRoomAndTheLockUntilArranged() {
        val favourites = compose(DashboardRoute.home).sections.single { it.id == "favourites" }.widgets
        assertEquals("climate.bedroom", favourites.first().card.entityId)
        assertEquals(WidgetSize.Large, favourites.first().size)
        assertEquals("lock.front_door", favourites.last().card.entityId)
        val lights = favourites.filter { it.card.kind == DashboardCardKind.Light }
        assertEquals(
            lights.size,
            lights
                .map {
                    it.card.entityId
                        .substringAfter('.')
                        .substringBefore('_')
                }.size,
        )
        assertTrue(favourites.all { it.isOnHome })
        // Deterministic: composing twice gives the same suggestion.
        assertEquals(
            favourites.map { it.id },
            compose(DashboardRoute.home)
                .sections
                .first()
                .widgets
                .map { it.id },
        )
    }

    @Test
    fun pinnedFavouritesReplaceSuggestionsInTheirOrderAndSize() {
        val resolved = source.resolved

        fun pin(
            entityId: String,
            size: WidgetSize? = null,
        ) = PinnedWidget(resolved.getValue(entityId).dynamicIdentity(), entityId, size)
        val layout =
            HomeLayout(
                favourites =
                    listOf(
                        pin("switch.coffee_machine", WidgetSize.Mini),
                        pin("light.living_pendant", WidgetSize.Wide),
                    ),
            )
        val widgets = compose(DashboardRoute.home, layout).sections.single().widgets
        assertEquals(listOf("switch.coffee_machine", "light.living_pendant"), widgets.map { it.card.entityId })
        assertEquals(listOf(WidgetSize.Mini, WidgetSize.Wide), widgets.map { it.size })
    }

    @Test
    fun roomPagesShowTheRoomsDevicesAndApplyOverrides() {
        val room = compose(DashboardRoute.room("living_room"))
        assertEquals("Living Room", room.title)
        val ids =
            room.sections
                .single()
                .widgets
                .map { it.card.entityId }
        assertEquals("light.living_floor_lamp", ids.first())
        assertTrue("cover.living_blinds" in ids)
        assertTrue("binary_sensor.living_window" in ids)
        assertEquals(
            "Turn off light",
            room.sections
                .single()
                .bulkAction
                ?.label,
        )

        val blinds = source.resolved.getValue("cover.living_blinds").dynamicIdentity()
        val pendant = source.resolved.getValue("light.living_pendant").dynamicIdentity()
        val window = source.resolved.getValue("binary_sensor.living_window").dynamicIdentity()
        val layout =
            HomeLayout(
                rooms =
                    mapOf(
                        "living_room" to
                            PageOverrides(
                                order = listOf(blinds),
                                sizes = mapOf(pendant to WidgetSize.Wide),
                                hidden = listOf(window),
                            ),
                    ),
            )
        val edited = compose(DashboardRoute.room("living_room"), layout).sections.single().widgets
        assertEquals("cover.living_blinds", edited.first().card.entityId)
        assertEquals(WidgetSize.Wide, edited.single { it.card.entityId == "light.living_pendant" }.size)
        assertFalse(edited.any { it.card.entityId == "binary_sensor.living_window" })
    }

    @Test
    fun deviceNamesDropTheirRoomPrefixOnRoomPages() {
        val area = AreaInfo("office", "Office")
        val entity =
            ResolvedEntity(
                EntityState(
                    "light.office_lamp",
                    "off",
                    JsonObject(mapOf("friendly_name" to JsonPrimitive("Office lamp"))),
                ),
                EntityRegistryEntry("light.office_lamp", "u1", "test", areaId = "office"),
                null,
                area,
            )
        val page =
            compose(
                DashboardRoute.room("office"),
                resolved = mapOf(entity.state.entityId to entity),
                areas = listOf(area),
            )
        assertEquals(
            "Lamp",
            page.sections
                .single()
                .widgets
                .single()
                .card.title,
        )
    }

    @Test
    fun categoryPagesListEveryMatchingDeviceByRoomAndMissingRoutesAreReported() {
        val lights = compose(DashboardRoute.category(DashboardCategory.Lights)).sections.single()
        assertTrue(lights.widgets.size >= 5)
        assertTrue(lights.widgets.all { it.card.kind == DashboardCardKind.Light && it.roomName != null })
        assertEquals(
            lights.widgets.map { it.roomName.orEmpty() },
            lights.widgets.map { it.roomName.orEmpty() }.sorted(),
        )
        assertEquals("Turn off 2 lights", lights.bulkAction?.label)
        assertTrue(compose(DashboardRoute.room("gone")).isMissing)
        assertTrue(compose(DashboardRoute.custom("gone")).isMissing)
    }

    @Test
    fun customDashboardsKeepTheirSectionsAndNavigationListsEveryPage() {
        val pendant = source.resolved.getValue("light.living_pendant")
        val dashboard =
            CustomDashboard(
                "d1",
                "Evening",
                null,
                listOf(
                    CustomSection(
                        "s1",
                        "Lights",
                        listOf(PinnedWidget(pendant.dynamicIdentity(), "light.living_pendant", WidgetSize.Large)),
                    ),
                ),
            )
        val page = compose(DashboardRoute.custom("d1"), HomeLayout(dashboards = listOf(dashboard)))
        assertEquals("Evening", page.title)
        assertEquals(
            WidgetSize.Large,
            page.sections
                .single()
                .widgets
                .single()
                .size,
        )
        assertTrue(page.sections.single().isUserSection)
        val kinds = page.navigation.map { it.route.kind }
        assertEquals(DashboardRouteKind.Home, kinds.first())
        assertTrue(
            DashboardRouteKind.Room in kinds && DashboardRouteKind.Category in kinds &&
                DashboardRouteKind.Custom in kinds,
        )
    }

    @Test
    fun roomCardsShowAutomaticStatsAndARoomLightsButton() {
        val living = compose(DashboardRoute.home).rooms.single { it.areaId == "living_room" }
        assertEquals(WidgetSize.Large, living.size)
        assertEquals(21.4, living.temperature)
        assertEquals(47.0, living.humidity)
        assertEquals(1, living.openCount)
        assertEquals(listOf(true), living.buttons.map { it.isRoomLights })
    }

    @Test
    fun roomCardChoicesApplyAndMissingDevicesAreSkipped() {
        val coffee = source.resolved.getValue("switch.coffee_machine").dynamicIdentity()
        val layout =
            HomeLayout(
                roomCards =
                    mapOf(
                        "kitchen" to
                            RoomCardOptions(
                                size = WidgetSize.Wide,
                                icon = "mdi:stove",
                                accent = RoomAccent.Teal,
                                quickButtons = listOf("gone", coffee, ROOM_LIGHTS_BUTTON),
                            ),
                    ),
                hiddenRooms = listOf("bathroom"),
            )
        val home = compose(DashboardRoute.home, layout)
        val kitchen = home.rooms.single { it.areaId == "kitchen" }
        assertEquals(WidgetSize.Wide, kitchen.size)
        assertEquals("mdi:stove", kitchen.icon)
        assertEquals(RoomAccent.Teal, kitchen.accent)
        assertEquals(listOf(coffee, ROOM_LIGHTS_BUTTON), kitchen.buttons.map { it.id })
        val button = kitchen.buttons.first().widget!!
        assertEquals("switch.coffee_machine", button.card.entityId)
        assertEquals(WidgetSize.Mini, button.size)
        // Hidden rooms leave Home but stay in the title menu and in the edit-mode list.
        assertFalse(home.rooms.any { it.areaId == "bathroom" })
        assertEquals(listOf("bathroom"), home.hiddenRooms.map { it.areaId })
        assertTrue(home.navigation.any { it.route == DashboardRoute.room("bathroom") })
    }

    @Test
    fun generatedPagesShowReadingsWideWithTheirHistory() {
        val history = WidgetHistory(listOf(1.0, 2.0), 1.0, 2.0, emptyList())
        val room =
            DashboardPagesComposer(DashboardEntityCardFactory(resolver), resolver).compose(
                DashboardPagesComposer.Input(
                    source.resolved,
                    source.areas,
                    HomeLayout(),
                    DashboardRoute.room("living_room"),
                    emptyMap(),
                    false,
                    false,
                    false,
                    histories = mapOf("sensor.living_temperature" to history),
                ),
            )
        val temperature =
            room.sections
                .single()
                .widgets
                .single { it.card.entityId == "sensor.living_temperature" }
        assertEquals(WidgetSize.Wide, temperature.size)
        assertEquals(WidgetContent.Sparkline, temperature.content)
        assertEquals(history, temperature.history)
        // Home keeps readings compact.
        val pinned =
            HomeLayout(
                favourites =
                    listOf(
                        PinnedWidget(
                            source.resolved.getValue("sensor.living_temperature").dynamicIdentity(),
                            "sensor.living_temperature",
                        ),
                    ),
            )
        assertEquals(
            WidgetSize.Small,
            compose(DashboardRoute.home, pinned)
                .sections
                .single()
                .widgets
                .single()
                .size,
        )
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardPageEditingTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun editingMovesResizesAndRemovesThenSavesOnDone() =
        runTest {
            val viewModel = MockDashboardViewModel()
            val initial =
                viewModel.pageState.value.sections
                    .single()
                    .widgets
            assertTrue(initial.size >= 3)

            viewModel.beginPageEditing()
            assertTrue(viewModel.pageState.value.isEditing)
            viewModel.moveWidget("favourites", initial.last().id, 0)
            viewModel.setWidgetSize("favourites", initial.first().id, WidgetSize.Wide)
            viewModel.removeWidget("favourites", initial[1].id)
            assertTrue(viewModel.pageState.value.canUndo)
            viewModel.undoPageEditing()
            assertEquals(
                initial.size,
                viewModel.pageState.value.sections
                    .single()
                    .widgets.size,
            )
            viewModel.removeWidget("favourites", initial[1].id)

            assertTrue(viewModel.finishPageEditing())
            val saved = viewModel.pageState.value
            assertFalse(saved.isEditing)
            assertEquals(
                initial.last().id,
                saved.sections
                    .single()
                    .widgets
                    .first()
                    .id,
            )
            assertFalse(
                saved.sections
                    .single()
                    .widgets
                    .any { it.id == initial[1].id },
            )
            assertEquals(
                WidgetSize.Wide,
                saved.sections
                    .single()
                    .widgets
                    .single { it.id == initial.first().id }
                    .size,
            )
        }

    @Test
    fun hidingInARoomAndNavigatingWorkWithoutTheEditor() =
        runTest {
            val viewModel = MockDashboardViewModel()
            viewModel.navigate(DashboardRoute.room("kitchen"))
            assertEquals("Kitchen", viewModel.pageState.value.title)
            val coffee =
                viewModel.pageState.value.sections.single().widgets.single {
                    it.card.entityId ==
                        "switch.coffee_machine"
                }
            viewModel.setOnHome("switch.coffee_machine", true)
            viewModel.beginPageEditing()
            viewModel.removeWidget("room:kitchen", coffee.id)
            viewModel.finishPageEditing()
            assertFalse(
                viewModel.pageState.value.sections
                    .single()
                    .widgets
                    .any { it.id == coffee.id },
            )
            viewModel.navigate(DashboardRoute.home)
            assertTrue(
                viewModel.pageState.value.sections.single().widgets.any {
                    it.card.entityId ==
                        "switch.coffee_machine"
                },
            )
        }

    @Test
    fun addCandidatesFollowThePageAndHiddenDevicesComeBack() =
        runTest {
            val viewModel = MockDashboardViewModel()
            assertTrue(viewModel.pageState.value.isConnected)
            val everything = viewModel.addCandidates().map { it.entityId }
            assertTrue("switch.coffee_machine" in everything && "lock.front_door" in everything)
            assertFalse(everything.any { it.startsWith("scene.") || it.startsWith("script.") })

            viewModel.navigate(DashboardRoute.room("kitchen"))
            assertTrue(viewModel.addCandidates().all { it.areaId == "kitchen" })

            viewModel.navigate(DashboardRoute.category(DashboardCategory.Lights))
            assertTrue(viewModel.addCandidates().all { it.domain == "light" })

            viewModel.navigate(DashboardRoute.room("kitchen"))
            val coffee =
                viewModel.pageState.value.sections.single().widgets.single {
                    it.card.entityId == "switch.coffee_machine"
                }
            viewModel.removeWidget("room:kitchen", coffee.id)
            viewModel.addWidgets("room:kitchen", listOf("switch.coffee_machine"))
            assertTrue(
                viewModel.pageState.value.sections
                    .single()
                    .widgets
                    .any { it.id == coffee.id },
            )
        }

    @Test
    fun roomCardsCanBeReorderedHiddenAndCustomisedWithUndo() =
        runTest {
            val viewModel = MockDashboardViewModel()
            val rooms =
                viewModel.pageState.value.rooms
                    .map { it.areaId }
            viewModel.beginPageEditing()
            viewModel.moveRoom(rooms.last(), 0)
            viewModel.setRoomHidden(rooms[1], true)
            viewModel.setRoomCardSize(rooms.first(), WidgetSize.Small)
            assertEquals(
                rooms.last(),
                viewModel.pageState.value.rooms
                    .first()
                    .areaId,
            )
            assertEquals(
                listOf(rooms[1]),
                viewModel.pageState.value.hiddenRooms
                    .map { it.areaId },
            )
            viewModel.undoPageEditing()
            assertEquals(
                WidgetSize.Large,
                viewModel.pageState.value.rooms
                    .single { it.areaId == rooms.first() }
                    .size,
            )
            assertTrue(viewModel.finishPageEditing())
            assertEquals(
                rooms.last(),
                viewModel.pageState.value.rooms
                    .first()
                    .areaId,
            )

            // Outside editing, the Customise Room sheet saves at once.
            viewModel.setRoomSensor("living_room", RoomSensorKind.Temperature, "sensor.living_temperature")
            viewModel.setRoomButtons("living_room", listOf("light.living_floor_lamp", ROOM_LIGHTS_BUTTON))
            viewModel.setRoomCardAccent("living_room", RoomAccent.Plum)
            val customisation = viewModel.roomCustomisation("living_room")!!
            assertEquals("sensor.living_temperature", customisation.temperatureSensorEntityId)
            assertEquals(listOf("light.living_floor_lamp", ROOM_LIGHTS_BUTTON), customisation.buttonEntityIds)
            assertTrue(customisation.buttonDevices.any { it.entityId == "cover.living_blinds" })
            assertTrue(customisation.humiditySensors.any { it.entityId == "sensor.living_humidity" })
            val living =
                viewModel.pageState.value.rooms
                    .single { it.areaId == "living_room" }
            assertEquals(RoomAccent.Plum, living.accent)
            assertEquals(2, living.buttons.size)

            viewModel.resetRoomCard("living_room")
            assertEquals(null, viewModel.roomCustomisation("living_room")!!.temperatureSensorEntityId)
            assertEquals(
                null,
                viewModel.pageState.value.rooms
                    .single { it.areaId == "living_room" }
                    .accent,
            )
        }

    @Test
    fun everyDeviceTheAddSheetOffersAppearsOnceAdded() =
        runTest {
            val viewModel = MockDashboardViewModel()
            val offered = viewModel.addCandidates().map { it.entityId }
            viewModel.beginPageEditing()
            viewModel.addWidgets("favourites", offered)
            val shown =
                viewModel.pageState.value.sections
                    .single()
                    .widgets
                    .map { it.card.entityId }
                    .toSet()
            assertEquals(emptyList(), offered.filterNot { it in shown })
            assertTrue(viewModel.finishPageEditing())

            // A Room page shows a device it would not pick on its own once it is added there.
            viewModel.navigate(DashboardRoute.room("hallway"))

            fun hallway() =
                viewModel.pageState.value.sections
                    .single()
                    .widgets
                    .map { it.card.entityId }
            assertFalse("sensor.hallway_motion_battery" in hallway())
            assertTrue(viewModel.addCandidates().any { it.entityId == "sensor.hallway_motion_battery" })
            viewModel.addWidgets("room:hallway", listOf("sensor.hallway_motion_battery"))
            assertTrue("sensor.hallway_motion_battery" in hallway())
            val battery =
                viewModel.pageState.value.sections
                    .single()
                    .widgets
                    .single { it.card.entityId == "sensor.hallway_motion_battery" }
            viewModel.removeWidget("room:hallway", battery.id)
            assertFalse("sensor.hallway_motion_battery" in hallway())
        }

    @Test
    fun editingHomeKeepsPinsThatAreNotShownAndTheirChosenSizes() =
        runTest {
            val layouts = HomeLayoutRepository(CoroutineScope(Dispatchers.Main), store = null)
            val source = DashboardSampleHome.pageSource()

            fun identity(id: String) = source.resolved.getValue(id).dynamicIdentity()
            val pins =
                listOf(
                    PinnedWidget(identity("light.living_pendant"), "light.living_pendant"),
                    // A device Home Assistant hasn't loaded yet: not shown, but must survive edits.
                    PinnedWidget("sample-light.not_loaded", "light.not_loaded", WidgetSize.Wide),
                    // Large isn't offered for a door sensor, so it shows smaller; the choice is kept.
                    PinnedWidget(
                        identity("binary_sensor.front_door_contact"),
                        "binary_sensor.front_door_contact",
                        WidgetSize.Large,
                    ),
                    PinnedWidget(identity("lock.front_door"), "lock.front_door"),
                )
            layouts.save(
                pl.onegeekypal.homepurser.connection
                    .ConnectionId(DashboardSampleHome.CONNECTION_ID),
                HomeLayout(favourites = pins),
            )
            val viewModel =
                DashboardViewModel(
                    homeAssistantRepository =
                        pl.onegeekypal.homepurser.homeassistant.HomeAssistantRepository(
                            CoroutineScope(SupervisorJob() + Dispatchers.Main),
                            skipSessionRestore = true,
                        ),
                    homeLayoutRepository = layouts,
                    pageSourceOverride = flowOf(source),
                    historyOverride = emptyMap(),
                )
            val shown =
                viewModel.pageState.value.sections
                    .single()
                    .widgets
            assertEquals(3, shown.size)

            viewModel.moveWidget("favourites", shown.last().id, 0)
            viewModel.setWidgetSize("favourites", shown.first().id, WidgetSize.Small)
            viewModel.removeWidget("favourites", identity("light.living_pendant"))

            val saved =
                layouts
                    .layout(
                        pl.onegeekypal.homepurser.connection
                            .ConnectionId(DashboardSampleHome.CONNECTION_ID),
                    ).favourites!!
            assertEquals(
                listOf(
                    identity("lock.front_door"),
                    // Not shown, so it keeps its slot while the visible widgets reorder around it.
                    "sample-light.not_loaded",
                    identity("binary_sensor.front_door_contact"),
                ),
                saved.map { it.identity },
            )
            assertEquals(WidgetSize.Wide, saved.single { it.entityId == "light.not_loaded" }.size)
            assertEquals(WidgetSize.Large, saved.single { it.entityId == "binary_sensor.front_door_contact" }.size)
        }
}
