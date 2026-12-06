import SwiftUI

struct AppBackgroundPreviewCard: View {
    let preset: AppBackgroundPreset
    let isSelected: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            AppBackgroundArtwork(preset: preset)
                .frame(maxWidth: .infinity)
                .aspectRatio(1.55, contentMode: .fit)
                .clipShape(.rect(cornerRadius: 14))
                .overlay {
                    RoundedRectangle(cornerRadius: 14)
                        .strokeBorder(
                            isSelected ? Color.accentColor : Color.primary.opacity(0.12),
                            lineWidth: isSelected ? 3 : 1
                        )
                }
                .overlay(alignment: .topTrailing) {
                    if isSelected {
                        Image(systemName: "checkmark.circle.fill")
                            .symbolRenderingMode(.palette)
                            .foregroundStyle(Color.hpOnAccent, Color.accentColor)
                            .font(.title2)
                            .padding(8)
                    }
                }

            Label(preset.title, systemImage: preset.symbol)
                .font(.subheadline)
                .bold(isSelected)
                .lineLimit(2)

            Text(preset.detail)
                .font(.caption)
                .foregroundStyle(.secondary)
                .lineLimit(2)
        }
        .padding(8)
        .frame(maxWidth: .infinity, minHeight: 44, alignment: .topLeading)
        .contentShape(.rect)
        .accessibilityHidden(true)
    }
}
