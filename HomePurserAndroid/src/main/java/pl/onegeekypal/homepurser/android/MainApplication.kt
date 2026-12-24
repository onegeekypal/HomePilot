package pl.onegeekypal.homepurser.android

import android.app.Application
import pl.onegeekypal.homepurser.AppContext
import pl.onegeekypal.homepurser.di.initKoin

class MainApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppContext.setUp(this)
        // Start Koin before any ViewModel is created.
        // This sets up the shared HomeAssistantRepository singleton and the
        // app-level CoroutineScope it depends on.
        initKoin()
    }
}
