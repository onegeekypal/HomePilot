package pl.onegeekypal.homepilot.android

import android.app.Application
import pl.onegeekypal.homepilot.AppContext

class MainApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppContext.setUp(this)
    }
}
