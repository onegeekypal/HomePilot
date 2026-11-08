package pl.onegeekypal.homepilot.dashboard

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import pl.onegeekypal.homepilot.homeassistant.dataModels.AreaInfo
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityRegistryEntry
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class DashboardTemplatesTest {
    private val unassigned =
        DashboardDynamicBlockDefinition(DashboardDynamicSource(DashboardDynamicSourceKind.Unassigned))

    @Test
    fun templatesHaveFreshIdentitiesAndPersistRulesRatherThanGeneratedCards() {
        DashboardTemplate.entries.forEach { template ->
            val first = dashboardFromTemplate(template, template.title)
            val second = dashboardFromTemplate(template, template.title)
            assertNotEquals(first.id, second.id)
            assertTrue(
                first.containers
                    .map { it.id }
                    .intersect(second.containers.map { it.id }.toSet())
                    .isEmpty(),
            )
            first.containers.forEach {
                assertTrue(it.items.isEmpty())
                it.dynamicDefinition?.requireValid()
            }
        }
        val home = dashboardFromTemplate(DashboardTemplate.HomeOverview, "Home")
        assertEquals(
            listOf(
                DashboardDynamicSourceKind.Rooms,
                DashboardDynamicSourceKind.Category,
                DashboardDynamicSourceKind.Unassigned,
            ),
            home.containers.mapNotNull { it.dynamicDefinition?.source?.kind },
        )
        assertEquals(DashboardOverviewKind.entries, home.containers.mapNotNull { it.overviewDefinition?.kind })
        assertEquals(DashboardDynamicPresentation.RoomSummaries, home.containers[3].dynamicDefinition!!.presentation)
        assertTrue(home.containers[4].dynamicDefinition!!.groupByRoom)
        assertTrue(dashboardFromTemplate(DashboardTemplate.Blank, "Blank").containers.isEmpty())
    }

    @Test
    fun explicitCreationSelectsAtomicallyWithoutCreatingAnIncidentalHome() =
        runTest {
            val repository = DashboardRepository(this, null)
            val definition = dashboardFromTemplate(DashboardTemplate.Lights, " Lights ")
            repository.createDashboard("server", definition)
            val instance =
                repository.document.value.instances
                    .getValue("server")
            assertEquals(definition.id, instance.activeDashboardId)
            assertEquals("Lights", instance.dashboards.single().name)
            assertFailsWith<IllegalArgumentException> { repository.createDashboard("server", " lights ") }
            assertEquals(
                instance,
                repository.document.value.instances
                    .getValue("server"),
            )
            repository.createDashboard("another-server", "Lights")
        }

    @Test
    fun existingEmptyDashboardIsNeverRepopulated() =
        runTest {
            val repository = DashboardRepository(this, null)
            repository.createDashboard("server", "Home")
            val before = repository.document.value
            repository.ensureDefaultDashboard("server")
            assertEquals(before, repository.document.value)
        }

    @Test
    fun namesAreSuggestedCaseInsensitivelyWithinLengthLimit() {
        assertEquals("Lights 3", suggestedDashboardName("Lights", listOf(" lights ", "LIGHTS 2")))
        val longName = "x".repeat(50)
        val suggestion = suggestedDashboardName(longName, listOf(longName))
        assertEquals(50, suggestion.length)
        assertTrue(suggestion.endsWith(" 2"))
    }

    @Test
    fun selectingIndividualsCreatesAnAllowlistAndPreservesAbsentSelections() {
        val selected = unassigned.withEntityVisible("a", false, listOf("a", "b"))
        assertEquals(DashboardEntitySelectionMode.Pick, selected.unassignedSelection.mode)
        assertFalse(selected.unassignedSelection.includes("a"))
        assertTrue(selected.unassignedSelection.includes("b"))
        assertFalse(selected.unassignedSelection.includes("new"))
        val changedWhileBIsAssigned = selected.withEntityVisible("a", true, listOf("a"))
        assertTrue(changedWhileBIsAssigned.unassignedSelection.includes("b"))
        assertTrue(
            changedWhileBIsAssigned
                .withSelectionMode(
                    DashboardEntitySelectionMode.ShowAll,
                ).unassignedSelection
                .includes("new"),
        )
        assertTrue(changedWhileBIsAssigned.withSelectionMode(DashboardEntitySelectionMode.ShowNone).isHiddenBySelection)
        assertEquals(
            listOf("a"),
            unassigned
                .withSelectionMode(DashboardEntitySelectionMode.ShowNone)
                .withEntityVisible("a", true, listOf("a", "b"))
                .unassignedSelection.selectedIdentities,
        )
    }

    @Test
    fun unassignedIncludesNormalSensorsButExcludesLightsHiddenDiagnosticsAndAssignedEntities() {
        val resolver = DashboardEntityResolver()
        val composer = DashboardDynamicComposer(DashboardEntityCardFactory(resolver), resolver)

        fun entity(
            id: String,
            category: String? = null,
            hidden: String? = null,
            area: AreaInfo? = null,
        ) = ResolvedEntity(
            EntityState(id, "off", JsonObject(emptyMap())),
            EntityRegistryEntry(id, id, "test", entityCategory = category, hiddenBy = hidden),
            null,
            area,
        )
        val temperature = entity("sensor.temperature")
        val entities =
            listOf(
                temperature,
                entity("switch.socket"),
                entity("light.lamp"),
                entity("media_player.unsupported"),
                entity("sensor.diagnostic", category = "diagnostic"),
                entity("switch.config", category = "config"),
                entity("switch.hidden", hidden = "user"),
                entity("switch.assigned", area = AreaInfo("room", "Room")),
            )
        composer.update(entities.associateBy { it.state.entityId }, listOf(AreaInfo("room", "Room")), false)
        assertEquals(
            setOf("sensor.temperature", "switch.socket"),
            composer
                .compose("unassigned", unassigned)
                .items
                .map { it.entityId }
                .toSet(),
        )
        val picked =
            unassigned.withEntityVisible(
                temperature.dynamicIdentity(),
                true,
                composer.compose("options", unassigned).entities.map { it.identity },
            )
        val assigned = temperature.copy(area = AreaInfo("room", "Room"))
        composer.update(mapOf(assigned.state.entityId to assigned), listOf(assigned.area!!), false)
        assertTrue(composer.compose("picked", picked).items.isEmpty())
        composer.update(mapOf(temperature.state.entityId to temperature), emptyList(), false)
        assertEquals(
            "sensor.temperature",
            composer
                .compose("picked", picked)
                .items
                .single()
                .entityId,
        )
    }

    @Test
    fun schema17MigrationPreservesEmptyDashboardAndSelectionRoundTrips() {
        val legacy =
            """
            {"schemaVersion":17,"instances":{"server":{"activeDashboardId":"home","dashboards":[
              {"id":"home","name":"Home","rank":0}
            ]}}}
            """.trimIndent()
        val migrated = Json.decodeFromString<DashboardStoreDocument>(legacy)
        assertEquals(DASHBOARD_SCHEMA_VERSION, migrated.schemaVersion)
        assertEquals(17, migrated.migratedFromVersion)
        assertEquals(
            DashboardOverviewKind.entries,
            migrated.instances
                .getValue(
                    "server",
                ).dashboards
                .single()
                .containers
                .mapNotNull {
                    it.overviewDefinition?.kind
                },
        )
        val selected = unassigned.withEntityVisible("a", false, listOf("a", "b"))
        assertEquals(selected, Json.decodeFromString<DashboardDynamicBlockDefinition>(Json.encodeToString(selected)))
    }
}
