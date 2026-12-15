import AuthenticationServices
import Combine
import UIKit

/// Retains the system browser for the lifetime of an authorization attempt.
@MainActor
final class NativeAuthorizationSession: NSObject, ObservableObject, ASWebAuthenticationPresentationContextProviding {
    private var session: ASWebAuthenticationSession?
    private var generation = 0

    func start(url: URL, callback: URL, completion: @escaping (URL?) -> Void) -> Bool {
        let callbackType: ASWebAuthenticationSession.Callback
        if callback.scheme == "https", let host = callback.host {
            callbackType = .https(host: host, path: callback.path)
        } else {
            #if DEBUG || NO_ASSOCIATED_DOMAINS
            guard callback.absoluteString == "pl.onegeekypal.homepilot.dev://oauth/callback" else { return false }
            callbackType = .customScheme("pl.onegeekypal.homepilot.dev")
            #else
            return false
            #endif
        }
        generation += 1
        let currentGeneration = generation
        let browser = ASWebAuthenticationSession(url: url, callback: callbackType) { [weak self] url, _ in
            Task { @MainActor in
                guard let self, self.generation == currentGeneration else { return }
                self.session = nil
                completion(url)
            }
        }
        browser.presentationContextProvider = self
        session = browser
        if !browser.start() {
            session = nil
            return false
        }
        return true
    }

    func cancel() {
        generation += 1
        session?.cancel()
        session = nil
    }

    func presentationAnchor(for session: ASWebAuthenticationSession) -> ASPresentationAnchor {
        guard let windowScene = UIApplication.shared.connectedScenes.compactMap({ $0 as? UIWindowScene }).first else {
            fatalError("No window scenes available")
        }
        return ASPresentationAnchor(windowScene: windowScene)
    }
}
