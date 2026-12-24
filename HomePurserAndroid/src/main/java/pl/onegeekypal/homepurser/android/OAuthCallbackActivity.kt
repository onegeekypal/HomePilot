package pl.onegeekypal.homepurser.android

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity

/** The shared transaction validates the complete URI and consumes it at most once. */
class OAuthCallbackActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        forward(intent)
        finish()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        forward(intent)
        finish()
    }

    private fun forward(intent: Intent?) {
        val uri = intent?.data ?: return
        val host = getString(R.string.oauth_callback_host)
        if (host.isEmpty() ||
            uri.scheme != "https" ||
            uri.host != host ||
            !uri.path.orEmpty().startsWith("/oauth/android/")
        ) {
            return
        }
        startActivity(
            Intent(this, MainActivity::class.java)
                .setAction(ACTION_OAUTH_CALLBACK)
                .setData(uri)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
    }
}

internal const val ACTION_OAUTH_CALLBACK = "pl.onegeekypal.homepurser.android.OAUTH_CALLBACK"
