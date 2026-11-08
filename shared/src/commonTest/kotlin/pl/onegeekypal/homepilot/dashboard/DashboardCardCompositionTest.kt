package pl.onegeekypal.homepilot.dashboard

import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.*
import pl.onegeekypal.homepilot.homeassistant.dataModels.*
import kotlin.test.*

class DashboardCardCompositionTest {
    private val factory = DashboardEntityCardFactory(DashboardEntityResolver())

    private fun entity(
        id: String,
        state: String,
        area: String = "kitchen",
        attributes: JsonObject = JsonObject(emptyMap()),
        advanced: Boolean = false,
    ): ResolvedEntity =
        ResolvedEntity(
            EntityState(id, state, attributes),
            EntityRegistryEntry(
                id,
                id,
                "test",
                deviceId = "device",
                entityCategory = if (advanced) "diagnostic" else null,
            ),
            DeviceRegistryEntry(
                "device",
                areaId = area,
                name = "Kitchen device",
            ),
            AreaInfo(area, area),
        )

    private fun listContent(selection: DashboardEntitySelection) =
        DashboardCardContentDefinition(
            DashboardCardContentType.EntitiesList,
            entitiesList = DashboardEntitiesListDefinition(selection),
        )

    private fun project(
        content: DashboardCardContentDefinition,
        resolved: Map<String, ResolvedEntity>,
    ) = DashboardCardProjector(
        factory,
    ).project(listOf(DashboardItem("card", 0, content)), resolved, emptyMap()).single()

    @Test fun allFamiliesRoundTripAndV12MigrationPreservesGeometryAndIds() {
        val content =
            listOf(
                DashboardCardContentDefinition.entity("light.one", CardVariant.Brightness),
                DashboardCardContentDefinition(
                    DashboardCardContentType.DeviceOverview,
                    deviceOverview = DashboardDeviceOverviewDefinition("device", "light.one", listOf("sensor.power")),
                ),
                listContent(DashboardEntitySelection(entityIds = listOf("light.one", "sensor.power"))),
                DashboardCardContentDefinition(
                    DashboardCardContentType.GroupControl,
                    groupControl =
                        DashboardGroupControlDefinition(
                            DashboardEntitySelection(
                                DashboardSelectionMode.Live,
                                areaId = "kitchen",
                                deviceType = "Lights",
                            ),
                        ),
                ),
                DashboardCardContentDefinition(
                    DashboardCardContentType.Gauge,
                    gauge = DashboardGaugeDefinition("sensor.power", 0.0, 100.0),
                ),
            )
        content.forEach {
            it.requireValidContent()
            assertEquals(it, Json.decodeFromString<DashboardCardContentDefinition>(Json.encodeToString(it)))
        }
        val block =
            DashboardContainerDefinition(
                "grid",
                rank = 19,
                blockType = DashboardBlockType.CardGrid,
                gridCapacity = 8,
                responsiveLayout = DashboardResponsiveLayout(DashboardBreakpointLayout(DashboardLayoutFlow.Wrap, 2)),
                items = listOf(DashboardItem("existing", 43, content[0])),
            )
        val document =
            DashboardStoreDocument(
                instances =
                    mapOf(
                        "server" to
                            InstanceDashboards(
                                "dash",
                                listOf(DashboardDefinition("dash", "Home", rank = 24, containers = listOf(block))),
                            ),
                    ),
            )
        val legacy =
            Json
                .encodeToString(
                    document,
                ).replace("\"schemaVersion\":$DASHBOARD_SCHEMA_VERSION", "\"schemaVersion\":12")
        val migrated = Json.decodeFromString<DashboardStoreDocument>(legacy)
        assertEquals(DASHBOARD_SCHEMA_VERSION, migrated.schemaVersion)
        val migratedDashboard =
            migrated.instances
                .getValue("server")
                .dashboards
                .single()
        assertEquals(
            DashboardOverviewKind.entries,
            migratedDashboard.containers.mapNotNull { it.overviewDefinition?.kind },
        )
        assertEquals(
            block.copy(rank = 3 * DASHBOARD_RANK_STEP),
            migratedDashboard.containers.single { it.id == "grid" },
        )
    }

