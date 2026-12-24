package pl.onegeekypal.homepurser.dashboard

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DashboardGridEngineTest {
    @Test
    fun phonesGetFourColumnsAndTabletsAnEvenNumberMore() {
        assertEquals(4, DashboardGridEngine.columns(370.0))
        assertEquals(4, DashboardGridEngine.columns(320.0))
        val tablet = DashboardGridEngine.columns(1000.0)
        assertTrue(tablet in 8..12)
        assertEquals(0, tablet % 2)
        assertEquals(12, DashboardGridEngine.columns(4000.0))
    }

    @Test
    fun smallWidgetsFillTheHoleBesideALargeOne() {
        val sizes = listOf(WidgetSize.Large, WidgetSize.Small, WidgetSize.Small)
        val placements = DashboardGridEngine.pack(sizes, 4)
        assertEquals(WidgetPlacement(0, 0, 0, 2, 2), placements[0])
        assertEquals(WidgetPlacement(1, 2, 0, 2, 1), placements[1])
        assertEquals(WidgetPlacement(2, 2, 1, 2, 1), placements[2])
    }

    @Test
    fun widgetsNeverOverlapAndPackingIsDeterministic() {
        val sizes = WidgetSize.entries.flatMap { listOf(it, it) }.shuffled(kotlin.random.Random(7))
        val first = DashboardGridEngine.pack(sizes, 4)
        assertEquals(first, DashboardGridEngine.pack(sizes, 4))
        val cells =
            first.flatMap { p ->
                (p.row until p.row + p.rows).flatMap { r ->
                    (
                        p.column until
                            p.column + p.columns
                    ).map { r to it }
                }
            }
        assertEquals(cells.size, cells.toSet().size)
        assertTrue(first.all { it.column + it.columns <= 4 })
    }

    @Test
    fun layoutHeightCountsOnlyUsedRows() {
        val layout = DashboardGridEngine.layout(listOf(WidgetSize.Small, WidgetSize.Small), 370.0)
        assertEquals(1, layout.rowCount)
        assertEquals(layout.unit, layout.totalHeight, 0.001)
        assertEquals(370.0, layout.widthOf(WidgetPlacement(0, 0, 0, 4, 1)), 0.001)
        assertEquals(0.0, DashboardGridEngine.layout(emptyList(), 370.0).totalHeight)
    }

    @Test
    fun movingReordersWithoutLosingItems() {
        assertEquals(listOf("b", "c", "a"), DashboardGridEngine.moved(listOf("a", "b", "c"), 0, 2))
        assertEquals(listOf("a", "b"), DashboardGridEngine.moved(listOf("a", "b"), 5, 0))
    }
}

class WidgetSpecsTest {
    @Test
    fun everySampleDeviceHasASupportedDefaultSizeThatFitsAPhone() {
        DashboardDevicePreviewFixtures.cards(DashboardCommandPhase.Idle).forEach { card ->
            val spec = WidgetSpecs.spec(card)
            assertTrue(spec.defaultSize in spec.supportedSizes, card.title)
            assertTrue(spec.supportedSizes.all { it.columns <= DashboardGridEngine.MIN_COLUMNS }, card.title)
        }
    }

    @Test
    fun unsupportedRequestsFallBackToTheClosestSupportedSize() {
        val toggle =
            DashboardDevicePreviewFixtures.cards(DashboardCommandPhase.Idle).first {
                it.kind ==
                    DashboardCardKind.Toggle
            }
        assertEquals(WidgetSize.Wide, WidgetSpecs.fit(toggle, WidgetSize.Wide))
        assertEquals(WidgetSize.Wide, WidgetSpecs.fit(toggle, WidgetSize.Hero))
        assertEquals(WidgetSize.Mini, WidgetSpecs.fit(toggle, WidgetSize.Mini))
        assertEquals(WidgetSize.Small, WidgetSpecs.fit(toggle, null))
    }

    @Test
    fun readingsAndThermostatsHaveNoOneTapAction() {
        val cards = DashboardDevicePreviewFixtures.cards(DashboardCommandPhase.Idle)
        assertEquals(null, WidgetSpecs.spec(cards.first { it.kind == DashboardCardKind.Sensor }).quickAction)
        assertEquals(null, WidgetSpecs.spec(cards.first { it.kind == DashboardCardKind.Climate }).quickAction)
        val lock = WidgetSpecs.spec(cards.first { it.entityId == "lock.front" }).quickAction
        assertTrue(lock?.requiresConfirmation == true)
    }

    @Test
    fun accessibilitySizesGrowInsteadOfClipping() {
        assertEquals(WidgetSize.Small, WidgetSpecs.accessible(WidgetSize.Mini))
        assertEquals(WidgetSize.Wide, WidgetSpecs.accessible(WidgetSize.Small))
        assertEquals(WidgetSize.Hero, WidgetSpecs.accessible(WidgetSize.Large))
    }

    @Test
    fun everySizeAKindOffersShowsMoreThanTheSizeBelowIt() {
        DashboardDevicePreviewFixtures.cards(DashboardCommandPhase.Idle).forEach { card ->
            val contents = WidgetSpecs.spec(card).supportedSizes.map { WidgetSpecs.content(card, it) }
            assertEquals(contents.size, contents.toSet().size, "${card.title}: $contents")
        }
    }

    @Test
    fun contentFollowsTheMatrix() {
        val cards = DashboardDevicePreviewFixtures.cards(DashboardCommandPhase.Idle)
        val climate = cards.first { it.kind == DashboardCardKind.Climate }
        assertEquals(WidgetContent.Reading, WidgetSpecs.content(climate, WidgetSize.Small))
        assertEquals(WidgetContent.Dial, WidgetSpecs.content(climate, WidgetSize.Large))
        assertEquals(WidgetContent.DialGraph, WidgetSpecs.content(climate, WidgetSize.Hero))
        val toggle = cards.first { it.kind == DashboardCardKind.Toggle }
        assertEquals(WidgetContent.Switch, WidgetSpecs.content(toggle, WidgetSize.Wide))
        // Larger text can grow a widget past what its kind offers; it still gets real content.
        assertEquals(WidgetContent.Switch, WidgetSpecs.content(toggle, WidgetSize.Hero))
        assertTrue(WidgetContent.Sparkline.needsHistory)
        assertFalse(WidgetContent.Slab.needsHistory)
    }
}
