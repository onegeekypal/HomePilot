package pl.onegeekypal.homepilot.dashboard

import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class DashboardRepositoryTest {
    @Test
    fun migratesV11SectionIdentitiesWithoutChangingLayoutsOrContent() {
        val grid =
            DashboardContainerDefinition(
                id = "grid",
                rank = 512,
                blockType = DashboardBlockType.CardGrid,
                gridCapacity = 6,
                responsiveLayout = DashboardResponsiveLayout(DashboardBreakpointLayout(DashboardLayoutFlow.Wrap, 2)),
                items =
                    listOf(
                        DashboardItem(
                            "lamp",
                            "light.lamp",
                            CardVariant.Brightness,
                            256,
                            CardOptions(titleOverride = "Desk lamp"),
                        ),
                    ),
            )
        val stacked =
            DashboardContainerDefinition(
                id = "stacked",
                rank = 123,
                blockType = DashboardBlockType.CollapsibleHeaderSection,
                // Classification follows resolved layouts, not the obsolete axis field.
                sectionAxis = DashboardSectionAxis.Horizontal,
                responsiveLayout =
                    DashboardResponsiveLayout(
                        DashboardBreakpointLayout(DashboardLayoutFlow.Stack),
                    ),
                children = listOf(grid),
            )
        val mixed =
            DashboardContainerDefinition(
                id = "mixed",
                rank = 456,
                blockType = DashboardBlockType.CollapsibleHeaderSection,
                title = "Rooms",
                subtitle = "All devices",
                headerIcon = "house",
                isCollapsible = true,
                headerItems =
                    listOf(
                        DashboardHeaderItem(
                            "status",
                            "sensor.temperature",
                            DashboardHeaderItemKind.Status,
                        ),
                    ),
                responsiveLayout =
                    DashboardResponsiveLayout(
                        phone = DashboardBreakpointLayout(DashboardLayoutFlow.Stack),
                        smallTablet = DashboardBreakpointOverride(flow = DashboardLayoutFlow.Wrap, itemsAcross = 3),
                        largeTablet = DashboardBreakpointOverride(flow = DashboardLayoutFlow.HorizontalScroll),
                    ),
                children = listOf(stacked),
            )
        val emptyStacked = stacked.copy(id = "empty", children = emptyList())
        val original =
            DashboardStoreDocument(
                instances =
                    mapOf(
                        "server" to
                            InstanceDashboards(
                                "dashboard",
                                listOf(
                                    DashboardDefinition(
                                        "dashboard",
                                        "Home",
                                        rank = 789,
                                        containers = listOf(mixed, emptyStacked),
                                    ),
                                ),
                            ),
                    ),
            )
        val encodedV11 =
            Json
                .encodeToString(
                    original,
                ).replace("\"schemaVersion\":$DASHBOARD_SCHEMA_VERSION", "\"schemaVersion\":11")
        val migrated = Json.decodeFromString<DashboardStoreDocument>(encodedV11)
        val expectedStacked = stacked.copy(blockType = DashboardBlockType.VerticalSection)
        val expectedMixed =
            mixed.copy(
                blockType = DashboardBlockType.HorizontalSection,
                children = listOf(expectedStacked),
            )
        val blocks =
            migrated.instances
                .getValue("server")
                .dashboards
                .single()
                .containers
                .filter { it.overviewDefinition == null }
                .map { block ->
                    block.copy(rank = if (block.id == "mixed") mixed.rank else emptyStacked.rank)
                }.sortedBy { if (it.id == "mixed") 0 else 1 }

        assertEquals(DASHBOARD_SCHEMA_VERSION, migrated.schemaVersion)
        assertEquals(11, migrated.migratedFromVersion)
        assertEquals(listOf(expectedMixed, emptyStacked.copy(blockType = DashboardBlockType.VerticalSection)), blocks)
        assertEquals(DashboardResponsiveResolver.resolve(mixed), DashboardResponsiveResolver.resolve(blocks[0]))
        assertEquals(DashboardResponsiveResolver.resolve(stacked), DashboardResponsiveResolver.resolve(blocks[1]))
        val encoded = Json.encodeToString(migrated)
        assertTrue("CollapsibleHeaderSection" !in encoded)
        assertEquals(migrated.instances, Json.decodeFromString<DashboardStoreDocument>(encoded).instances)
    }

    @Test
    fun currentSectionIdentitiesSurviveRoundTripRegardlessOfLayout() {
        val blocks =
            listOf(
                DashboardContainerDefinition(
                    id = "vertical",
                    rank = 0,
                    blockType = DashboardBlockType.VerticalSection,
                    responsiveLayout =
                        DashboardResponsiveLayout(
                            DashboardBreakpointLayout(DashboardLayoutFlow.HorizontalScroll, 2),
                        ),
                ),
                DashboardContainerDefinition(
                    id = "horizontal",
                    rank = 1024,
                    blockType = DashboardBlockType.HorizontalSection,
                    responsiveLayout = DashboardResponsiveLayout(DashboardBreakpointLayout(DashboardLayoutFlow.Stack)),
                ),
            )
        val original =
            DashboardStoreDocument(
                instances =
                    mapOf(
                        "server" to
                            InstanceDashboards(
                                "dashboard",
                                listOf(DashboardDefinition("dashboard", "Home", rank = 0, containers = blocks)),
                            ),
                    ),
            )
        val decoded = Json.decodeFromString<DashboardStoreDocument>(Json.encodeToString(original))
        assertEquals(original, decoded)
    }

    @Test
    fun migratesLegacyVerticalCollectionsToValidSingleColumnProfiles() {
        for (version in 7..10) {
            for (columns in 1..3) {
                val document =
                    Json.decodeFromString<DashboardStoreDocument>(
                        """
                        {"schemaVersion":$version,"instances":{"server":{"activeDashboardId":"dashboard","dashboards":[{"id":"dashboard","name":"Home","rank":0,"containers":[{"id":"section","rank":0,"blockType":"CollapsibleHeaderSection","children":[{"id":"collection","rank":0,"blockType":"CardCollection","collectionFlow":"VerticalScroll","gridColumns":$columns,"visibleRows":3}]}]}]}}}
                        """.trimIndent(),
                    )
                val roundTrip = Json.decodeFromString<DashboardStoreDocument>(Json.encodeToString(document))
                for (migrated in listOf(document, roundTrip)) {
                    val collection =
                        migrated.instances
                            .getValue(
                                "server",
                            ).dashboards
                            .single()
                            .containers
                            .single { it.id == "section" }
                            .children
                            .single()
                    collection.requireValidResponsiveLayout()
                    assertEquals(3, collection.visibleRows)
                    for (window in DashboardWindowClass.entries) {
                        val profile = collection.effectiveResponsiveLayout().resolved(window)
                        assertEquals(DashboardLayoutFlow.VerticalScroll, profile.flow)
                        assertEquals(1, profile.itemsAcross)
                    }
                }
            }
        }
    }

    @Test
    fun migratesV10GeometryIntoResponsiveProfilesWithoutChangingCapacity() {
        val document =
            Json.decodeFromString<DashboardStoreDocument>(
                """
                {"schemaVersion":10,"instances":{"server":{"activeDashboardId":"dashboard","dashboards":[{"id":"dashboard","name":"Home","rank":0,"containers":[{"id":"section","rank":0,"blockType":"CollapsibleHeaderSection","sectionAxis":"Horizontal","sectionHorizontalMode":"Fixed","sectionFixedBlockCount":2,"sectionNarrowLayout":"Stack","children":[{"id":"grid","rank":0,"blockType":"CardGrid","gridRows":2,"gridColumns":3}]}]}]}}}
                """.trimIndent(),
            )

        val section =
            document.instances
                .getValue("server")
                .dashboards
                .single()
                .containers
                .single { it.id == "section" }
        val grid = section.children.single()
        assertEquals(10, document.migratedFromVersion)
        assertEquals(DASHBOARD_SCHEMA_VERSION, document.schemaVersion)
        assertEquals(DashboardLayoutFlow.Stack, section.responsiveLayout?.phone?.flow)
        assertEquals(DashboardLayoutFlow.Wrap, section.responsiveLayout?.resolved(DashboardWindowClass.Regular)?.flow)
        assertEquals(2, section.responsiveLayout?.resolved(DashboardWindowClass.Regular)?.itemsAcross)
        assertEquals(6, grid.gridCapacity)
        assertEquals(
            listOf(2, 3, 3),
            DashboardResponsiveResolver.resolve(grid).let {
                listOf(it.narrow.columns, it.regular.columns, it.wide.columns)
            },
        )

        val roundTrip = Json.decodeFromString<DashboardStoreDocument>(Json.encodeToString(document))
        val roundTripGrid =
            roundTrip.instances
                .getValue(
                    "server",
                ).dashboards
                .single()
                .containers
                .single { it.id == "section" }
                .children
                .single()
        assertEquals(6, roundTripGrid.gridCapacity)
        assertEquals(3, roundTripGrid.responsiveLayout?.resolved(DashboardWindowClass.Wide)?.itemsAcross)
    }

    @Test
    fun migratesV9EntityCardsToGenericContentRecursivelyWithoutLegacyFields() {
        val document =
            Json.decodeFromString<DashboardStoreDocument>(
                """
                {"schemaVersion":9,"instances":{"server":{"activeDashboardId":"dashboard","dashboards":[{"id":"dashboard","name":"Home","rank":0,"containers":[{"id":"section","rank":0,"blockType":"CollapsibleHeaderSection","children":[{"id":"grid","rank":0,"blockType":"CardGrid","items":[{"id":"card","entityId":"light.one","variant":"Brightness","rank":0,"options":{"titleOverride":"Lamp","showName":false,"showState":true}}]}]}]}]}}}
                """.trimIndent(),
            )

        val item =
            document.instances
                .getValue("server")
                .dashboards
                .single()
                .containers
                .single { it.id == "section" }
                .children
                .single()
                .items
                .single()
        assertEquals(DASHBOARD_SCHEMA_VERSION, document.schemaVersion)
        assertEquals(9, document.migratedFromVersion)
        assertEquals(DashboardCardContentType.Entity, item.contentType)
        assertEquals("light.one", item.entityContent?.entityId)
        assertEquals(CardVariant.Brightness, item.entityContent?.variant)
        assertEquals("Lamp", item.entityContent?.options?.titleOverride)
        assertEquals(false, item.entityContent?.options?.showName)

        val encoded = Json.encodeToString(document)
        val itemJson =
            Json
                .parseToJsonElement(encoded)
                .jsonObject
                .getValue("instances")
                .jsonObject
                .getValue("server")
                .jsonObject
                .getValue("dashboards")
                .jsonArray
                .single()
                .jsonObject
                .getValue("containers")
                .jsonArray
                .single { it.jsonObject["id"]?.toString() == "\"section\"" }
                .jsonObject
                .getValue("children")
                .jsonArray
                .single()
                .jsonObject
                .getValue("items")
                .jsonArray
                .single()
                .jsonObject
        assertTrue("content" in itemJson)
        assertTrue("entityId" !in itemJson)
        assertTrue("variant" !in itemJson)
        assertTrue("options" !in itemJson)

        val roundTrip = Json.decodeFromString<DashboardStoreDocument>(encoded)
        assertEquals(
            "light.one",
            roundTrip.instances
                .getValue("server")
                .dashboards
                .single()
                .allItems()
                .single()
                .entityId,
        )
    }

    @Test
    fun migratesV8GridsToOccupiedRowsRecursivelyWithoutDroppingCards() {
        val document =
            Json.decodeFromString<DashboardStoreDocument>(
                """
                {"schemaVersion":8,"instances":{"server":{"activeDashboardId":"dashboard","dashboards":[{"id":"dashboard","name":"Home","rank":0,"containers":[{"id":"section","rank":0,"blockType":"CollapsibleHeaderSection","children":[{"id":"grid","rank":0,"blockType":"CardGrid","gridRows":3,"gridColumns":2,"cardSize":"Large","items":[{"id":"one","entityId":"light.one","variant":"Toggle","rank":0},{"id":"two","entityId":"light.two","variant":"Toggle","rank":1024},{"id":"three","entityId":"light.three","variant":"Toggle","rank":2048}]}]}]}]}}}
                """.trimIndent(),
            )

        val grid =
            document.instances
                .getValue("server")
                .dashboards
                .single()
                .containers
                .single { it.id == "section" }
                .children
                .single()
        assertEquals(DASHBOARD_SCHEMA_VERSION, document.schemaVersion)
        assertEquals(8, document.migratedFromVersion)
        assertEquals(2, grid.gridRows)
        assertEquals(DashboardCardSize.Small, grid.cardSize)
        assertEquals(listOf("one", "two", "three"), grid.items.map { it.id })

        val roundTrip = Json.decodeFromString<DashboardStoreDocument>(Json.encodeToString(document))
        assertEquals(
            2,
            roundTrip.instances
                .getValue("server")
                .dashboards
                .single()
                .containers
                .single { it.id == "section" }
                .children
                .single()
                .gridRows,
        )
    }

    @Test
    fun migratesLegacyBlockGroupsToFixedSectionsWithoutDroppingChildren() {
        val document =
            Json.decodeFromString<DashboardStoreDocument>(
                """
                {"schemaVersion":7,"instances":{"server":{"activeDashboardId":"dashboard","dashboards":[{"id":"dashboard","name":"Home","rank":0,"containers":[{"id":"group","title":"Devices","rank":0,"blockType":"BlockGroup","children":[{"id":"grid","rank":0,"blockType":"CardGrid"},{"id":"feature","rank":1024,"blockType":"FeatureCard"}]}]}]}}}
                """.trimIndent(),
            )

        val section =
            document.instances
                .getValue("server")
                .dashboards
                .single()
                .containers
                .single { it.id == "group" }
        assertEquals(DASHBOARD_SCHEMA_VERSION, document.schemaVersion)
        assertEquals(DashboardBlockType.HorizontalSection, section.blockType)
        assertEquals(DashboardSectionAxis.Horizontal, section.sectionAxis)
        assertEquals(DashboardSectionHorizontalMode.Fixed, section.sectionHorizontalMode)
        assertEquals(2, section.sectionFixedBlockCount)
        assertEquals(DashboardSectionNarrowLayout.Stack, section.sectionNarrowLayout)
        assertEquals(listOf("grid", "feature"), section.children.map { it.id })
    }

    @Test
    fun managesMultipleDashboardsAndActiveFallback() =
        runTest {
            val repository = DashboardRepository(this, null)
            repository.ensureDefaultDashboard("server-a")
            val home = repository.instance("server-a").dashboards.single()
            val upstairs = repository.createDashboard("server-a", "Upstairs")
            val downstairs = repository.createDashboard("server-a", "Downstairs")

            repository.selectDashboard("server-a", upstairs)
            repository.moveDashboard("server-a", downstairs, home.id)
            repository.deleteDashboard("server-a", upstairs)

            val instance = repository.instance("server-a")
            assertEquals(listOf("Downstairs", "Home"), instance.dashboards.sortedBy { it.rank }.map { it.name })
            assertEquals(home.id, instance.activeDashboardId)
        }

    @Test
    fun dashboardRenamePreservesSelectionAndOrderAndRejectsDuplicateNames() =
        runTest {
            val repository = DashboardRepository(this, null)
            repository.ensureDefaultDashboard("server")
            val home =
                repository
                    .instance("server")
                    .dashboards
                    .single()
                    .id
            val energy = repository.createDashboard("server", "Energy")
            repository.selectDashboard("server", energy)
            repository.renameDashboard("server", energy, "  Power  ")
            val renamed = repository.instance("server")
            assertEquals("Power", repository.dashboard("server", energy).name)
            assertEquals(energy, renamed.activeDashboardId)
            assertEquals(listOf(home, energy), renamed.dashboards.sortedBy { it.rank }.map { it.id })
            assertFailsWith<IllegalArgumentException> { repository.renameDashboard("server", energy, " home ") }
            assertEquals(renamed, repository.instance("server"))
        }

    @Test
    fun dashboardReorderSupportsBothDirectionsAndMiddleDeletionSelectsNext() =
        runTest {
            val repository = DashboardRepository(this, null)
            repository.ensureDefaultDashboard("server")
            val home =
                repository
                    .instance("server")
                    .dashboards
                    .single()
                    .id
            val energy = repository.createDashboard("server", "Energy")
            val rooms = repository.createDashboard("server", "Rooms")
            repository.selectDashboard("server", energy)
            repository.moveDashboard("server", home, null)
            assertEquals(
                listOf(energy, rooms, home),
                repository
                    .instance("server")
                    .dashboards
                    .sortedBy { it.rank }
                    .map { it.id },
            )
            assertEquals(energy, repository.instance("server").activeDashboardId)
            repository.moveDashboard("server", home, energy)
            assertEquals(
                listOf(home, energy, rooms),
                repository
                    .instance("server")
                    .dashboards
                    .sortedBy { it.rank }
                    .map { it.id },
            )
            repository.deleteDashboard("server", energy)
            assertEquals(rooms, repository.instance("server").activeDashboardId)
        }

    @Test
    fun defaultHomeIsPopulatedButExplicitBlankDashboardsStayEmptyAndInstancesRemainIsolated() =
        runTest {
            val repository = DashboardRepository(this, null)
            repository.ensureDefaultDashboard("server-a")
            repository.ensureDefaultDashboard("server-b")
            assertEquals(
                6,
                repository
                    .instance("server-a")
                    .dashboards
                    .single()
                    .containers
                    .size,
            )
            val id = repository.createDashboard("server-a", "Energy")
            val dashboard = repository.dashboard("server-a", id)
            assertTrue(dashboard.containers.isEmpty())

            val container = repository.createContainer("server-a", id, "Meters", ContainerLayoutPreset.StatusList)
            repository.renameContainer("server-a", id, container, "Energy meters")
            repository.updateContainerLayout("server-a", id, container, ContainerLayoutPreset.HorizontalStrip)

            assertEquals(2, repository.instance("server-a").dashboards.size)
            assertEquals(1, repository.instance("server-b").dashboards.size)
            assertNotEquals(
                repository.instance("server-a").activeDashboardId,
                repository.instance("server-b").activeDashboardId,
            )
            assertEquals(
                "Energy meters",
                repository
                    .dashboard("server-a", id)
                    .containers
                    .single()
                    .title,
            )
        }

    @Test
    fun allowsDuplicateEntitiesAndMovesCardsAcrossContainers() =
        runTest {
            val repository = DashboardRepository(this, null)
            repository.createDashboard("server", "Home")
            val dashboard = repository.instance("server").dashboards.single()
            val first = repository.createContainer("server", dashboard.id, "First", ContainerLayoutPreset.AdaptiveGrid)
            val second = repository.createContainer("server", dashboard.id, "Second", ContainerLayoutPreset.StatusList)
            repository.addEntity("server", dashboard.id, first, "light.one", CardVariant.Toggle)
            repository.addEntity("server", dashboard.id, first, "sensor.two", CardVariant.Value)

            repository.addEntity("server", dashboard.id, second, "light.one", CardVariant.Toggle)
            val sensor =
                repository
                    .dashboard("server", dashboard.id)
                    .containers[0]
                    .items
                    .last()
            repository.moveItem("server", dashboard.id, sensor.id, second, null)

            val moved = repository.dashboard("server", dashboard.id)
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
    fun migratesV1ToFreshDashboardBlocks() {
        val legacy =
            """
            {
              "schemaVersion": 1,
              "instances": {
                "server": {
                  "activeDashboardId": "dashboard",
                  "dashboards": [{
                    "id": "dashboard",
                    "name": "Office",
                    "scope": {"type":"pl.onegeekypal.homepilot.dashboard.DashboardScope.All"},
                    "rank": 0,
                    "items": [
                      {"id":"one","entityId":"light.one","variant":"Toggle","size":"Compact","rank":0},
                      {"id":"two","entityId":"sensor.two","variant":"Value","size":"Standard","rank":1024},
                      {"id":"three","entityId":"climate.three","variant":"Thermostat","size":"Wide","rank":2048},
                      {"id":"four","entityId":"lock.four","variant":"Security","size":"Hero","rank":3072}
                    ]
                  }]
                }
              }
            }
            """.trimIndent()

        val migrated = Json.decodeFromString<DashboardStoreDocument>(legacy)
        val dashboard =
            migrated.instances
                .getValue("server")
                .dashboards
                .single()
        assertEquals(1, migrated.migratedFromVersion)
        assertTrue(dashboard.containers.isEmpty())
        val encoded = Json.encodeToString(migrated)
        assertTrue("\"schemaVersion\":$DASHBOARD_SCHEMA_VERSION" in encoded)
        assertTrue("\"size\"" !in encoded)
    }

    @Test
    fun migratesV2ToOrderedContainersAndDropsLegacyHeader() {
        val legacy =
            """
            {
              "schemaVersion": 2,
              "instances": {
                "server": {
                  "activeDashboardId": "dashboard",
                  "dashboards": [{
                    "id": "dashboard",
                    "name": "Office",
                    "scope": {"type":"pl.onegeekypal.homepilot.dashboard.DashboardScope.All"},
                    "rank": 0,
                    "header": {"title":"Office","subtitle":"Upstairs","showStatusChips":true},
                    "containers": [
                      {"id":"first","title":"First","rank":0,"layoutPreset":"AdaptiveGrid","items":[]},
                      {"id":"second","title":"Second","rank":1024,"layoutPreset":"StatusList","items":[]}
                    ]
                  }]
                }
              }
            }
            """.trimIndent()

        val migrated = Json.decodeFromString<DashboardStoreDocument>(legacy)
        val dashboard =
            migrated.instances
                .getValue("server")
                .dashboards
                .single()
        assertEquals(2, migrated.migratedFromVersion)
        assertTrue(dashboard.containers.isEmpty())

        val encoded = Json.encodeToString(migrated)
        assertTrue("\"header\"" !in encoded)
        assertEquals(
            dashboard,
            Json
                .decodeFromString<DashboardStoreDocument>(encoded)
                .instances
                .getValue("server")
                .dashboards
                .single(),
        )
    }

    @Test
    fun migratesV3AndRemovesIntroBlockFromPersistence() {
        val legacy =
            """
            {
              "schemaVersion": 3,
              "instances": {
                "server": {
                  "activeDashboardId": "dashboard",
                  "dashboards": [{
                    "id": "dashboard",
                    "name": "Office",
                    "scope": {"type":"pl.onegeekypal.homepilot.dashboard.DashboardScope.All"},
                    "rank": 0,
                    "header": {
                      "id": "intro",
                      "rank": 0,
                      "title": "Office",
                      "subtitle": "Upstairs",
                      "showStatusChips": true
                    },
                    "containers": [
                      {"id":"lights","rank":1024,"layoutPreset":"AdaptiveGrid","items":[]}
                    ]
                  }]
                }
              }
            }
            """.trimIndent()

        val migrated = Json.decodeFromString<DashboardStoreDocument>(legacy)
        val dashboard =
            migrated.instances
                .getValue("server")
                .dashboards
                .single()

        assertEquals(3, migrated.migratedFromVersion)
        assertTrue(dashboard.containers.isEmpty())
        val encoded = Json.encodeToString(migrated)
        assertTrue("\"schemaVersion\":$DASHBOARD_SCHEMA_VERSION" in encoded)
        assertTrue("\"header\"" !in encoded)
        assertTrue("intro" !in encoded)
    }

    @Test
    fun serializesV4DocumentAndPreservesAreaScope() {
        val dashboard =
            DashboardDefinition(
                id = "dashboard",
                name = "Office",
                scope = DashboardScope.Area("office"),
                rank = 0,
                containers = emptyList(),
            )
        val document =
            DashboardStoreDocument(
                instances =
                    mapOf("server" to InstanceDashboards("dashboard", listOf(dashboard))),
            )
        val encoded = Json.encodeToString(document)
        assertEquals(document, Json.decodeFromString<DashboardStoreDocument>(encoded))
    }

    @Test
    fun recognizesFutureSchemaWithoutDecodingOrDowngradingIt() {
        val future = Json.decodeFromString<DashboardStoreDocument>("""{"schemaVersion":99,"futureData":{"x":1}}""")
        assertEquals(99, future.schemaVersion)
        assertTrue(future.instances.isEmpty())
    }

    @Test
    fun decodesSchemaSixAndWritesCurrentSchema() {
        val document =
            Json.decodeFromString<DashboardStoreDocument>(
                """{"schemaVersion":6,"instances":{}}""",
            )

        assertEquals(6, document.migratedFromVersion)
        assertTrue("\"schemaVersion\":$DASHBOARD_SCHEMA_VERSION" in Json.encodeToString(document))
    }

    @Test
    fun validatesNamesDeletesNonemptyBlocksAndPreservesDashboardInvariant() =
        runTest {
            val repository = DashboardRepository(this, null)
            repository.ensureDefaultDashboard("server")
            val home = repository.instance("server").dashboards.single()
            assertFailsWith<IllegalArgumentException> {
                repository.createDashboard("server", " ")
            }
            assertFailsWith<IllegalArgumentException> { repository.deleteDashboard("server", home.id) }
            val container = repository.createContainer("server", home.id, null, ContainerLayoutPreset.AdaptiveGrid)
            repository.addEntity("server", home.id, container, "light.one", CardVariant.Toggle)
            repository.deleteContainer("server", home.id, container)
            val updated = repository.dashboard("server", home.id)
            assertTrue(updated.containers.none { it.id == container })
            assertTrue(updated.containers.flatMap { it.items }.none { it.entityId == "light.one" })
        }

    @Test
    fun commitsDraftAtomicallyAndRejectsConflicts() =
        runTest {
            val repository = DashboardRepository(this, null)
            repository.ensureDefaultDashboard("server")
            val original = repository.instance("server").dashboards.single()
            val draft =
                original.copy(
                    containers =
                        listOf(
                            DashboardContainerDefinition(
                                "second",
                                rank = 2048,
                                layoutPreset = ContainerLayoutPreset.StatusList,
                            ),
                            DashboardContainerDefinition(
                                "first",
                                rank = 0,
                                layoutPreset = ContainerLayoutPreset.AdaptiveGrid,
                            ),
                        ),
                )

            repository.commitDashboardDraft("server", original.id, original, draft)
            val committed = repository.dashboard("server", original.id)
            assertEquals(listOf("first", "second"), committed.containers.sortedBy { it.rank }.map { it.id })
            assertEquals(listOf(0L, DASHBOARD_RANK_STEP), committed.containers.sortedBy { it.rank }.map { it.rank })

            assertFailsWith<IllegalStateException> {
                repository.commitDashboardDraft("server", original.id, original, original)
            }
        }

    @Test
    fun validatesCollapsibleSectionTitleItemsAndAllowsNestedSections() =
        runTest {
            val repository = DashboardRepository(this, null)
            repository.ensureDefaultDashboard("server")
            val original = repository.instance("server").dashboards.single()
            val validSection =
                DashboardContainerDefinition(
                    id = "section",
                    title = "Rooms",
                    rank = 0,
                    blockType = DashboardBlockType.CollapsibleHeaderSection,
                    isCollapsible = true,
                )

            repository.commitDashboardDraft(
                "server",
                original.id,
                original,
                original.copy(containers = listOf(validSection)),
            )
            val committed = repository.dashboard("server", original.id)

            assertFailsWith<IllegalArgumentException> {
                repository.commitDashboardDraft(
                    "server",
                    original.id,
                    committed,
                    committed.copy(containers = listOf(validSection.copy(title = null))),
                )
            }
            repository.commitDashboardDraft(
                "server",
                original.id,
                committed,
                committed.copy(
                    containers =
                        listOf(
                            validSection.copy(
                                children = listOf(validSection.copy(id = "nested", title = "Nested")),
                            ),
                        ),
                ),
            )
            val nestedCommitted = repository.dashboard("server", original.id)
            assertEquals(
                "nested",
                nestedCommitted.containers
                    .single()
                    .children
                    .single()
                    .id,
            )
            assertFailsWith<IllegalArgumentException> {
                repository.commitDashboardDraft(
                    "server",
                    original.id,
                    nestedCommitted,
                    nestedCommitted.copy(
                        containers =
                            listOf(
                                validSection.copy(
                                    items = listOf(DashboardItem("card", "light.one", CardVariant.Toggle, 0)),
                                ),
                            ),
                    ),
                )
            }
        }

    @Test
    fun concurrentMutationsRemainAtomic() =
        runTest {
            val repository = DashboardRepository(this, null)
            repository.ensureDefaultDashboard("server")
            val jobs =
                (1..8).map { index ->
                    launch {
                        repository.createDashboard("server", "Dashboard $index")
                    }
                }
            jobs.forEach { it.join() }
            val dashboards = repository.instance("server").dashboards
            assertEquals(9, dashboards.size)
            assertEquals(dashboards.indices.map { it * DASHBOARD_RANK_STEP }, dashboards.map { it.rank })
        }

    @Test
    fun responsiveResolverDefinesEveryPresetAtEveryWidth() {
        ContainerLayoutPreset.entries.forEach { preset ->
            val layouts = DashboardResponsiveResolver.resolve(preset)
            DashboardWindowClass.entries.forEach { window ->
                assertTrue(layouts.forWindow(window).columns > 0)
            }
        }
        val grid = DashboardResponsiveResolver.resolve(ContainerLayoutPreset.AdaptiveGrid)
        assertEquals(listOf(2, 3, 4), listOf(grid.narrow.columns, grid.regular.columns, grid.wide.columns))
        assertEquals(
            ContainerFlow.Horizontal,
            DashboardResponsiveResolver.resolve(ContainerLayoutPreset.HorizontalStrip).narrow.flow,
        )
    }

    private fun DashboardRepository.instance(instanceId: String): InstanceDashboards =
        document.value.instances.getValue(instanceId)

    private fun DashboardRepository.dashboard(
        instanceId: String,
        dashboardId: String,
    ): DashboardDefinition = instance(instanceId).dashboards.first { it.id == dashboardId }
}