    @Test fun unionRejectsMissingMismatchedAndExtraPayloads() {
        assertFailsWith<IllegalArgumentException> {
            DashboardCardContentDefinition(DashboardCardContentType.Gauge).requireValidContent()
        }
        assertFailsWith<IllegalArgumentException> {
            DashboardCardContentDefinition(
                DashboardCardContentType.Gauge,
                entity = DashboardEntityCardDefinition("sensor.one", CardVariant.Value),
            ).requireValidContent()
        }
        assertFailsWith<IllegalArgumentException> {
            DashboardCardContentDefinition
                .entity(
                    "sensor.one",
                    CardVariant.Value,
                ).copy(gauge = DashboardGaugeDefinition("sensor.one", 0.0, 1.0))
                .requireValidContent()
        }
    }

    @Test fun fixedMembersKeepOrderAndMissingMembersWhileDeduplicating() {
        val ids = listOf("sensor.two", "sensor.missing", "sensor.two", "sensor.one")
        val content = listContent(DashboardEntitySelection(entityIds = ids))
        val card =
            project(
                content,
                mapOf(
                    "sensor.two" to entity("sensor.two", "2"),
                    "sensor.one" to entity("sensor.one", "1"),
                ),
            )
        assertEquals(listOf("sensor.two", "sensor.missing", "sensor.one"), card.composite!!.members.map { it.entityId })
        assertEquals(DashboardCardKind.Unavailable, card.composite.members[1].kind)
    }

    @Test fun liveSelectionTracksAreaMembershipAndExclusionsWithoutIncludingDiagnosticsOrGroups() {
        val resolved =
            mapOf(
                "light.one" to entity("light.one", "on"),
                "light.two" to entity("light.two", "off"),
                "light.other" to entity("light.other", "off", "office"),
                "light.diag" to entity("light.diag", "on", advanced = true),
                "light.group" to
                    entity(
                        "light.group",
                        "on",
                        attributes = buildJsonObject { putJsonArray("entity_id") { add("light.one") } },
                    ),
            )
        val selection =
            DashboardEntitySelection(
                DashboardSelectionMode.Live,
                areaId = "kitchen",
                deviceType = "Lights",
                excludedEntityIds = listOf("light.two"),
            )
        assertEquals(listOf("light.one"), selection.resolveIds(resolved))
        assertEquals(
            listOf("light.new", "light.one"),
            selection.resolveIds(resolved + ("light.new" to entity("light.new", "off"))),
        )
        assertEquals(emptyList(), selection.resolveIds(resolved + ("light.one" to entity("light.one", "on", "office"))))
    }

    @Test fun projectorInvalidatesForAnyMemberAndMembershipChangeButReusesUnrelatedUpdates() {
        val projector = DashboardCardProjector(factory)
        val content = listContent(DashboardEntitySelection(DashboardSelectionMode.Live, deviceType = "Sensors"))
        val item = DashboardItem("list", 0, content)
        val firstEntities = mapOf("sensor.one" to entity("sensor.one", "1"), "sensor.two" to entity("sensor.two", "2"))
        val first = projector.project(listOf(item), firstEntities, emptyMap()).single()
        assertSame(
            first,
            projector
                .project(
                    listOf(item),
                    firstEntities + ("light.other" to entity("light.other", "on")),
                    emptyMap(),
                ).single(),
        )
        val changed =
            projector
                .project(
                    listOf(item),
                    firstEntities + ("sensor.two" to entity("sensor.two", "20")),
                    emptyMap(),
                ).single()
        assertNotSame(first, changed)
        assertEquals(
            "20",
            changed.composite!!
                .members
                .last()
                .displayState,
        )
        assertEquals(
            3,
            projector
                .project(
                    listOf(item),
                    firstEntities + ("sensor.three" to entity("sensor.three", "3")),
                    emptyMap(),
                ).single()
                .composite!!
                .members.size,
        )
    }

