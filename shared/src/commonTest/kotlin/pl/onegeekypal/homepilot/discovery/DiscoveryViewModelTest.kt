package pl.onegeekypal.homepilot.discovery

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import pl.onegeekypal.homepilot.auth.HAOAuthRepository
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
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

            override fun stopDiscovery() {}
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
        val vm = DiscoveryViewModel(repository = fakeRepository, oAuthRepository = HAOAuthRepository())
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
                oAuthRepository = HAOAuthRepository(),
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
        val vm = DiscoveryViewModel(repository = fakeRepository, oAuthRepository = HAOAuthRepository())
        vm.startScan()
        vm.stopScan()
        assertEquals(false, vm.uiState.value.isScanning)
    }

    @Test
    fun onOAuthCodeReceived_stateMismatch_setsError() {
        val vm = DiscoveryViewModel(repository = fakeRepository, oAuthRepository = HAOAuthRepository())
        // No buildAuthorizationUrl called, so _pendingOAuthState is null → mismatch.
        vm.onOAuthCodeReceived(code = "abc", state = "wrong_state")
        assertNotNull(vm.uiState.value.error)
        assertNull(vm.uiState.value.pendingAuthServer)
    }

    @Test
    fun buildAuthorizationUrl_setsPendingAuthServer() {
        val vm = DiscoveryViewModel(repository = fakeRepository, oAuthRepository = HAOAuthRepository())
        vm.buildAuthorizationUrl(fakeServer)
        assertEquals(fakeServer, vm.uiState.value.pendingAuthServer)
        assertNull(vm.uiState.value.error)
    }

    @Test
    fun cancelOAuth_clearsPendingAuthServer() {
        val vm = DiscoveryViewModel(repository = fakeRepository, oAuthRepository = HAOAuthRepository())
        vm.buildAuthorizationUrl(fakeServer)
        assertNotNull(vm.uiState.value.pendingAuthServer)
        vm.cancelOAuth()
        assertNull(vm.uiState.value.pendingAuthServer)
    }
}
