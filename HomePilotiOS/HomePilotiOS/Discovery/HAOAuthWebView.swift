import SwiftUI
import WebKit

/// In-app WKWebView for the Home Assistant OAuth2 authorization code flow.
///
/// HA validates redirect_uri against client_id at the login-flow submission step
/// (POST /auth/login_flow/…). Non-http(s) URI schemes are only accepted if the
/// client_id URL publishes IndieAuth metadata listing them — requiring server-side
/// configuration we cannot guarantee. Using the same HTTPS URL for both client_id
/// and redirect_uri is always accepted without any IndieAuth lookup.
///
/// WKWebView's navigation delegate can intercept ANY URL pattern (not just custom
/// schemes), so we cancel the navigation to https://homepilot.app/ before it
/// is loaded and extract code + state from the query parameters.
struct HAOAuthWebView: UIViewRepresentable {
    let url: URL
    let redirectURL: URL
    let onCode: (String, String) -> Void
    let onCancel: () -> Void

    func makeUIView(context: Context) -> WKWebView {
        let webView = WKWebView()
        webView.navigationDelegate = context.coordinator
        print("[DiscoveryOAuth] Loading authorization URL=\(url.absoluteString)")
        webView.load(URLRequest(url: url))
        return webView
    }

    func updateUIView(_ uiView: WKWebView, context: Context) {}

    func makeCoordinator() -> Coordinator {
        Coordinator(redirectURL: redirectURL, onCode: onCode, onCancel: onCancel)
    }

    @MainActor
    final class Coordinator: NSObject, WKNavigationDelegate {
        private let redirectURL: URL
        private let onCode: (String, String) -> Void
        private let onCancel: () -> Void

        init(redirectURL: URL,
             onCode: @escaping (String, String) -> Void,
             onCancel: @escaping () -> Void) {
            self.redirectURL = redirectURL
            self.onCode = onCode
            self.onCancel = onCancel
        }

        func webView(
            _ webView: WKWebView,
            decidePolicyFor navigationAction: WKNavigationAction,
            decisionHandler: @escaping @MainActor (WKNavigationActionPolicy) -> Void
        ) {
            guard let url = navigationAction.request.url else {
                print("[DiscoveryOAuth] Navigation action without URL")
                decisionHandler(.allow)
                return
            }

            print("[DiscoveryOAuth] Navigation action type=\(navigationAction.navigationType.rawValue) url=\(url.absoluteString)")

            // Intercept the redirect before WKWebView loads the redirect target.
            // Compare scheme and host exactly to avoid prefix-matching false positives
            // (e.g. https://homepilot.app.evil.com/ would fool a simple hasPrefix check).
            let requestComponents = URLComponents(url: url, resolvingAgainstBaseURL: false)
            let redirectComponents = URLComponents(url: redirectURL, resolvingAgainstBaseURL: false)
            if requestComponents?.scheme == redirectComponents?.scheme,
               requestComponents?.host == redirectComponents?.host {
                print("[DiscoveryOAuth] Intercepted OAuth redirect url=\(url.absoluteString)")
                decisionHandler(.cancel)
                if let code = requestComponents?.queryItems?.first(where: { $0.name == "code" })?.value,
                   let state = requestComponents?.queryItems?.first(where: { $0.name == "state" })?.value {
                    print("[DiscoveryOAuth] Redirect contains authorization code; completing OAuth")
                    onCode(code, state)
                } else {
                    print("[DiscoveryOAuth] Redirect missing authorization code or state")
                    onCancel()
                }
                return
            }

            decisionHandler(.allow)
        }

        func webView(_ webView: WKWebView, didStartProvisionalNavigation navigation: WKNavigation!) {
            print("[DiscoveryOAuth] Started loading url=\(webView.url?.absoluteString ?? "unknown")")
        }

        func webView(_ webView: WKWebView, didFinish navigation: WKNavigation!) {
            print("[DiscoveryOAuth] Finished loading url=\(webView.url?.absoluteString ?? "unknown")")
        }

        func webView(
            _ webView: WKWebView,
            didFailProvisionalNavigation navigation: WKNavigation!,
            withError error: Error
        ) {
            print("[DiscoveryOAuth] Provisional navigation failed code=\((error as NSError).code) domain=\((error as NSError).domain) description=\(error.localizedDescription) url=\(webView.url?.absoluteString ?? "unknown")")
        }

        func webView(_ webView: WKWebView, didFail navigation: WKNavigation!, withError error: Error) {
            print("[DiscoveryOAuth] Navigation failed code=\((error as NSError).code) domain=\((error as NSError).domain) description=\(error.localizedDescription) url=\(webView.url?.absoluteString ?? "unknown")")
        }
    }
}
