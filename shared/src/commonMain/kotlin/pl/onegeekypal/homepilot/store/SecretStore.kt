package pl.onegeekypal.homepilot.store

import com.liftric.kvault.KVault

internal expect fun createSecretStore(): SecretStore

class SecretStore internal constructor(
    private val vault: KVault,
) {
    fun putString(
        key: String,
        value: String,
    ): Boolean = vault.set(key = key, stringValue = value)

    fun getString(key: String): String? = vault.string(forKey = key)

    fun contains(key: String): Boolean = vault.existsObject(forKey = key)

    fun remove(key: String): Boolean = vault.deleteObject(forKey = key)

    fun clear(): Boolean = vault.clear()
}
