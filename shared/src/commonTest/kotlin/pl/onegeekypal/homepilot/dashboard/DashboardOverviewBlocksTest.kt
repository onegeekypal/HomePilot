package pl.onegeekypal.homepilot.dashboard

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DashboardOverviewBlocksTest {
    @Test
    fun currentOverviewBlocksHaveTypedContentAndValidGeometry() {
        for (kind in DashboardOverviewKind.entries) {
            val block = overviewBlock(kind, kind.name)
            assertEquals(kind, block.overviewDefinition?.kind)
            block.requireValidOverviewContent()
            block.requireValidResponsiveLayout()
        }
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
        assertFailsWith<IllegalArgumentException> {
            DashboardOverviewPreferences(
                glance = DashboardGlancePreferences(openingPairs = listOf(DashboardOpeningPair("id", ref, ref))),
            ).requireValid()
        }
    }
}
