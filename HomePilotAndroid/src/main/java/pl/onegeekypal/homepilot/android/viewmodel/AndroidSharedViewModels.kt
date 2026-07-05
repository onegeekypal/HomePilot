package pl.onegeekypal.homepilot.android.viewmodel

import androidx.lifecycle.ViewModel
import pl.onegeekypal.homepilot.auth.AuthViewModel
import pl.onegeekypal.homepilot.discovery.DiscoveryViewModel
import pl.onegeekypal.homepilot.mainTabs.agenda.AgendaViewModel
import pl.onegeekypal.homepilot.mainTabs.home.HomeViewModel
import pl.onegeekypal.homepilot.profile.ProfileViewModel

class AndroidSharedViewModels : ViewModel() {
    val appViewModel: AuthViewModel = AuthViewModel()
    val homeViewModel: HomeViewModel = HomeViewModel()
    val discoveryViewModel: DiscoveryViewModel = DiscoveryViewModel()
    val profileViewModel: ProfileViewModel = ProfileViewModel()
    val agendaViewModel: AgendaViewModel = AgendaViewModel()
}
