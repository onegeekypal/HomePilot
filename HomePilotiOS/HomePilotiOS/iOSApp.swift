import SwiftUI
import shared

@main
struct iOSApp: App {
    init() {
        // Start Koin before any ViewModel is created.
        // Sets up the shared HomeAssistantRepository singleton and the app-level
        // CoroutineScope it depends on.
        SharedModuleKt.doInitKoin()
    }

	var body: some Scene {
		WindowGroup {
			ContentView()
		}
	}
}
