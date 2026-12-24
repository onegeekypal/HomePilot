package pl.onegeekypal.homepurser.android.viewmodel

import androidx.lifecycle.ViewModel
import pl.onegeekypal.homepurser.auth.AuthViewModel
import pl.onegeekypal.homepurser.background.BackgroundViewModel
import pl.onegeekypal.homepurser.dashboard.DashboardViewModel
import pl.onegeekypal.homepurser.discovery.DiscoveryViewModel
import pl.onegeekypal.homepurser.homeassistant.presentation.HomeAssistantViewModel
import pl.onegeekypal.homepurser.mainTabs.agenda.AgendaViewModel
import pl.onegeekypal.homepurser.profile.ProfileViewModel

class AndroidSharedViewModels : ViewModel() {
    val appViewModel: AuthViewModel = AuthViewModel()
    val homeAssistantViewModel: HomeAssistantViewModel = HomeAssistantViewModel()
    val dashboardViewModel: DashboardViewModel = DashboardViewModel()
    val discoveryViewModel: DiscoveryViewModel = DiscoveryViewModel()
    val profileViewModel: ProfileViewModel = ProfileViewModel()
    val agendaViewModel: AgendaViewModel = AgendaViewModel()
    val backgroundViewModel: BackgroundViewModel = BackgroundViewModel()
}
