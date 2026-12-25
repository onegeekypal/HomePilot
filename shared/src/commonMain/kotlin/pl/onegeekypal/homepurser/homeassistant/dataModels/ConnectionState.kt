package pl.onegeekypal.homepurser.homeassistant.dataModels

sealed class ConnectionState {
    data object Disconnected : ConnectionState()

    data object Connecting : ConnectionState()

    data object DataLoading : ConnectionState()

    data object Connected : ConnectionState()

    data class Error(
        val exception: Throwable,
    ) : ConnectionState()
}
