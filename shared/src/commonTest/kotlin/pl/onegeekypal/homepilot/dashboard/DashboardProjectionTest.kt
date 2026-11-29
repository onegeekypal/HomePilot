package pl.onegeekypal.homepilot.dashboard

import pl.onegeekypal.homepilot.homeassistant.ActiveConnectionOwner
import pl.onegeekypal.homepilot.homeassistant.RegistrySyncState
import pl.onegeekypal.homepilot.homeassistant.dataModels.ConnectionState
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class DashboardProjectionTest {
    private val owner = ActiveConnectionOwner("connection", 1)
    private val scene = EntityState("scene.movie", "2026-11-01T20:00:00+00:00")
    private val favourite = DashboardOverviewEntityRef("entity:scene.movie", "scene.movie")
    private val dashboard =
        DashboardDefinition(
            id = "home",
            name = "Home",
            rank = 0,
            containers = listOf(overviewBlock(DashboardOverviewKind.Favourites, "favourites")),
            overviewPreferences = DashboardOverviewPreferences(favourites = listOf(favourite)),
        )
    private val document =
        DashboardStoreDocument(connections = mapOf(owner.connectionId to InstanceDashboards("home", listOf(dashboard))))

    private fun snapshot(
        hasCompleted: Boolean = true,
        commandsReady: Boolean = true,
        registry: RegistrySyncState = RegistrySyncState(),
    ) = HomeAssistantSnapshot(
        states = listOf(scene),
        entities = emptyList(),
        devices = emptyList(),
        areas = emptyList(),
        registry = registry,
        instanceId = "server",
        generation = 1,
        hasCompleted = hasCompleted,
        commandsReady = commandsReady,
    )

    private fun DashboardProjection.projectOnce(snapshot: HomeAssistantSnapshot): DashboardUiState =
        project(
            DashboardBase("server", owner, ConnectionState.Connected, snapshot, document),
            actionStates = emptyMap(),
            eligibility = emptyMap(),
            session = null,
            isSaving = false,
            repositoryError = null,
            feedback = EditorFeedback(null, null, null, null),
        ).first

    private fun projection(): DashboardProjection {
        val resolver = DashboardEntityResolver()
        return DashboardProjection(DashboardEntityCardFactory(resolver), resolver)
    }

    private fun DashboardUiState.favouritesBlock(): DashboardContainerUiState =
        allContainers.single { it.overviewKind == DashboardOverviewKind.Favourites }

    @Test
    fun completeSnapshotEnablesFavourites() {
        val ui = projection().projectOnce(snapshot())

        val block = ui.favouritesBlock()
        val item = block.overviewFavourites.single()
        assertTrue(item.available)
        assertFalse(assertNotNull(block.overview).stale)
        assertTrue(ui.canSelectDynamicEntities)
    }

    @Test
    fun firstLoadWithoutACachedSnapshotIsLoadingNotStale() {
        val ui = projection().projectOnce(snapshot(hasCompleted = false, commandsReady = false))

        val overview = assertNotNull(ui.favouritesBlock().overview)
        assertTrue(overview.loading)
        assertFalse(overview.stale)
        val item = ui.favouritesBlock().overviewFavourites.single()
        assertFalse(item.available)
    }

    @Test
    fun registryLoadAfterACompleteSnapshotKeepsTheCachedEntitiesAndMarksTheOverviewStale() {
        val projection = projection()
        projection.projectOnce(snapshot())

        val ui = projection.projectOnce(snapshot(registry = RegistrySyncState(pending = setOf("rooms and devices"))))

        val overview = assertNotNull(ui.favouritesBlock().overview)
        assertTrue(overview.stale)
        assertFalse(overview.loading)
        val item = ui.favouritesBlock().overviewFavourites.single()
        assertFalse(item.available)
        assertNotEquals("Unavailable: entity not found", item.feedback)
    }

    @Test
    fun favouritesWaitWhileCommandsAreNotReady() {
        val ui = projection().projectOnce(snapshot(commandsReady = false))

        val item = ui.favouritesBlock().overviewFavourites.single()
        assertFalse(item.available)
        assertEquals("Updating room and device information…", item.feedback)
        assertFalse(assertNotNull(ui.favouritesBlock().overview).stale)
        assertFalse(ui.canSelectDynamicEntities)
    }
}
