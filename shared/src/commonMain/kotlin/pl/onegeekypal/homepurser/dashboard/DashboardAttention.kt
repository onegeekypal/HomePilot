package pl.onegeekypal.homepurser.dashboard

/** Why a device appears in the Home attention banner. */
enum class DashboardAttentionCategory { Smoke, Gas, Moisture, Safety, LowBattery }

/** One device that needs the user's attention: a safety alarm or a low battery. */
data class DashboardOverviewIssue(
    val entityId: String,
    val title: String,
    val category: DashboardAttentionCategory,
)
