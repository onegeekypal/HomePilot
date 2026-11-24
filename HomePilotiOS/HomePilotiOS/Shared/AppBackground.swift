import SwiftUI

struct AppBackgroundView: View {
    @AppStorage(AppBackgroundPreference.storageKey) private var rawPreset = ""

    private var preset: AppBackgroundPreset {
        AppBackgroundPreference.resolve(rawValue: rawPreset)
    }

    var body: some View {
        AppBackgroundArtwork(preset: preset)
            .ignoresSafeArea()
            .allowsHitTesting(false)
            .accessibilityHidden(true)
            .accessibilityIdentifier("appBackground.\(preset.rawValue)")
            .task {
                guard rawPreset != preset.rawValue else { return }
                rawPreset = preset.rawValue
            }
    }
}
