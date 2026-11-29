package pl.onegeekypal.homepilot.dashboard

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import pl.onegeekypal.homepilot.homeassistant.dataModels.AreaInfo
import pl.onegeekypal.homepilot.homeassistant.dataModels.DeviceRegistryEntry
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityRegistryEntry
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityState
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
    fun windowClassesUseAvailableWidthBoundaries() {
        assertEquals(DashboardWindowClass.Narrow, dashboardWindowClassForWidth(599.0))
        assertEquals(DashboardWindowClass.Regular, dashboardWindowClassForWidth(600.0))
        assertEquals(DashboardWindowClass.Regular, dashboardWindowClassForWidth(839.0))
        assertEquals(DashboardWindowClass.Wide, dashboardWindowClassForWidth(840.0))
    }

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
                item.withEntityOptions(CardOptions(showName = false, showState = false)),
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
    fun blockingWarningsOnlyMarkLocalSaveBlockers() {
        fun child(id: String) = DashboardContainerDefinition(id = id, rank = id.length.toLong())
        val fixedSection =
            DashboardContainerDefinition(
                id = "section",
                rank = 0,
                blockType = DashboardBlockType.VerticalSection,
                sectionAxis = DashboardSectionAxis.Horizontal,
                sectionHorizontalMode = DashboardSectionHorizontalMode.Fixed,
                sectionFixedBlockCount = 3,
                children = listOf(child("one"), child("two"), child("three")),
            )
        val gridItem = DashboardItem("one", "light.one", CardVariant.Toggle, 0)
        val grid =
            DashboardContainerDefinition(
                id = "grid",
                rank = 0,
                blockType = DashboardBlockType.CardGrid,
                gridRows = 1,
                gridColumns = 1,
                items = listOf(gridItem),
            )

        assertFalse(fixedSection.hasBlockingWarning())
        assertFalse(fixedSection.copy(children = fixedSection.children + child("four")).hasBlockingWarning())
        assertFalse(grid.hasBlockingWarning())
        assertTrue(grid.copy(gridCapacity = 1, items = grid.items + gridItem.copy(id = "two")).hasBlockingWarning())
        assertTrue(fixedSection.copy(isCollapsible = true, title = null).hasBlockingWarning())
    }

    @Test
    fun cardSizesMapToFixedRowSpansAndResolverPreservesThem() {
        fun resolvedSize(size: DashboardCardSize) =
            DashboardResponsiveResolver
                .resolve(
                    DashboardContainerDefinition(
                        id = size.name,
                        rank = 0,
                        blockType = DashboardBlockType.FeatureCard,
                        cardSize = size,
                    ),
                ).narrow.cardSize

        assertEquals(112, DashboardCardHeightLattice.points(DashboardCardSize.Small))
        assertEquals(236, DashboardCardHeightLattice.points(DashboardCardSize.Medium))
        assertEquals(360, DashboardCardHeightLattice.points(DashboardCardSize.Large))
        assertEquals(112, DashboardCardHeightLattice.blockHeight(1))
        assertEquals(236, DashboardCardHeightLattice.blockHeight(2))
        assertEquals(360, DashboardCardHeightLattice.blockHeight(3))
        assertEquals(1, DashboardCardSize.Small.rowSpan)
        assertEquals(2, DashboardCardSize.Medium.rowSpan)
        assertEquals(3, DashboardCardSize.Large.rowSpan)
        DashboardCardSize.entries.forEach { size -> assertEquals(size, resolvedSize(size)) }
    }

    @Test
    fun responsiveLayoutsCascadeOverridesAndKeepGridCapacityFixed() {
        val grid =
            DashboardContainerDefinition(
                id = "grid",
                rank = 0,
                blockType = DashboardBlockType.CardGrid,
                gridCapacity = 9,
                responsiveLayout =
                    DashboardResponsiveLayout(
                        phone = DashboardBreakpointLayout(DashboardLayoutFlow.Wrap, 2),
                        smallTablet = DashboardBreakpointOverride(itemsAcross = 4),
                        largeTablet = DashboardBreakpointOverride(itemsAcross = 6),
                    ),
            )

        val layouts = DashboardResponsiveResolver.resolve(grid)
        assertEquals(listOf(2, 4, 6), listOf(layouts.narrow.columns, layouts.regular.columns, layouts.wide.columns))
        assertEquals(
            listOf(5, 3, 2),
            listOf(layouts.narrow.reservedRows, layouts.regular.reservedRows, layouts.wide.reservedRows),
        )
        assertEquals(9, grid.cardCapacity())
    }

    @Test
    fun responsiveItemsAcrossLimitsAreValidatedPerWindowClass() {
        fun grid(layout: DashboardResponsiveLayout) =
            DashboardContainerDefinition(
                id = "grid",
                rank = 0,
                blockType = DashboardBlockType.CardGrid,
                responsiveLayout = layout,
            )

        assertFailsWith<IllegalArgumentException> {
            grid(
                DashboardResponsiveLayout(DashboardBreakpointLayout(DashboardLayoutFlow.Wrap, 3)),
            ).requireValidResponsiveLayout()
        }
        assertFailsWith<IllegalArgumentException> {
            grid(
                DashboardResponsiveLayout(
                    DashboardBreakpointLayout(DashboardLayoutFlow.Wrap, 2),
                    smallTablet = DashboardBreakpointOverride(itemsAcross = 5),
                ),
            ).requireValidResponsiveLayout()
        }
        assertFailsWith<IllegalArgumentException> {
            grid(
                DashboardResponsiveLayout(
                    DashboardBreakpointLayout(DashboardLayoutFlow.Wrap, 2),
                    largeTablet = DashboardBreakpointOverride(itemsAcross = 7),
                ),
            ).requireValidResponsiveLayout()
        }
    }

    @Test
    fun presentationPolicyProgressivelyRevealsSelectedAndSupportingControls() {
        val cover =
            DashboardCard(
                itemId = "cover",
                entityId = "cover.blind",
                kind = DashboardCardKind.Cover,
                title = "Blind",
                displayState = "open",
                variant = CardVariant.Position,
                isOn = true,
                percentage = 50,
            )
        val small = DashboardCardPresentationPolicy.resolve(cover, DashboardCardSize.Small)
        val medium = DashboardCardPresentationPolicy.resolve(cover, DashboardCardSize.Medium)
        val large = DashboardCardPresentationPolicy.resolve(cover, DashboardCardSize.Large)

        assertEquals(DashboardPrimaryActionPlacement.Inline, small.primaryActionPlacement)
        assertFalse(small.showsVariantControl)
        assertTrue(small.offersMoreControls)
        assertTrue(medium.showsVariantControl)
        assertFalse(medium.showsSupportingControls)
        assertTrue(medium.offersMoreControls)
        assertTrue(large.showsVariantControl)
        assertTrue(large.showsSupportingControls)
        assertFalse(large.offersMoreControls)

        val sensor = cover.copyEntity(kind = DashboardCardKind.Sensor, variant = CardVariant.Value)
        DashboardCardSize.entries.forEach { size ->
            val presentation = DashboardCardPresentationPolicy.resolve(sensor, size)
            assertEquals(DashboardPrimaryActionPlacement.None, presentation.primaryActionPlacement)
            assertFalse(presentation.offersMoreControls)
        }
    }

    @Test
    fun primaryActionsUseExplicitControlsAndRetainUnlockConfirmation() {
        listOf(DashboardCardKind.Light, DashboardCardKind.Toggle, DashboardCardKind.Fan).forEach { kind ->
            val card = entityCard("light.lamp", kind, isOn = false)
            DashboardCardSize.entries.forEach { size ->
                val presentation = DashboardCardPresentationPolicy.resolve(card, size)
                assertEquals(DashboardPrimaryActionPlacement.Inline, presentation.primaryActionPlacement)
                assertEquals("Turn on", presentation.primaryAction?.label)
            }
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
        DashboardCardSize.entries.forEach { size ->
            val action = DashboardCardPresentationPolicy.resolve(lock, size)
            assertEquals(DashboardPrimaryActionPlacement.Inline, action.primaryActionPlacement)
            assertEquals("Unlock", action.primaryAction?.label)
            assertTrue(action.primaryAction?.requiresConfirmation == true)
        }
    }

    @Test
    fun coverPrimaryActionsRespectReportedCapabilities() {
        val cover =
            DashboardCard(
                itemId = "cover",
                entityId = "cover.blind",
                kind = DashboardCardKind.Cover,
                title = "Blind",
                displayState = "open",
                variant = CardVariant.Status,
            )
        val unsupported = cover.copy(entityCard = requireNotNull(cover.entityCard).copy(canClose = false))
        val presentation = DashboardCardPresentationPolicy.resolve(unsupported, DashboardCardSize.Small)
        assertEquals(DashboardPrimaryActionPlacement.None, presentation.primaryActionPlacement)
        assertEquals(null, presentation.primaryAction)
    }

    private fun entityCard(
        entityId: String,
        kind: DashboardCardKind,
        isOn: Boolean? = null,
        variant: CardVariant = CardVariant.Toggle,
    ) = DashboardCard(
        itemId = "item",
        contentType = DashboardCardContentType.Entity,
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
