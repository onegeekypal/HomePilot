package pl.onegeekypal.homepilot.auth

import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import pl.onegeekypal.homepilot.discovery.DiscoveredServer
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow as KmpMutableStateFlow

/**
 * Preview / test stand-in for [AuthViewModel].
 * All session methods are no-ops and [reauthRequired] is always `false`.
 * Does not require Koin to be initialised.
 */
class MockAuthViewModel : AuthViewModel(skipSessionRestore = true) {
    @NativeCoroutinesState
    override val reauthRequired: StateFlow<Boolean> =
        KmpMutableStateFlow<Boolean>(viewModelScope, false).asStateFlow()

    override fun configure(
        server: DiscoveredServer,
        token: HAOAuthToken,
    ) = Unit

    override fun logout() = Unit

    override fun clearReauthRequired() = Unit
}
