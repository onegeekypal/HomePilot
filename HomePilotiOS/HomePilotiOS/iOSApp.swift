import SwiftUI
import shared

@main
struct iOSApp: App {
    init() {
        // Start Koin before any ViewModel is created.
        // Sets up the shared HomeAssistantRepository singleton and the app-level
        // CoroutineScope it depends on.
        SharedModuleKt.doInitKoin()

        // Configure the shared Nuke ImagePipeline with a 50 MB disk cache and
        // a 15-minute TTL that mirrors the KMM ProfileCache expiry window.
        ImagePipelineConfig.setup()
    }

	var body: some Scene {
		WindowGroup {
			ContentView()
		}
	}
}
