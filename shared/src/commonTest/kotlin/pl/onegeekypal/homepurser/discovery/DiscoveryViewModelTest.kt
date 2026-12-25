package pl.onegeekypal.homepurser.discovery

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class DiscoveryViewModelTest {
    private val testDispatcher = UnconfinedTestDispatcher()

    private val fakeServer =
        DiscoveredServer(
            id = "test_id",
            name = "Test Server",
            host = "192.168.1.1",
            port = 8123,
            addresses = listOf("192.168.1.1"),
            isSecure = false,
        )

    private val fakeRepository =
        object : DiscoveryRepository {
            override fun startDiscovery() = flow { emit(fakeServer) }
        }

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun initialState_isNotScanning_andServersEmpty() {
        val vm = DiscoveryViewModel(repository = fakeRepository)
        assertEquals(false, vm.uiState.value.isScanning)
        assertEquals(emptyList(), vm.uiState.value.servers)
        assertNull(vm.uiState.value.error)
    }

    @Test
    fun startScan_accumulatesServers_andFinishesScanning() {
        // With UnconfinedTestDispatcher the launched coroutine runs eagerly.
        // The fake repository emits one server then completes, so withTimeout exits
        // normally and isScanning is reset to false in the finally block.
        val vm =
            DiscoveryViewModel(
                repository = fakeRepository,
                scanDurationMillis = 5_000L,
            )
        vm.startScan()
        assertEquals(1, vm.uiState.value.servers.size)
        assertEquals(
            fakeServer,
            vm.uiState.value.servers
                .first(),
        )
        assertEquals(false, vm.uiState.value.isScanning)
    }

    @Test
    fun stopScan_setsIsScanningFalse() {
        var stopped = false
        val repository =
            object : DiscoveryRepository {
                override fun startDiscovery() =
                    flow {
                        try {
                            emit(fakeServer)
                            awaitCancellation()
                        } finally {
                            stopped = true
                        }
                    }
            }
        val vm = DiscoveryViewModel(repository = repository)
        vm.startScan()
        assertEquals(true, vm.uiState.value.isScanning)
        vm.stopScan()
        assertEquals(false, vm.uiState.value.isScanning)
        assertEquals(true, stopped)
    }
}