    @Test fun haGroupUsesServerStateAndNativeDomainId() {
        val selection =
            DashboardEntitySelection(DashboardSelectionMode.HomeAssistantGroup, groupEntityId = "light.kitchen")
        val content =
            DashboardCardContentDefinition(
                DashboardCardContentType.GroupControl,
                groupControl = DashboardGroupControlDefinition(selection),
            )
        val resolved =
            mapOf(
                "light.kitchen" to
                    entity(
                        "light.kitchen",
                        "off",
                        attributes = buildJsonObject { putJsonArray("entity_id") { add("light.one") } },
                    ),
                "light.one" to entity("light.one", "on"),
            )
        val card = project(content, resolved)
        assertEquals("off", card.displayState)
        assertEquals("light.kitchen", card.composite!!.groupEntityId)
        assertTrue(card.composite.canControlGroup)
        assertFalse(project(content, emptyMap()).composite!!.canControlGroup)
    }

    @Test fun gaugesNeverTreatInvalidStateAsZeroAndClampOnlyVisualFill() {
        val content =
            DashboardCardContentDefinition(
                DashboardCardContentType.Gauge,
                gauge =
                    DashboardGaugeDefinition(
                        "sensor.one",
                        -10.0,
                        50.0,
                        listOf(
                            DashboardGaugeBand(30.0, DashboardGaugeTone.Warning),
                            DashboardGaugeBand(40.0, DashboardGaugeTone.Critical),
                        ),
                    ),
            )
        for (state in listOf("unknown", "unavailable", "NaN", "Infinity", "broken")) {
            assertNull(
                project(
                    content,
                    mapOf("sensor.one" to entity("sensor.one", state)),
                ).gaugeState!!.value,
            )
        }
        val gauge = project(content, mapOf("sensor.one" to entity("sensor.one", "60"))).gaugeState!!
        assertEquals(60.0, gauge.value)
        assertEquals(1.0, gauge.fraction)
        assertEquals(DashboardGaugeTone.Critical, gauge.tone)
        assertFailsWith<IllegalArgumentException> {
            content.copy(gauge = content.gauge!!.copy(maximum = -10.0)).requireValidContent()
        }
        assertFailsWith<IllegalArgumentException> {
            content
                .copy(
                    gauge = content.gauge!!.copy(bands = listOf(DashboardGaugeBand(90.0, DashboardGaugeTone.Warning))),
                ).requireValidContent()
        }
    }

    @Test fun devicePrimarySelectionRequiresUnambiguousControlAndNeverChangesStoredPrimary() {
        fun candidate(
            id: String,
            domain: String,
        ) = DashboardEntityCandidate(id, id, domain, null, null, deviceId = "device")
        val light = candidate("light.one", "light")
        val switch = candidate("switch.one", "switch")
        val sensor = candidate("sensor.power", "sensor")
        val device =
            DashboardDeviceCandidate("device", "Plug", listOf(light.entityId, switch.entityId, sensor.entityId))
        val draft = DashboardCardCatalog.newDraft(DashboardCardContentType.DeviceOverview)
        assertEquals("", draft.choosingDevice(device, listOf(light, switch, sensor)).entityId)
        assertEquals("light.one", draft.choosingDevice(device, listOf(light, sensor)).entityId)
        val content = draft.choosingDevice(device, listOf(light, sensor)).content()
        val card = project(content, mapOf("sensor.power" to entity("sensor.power", "20")))
        assertEquals("light.one", card.composite!!.primaryEntityId)
        assertEquals(
            DashboardCardKind.Unavailable,
            card.composite.members
                .first()
                .kind,
        )
    }

    @Test fun capabilitiesHideUnsupportedVariantsAndRejectDispatch() {
        val onOff =
            entity(
                "light.one",
                "on",
                attributes = buildJsonObject { putJsonArray("supported_color_modes") { add("onoff") } },
            )
        assertFalse(CardVariant.Brightness in factory.capabilityVariants("light.one", onOff))
        assertFailsWith<IllegalArgumentException> {
            factory.requireActionSupported("light.one", onOff, DashboardAction.SetPercentage(50))
        }
        val cover = entity("cover.one", "closed", attributes = buildJsonObject { put("supported_features", 1) })
        assertFailsWith<IllegalArgumentException> {
            factory.requireActionSupported(
                "cover.one",
                cover,
                DashboardAction.Stop,
            )
        }
        assertFailsWith<IllegalArgumentException> {
            factory.requireActionSupported(
                "light.one",
                onOff.copy(state = onOff.state.copy(state = "unavailable")),
                DashboardAction.Primary,
            )
        }
    }

