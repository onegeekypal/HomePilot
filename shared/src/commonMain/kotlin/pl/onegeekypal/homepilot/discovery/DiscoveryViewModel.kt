package pl.onegeekypal.homepilot.discovery

import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import com.rickclephas.kmp.observableviewmodel.ViewModel
import com.rickclephas.kmp.observableviewmodel.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.withTimeout
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow as KmpMutableStateFlow

data class DiscoveryUiState(
    val isScanning: Boolean = false,
    val servers: List<DiscoveredServer> = emptyList(),
    val error: String? = null,
)

class DiscoveryViewModel(
    private val repository: DiscoveryRepository = DiscoveryRepositoryImpl(MdnsDiscoveryServiceImpl()),
    private val scanDurationMillis: Long = 12_000L
) : ViewModel() {


    private val _uiState = KmpMutableStateFlow(viewModelScope, DiscoveryUiState())

    @NativeCoroutinesState
    val uiState: StateFlow<DiscoveryUiState> = _uiState.asStateFlow()

    private var scanJob: Job? = null

    fun startScan() {
        scanJob?.cancel()
        _uiState.value = _uiState.value.copy(isScanning = true, error = null)

        scanJob = viewModelScope.launch {
            try {
                withTimeout(scanDurationMillis) {
                    repository.startDiscovery()
                        .catch { throwable ->
                            _uiState.value =
                                _uiState.value.copy(error = throwable.message, isScanning = false)
                        }
                        .collect { server ->
                            _uiState.value = _uiState.value.copy(
                                servers = (_uiState.value.servers + server).distinctBy { "${it.host}:${it.port}" }
                            )
                        }
                }
            } catch (_: TimeoutCancellationException) {
            } finally {
                repository.stopDiscovery()
                _uiState.value = _uiState.value.copy(isScanning = false)
            }
        }
    }

    fun stopScan() {
        scanJob?.cancel()
        repository.stopDiscovery()
        _uiState.value = _uiState.value.copy(isScanning = false)
    }
}
