package pl.onegeekypal.homepilot.store

import com.liftric.kvault.KVault

internal actual fun createSecretStore(): SecretStore = SecretStore(KVault())
