package pl.onegeekypal.homepilot.android.viewmodel

import androidx.lifecycle.ViewModel
import pl.onegeekypal.homepilot.discovery.DiscoveryViewModel
import pl.onegeekypal.homepilot.mainTabs.home.HomeViewModel

class AndroidSharedViewModels : ViewModel() {
    val homeViewModel: HomeViewModel = HomeViewModel()
    val discoveryViewModel: DiscoveryViewModel = DiscoveryViewModel()
}
