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
import org.koin.mp.KoinPlatform
import pl.onegeekypal.homepilot.auth.HAOAuthRepository
import pl.onegeekypal.homepilot.auth.HAOAuthToken
import kotlin.random.Random
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow as KmpMutableStateFlow

data class DiscoveryUiState(
    val isScanning: Boolean = false,
    val servers: List<DiscoveredServer> = emptyList(),
    val error: String? = null,
    val pendingAuthServer: DiscoveredServer? = null,
    val authToken: HAOAuthToken? = null,
    val authenticatedServer: DiscoveredServer? = null,
)

open class DiscoveryViewModel internal constructor(
    private val repository: DiscoveryRepository,
    private val scanDurationMillis: Long = 12_000L,
    private val oAuthRepository: HAOAuthRepository,
) : ViewModel() {
    /**
     * No-arg constructor for platform callers (iOS SwiftUI, Android `viewModel()`).
     * Resolves [DiscoveryRepository] and [HAOAuthRepository] from the Koin context,
     * which must be started before the first ViewModel is created.
     */
    constructor() : this(
        repository = KoinPlatform.getKoin().get(),
        oAuthRepository = KoinPlatform.getKoin().get(),
    )

    private val _uiState = KmpMutableStateFlow(viewModelScope, DiscoveryUiState())

    @NativeCoroutinesState
    open val uiState: StateFlow<DiscoveryUiState> = _uiState.asStateFlow()

    private var scanJob: Job? = null
    private var pendingOAuthState: String? = null

    val oAuthRedirectUri: String get() = oAuthRepository.redirectUri

    fun buildAuthorizationUrl(server: DiscoveredServer): String {
        val state =
            Random.nextBytes(16).joinToString("") { byte ->
                val v = byte.toInt() and 0xff
                if (v < 16) "0${v.toString(16)}" else v.toString(16)
            }
        pendingOAuthState = state
        _uiState.value = _uiState.value.copy(pendingAuthServer = server, authToken = null, error = null)
        return oAuthRepository.buildAuthorizationUrl(server, state)
    }

    fun onOAuthCodeReceived(
        code: String,
        state: String,
    ) {
        if (state != pendingOAuthState) {
            _uiState.value =
                _uiState.value.copy(
                    error = "OAuth state mismatch. Possible CSRF attack.",
                    pendingAuthServer = null,
                )
            pendingOAuthState = null
            return
        }
        pendingOAuthState = null
        val server = _uiState.value.pendingAuthServer ?: return
        viewModelScope.launch {
            try {
                val token = oAuthRepository.exchangeCodeForToken(server, code)
                _uiState.value =
                    _uiState.value.copy(
                        authToken = token,
                        authenticatedServer = server,
                        pendingAuthServer = null,
                        error = null,
                    )
            } catch (e: Exception) {
                _uiState.value =
                    _uiState.value.copy(
                        error = e.message ?: "Authentication failed. Please try again.",
                        pendingAuthServer = null,
                    )
            }
        }
    }

    fun cancelOAuth() {
        pendingOAuthState = null
        _uiState.value = _uiState.value.copy(pendingAuthServer = null)
    }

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