    @Test fun composerSeparatesSourcesCapabilitiesArchetypesAndPresentations() {
        val humidity =
            DashboardEntityCandidate(
                entityId = "sensor.humidity",
                title = "Humidity",
                domain = "sensor",
                areaId = "kitchen",
                areaName = "Kitchen",
                unit = "%",
                numeric = true,
            )
        val recommendations = DashboardCardComposer.recommendations(humidity)
        assertEquals(listOf("value", "gauge", "status"), recommendations.map { it.recipe.id })
        assertEquals(DashboardCardArchetype.Metric, recommendations.first().recipe.archetype)
        assertEquals(DashboardCardSourceKind.Entity, DashboardCardComposer.capabilities(humidity).source.kind)

        val value = DashboardCardComposer.draftFor(DashboardCardCatalog.recipes.first { it.id == "value" }, humidity)
        val status = DashboardCardComposer.draftFor(DashboardCardCatalog.recipes.first { it.id == "status" }, humidity)
        assertEquals(CardVariant.Value, value.variant)
        assertEquals(CardVariant.Status, status.variant)

        val light =
            humidity.copy(
                entityId = "light.kitchen",
                domain = "light",
                numeric = false,
                canToggle = true,
                unit = null,
            )
        val control = DashboardCardComposer.recommended(light)
        assertEquals("control", control.id)
        assertEquals(CardVariant.Toggle, DashboardCardComposer.draftFor(control, light).variant)
    }

    @Test fun groupDispatchKeepsIndividualOutcomesAndDoesNotRetryUnknownResults() =
        runTest {
            val outcomes = mutableListOf<DashboardCommandResult>()
            val calls = mutableListOf<String>()
            runGroupCommands(
                listOf("light.ok", "switch.bad", "fan.timeout", "light.offline", "light.ok"),
                false,
                eligible = { it != "light.offline" },
                execute = { call ->
                    val id = call.payload["entity_id"]!!.jsonPrimitive.content
                    calls.add(id)
                    assertEquals("turn_off", call.service)
                    when (id) {
                        "switch.bad" -> error("Rejected")
                        "fan.timeout" -> withTimeout(1) { delay(10) }
                        else -> Unit
                    }
                },
                onResult = outcomes::add,
            )
            assertEquals(listOf("light.ok", "switch.bad", "fan.timeout"), calls)
            assertEquals(
                listOf(
                    DashboardCommandStatus.Accepted,
                    DashboardCommandStatus.Failed,
                    DashboardCommandStatus.Uncertain,
                    DashboardCommandStatus.Skipped,
                ),
                outcomes.map {
                    it.status
                },
            )
            val retryIds = outcomes.filter { it.status == DashboardCommandStatus.Failed }.map { it.entityId }
            assertEquals(listOf("switch.bad"), retryIds)
        }

    @Test fun ktorTimeoutsRemainUncertainAndDoNotStopOtherMembers() =
        runTest {
            val outcomes = mutableListOf<DashboardCommandResult>()
            runGroupCommands(
                listOf("light.request", "light.socket", "light.ok"),
                true,
                eligible = { true },
                execute = { call ->
                    when (call.payload["entity_id"]!!.jsonPrimitive.content) {
                        "light.request" -> throw HttpRequestTimeoutException(
                            "http://homeassistant/api/services/light/turn_on",
                            6_000L,
                        )

                        "light.socket" -> throw SocketTimeoutException("Response timed out")
                    }
                },
                onResult = outcomes::add,
            )
            assertEquals(
                listOf(
                    DashboardCommandStatus.Uncertain,
                    DashboardCommandStatus.Uncertain,
                    DashboardCommandStatus.Accepted,
                ),
                outcomes.map {
                    it.status
                },
            )
            assertTrue(outcomes.none { it.status == DashboardCommandStatus.Failed })
        }
}
