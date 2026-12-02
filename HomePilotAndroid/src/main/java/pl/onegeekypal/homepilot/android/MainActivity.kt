package pl.onegeekypal.homepilot.android

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.KeyboardShortcutGroup
import android.view.Menu
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.launch
import pl.onegeekypal.homepilot.android.viewmodel.AndroidSharedViewModels
import pl.onegeekypal.homepilot.store.setCacheAndFiles

@FlowPreview
class MainActivity : ComponentActivity() {
    private var callbackUrl by mutableStateOf<String?>(null)
    private var networkAllowed by mutableStateOf(false)
    private val networkPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            updateNetworkPermission()
        }

    private fun updateNetworkPermission() {
        val allowed =
            !needsLocalNetworkPermission(
                Build.VERSION.SDK_INT,
                checkSelfPermission(LOCAL_NETWORK_PERMISSION) == PackageManager.PERMISSION_GRANTED,
            )
        val lost = networkAllowed && !allowed
        networkAllowed = allowed
        if (lost) {
            val models = ViewModelProvider(this)[AndroidSharedViewModels::class.java]
            models.discoveryViewModel.stopScan()
            lifecycleScope.launch {
                models.appViewModel.pauseForNetworkPermission()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        updateNetworkPermission()
    }

    /** Lists the Agenda's Ctrl shortcuts in the system Keyboard Shortcuts Helper (Meta + /). */
    override fun onProvideKeyboardShortcuts(
        data: MutableList<KeyboardShortcutGroup>,
        menu: Menu?,
        deviceId: Int,
    ) {
        super.onProvideKeyboardShortcuts(data, menu, deviceId)
        data += agendaKeyboardShortcuts()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setCacheAndFiles(context = this)
        receiveCallback(intent)
        updateNetworkPermission()

        setContent {
            MyApplicationTheme {
                Scaffold { innerPaddingValues ->
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .padding(innerPaddingValues),
                        ) {
                            if (networkAllowed) {
                                MainPageView(callbackUrl = callbackUrl, onCallbackConsumed = { callbackUrl = null })
                            } else {
                                Text("Local network access")
                                Text(
                                    "HomePilot discovers devices and connects to saved Home Assistant addresses, which may resolve on your local network. Allow access to connect. Your saved sign-ins are retained if you decline.",
                                )
                                Button(onClick = {
                                    if (Build.VERSION.SDK_INT >= 37) networkPermission.launch(LOCAL_NETWORK_PERMISSION)
                                }) { Text("Allow local network access") }
                                TextButton(onClick = {
                                    startActivity(
                                        Intent(
                                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                            Uri.parse("package:$packageName"),
                                        ),
                                    )
                                }) { Text("Open app settings") }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receiveCallback(intent)
    }

    private fun receiveCallback(intent: Intent?) {
        if (intent?.action == ACTION_OAUTH_CALLBACK) {
            callbackUrl = intent.dataString
            intent.data = null
            intent.action = null
        }
    }
}

internal const val LOCAL_NETWORK_PERMISSION = "android.permission.ACCESS_LOCAL_NETWORK"

internal fun needsLocalNetworkPermission(
    sdk: Int,
    granted: Boolean,
): Boolean = sdk >= 37 && !granted
