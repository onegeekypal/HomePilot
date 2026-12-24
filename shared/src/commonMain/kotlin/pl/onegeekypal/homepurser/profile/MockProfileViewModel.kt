package pl.onegeekypal.homepurser.profile

import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import pl.onegeekypal.homepurser.homeassistant.dataModels.CurrentUser
import pl.onegeekypal.homepurser.homeassistant.dataModels.MfaModule
import pl.onegeekypal.homepurser.homeassistant.dataModels.PersonState
import pl.onegeekypal.homepurser.homeassistant.dataModels.UserCredential
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow as KmpMutableStateFlow

/**
 * Mock [ProfileViewModel] for SwiftUI previews and Android Compose previews.
 * Does not connect to Koin or make any network calls.
 */
class MockProfileViewModel : ProfileViewModel(skipSessionRestore = true) {
    private val _currentUser =
        KmpMutableStateFlow<CurrentUser?>(
            viewModelScope,
            CurrentUser(
                id = "mock-user-id",
                name = "John Doe",
                isOwner = true,
                isAdmin = true,
                credentials = listOf(UserCredential(authProviderType = "homeassistant")),
                mfaModules = listOf(MfaModule(id = "totp", name = "TOTP", enabled = true)),
            ),
        )

    private val _personState =
        KmpMutableStateFlow<PersonState?>(
            viewModelScope,
            PersonState(entityPictureUrl = null, presenceState = "home"),
        )

    @NativeCoroutinesState
    override val currentUser: StateFlow<CurrentUser?> = _currentUser.asStateFlow()

    @NativeCoroutinesState
    override val personState: StateFlow<PersonState?> = _personState.asStateFlow()
}
