package pl.onegeekypal.homepilot.android

import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri

/**
 * In-app WebView for the Home Assistant OAuth2 authorization code flow.
 *
 * The redirect_uri (provided via [redirectUrl]) is intercepted in [shouldOverrideUrlLoading]
 * before the WebView actually loads it. The interception compares scheme and host individually
 * rather than using a simple string prefix check — a prefix check would falsely match
 * https://homepilot.app.evil.com/ when the redirect URI is https://homepilot.app/.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HAOAuthWebView(
    url: String,
    redirectUrl: String,
    onCode: (code: String, state: String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val redirectUri = redirectUrl.toUri()
    AndroidView(
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                webViewClient =
                    object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView,
                            request: WebResourceRequest,
                        ): Boolean {
                            val requestUri = request.url
                            // Compare scheme and host individually to prevent prefix-matching
                            // false positives (e.g. https://homepilot.app.evil.com/ would match
                            // https://homepilot.app/ with a naive startsWith check).
                            if (requestUri.scheme == redirectUri.scheme &&
                                requestUri.host == redirectUri.host
                            ) {
                                val code = requestUri.getQueryParameter("code")
                                val state = requestUri.getQueryParameter("state")
                                if (code != null && state != null) {
                                    onCode(code, state)
                                } else {
                                    onDismiss()
                                }
                                return true
                            }
                            return false
                        }
                    }
                loadUrl(url)
            }
        },
        modifier = modifier,
    )
}
