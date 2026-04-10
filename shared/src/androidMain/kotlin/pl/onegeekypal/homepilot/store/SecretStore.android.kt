package pl.onegeekypal.homepilot.store

import com.liftric.kvault.KVault
import pl.onegeekypal.homepilot.AppContext

actual val secretStore: SecretStore by lazy { SecretStore(KVault(context = AppContext.get())) }
