package pl.onegeekypal.homepilot.mainTabs.home

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityState
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelHelpersTest {
    private val testDispatcher = UnconfinedTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun getEntityStatesForDevice_returnsMatchingStates() {
        val vm = MockHomeViewModel()
        // MockHomeViewModel has device_hue_bridge linked to light.living_room via the entity registry
        val device = vm.devices.value.first { it.id == "device_hue_bridge" }
        val states = vm.getEntityStatesForDevice(device)
        assertTrue(states.isNotEmpty(), "Expected at least one entity state for device_hue_bridge")
        assertTrue(states.any { it.entityId == "light.living_room" })
    }

    @Test
    fun getEntityStatesForDevice_unknownDevice_returnsEmptyList() {
        val vm = MockHomeViewModel()
        val unknownDevice =
            vm.devices.value
                .first()
                .copy(id = "device_unknown")
        val states = vm.getEntityStatesForDevice(unknownDevice)
        assertEquals(emptyList(), states)
    }

    @Test
    fun getAreaForEntityState_returnsAreaFromEntityRegistry() {
        val vm = MockHomeViewModel()
        // light.living_room → EntityRegistryEntry.areaId = "living_room"
        val entityState = vm.allEntities.value.first { it.entityId == "light.living_room" }
        val area = vm.getAreaForEntityState(entityState)
        assertEquals("living_room", area)
    }

    @Test
    fun getAreaForEntityState_returnsNullForUnknownEntity() {
        val vm = MockHomeViewModel()
        val unknownEntityState = EntityState(entityId = "nonexistent.entity", state = "unknown")
        val area = vm.getAreaForEntityState(unknownEntityState)
        assertNull(area)
    }
}
