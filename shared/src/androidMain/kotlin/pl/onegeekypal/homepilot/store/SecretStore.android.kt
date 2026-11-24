package pl.onegeekypal.homepilot.store

import com.liftric.kvault.KVault
import pl.onegeekypal.homepilot.AppContext

internal actual fun createSecretStore(): SecretStore = SecretStore(AndroidSecretBackend())

private class AndroidSecretBackend : SecretBackend {
    private val vault by lazy { KVault(context = AppContext.get(), fileName = "secure-shared-preferences") }

    override fun read(key: String): SecretRead =
        try {
            vault.string(forKey = key)?.let { SecretRead.Found(it) } ?: SecretRead.Absent
        } catch (_: Exception) {
            SecretRead.Unavailable
        }

    override fun write(
        key: String,
        value: String,
    ): Boolean =
        try {
            vault.set(key, value)
        } catch (_: Exception) {
            false
        }

    override fun delete(key: String): Boolean =
        try {
            vault.deleteObject(key)
        } catch (_: Exception) {
            false
        }
}
