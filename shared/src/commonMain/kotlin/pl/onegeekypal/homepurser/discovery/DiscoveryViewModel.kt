package pl.onegeekypal.homepurser.discovery

import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import com.rickclephas.kmp.observableviewmodel.ViewModel
import com.rickclephas.kmp.observableviewmodel.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.withTimeout
import org.koin.mp.KoinPlatform
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow as KmpMutableStateFlow

data class DiscoveryUiState(
    val isScanning: Boolean = false,
    val servers: List<DiscoveredServer> = emptyList(),
    val error: String? = null,
)

open class DiscoveryViewModel internal constructor(
    private val repository: DiscoveryRepository,
    private val scanDurationMillis: Long = 12_000L,
) : ViewModel() {
    /**
     * No-arg constructor for platform callers (iOS SwiftUI, Android `viewModel()`).
     * Resolves [DiscoveryRepository] and [HAOAuthRepository] from the Koin context,
     * which must be started before the first ViewModel is created.
     */
    constructor() : this(
        repository = KoinPlatform.getKoin().get(),
    )

    private val _uiState = KmpMutableStateFlow(viewModelScope, DiscoveryUiState())

    @NativeCoroutinesState
    open val uiState: StateFlow<DiscoveryUiState> = _uiState.asStateFlow()

    private var scanJob: Job? = null

    fun startScan() {
        scanJob?.cancel()
        _uiState.value = _uiState.value.copy(isScanning = true, error = null)

        scanJob =
            viewModelScope.launch {
                try {
                    withTimeout(scanDurationMillis) {
                        repository
                            .startDiscovery()
                            .catch { throwable ->
                                _uiState.value =
                                    _uiState.value.copy(error = throwable.message, isScanning = false)
                            }.collect { server ->
                                _uiState.value =
                                    _uiState.value.copy(
                                        servers =
                                            (_uiState.value.servers + server).distinctBy {
                                                "${it.host}:${it.port}"
                                            },
                                    )
                            }
                    }
                } catch (_: TimeoutCancellationException) {
                } finally {
                    _uiState.value = _uiState.value.copy(isScanning = false)
                }
            }
    }

    fun stopScan() {
        scanJob?.cancel()
        _uiState.value = _uiState.value.copy(isScanning = false)
    }
}
