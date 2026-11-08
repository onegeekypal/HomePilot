import SwiftUI

struct AppBackgroundPickerContent: View {
    let selectedPreset: AppBackgroundPreset
    let onSelect: (AppBackgroundPreset) -> Void

    private let columns = [
        GridItem(.adaptive(minimum: 138, maximum: 220), spacing: 12, alignment: .top)
    ]

    var body: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 24) {
                ForEach(AppBackgroundCategory.allCases) { category in
                    VStack(alignment: .leading, spacing: 12) {
                        Text(category.title).font(.headline)
                        LazyVGrid(columns: columns, alignment: .leading, spacing: 12) {
                            ForEach(AppBackgroundPreset.presets(in: category)) { preset in
                                Button(action: { onSelect(preset) }) {
                                    AppBackgroundPreviewCard(
                                        preset: preset,
                                        isSelected: preset == selectedPreset
                                    )
                                }
                                .buttonStyle(.plain)
                                .accessibilityElement(children: .ignore)
                                .accessibilityLabel(preset.title)
                                .accessibilityHint(preset.detail)
                                .accessibilityValue(preset == selectedPreset ? "Selected" : "Not selected")
                                .accessibilityIdentifier("appBackgroundOption.\(preset.rawValue)")
                            }
                        }
                    }
                }
                Text("Backgrounds appear throughout the main tabs. Profile, Dashboard Studio, and other sheets keep standard system surfaces.")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
            .padding(16)
        }
        .background(.background)
    }
}

#Preview("Background picker") {
    AppBackgroundPickerContent(selectedPreset: .warmLinen, onSelect: { _ in })
}
