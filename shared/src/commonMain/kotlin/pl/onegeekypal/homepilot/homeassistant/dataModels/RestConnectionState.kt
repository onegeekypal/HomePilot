package pl.onegeekypal.homepilot.homeassistant.dataModels

sealed class RestConnectionState {
    data object Initial : RestConnectionState()
    data object DataLoading : RestConnectionState()
    data object Success : RestConnectionState()
    data class Error(val exception: Throwable) : RestConnectionState()
}