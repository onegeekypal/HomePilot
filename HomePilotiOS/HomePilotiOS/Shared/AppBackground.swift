import SwiftUI

struct AppBackgroundView: View {
    @AppStorage(AppBackgroundPreference.storageKey) private var rawPreset = ""
    @AppStorage(AppBackgroundPreference.legacyStorageKey) private var legacyStyle = ""

    private var preset: AppBackgroundPreset {
        AppBackgroundPreference.resolve(rawValue: rawPreset, legacyValue: legacyStyle)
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
