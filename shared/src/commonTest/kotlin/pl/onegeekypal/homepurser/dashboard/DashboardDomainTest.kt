package pl.onegeekypal.homepurser.dashboard

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import pl.onegeekypal.homepurser.homeassistant.dataModels.AreaInfo
import pl.onegeekypal.homepurser.homeassistant.dataModels.DeviceRegistryEntry
import pl.onegeekypal.homepurser.homeassistant.dataModels.EntityRegistryEntry
import pl.onegeekypal.homepurser.homeassistant.dataModels.EntityState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class DashboardDomainTest {
    private val resolver = DashboardEntityResolver()
    private val factory = DashboardEntityCardFactory(resolver)

    @Test
    fun resolvesEntityAreaBeforeInheritedDeviceArea() {
        val states = listOf(EntityState("light.one", "on"), EntityState("light.two", "off"))
        val registries =
            listOf(
                EntityRegistryEntry("light.one", "one", "test", areaId = "entity-area", deviceId = "device"),
                EntityRegistryEntry("light.two", "two", "test", deviceId = "device"),
            )
        val resolved =
            resolver.resolve(
                states,
                registries,
                listOf(DeviceRegistryEntry(id = "device", areaId = "device-area")),
                listOf(AreaInfo("entity-area", "Entity Area"), AreaInfo("device-area", "Device Area")),
            )
        assertEquals("entity-area", resolved.getValue("light.one").area?.id)
        assertEquals("device-area", resolved.getValue("light.two").area?.id)
    }

    @Test
    fun candidatesIncludeEntitiesFromEveryArea() {
        val resolved =
            resolver.resolve(
                listOf(EntityState("light.office", "on"), EntityState("light.kitchen", "off")),
                listOf(
                    EntityRegistryEntry("light.office", "office", "test", areaId = "office"),
                    EntityRegistryEntry("light.kitchen", "kitchen", "test", areaId = "kitchen"),
                ),
                emptyList(),
                listOf(AreaInfo("office", "Office"), AreaInfo("kitchen", "Kitchen")),
            )

        assertEquals(
            setOf("light.office", "light.kitchen"),
            resolver.candidates(resolved).mapTo(mutableSetOf(), DashboardEntityCandidate::entityId),
        )
    }

    @Test
    fun basicCandidatesAreCatalogCandidatesWithoutAdvancedEntriesInSameOrder() {
        val resolved =
            resolver.resolve(
                listOf(
                    EntityState("sensor.kitchen_signal", "-60"),
                    EntityState("light.kitchen", "off"),
                    EntityState("switch.office_config", "on"),
                    EntityState("light.office", "on"),
                    EntityState("sensor.hall", "21"),
                ),
                listOf(
                    EntityRegistryEntry(
                        "sensor.kitchen_signal",
                        "signal",
                        "test",
                        areaId = "kitchen",
                        entityCategory = "diagnostic",
                    ),
                    EntityRegistryEntry("light.kitchen", "kitchen", "test", areaId = "kitchen"),
                    EntityRegistryEntry(
                        "switch.office_config",
                        "config",
                        "test",
                        areaId = "office",
                        entityCategory = "config",
                    ),
                    EntityRegistryEntry("light.office", "office", "test", areaId = "office"),
                ),
                emptyList(),
                listOf(AreaInfo("office", "Office"), AreaInfo("kitchen", "Kitchen")),
            )

        val catalog = resolver.candidates(resolved, includeAdvanced = true)
        assertTrue(catalog.any(DashboardEntityCandidate::isAdvanced))
        assertEquals(resolver.candidates(resolved), catalog.filterNot(DashboardEntityCandidate::isAdvanced))
    }

    @Test
    fun factoryParsesAttributesAndFallsBackSafely() {
        val state =
            EntityState(
                "light.one",
                "on",
                JsonObject(mapOf("friendly_name" to JsonPrimitive("Desk"), "brightness" to JsonPrimitive(128))),
            )
        val entity = ResolvedEntity(state, null, null, null)
        val item = DashboardItem("item", "light.one", CardVariant.Brightness, 0)
        val card = factory.create(item, entity, CardActionState())
        assertEquals(DashboardCardKind.Light, card.kind)
        assertEquals("Desk", card.title)
        assertEquals("Desk", card.semanticTitle)
        assertEquals("on", card.semanticState)
        assertEquals(50, card.percentage)

        val visuallyHidden =
            factory.create(
                item.copy(options = CardOptions(showName = false, showState = false)),
                entity,
                CardActionState(),
            )
        assertEquals("", visuallyHidden.title)
        assertEquals("", visuallyHidden.displayState)
        assertEquals("Desk", visuallyHidden.semanticTitle)
        assertEquals("on", visuallyHidden.semanticState)

        val unavailable = factory.create(item, null, CardActionState())
        assertEquals(DashboardCardKind.Unavailable, unavailable.kind)
    }

    @Test
    fun projectorReusesUnchangedCards() {
        val projector = DashboardCardProjector(factory)
        val item = DashboardItem("item", "sensor.one", CardVariant.Value, 0)
        val resolved = mapOf("sensor.one" to ResolvedEntity(EntityState("sensor.one", "1"), null, null, null))
        val first = projector.project(listOf(item), resolved, emptyMap()).single()
        val second = projector.project(listOf(item), resolved, emptyMap()).single()
        assertSame(first, second)

        val changed = mapOf("sensor.one" to ResolvedEntity(EntityState("sensor.one", "2"), null, null, null))
        assertTrue(projector.project(listOf(item), changed, emptyMap()).single() !== first)
    }

    @Test
    fun actionDispatcherMapsCoreServices() {
        val dispatcher = DashboardActionDispatcher()
        val light = entityCard(entityId = "light.one", kind = DashboardCardKind.Light, isOn = false)
        assertEquals("turn_on", dispatcher.serviceCall(light, DashboardAction.Primary).service)
        val brightness = dispatcher.serviceCall(light, DashboardAction.SetPercentage(150))
        assertEquals(100, brightness.payload["brightness_pct"]?.toString()?.toInt())

        val climate = light.copyEntity(entityId = "climate.office", kind = DashboardCardKind.Climate)
        val hvac = dispatcher.serviceCall(climate, DashboardAction.SetHvacMode("heat"))
        assertEquals("set_hvac_mode", hvac.service)
        assertEquals("\"heat\"", hvac.payload["hvac_mode"].toString())

        val closedCover = light.copyEntity(entityId = "cover.blind", kind = DashboardCardKind.Cover, isOn = false)
        assertEquals("open_cover", dispatcher.serviceCall(closedCover, DashboardAction.Primary).service)
        assertEquals(
            "close_cover",
            dispatcher.serviceCall(closedCover.copyEntity(isOn = true), DashboardAction.Primary).service,
        )
    }

    @Test
    fun climateFactoryParsesOnlyValidModes() {
        val modes =
            buildJsonArray {
                add(JsonPrimitive("heat"))
                add(JsonObject(emptyMap()))
                add(JsonPrimitive("off"))
            }
        val entity =
            ResolvedEntity(
                EntityState("climate.office", "heat", JsonObject(mapOf("hvac_modes" to modes))),
                null,
                null,
                null,
            )
        val item = DashboardItem("item", "climate.office", CardVariant.Status, 0)
        val card = factory.create(item, entity, CardActionState())
        assertEquals(listOf("heat", "off"), card.modes)
        assertEquals("heat", card.selectedMode)
    }

    @Test
    fun quickActionsUseExplicitControlsAndRetainUnlockConfirmation() {
        listOf(DashboardCardKind.Light, DashboardCardKind.Toggle, DashboardCardKind.Fan).forEach { kind ->
            assertEquals("Turn on", entityCard("light.lamp", kind, isOn = false).quickAction()?.label)
        }
        val lock =
            DashboardCard(
                itemId = "lock",
                entityId = "lock.front",
                kind = DashboardCardKind.Lock,
                title = "Front door",
                displayState = "locked",
                variant = CardVariant.Status,
            )
        assertEquals("Unlock", lock.quickAction()?.label)
        assertTrue(lock.quickAction()?.requiresConfirmation == true)
        assertEquals(null, entityCard("sensor.one", DashboardCardKind.Sensor).quickAction())
    }

    @Test
    fun coverQuickActionsRespectReportedCapabilities() {
        val cover =
            DashboardCard(
                itemId = "cover",
                entityId = "cover.blind",
                kind = DashboardCardKind.Cover,
                title = "Blind",
                displayState = "open",
                variant = CardVariant.Status,
            )
        assertEquals("Close", cover.quickAction()?.label)
        val unsupported = cover.copy(entityCard = requireNotNull(cover.entityCard).copy(canClose = false))
        assertEquals(null, unsupported.quickAction())
    }

    @Test
    fun capabilitiesHideUnsupportedVariantsAndRejectDispatch() {
        val onOff =
            ResolvedEntity(
                EntityState(
                    "light.one",
                    "on",
                    JsonObject(mapOf("supported_color_modes" to buildJsonArray { add(JsonPrimitive("onoff")) })),
                ),
                null,
                null,
                null,
            )
        assertFalse(CardVariant.Brightness in factory.capabilityVariants("light.one", onOff))
        assertFailsWith<IllegalArgumentException> {
            factory.requireActionSupported("light.one", onOff, DashboardAction.SetPercentage(50))
        }
        val cover =
            ResolvedEntity(
                EntityState("cover.one", "closed", JsonObject(mapOf("supported_features" to JsonPrimitive(1)))),
                null,
                null,
                null,
            )
        assertFailsWith<IllegalArgumentException> {
            factory.requireActionSupported("cover.one", cover, DashboardAction.Stop)
        }
        assertFailsWith<IllegalArgumentException> {
            factory.requireActionSupported(
                "light.one",
                onOff.copy(state = onOff.state.copy(state = "unavailable")),
                DashboardAction.Primary,
            )
        }
    }

    private fun entityCard(
        entityId: String,
        kind: DashboardCardKind,
        isOn: Boolean? = null,
        variant: CardVariant = CardVariant.Toggle,
    ) = DashboardCard(
        itemId = "item",
        title = "Light",
        displayState = if (isOn == true) "on" else "off",
        entityCard = DashboardEntityCardUiState(entityId, kind, variant, isOn),
        isActive = isOn == true,
    )

    private fun DashboardCard.copyEntity(
        entityId: String = requireNotNull(entityCard).entityId,
        kind: DashboardCardKind = requireNotNull(entityCard).kind,
        isOn: Boolean? = requireNotNull(entityCard).isOn,
        variant: CardVariant = requireNotNull(entityCard).variant,
    ): DashboardCard {
        val updated = requireNotNull(entityCard).copy(entityId = entityId, kind = kind, isOn = isOn, variant = variant)
        return copy(entityCard = updated, isActive = isOn == true)
    }
}
