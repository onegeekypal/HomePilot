package pl.onegeekypal.homepurser

import android.app.Application
import android.content.Context

@Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")
actual object AppContext {
    private lateinit var application: Application

    fun setUp(context: Application) {
        application = context
    }

    fun get(): Context {
        if (!::application.isInitialized) {
            throw IllegalStateException("AppContext not initialized")
        }
        return application.applicationContext
    }
}
