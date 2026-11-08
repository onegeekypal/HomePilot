package pl.onegeekypal.homepilot.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pl.onegeekypal.homepilot.dashboard.DashboardDevicePreviewFixtures
import pl.onegeekypal.homepilot.dashboard.DashboardRoomDesign
import pl.onegeekypal.homepilot.dashboard.MockDashboardViewModel
import pl.onegeekypal.homepilot.dashboard.dashboardWindowClassForWidth

class DashboardRoomGalleryActivity : ComponentActivity() {
    private val viewModel = MockDashboardViewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val design = intent.getStringExtra(EXTRA_ROOM_DESIGN).toRoomDesign()
        val summary = intent.getBooleanExtra(EXTRA_ROOM_SUMMARY, false)

        setContent {
            val systemDark = isSystemInDarkTheme()
            var darkTheme by remember {
                mutableStateOf(
                    if (intent.hasExtra(EXTRA_DARK)) intent.getBooleanExtra(EXTRA_DARK, false) else systemDark,
                )
            }
            MyApplicationTheme(darkTheme = darkTheme) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(
                                    WindowInsets.safeDrawing,
                                ).verticalScroll(rememberScrollState())
                                .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("Sample devices — not live", style = MaterialTheme.typography.headlineSmall)
                        Text("Read-only preview", style = MaterialTheme.typography.bodySmall)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Dark theme", modifier = Modifier.weight(1f))
                            Switch(checked = darkTheme, onCheckedChange = { darkTheme = it })
                        }
                        BoxWithConstraints {
                            val state =
                                remember(design, summary) {
                                    DashboardDevicePreviewFixtures.roomBlock(design, summary)
                                }
                            DashboardDynamicBlockContent(
                                dynamic = state,
                                windowClass = dashboardWindowClassForWidth(maxWidth.value.toDouble()),
                                editing = true,
                                viewModel = viewModel,
                                controlsEnabled = false,
                            )
                        }
                    }
                }
            }
        }
    }

    private fun String?.toRoomDesign(): DashboardRoomDesign =
        when (this) {
            "ledger" -> DashboardRoomDesign.Ledger
            "grid" -> DashboardRoomDesign.DeviceGrid
            else -> DashboardRoomDesign.Panels
        }

    private companion object {
        const val EXTRA_ROOM_DESIGN = "room-design"
        const val EXTRA_ROOM_SUMMARY = "room-summary"
        const val EXTRA_DARK = "dark"
    }
}
