package pl.onegeekypal.homepurser.dashboard

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.flowOf
import pl.onegeekypal.homepurser.homeassistant.HomeAssistantRepository

/**
 * Preview and UI-test ViewModel. It renders [DashboardSampleHome] through the production page
 * composer, so previews match what new users see. Layout edits stay in memory; device commands
 * are never sent because the repository never connects.
 */
class MockDashboardViewModel :
    DashboardViewModel(
        homeAssistantRepository =
            HomeAssistantRepository(
                scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
                skipSessionRestore = true,
            ),
        pageSourceOverride = flowOf(DashboardSampleHome.pageSource()),
        historyOverride = DashboardSampleHome.histories(),
    )
