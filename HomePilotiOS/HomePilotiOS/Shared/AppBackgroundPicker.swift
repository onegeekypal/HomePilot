import SwiftUI

struct AppBackgroundPicker: View {
    @AppStorage(AppBackgroundPreference.storageKey) private var rawPreset = ""

    private var selectedPreset: AppBackgroundPreset {
        AppBackgroundPreference.resolve(rawValue: rawPreset)
    }

    var body: some View {
        AppBackgroundPickerContent(selectedPreset: selectedPreset) { preset in
            rawPreset = preset.rawValue
        }
        .navigationTitle("Background")
        .navigationBarTitleDisplayMode(.inline)
        .task {
            guard rawPreset != selectedPreset.rawValue else { return }
            rawPreset = selectedPreset.rawValue
        }
    }
}
