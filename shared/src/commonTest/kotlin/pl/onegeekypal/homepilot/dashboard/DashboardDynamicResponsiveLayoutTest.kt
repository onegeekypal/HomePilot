package pl.onegeekypal.homepilot.dashboard

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DashboardDynamicResponsiveLayoutTest {
    private val explicitLayout =
        DashboardResponsiveLayout(
            phone = DashboardBreakpointLayout(DashboardLayoutFlow.Stack, 1),
            smallTablet = DashboardBreakpointOverride(DashboardLayoutFlow.Wrap, 2),
            largeTablet = DashboardBreakpointOverride(DashboardLayoutFlow.Wrap, 3),
        )

    private fun definition(
        roomLayout: DashboardResponsiveLayout = explicitLayout,
        deviceLayout: DashboardResponsiveLayout = explicitLayout,
    ) = DashboardDynamicBlockDefinition(
        DashboardDynamicSource(DashboardDynamicSourceKind.Rooms),
        DashboardDynamicPresentation.ExpandedRooms,
        roomLayout = roomLayout,
        deviceLayout = deviceLayout,
    )

    private val DashboardDynamicBlockDefinition.room: DashboardResponsiveLayout
        get() = requireNotNull(roomLayout)

    private val DashboardDynamicBlockDefinition.device: DashboardResponsiveLayout
        get() = requireNotNull(deviceLayout)

    @Test
    fun roomColumnsUpdateOnlySelectedBreakpointAndDefaultLayoutRemainsUnchanged() {
        val configured = definition().withRoomColumns(DashboardWindowClass.Regular, 4)

        assertEquals(1, configured.room.phone.itemsAcross)
        assertEquals(4, configured.room.smallTablet!!.itemsAcross)
        assertEquals(3, configured.room.largeTablet!!.itemsAcross)
        assertEquals(
            listOf(1, 2, 3),
            listOf(
                defaultDynamicRoomLayout().phone.itemsAcross,
                defaultDynamicRoomLayout().smallTablet!!.itemsAcross,
                defaultDynamicRoomLayout().largeTablet!!.itemsAcross,
            ),
        )

        val arrangementChanged = configured.withRoomLayout(DashboardWindowClass.Regular, DashboardDynamicLayout.List)
        assertEquals(1, arrangementChanged.room.smallTablet!!.itemsAcross)
        assertEquals(DashboardLayoutFlow.Stack, arrangementChanged.room.phone.flow)
        assertEquals(3, arrangementChanged.room.largeTablet!!.itemsAcross)
    }

    @Test
    fun deviceLayoutUpdatePreservesSelectedBreakpointColumnsAndOtherBreakpoints() {
        val configured =
            definition()
                .withDeviceColumns(DashboardWindowClass.Regular, 4)
                .withDeviceLayout(DashboardWindowClass.Regular, DashboardDynamicLayout.HorizontalScroll)

        assertEquals(DashboardLayoutFlow.Stack, configured.device.phone.flow)
        assertEquals(1, configured.device.phone.itemsAcross)
        assertEquals(DashboardLayoutFlow.HorizontalScroll, configured.device.smallTablet!!.flow)
        assertEquals(4, configured.device.smallTablet!!.itemsAcross)
        assertEquals(DashboardLayoutFlow.Wrap, configured.device.largeTablet!!.flow)
        assertEquals(3, configured.device.largeTablet!!.itemsAcross)
    }

    @Test
    fun followingArrangementColumnsAndWholeBreakpointPreserveExpectedFields() {
        val arranged =
            definition()
                .withRoomColumns(DashboardWindowClass.Regular, 4)
                .withRoomArrangementFollowing(DashboardWindowClass.Regular)
        assertNull(arranged.room.smallTablet!!.flow)
        assertEquals(1, arranged.room.smallTablet!!.itemsAcross)

        val columnsFollow =
            definition()
                .withRoomColumns(DashboardWindowClass.Regular, 4)
                .withRoomColumnsFollowing(DashboardWindowClass.Regular)
        assertEquals(DashboardLayoutFlow.Wrap, columnsFollow.room.smallTablet!!.flow)
        assertNull(columnsFollow.room.smallTablet!!.itemsAcross)

        val wholeFollow = definition().withRoomLayoutFollowing(DashboardWindowClass.Regular)
        assertNull(wholeFollow.room.smallTablet)
        assertEquals(explicitLayout.largeTablet, wholeFollow.room.largeTablet)
    }

    @Test
    fun followingBlockDefaultsClearsOnlyRoomDeviceLayoutOverride() {
        val otherRoom = definition().withRoomDeviceColumns("kitchen", DashboardWindowClass.Regular, 5)
        val configured =
            otherRoom
                .withRoomDesignOverride("living", DashboardRoomDesign.DeviceGrid)
                .withRoomCardPresentation("living", DashboardDynamicCardPresentation.Detailed)
                .withRoomDeviceColumns("living", DashboardWindowClass.Regular, 4)
        val blockDeviceLayout = configured.device

        val reset = configured.withRoomDeviceLayoutFollowingBlockDefaults("living")
        assertEquals(DashboardRoomDesign.DeviceGrid, reset.roomOptions("living").roomDesign)
        assertEquals(DashboardDynamicCardPresentation.Detailed, reset.roomOptions("living").cardPresentation)
        assertEquals(blockDeviceLayout, reset.device)
        assertNull(
            reset.overrides.roomOverrides
                .getValue("living")
                .deviceLayout,
        )
        assertEquals(
            otherRoom.overrides.roomOverrides.getValue("kitchen"),
            reset.overrides.roomOverrides.getValue("kitchen"),
        )
    }

    @Test
    fun clearingLastRoomDeviceLayoutOverridePrunesEmptyRoomOverride() {
        val configured = definition().withRoomDeviceColumns("living", DashboardWindowClass.Regular, 4)
        val reset = configured.withRoomDeviceLayoutFollowingBlockDefaults("living")

        assertEquals(false, reset.overrides.roomOverrides.containsKey("living"))
    }

    @Test
    fun partialBlockAndPerRoomLayoutsSurviveJsonRoundTrip() {
        val configured =
            definition()
                .withRoomColumns(DashboardWindowClass.Regular, 4)
                .withDeviceArrangementFollowing(DashboardWindowClass.Regular)
                .withRoomDesignOverride("living", DashboardRoomDesign.DeviceGrid)
                .withRoomDeviceColumns("living", DashboardWindowClass.Regular, 5)
                .withRoomDeviceArrangementFollowing("living", DashboardWindowClass.Regular)

        assertEquals(
            configured,
            Json.decodeFromString<DashboardDynamicBlockDefinition>(Json.encodeToString(configured)),
        )
    }

    @Test
    fun followingWideArrangementNormalizesListColumnsForRoomDeviceAndRoomDeviceOverride() {
        val layout =
            DashboardResponsiveLayout(
                phone = DashboardBreakpointLayout(DashboardLayoutFlow.Wrap, 2),
                smallTablet = DashboardBreakpointOverride(DashboardLayoutFlow.Stack, 1),
                largeTablet = DashboardBreakpointOverride(DashboardLayoutFlow.Wrap, 4),
            )
        val configured = definition(roomLayout = layout, deviceLayout = layout)

        val room = configured.withRoomArrangementFollowing(DashboardWindowClass.Wide)
        val device = configured.withDeviceArrangementFollowing(DashboardWindowClass.Wide)
        val roomDevice =
            configured
                .withRoomDeviceColumns("living", DashboardWindowClass.Wide, 4)
                .withRoomDeviceArrangementFollowing("living", DashboardWindowClass.Wide)

        listOf(
            room.resolvedRoomLayout(),
            device.resolvedDeviceLayout(),
            roomDevice.roomOptions("living").deviceLayout,
        ).forEach {
            assertEquals(DashboardLayoutFlow.Stack, it.resolved(DashboardWindowClass.Wide).flow)
            assertEquals(1, it.resolved(DashboardWindowClass.Wide).itemsAcross)
        }
        room.requireValid()
        device.requireValid()
        roomDevice.requireValid()
    }

    @Test
    fun followingWideColumnsKeepsExplicitListValid() {
        val layout =
            DashboardResponsiveLayout(
                phone = DashboardBreakpointLayout(DashboardLayoutFlow.Wrap, 2),
                smallTablet = DashboardBreakpointOverride(DashboardLayoutFlow.Wrap, 4),
                largeTablet = DashboardBreakpointOverride(DashboardLayoutFlow.Stack, 1),
            )

        val configured =
            definition(deviceLayout = layout)
                .withDeviceColumnsFollowing(DashboardWindowClass.Wide)

        assertEquals(DashboardLayoutFlow.Stack, configured.device.largeTablet!!.flow)
        assertEquals(1, configured.device.largeTablet!!.itemsAcross)
        assertEquals(1, configured.resolvedDeviceLayout().resolved(DashboardWindowClass.Wide).itemsAcross)
        configured.requireValid()
    }

    @Test
    fun changingPhoneToListNormalizesDependentColumnOnlyOverrides() {
        val layout =
            DashboardResponsiveLayout(
                phone = DashboardBreakpointLayout(DashboardLayoutFlow.Wrap, 2),
                smallTablet = DashboardBreakpointOverride(itemsAcross = 4),
                largeTablet = DashboardBreakpointOverride(itemsAcross = 6),
            )

        val configured =
            definition(deviceLayout = layout)
                .withDeviceLayout(DashboardWindowClass.Narrow, DashboardDynamicLayout.List)

        assertEquals(1, configured.device.phone.itemsAcross)
        assertNull(configured.device.smallTablet!!.flow)
        assertEquals(1, configured.device.smallTablet!!.itemsAcross)
        assertNull(configured.device.largeTablet!!.flow)
        assertEquals(1, configured.device.largeTablet!!.itemsAcross)
        configured.requireValid()
    }

    @Test
    fun normalizationPreservesGridAndHorizontalScrollColumnsAndPartialFlows() {
        val layout =
            DashboardResponsiveLayout(
                phone = DashboardBreakpointLayout(DashboardLayoutFlow.Wrap, 2),
                smallTablet = DashboardBreakpointOverride(itemsAcross = 4),
                largeTablet = DashboardBreakpointOverride(DashboardLayoutFlow.HorizontalScroll, 6),
            )

        val configured =
            definition(roomLayout = layout)
                .withRoomColumns(DashboardWindowClass.Wide, 5)

        assertNull(configured.room.smallTablet!!.flow)
        assertEquals(4, configured.room.smallTablet!!.itemsAcross)
        assertEquals(DashboardLayoutFlow.HorizontalScroll, configured.room.largeTablet!!.flow)
        assertEquals(5, configured.room.largeTablet!!.itemsAcross)
        configured.requireValid()
    }
}
