package pl.onegeekypal.homepilot.store

import com.liftric.kvault.KVault

actual val secretStore: SecretStore = SecretStore(KVault())
