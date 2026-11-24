package pl.onegeekypal.homepilot.dashboard

import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import pl.onegeekypal.homepilot.connection.ConnectionId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class DashboardRepositoryTest {
    private val account = ConnectionId("account-a")

    @Test
    fun managesMultipleDashboardsAndActiveFallback() =
        runTest {
            val repository = DashboardRepository(this, null)
            repository.ensureDefaultDashboard(account)
            val home = repository.instance().dashboards.single()
            val upstairs = repository.createDashboard(account, "Upstairs")
            val downstairs = repository.createDashboard(account, "Downstairs")
            repository.selectDashboard(account, upstairs)
            repository.moveDashboard(account, downstairs, home.id)
            repository.deleteDashboard(account, upstairs)
            assertEquals(
                listOf("Downstairs", "Home"),
                repository
                    .instance()
                    .dashboards
                    .sortedBy { it.rank }
                    .map { it.name },
            )
            assertEquals(home.id, repository.instance().activeDashboardId)
        }

    @Test
    fun renamePreservesSelectionAndOrderAndRejectsDuplicateNames() =
        runTest {
            val repository = DashboardRepository(this, null)
            repository.ensureDefaultDashboard(account)
            val home =
                repository
                    .instance()
                    .dashboards
                    .single()
                    .id
            val energy = repository.createDashboard(account, "Energy")
            repository.renameDashboard(account, energy, "  Power  ")
            val renamed = repository.instance()
            assertEquals("Power", repository.dashboard(energy).name)
            assertEquals(energy, renamed.activeDashboardId)
            assertEquals(listOf(home, energy), renamed.dashboards.sortedBy { it.rank }.map { it.id })
            assertFailsWith<IllegalArgumentException> { repository.renameDashboard(account, energy, " home ") }
            assertEquals(renamed, repository.instance())
        }

    @Test
    fun reorderSupportsBothDirectionsAndMiddleDeletionSelectsNext() =
        runTest {
            val repository = DashboardRepository(this, null)
            repository.ensureDefaultDashboard(account)
            val home =
                repository
                    .instance()
                    .dashboards
                    .single()
                    .id
            val energy = repository.createDashboard(account, "Energy")
            val rooms = repository.createDashboard(account, "Rooms")
            repository.selectDashboard(account, energy)
            repository.moveDashboard(account, home, null)
            assertEquals(
                listOf(energy, rooms, home),
                repository
                    .instance()
                    .dashboards
                    .sortedBy { it.rank }
                    .map { it.id },
            )
            assertEquals(energy, repository.instance().activeDashboardId)
            repository.moveDashboard(account, home, energy)
            assertEquals(
                listOf(home, energy, rooms),
                repository
                    .instance()
                    .dashboards
                    .sortedBy { it.rank }
                    .map { it.id },
            )
            repository.deleteDashboard(account, energy)
            assertEquals(rooms, repository.instance().activeDashboardId)
        }

    @Test
    fun defaultsArePopulatedButExplicitBlankDashboardsStayEmptyAndAccountsAreIsolated() =
        runTest {
            val repository = DashboardRepository(this, null)
            val other = ConnectionId("account-b")
            repository.ensureDefaultDashboard(account)
            repository.ensureDefaultDashboard(other)
            assertEquals(
                6,
                repository
                    .instance()
                    .dashboards
                    .single()
                    .containers.size,
            )
            val id = repository.createDashboard(account, "Energy")
            assertTrue(repository.dashboard(id).containers.isEmpty())
            val container = repository.createContainer(account, id, "Meters", ContainerLayoutPreset.StatusList)
            repository.renameContainer(account, id, container, "Energy meters")
            repository.updateContainerLayout(account, id, container, ContainerLayoutPreset.HorizontalStrip)
            assertEquals(2, repository.instance().dashboards.size)
            assertEquals(
                1,
                repository.document.value.connections
                    .getValue(other.value)
                    .dashboards.size,
            )
            assertNotEquals(
                repository.instance().activeDashboardId,
                repository.document.value.connections
                    .getValue(other.value)
                    .activeDashboardId,
            )
            assertEquals(
                "Energy meters",
                repository
                    .dashboard(id)
                    .containers
                    .single()
                    .title,
            )
        }

    @Test
    fun allowsDuplicateEntitiesAndMovesCardsAcrossContainers() =
        runTest {
            val repository = DashboardRepository(this, null)
            val dashboard = repository.createDashboard(account, "Home")
            val first = repository.createContainer(account, dashboard, "First", ContainerLayoutPreset.AdaptiveGrid)
            val second = repository.createContainer(account, dashboard, "Second", ContainerLayoutPreset.StatusList)
            repository.addEntity(account, dashboard, first, "light.one", CardVariant.Toggle)
            repository.addEntity(account, dashboard, first, "sensor.two", CardVariant.Value)
            repository.addEntity(account, dashboard, second, "light.one", CardVariant.Toggle)
            val sensor =
                repository
                    .dashboard(dashboard)
                    .containers[0]
                    .items
                    .last()
            repository.moveItem(account, dashboard, sensor.id, second, null)
            val moved = repository.dashboard(dashboard)
            assertEquals(listOf("light.one"), moved.containers[0].items.map { it.entityId })
            assertEquals(listOf("light.one", "sensor.two"), moved.containers[1].items.map { it.entityId })
            assertEquals(
                DASHBOARD_RANK_STEP,
                moved.containers[1]
                    .items
                    .last()
                    .rank,
            )
        }

    @Test
    fun validatesNamesDeletesNonemptyBlocksAndPreservesDashboardInvariant() =
        runTest {
            val repository = DashboardRepository(this, null)
            repository.ensureDefaultDashboard(account)
            val home = repository.instance().dashboards.single()
            assertFailsWith<IllegalArgumentException> { repository.createDashboard(account, " ") }
            assertFailsWith<IllegalArgumentException> { repository.deleteDashboard(account, home.id) }
            val container = repository.createContainer(account, home.id, null, ContainerLayoutPreset.AdaptiveGrid)
            repository.addEntity(account, home.id, container, "light.one", CardVariant.Toggle)
            repository.deleteContainer(account, home.id, container)
            val updated = repository.dashboard(home.id)
            assertTrue(updated.containers.none { it.id == container })
            assertTrue(updated.allItems().none { it.entityId == "light.one" })
        }

    @Test
    fun commitsDraftAtomicallyAndRejectsConflicts() =
        runTest {
            val repository = DashboardRepository(this, null)
            repository.ensureDefaultDashboard(account)
            val original = repository.instance().dashboards.single()
            val draft =
                original.copy(
                    containers =
                        listOf(
                            DashboardContainerDefinition("second", rank = 2048),
                            DashboardContainerDefinition("first", rank = 0),
                        ),
                )
            repository.commitDashboardDraft(account, original.id, original, draft)
            val committed = repository.dashboard(original.id)
            assertEquals(listOf("first", "second"), committed.containers.sortedBy { it.rank }.map { it.id })
            assertEquals(listOf(0L, DASHBOARD_RANK_STEP), committed.containers.sortedBy { it.rank }.map { it.rank })
            assertFailsWith<IllegalStateException> {
                repository.commitDashboardDraft(
                    account,
                    original.id,
                    original,
                    original,
                )
            }
        }

    @Test
    fun validatesCollapsibleSectionTitleAndItemsAndAllowsNesting() =
        runTest {
            val repository = DashboardRepository(this, null)
            repository.ensureDefaultDashboard(account)
            val original = repository.instance().dashboards.single()
            val section =
                DashboardContainerDefinition(
                    "section",
                    title = "Rooms",
                    rank = 0,
                    blockType = DashboardBlockType.VerticalSection,
                    isCollapsible = true,
                )
            repository.commitDashboardDraft(account, original.id, original, original.copy(containers = listOf(section)))
            val committed = repository.dashboard(original.id)
            assertFailsWith<IllegalArgumentException> {
                repository.commitDashboardDraft(
                    account,
                    original.id,
                    committed,
                    committed.copy(containers = listOf(section.copy(title = null))),
                )
            }
            repository.commitDashboardDraft(
                account,
                original.id,
                committed,
                committed.copy(
                    containers =
                        listOf(
                            section.copy(children = listOf(section.copy(id = "nested", title = "Nested"))),
                        ),
                ),
            )
            val nested = repository.dashboard(original.id)
            assertEquals(
                "nested",
                nested.containers
                    .single()
                    .children
                    .single()
                    .id,
            )
            assertFailsWith<IllegalArgumentException> {
                repository.commitDashboardDraft(
                    account,
                    original.id,
                    nested,
                    nested.copy(
                        containers =
                            listOf(
                                section.copy(items = listOf(DashboardItem("card", "light.one", CardVariant.Toggle, 0))),
                            ),
                    ),
                )
            }
        }

    @Test
    fun concurrentMutationsRemainAtomic() =
        runTest {
            val repository = DashboardRepository(this, null)
            repository.ensureDefaultDashboard(account)
            (1..8)
                .map { index ->
                    launch { repository.createDashboard(account, "Dashboard $index") }
                }.forEach { it.join() }
            val dashboards = repository.instance().dashboards
            assertEquals(9, dashboards.size)
            assertEquals(dashboards.indices.map { it * DASHBOARD_RANK_STEP }, dashboards.map { it.rank })
        }

    @Test
    fun responsiveResolverDefinesEveryPresetAtEveryWidth() {
        ContainerLayoutPreset.entries.forEach { preset ->
            val layouts = DashboardResponsiveResolver.resolve(preset)
            DashboardWindowClass.entries.forEach { window -> assertTrue(layouts.forWindow(window).columns > 0) }
        }
        val grid = DashboardResponsiveResolver.resolve(ContainerLayoutPreset.AdaptiveGrid)
        assertEquals(listOf(2, 3, 4), listOf(grid.narrow.columns, grid.regular.columns, grid.wide.columns))
        assertEquals(
            ContainerFlow.Horizontal,
            DashboardResponsiveResolver.resolve(ContainerLayoutPreset.HorizontalStrip).narrow.flow,
        )
    }

    private fun DashboardRepository.instance(): InstanceDashboards = document.value.connections.getValue(account.value)

    private fun DashboardRepository.dashboard(id: String): DashboardDefinition =
        instance().dashboards.first {
            it.id ==
                id
        }
}
