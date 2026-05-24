package pl.onegeekypal.homepilot.store

import com.liftric.kvault.KVault
import pl.onegeekypal.homepilot.AppContext

internal actual fun createSecretStore(): SecretStore =
    SecretStore(KVault(context = AppContext.get()))
