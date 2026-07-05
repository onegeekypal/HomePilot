package pl.onegeekypal.homepilot.store

import com.liftric.kvault.KVault
import platform.Foundation.NSUserDefaults

private const val INSTALL_MARKER_KEY = "pl.onegeekypal.homepilot.installMarker.v1"

internal actual fun createSecretStore(): SecretStore {
    val store = SecretStore(KVault())
    val defaults = NSUserDefaults.standardUserDefaults

    if (!defaults.boolForKey(INSTALL_MARKER_KEY)) {
        store.clear()
        defaults.setBool(true, forKey = INSTALL_MARKER_KEY)
    }

    return store
}
