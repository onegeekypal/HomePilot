package pl.onegeekypal.homepilot.dashboard

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class DashboardOverviewMigrationTest {
    @Test
    fun upgradesOnlyExistingHomeAndDoesNotRepeatAfterSave() {
        val source =
            """
            {"schemaVersion":18,"instances":{"a":{"activeDashboardId":"other","dashboards":[
              {"id":"home","name":" HOME ","rank":0,"containers":[{"id":"old","rank":2}]},
              {"id":"other","name":"Kitchen","rank":1024}
            ]}}}
            """.trimIndent()
        val first = Json.decodeFromString<DashboardStoreDocument>(source)
        val instance = first.instances.getValue("a")
        assertEquals("other", instance.activeDashboardId)
        val home = instance.dashboards.first()
        assertEquals(DashboardOverviewKind.entries, home.containers.mapNotNull { it.overviewDefinition?.kind })
        assertEquals("old", home.containers.last().id)
        assertTrue(
            instance.dashboards
                .last()
                .containers
                .isEmpty(),
        )
        val deleted =
            first.copy(
                instances =
                    mapOf(
                        "a" to
                            instance.copy(
                                dashboards =
                                    listOf(
                                        home.copy(containers = home.containers.drop(1)),
                                        instance.dashboards.last().copy(name = "Home"),
                                    ),
                            ),
                    ),
            )
        val roundTrip = Json.decodeFromString<DashboardStoreDocument>(Json.encodeToString(deleted))
        assertEquals(
            2,
            roundTrip.instances.getValue("a").dashboards.first().containers.count {
                it.overviewDefinition !=
                    null
            },
        )
        assertTrue(
            roundTrip.instances
                .getValue("a")
                .dashboards
                .last()
                .containers
                .isEmpty(),
        )
    }

    @Test
    fun nestedTypedSectionsPreventDuplicatesAndExistingRankOrderSurvives() {
        val typed = overviewBlock(DashboardOverviewKind.Favourites, "fav")
        val old = DashboardContainerDefinition("old", rank = -1)
        val group =
            DashboardContainerDefinition(
                "group",
                rank = 5,
                blockType = DashboardBlockType.VerticalSection,
                children = listOf(typed),
            )
        val dashboard = DashboardDefinition("id", "Home", rank = 0, containers = listOf(group, old))
        val document =
            DashboardStoreDocument(instances = mapOf("server" to InstanceDashboards("id", listOf(dashboard))))
        val upgraded =
            document
                .upgradeHomeOverviewSections()
                .instances
                .getValue("server")
                .dashboards
                .single()
        assertEquals(1, upgraded.allBlocks().count { it.overviewDefinition?.kind == DashboardOverviewKind.Favourites })
        assertEquals(listOf("old", "group"), upgraded.containers.takeLast(2).map { it.id })
        assertEquals(
            0,
            upgraded.containers
                .last()
                .children
                .single()
                .rank,
        )
    }

    @Test
    fun migrationRejectsInvalidNewPreferences() {
        val source =
            """
            {"schemaVersion":18,"instances":{"server":{"activeDashboardId":"home","dashboards":[
              {"id":"home","name":"Home","rank":0,
               "overviewPreferences":{"attention":{"lowBatteryThresholdPercent":101.0}}}
            ]}}}
            """.trimIndent()
        assertFailsWith<IllegalArgumentException> { Json.decodeFromString<DashboardStoreDocument>(source) }
    }

    @Test
    fun malformedAndDuplicatePreferencesAreRejected() {
        val ref = DashboardOverviewEntityRef("entity:light.a", "light.a")
        assertFailsWith<IllegalArgumentException> {
            DashboardOverviewPreferences(
                favourites = listOf(ref, ref),
            ).requireValid()
        }
        assertFailsWith<IllegalArgumentException> {
            DashboardOverviewPreferences(
                favourites = listOf(DashboardOverviewEntityRef("registry:garbage", "light.a")),
            ).requireValid()
        }
        assertFailsWith<IllegalArgumentException> {
            DashboardOverviewPreferences(
                attention = DashboardAttentionPreferences(lowBatteryThresholdPercent = Double.NaN),
            ).requireValid()
        }
        val pair = DashboardOpeningPair("id", ref, ref)
        assertFailsWith<IllegalArgumentException> {
            DashboardOverviewPreferences(
                glance = DashboardGlancePreferences(openingPairs = listOf(pair)),
            ).requireValid()
        }
    }
}
