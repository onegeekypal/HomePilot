package pl.onegeekypal.homepilot.android.viewmodel

import androidx.lifecycle.ViewModel
import pl.onegeekypal.homepilot.auth.AuthViewModel
import pl.onegeekypal.homepilot.background.BackgroundViewModel
import pl.onegeekypal.homepilot.dashboard.DashboardViewModel
import pl.onegeekypal.homepilot.discovery.DiscoveryViewModel
import pl.onegeekypal.homepilot.homeassistant.presentation.HomeAssistantViewModel
import pl.onegeekypal.homepilot.mainTabs.agenda.AgendaViewModel
import pl.onegeekypal.homepilot.profile.ProfileViewModel

class AndroidSharedViewModels : ViewModel() {
    val appViewModel: AuthViewModel = AuthViewModel()
    val homeAssistantViewModel: HomeAssistantViewModel = HomeAssistantViewModel()
    val dashboardViewModel: DashboardViewModel = DashboardViewModel()
    val discoveryViewModel: DiscoveryViewModel = DiscoveryViewModel()
    val profileViewModel: ProfileViewModel = ProfileViewModel()
    val agendaViewModel: AgendaViewModel = AgendaViewModel()
    val backgroundViewModel: BackgroundViewModel = BackgroundViewModel()
}
