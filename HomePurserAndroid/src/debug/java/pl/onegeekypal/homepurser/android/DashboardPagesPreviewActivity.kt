package pl.onegeekypal.homepurser.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pl.onegeekypal.homepurser.dashboard.DashboardCommandPhase
import pl.onegeekypal.homepurser.dashboard.DashboardDevicePreviewFixtures
import pl.onegeekypal.homepurser.dashboard.MockDashboardViewModel
import pl.onegeekypal.homepurser.dashboard.WidgetSize
import pl.onegeekypal.homepurser.dashboard.WidgetSpecs
import pl.onegeekypal.homepurser.homeassistant.dataModels.ConnectionState

/**
 * Debug-only: the dashboard pages on the shared sample home, for previews and screenshots.
 * `adb shell am start -n com.example.homepurser.debug/pl.onegeekypal.homepurser.android.DashboardPagesPreviewActivity`
 * Add `--ez gallery true` for every widget kind at every size it supports.
 * Add `--es phase sending` or `--es phase failed` to preview command feedback in the gallery.
 * Sample data only; no Home Assistant connection and no device commands.
 */
class DashboardPagesPreviewActivity : ComponentActivity() {
    private val viewModel = MockDashboardViewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val offline = intent.getBooleanExtra("offline", false)
        val gallery = intent.getBooleanExtra("gallery", false)
        val phase =
            when (intent.getStringExtra("phase")) {
                "sending" -> DashboardCommandPhase.Sending
                "failed" -> DashboardCommandPhase.Failed
                else -> DashboardCommandPhase.Idle
            }
        setContent {
            MyApplicationTheme {
                Surface(Modifier.fillMaxSize().safeDrawingPadding(), color = MaterialTheme.colorScheme.background) {
                    if (gallery) {
                        WidgetGallery(viewModel, phase)
                    } else {
                        DashboardPagesScreen(
                            viewModel = viewModel,
                            connectionState = if (offline) ConnectionState.Disconnected else ConnectionState.Connected,
                            onReconnect = {},
                        )
                    }
                }
            }
        }
    }
}

/** Every device kind at every size it supports, on preview fixtures. Widgets here never send commands. */
@Composable
private fun WidgetGallery(
    viewModel: MockDashboardViewModel,
    phase: DashboardCommandPhase,
) {
    val cards = DashboardDevicePreviewFixtures.cards(phase)
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Text("Widgets", style = MaterialTheme.typography.headlineLarge)
        WidgetSize.entries.forEach { size ->
            val shown = cards.filter { size in WidgetSpecs.spec(it).supportedSizes }
            Text("${size.name} · ${size.columns}×${size.rows}", style = MaterialTheme.typography.titleLarge)
            // As on real pages, large text grows each widget one size.
            val drawn = shownWidgetSize(size)
            WidgetGrid(shown.map { drawn }) {
                shown.forEach { card ->
                    WidgetView(
                        card = card,
                        size = drawn,
                        viewModel = viewModel,
                        history = DashboardDevicePreviewFixtures.history(card),
                        interactive = false,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}
