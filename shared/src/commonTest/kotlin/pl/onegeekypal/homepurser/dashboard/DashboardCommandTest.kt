package pl.onegeekypal.homepurser.dashboard

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import pl.onegeekypal.homepurser.homeassistant.ActiveConnectionOwner
import pl.onegeekypal.homepurser.homeassistant.HomeAssistantRepository
import pl.onegeekypal.homepurser.homeassistant.OverviewRequestRejectedException
import pl.onegeekypal.homepurser.homeassistant.ServiceCall
import pl.onegeekypal.homepurser.homeassistant.dataModels.ConnectionState
import pl.onegeekypal.homepurser.homeassistant.dataModels.EntityState
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The device command lifecycle: send, wait for the device to confirm, and report honestly when it
 * does not. Runs against the sample home with Home Assistant replaced by in-memory flows.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DashboardCommandTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private class Fixture(
        val viewModel: DashboardViewModel,
        val connection: MutableStateFlow<ConnectionState>,
        val states: MutableStateFlow<List<EntityState>>,
        val owner: MutableStateFlow<ActiveConnectionOwner?>,
        val calls: MutableList<ServiceCall>,
    ) {
        /** The light card from the Living Room page; reads the live card each time. */
        fun card(entityId: String): DashboardCard {
            val area =
                DashboardSampleHome
                    .pageSource()
                    .resolved
                    .getValue(entityId)
                    .area!!
                    .id
            viewModel.navigate(DashboardRoute.room(area))
            return viewModel.pageState.value.sections
                .flatMap { it.widgets }
                .single { it.card.entityId == entityId }
                .card
        }

        /** Home Assistant reports a new state for [entityId], as a state_changed event would. */
        fun report(
            entityId: String,
            state: String,
        ) {
            states.value = states.value.map { if (it.entityId == entityId) it.copy(state = state) else it }
        }
    }

    private fun TestScope.fixture(service: suspend (ServiceCall) -> Unit = {}): Fixture {
        val connection = MutableStateFlow<ConnectionState>(ConnectionState.Connected)
        val states = MutableStateFlow(DashboardSampleHome.states)
        val owner =
            MutableStateFlow<ActiveConnectionOwner?>(ActiveConnectionOwner(DashboardSampleHome.CONNECTION_ID, 1))
        val calls = mutableListOf<ServiceCall>()
        val viewModel =
            DashboardViewModel(
                homeAssistantRepository =
                    HomeAssistantRepository(
                        CoroutineScope(SupervisorJob() + Dispatchers.Main),
                        skipSessionRestore = true,
                    ),
                activeInstanceId = MutableStateFlow(DashboardSampleHome.CONNECTION_ID),
                activeOwner = owner,
                pageSourceOverride = flowOf(DashboardSampleHome.pageSource()),
                connectionState = connection,
                entityStates = states,
                executeService = { call ->
                    calls += call
                    service(call)
                },
            )
        runCurrent()
        return Fixture(viewModel, connection, states, owner, calls)
    }

    @Test
    fun aCommandWaitsForTheDeviceAndClearsWhenConfirmed() =
        runTest {
            val f = fixture()
            f.viewModel.primaryAction(f.card(LAMP).itemId)

            assertEquals(ServiceCall("light", "turn_on", f.calls.single().payload), f.calls.single())
            assertEquals(
                LAMP,
                f.calls
                    .single()
                    .payload["entity_id"]
                    .toString()
                    .trim('"'),
            )
            assertEquals(CardActionStatus.Pending, f.card(LAMP).actionStatus)
            assertEquals(DashboardCommandPhase.AwaitingDevice, f.card(LAMP).entityCard?.commandPhase)

            f.report(LAMP, "on")
            runCurrent()
            assertEquals(CardActionStatus.Idle, f.card(LAMP).actionStatus)
            assertNull(f.card(LAMP).actionError)
        }

    @Test
    fun aDeviceThatNeverConfirmsIsReportedAsUnknownNotAsDone() =
        runTest {
            val f = fixture()
            f.viewModel.primaryAction(f.card(LAMP).itemId)
            advanceTimeBy(10_001)
            runCurrent()

            val card = f.card(LAMP)
            assertEquals(CardActionStatus.Failed, card.actionStatus)
            assertEquals(DashboardCommandPhase.Unconfirmed, card.entityCard?.commandPhase)
            assertEquals("Device did not confirm. Outcome unknown.", card.actionError)
            // The outcome is unknown, so sending it again could double an action: no retry offered.
            assertFalse(card.entityCard?.canRetry == true)
        }

    @Test
    fun losingTheConnectionWhileWaitingIsUnknownNotFailed() =
        runTest {
            val f = fixture()
            f.viewModel.primaryAction(f.card(LAMP).itemId)
            f.connection.value = ConnectionState.Disconnected
            runCurrent()

            assertEquals(DashboardCommandPhase.Unconfirmed, f.card(LAMP).entityCard?.commandPhase)
            assertEquals("Outcome unknown. Check the device before trying again.", f.card(LAMP).actionError)
        }

    @Test
    fun aRejectedCommandCanBeRetriedAndSendsTheSameCallAgain() =
        runTest {
            var reject = true
            val f = fixture { if (reject) throw OverviewRequestRejectedException() }
            val itemId = f.card(LAMP).itemId
            f.viewModel.primaryAction(itemId)

            val failed = f.card(LAMP)
            assertEquals(DashboardCommandPhase.Failed, failed.entityCard?.commandPhase)
            assertEquals("Command rejected by Home Assistant.", failed.actionError)
            assertTrue(failed.entityCard?.canRetry == true)

            reject = false
            f.viewModel.retryAction(itemId)
            assertEquals(2, f.calls.size)
            assertEquals(f.calls[0], f.calls[1])
            f.report(LAMP, "on")
            runCurrent()
            assertEquals(CardActionStatus.Idle, f.card(LAMP).actionStatus)
        }

    @Test
    fun aRejectedLockCommandIsNeverOfferedForRetry() =
        runTest {
            val f = fixture { throw OverviewRequestRejectedException() }
            f.viewModel.setPower(f.card(LOCK).itemId, false)

            assertEquals("unlock", f.calls.single().service)
            assertEquals(DashboardCommandPhase.Failed, f.card(LOCK).entityCard?.commandPhase)
            assertFalse(f.card(LOCK).entityCard?.canRetry == true)
            f.viewModel.retryAction(f.card(LOCK).itemId)
            assertEquals(1, f.calls.size)
        }

    @Test
    fun dismissingAFailureClearsItAndForgetsTheRetry() =
        runTest {
            val f = fixture { throw OverviewRequestRejectedException() }
            val itemId = f.card(LAMP).itemId
            f.viewModel.primaryAction(itemId)
            f.viewModel.dismissActionError(itemId)

            assertEquals(CardActionStatus.Idle, f.card(LAMP).actionStatus)
            assertNull(f.card(LAMP).actionError)
            f.viewModel.retryAction(itemId)
            assertEquals(1, f.calls.size)
        }

    @Test
    fun nothingIsSentWhileOfflineOrEditing() =
        runTest {
            val f = fixture()
            val itemId = f.card(LAMP).itemId

            f.connection.value = ConnectionState.Disconnected
            f.viewModel.primaryAction(itemId)
            assertTrue(f.calls.isEmpty())

            f.connection.value = ConnectionState.Connected
            f.viewModel.beginPageEditing()
            f.viewModel.primaryAction(itemId)
            assertTrue(f.calls.isEmpty())
        }

    @Test
    fun aSecondTapWhileWaitingIsIgnored() =
        runTest {
            val f = fixture()
            val itemId = f.card(LAMP).itemId
            f.viewModel.primaryAction(itemId)
            f.viewModel.primaryAction(itemId)
            assertEquals(1, f.calls.size)
        }

    @Test
    fun aCommandAlreadyMatchingTheDeviceIsNotSent() =
        runTest {
            val f = fixture()
            // The pendant is already on: turning it on again would be a no-op round trip.
            f.viewModel.setPower(f.card(PENDANT).itemId, true)
            assertTrue(f.calls.isEmpty())
        }

    @Test
    fun switchingConnectionDropsPendingCommandsFromThePreviousOne() =
        runTest {
            val sent = CompletableDeferred<Unit>()
            val f = fixture { sent.await() }
            f.viewModel.primaryAction(f.card(LAMP).itemId)
            assertEquals(CardActionStatus.Pending, f.card(LAMP).actionStatus)

            f.owner.value = ActiveConnectionOwner(DashboardSampleHome.CONNECTION_ID, 2)
            runCurrent()
            assertEquals(CardActionStatus.Idle, f.card(LAMP).actionStatus)
            // The old request finishing late must not bring its state back.
            sent.complete(Unit)
            f.report(LAMP, "on")
            runCurrent()
            assertEquals(CardActionStatus.Idle, f.card(LAMP).actionStatus)
            assertNull(f.card(LAMP).actionError)
        }

    @Test
    fun roomLightsSwitchTheRoomsOwnLightsIncludingHiddenOnesButNotAddedOnes() =
        runTest {
            val f = fixture()
            f.viewModel.navigate(DashboardRoute.room("living_room"))
            val floorLamp = f.card("light.living_floor_lamp")
            f.viewModel.beginPageEditing()
            val floorLampWidget =
                f.viewModel.pageState.value.sections
                    .single()
                    .widgets
                    .single { it.card.itemId == floorLamp.itemId }
            // Hide the room's own (off) floor lamp and add an (off) light from the kitchen.
            f.viewModel.removeWidget("room:living_room", floorLampWidget.id)
            f.viewModel.addWidgets("room:living_room", listOf("light.kitchen_ceiling"))
            assertTrue(f.viewModel.finishPageEditing())

            f.viewModel.setRoomLights("living_room", true)
            assertEquals(
                listOf("light.living_floor_lamp"),
                f.calls.map { it.payload["entity_id"].toString().trim('"') },
            )
        }

    @Test
    fun roomLightsOffTurnsOffOnlyTheLightsThatAreOn() =
        runTest {
            val f = fixture()
            f.viewModel.turnOffRoomLights("living_room")
            assertEquals(listOf("turn_off"), f.calls.map { it.service })
            assertEquals(
                PENDANT,
                f.calls
                    .single()
                    .payload["entity_id"]
                    .toString()
                    .trim('"'),
            )
        }

    private companion object {
        const val LAMP = "light.living_floor_lamp"
        const val PENDANT = "light.living_pendant"
        const val LOCK = "lock.front_door"
    }
}
