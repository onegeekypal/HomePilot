import KMPObservableViewModelSwiftUI
import SwiftUI
@preconcurrency import shared

/// Profile → Background: the style, its palette (abstract styles) or which signals the sky
/// follows (Sky light).
struct BackgroundSettingsScreen: View {
    @StateViewModel var viewModel: BackgroundViewModel

    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.colorSchemeContrast) private var contrast

    private var state: BackgroundUiState { viewModel.state }
    private var prefs: BackgroundPreferences { state.preferences }

    /// The sky to preview: the live one when Sky light is on, otherwise a clear day.
    private var previewSky: BackgroundColor {
        state.background.sky
            ?? SkyPalette.shared.colors(mood: SkyMood(phase: .day, weather: .clear, season: .spring))
    }

    private var previewPalette: [BackgroundColor] { AbstractPalettes.shared.colors(palette: prefs.palette) }

    var body: some View {
        List {
            Section {
                ForEach(shared.BackgroundStyle.entries, id: \.self) { style in
                    styleRow(style)
                }
            }

            if prefs.style.isAbstract {
                Section {
                    paletteGrid
                } header: {
                    Text("Palette")
                } footer: {
                    Text("Every style moves slowly. It holds still with Reduce Motion or Low Power Mode.")
                        .font(.hpFootnote)
                }
            }

            if prefs.style == .sky {
                Section {
                    Toggle("Time of day", isOn: binding(prefs.followTimeOfDay, viewModel.setFollowTimeOfDay))
                    Toggle("Weather", isOn: binding(prefs.followWeather, viewModel.setFollowWeather))
                    if prefs.followWeather {
                        weatherPicker
                    }
                    Toggle("Season", isOn: binding(prefs.followSeason, viewModel.setFollowSeason))
                } header: {
                    Text("Sky follows")
                } footer: {
                    Text(skyFooter).font(.hpFootnote)
                }
            }
        }
        .navigationTitle("Background")
        .navigationBarTitleDisplayMode(.inline)
    }

    // MARK: Styles

    private func detail(_ style: shared.BackgroundStyle) -> String {
        switch style {
        case .sky: "A soft wash of the sky's colour."
        case .drift: "Soft colours drifting slowly."
        case .aurora: "Gentle ribbons of colour."
        case .horizon: "Colour rising softly from below."
        case .tilt: "Light that shifts as you tilt."
        default: "A quiet canvas with a faint drifting light."
        }
    }

    private func previewColors(_ style: shared.BackgroundStyle) -> [BackgroundColor] {
        if style.isAbstract { return previewPalette }
        return style == .sky ? AbstractPalettes.shared.sky(color: previewSky) : AbstractPalettes.shared.plain
    }

    private func preview(_ style: shared.BackgroundStyle) -> some View {
        SceneBackground(style: style, palette: previewColors(style), still: true)
    }

    private func styleRow(_ style: shared.BackgroundStyle) -> some View {
        let selected = prefs.style == style
        return Button {
            viewModel.setStyle(style: style)
        } label: {
            HStack(spacing: Theme.Space.x12) {
                preview(style)
                    .frame(width: 44, height: 60)
                    .clipShape(RoundedRectangle(cornerRadius: Theme.Radius.sm, style: .continuous))
                    .overlay(
                        RoundedRectangle(cornerRadius: Theme.Radius.sm, style: .continuous)
                            .strokeBorder(Color.hpTextSecondary.opacity(0.25))
                    )
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: Theme.Space.x4) {
                    Text(style.title).font(.hpBody).foregroundStyle(Color.hpText)
                    Text(detail(style)).font(.hpFootnote).foregroundStyle(Color.hpTextSecondary)
                }
                Spacer()
                if selected {
                    Image(systemName: "checkmark").foregroundStyle(Color.accentColor)
                }
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(selected ? .isSelected : [])
        .accessibilityValue(selected ? "Selected" : "")
        .accessibilityIdentifier("backgroundStyle.\(style.name.lowercased())")
    }

    // MARK: Palettes

    private var paletteGrid: some View {
        LazyVGrid(columns: [GridItem(.adaptive(minimum: 72), spacing: Theme.Space.x12)], spacing: Theme.Space.x12) {
            ForEach(BackgroundPaletteName.entries, id: \.self) { palette in
                paletteSwatch(palette)
            }
        }
        .padding(.vertical, Theme.Space.x8)
    }

    private func paletteSwatch(_ palette: BackgroundPaletteName) -> some View {
        let selected = prefs.palette == palette
        let dark = colorScheme == .dark
        let increased = contrast == .increased
        let colors = AbstractPalettes.shared.colors(palette: palette)
            .map { Color(agendaArgb: $0.value(dark: dark, increasedContrast: increased)) }
        return Button {
            viewModel.setPalette(palette: palette)
        } label: {
            VStack(spacing: Theme.Space.x4) {
                RoundedRectangle(cornerRadius: Theme.Radius.md, style: .continuous)
                    .fill(LinearGradient(colors: colors, startPoint: .topLeading, endPoint: .bottomTrailing))
                    .frame(height: 44)
                    .overlay(
                        RoundedRectangle(cornerRadius: Theme.Radius.md, style: .continuous)
                            .strokeBorder(selected ? Color.accentColor : Color.hpTextSecondary.opacity(0.25),
                                          lineWidth: selected ? 2 : 1)
                    )
                Text(palette.title)
                    .font(.hpCaption)
                    .foregroundStyle(selected ? Color.hpText : Color.hpTextSecondary)
                    .lineLimit(1)
            }
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(selected ? .isSelected : [])
        .accessibilityValue(selected ? "Selected" : "")
        .accessibilityIdentifier("backgroundPalette.\(palette.name.lowercased())")
    }

    // MARK: Sky light

    @ViewBuilder private var weatherPicker: some View {
        let options = state.weatherEntities
        if options.isEmpty {
            LabeledContent("Weather source", value: "None found")
                .foregroundStyle(Color.hpTextSecondary)
        } else {
            Picker("Weather source", selection: Binding(
                get: { prefs.weatherEntityId.flatMap { id in options.first { $0.entityId == id }?.entityId } ?? options[0].entityId },
                set: { viewModel.setWeatherEntity(entityId: $0) }
            )) {
                ForEach(options, id: \.entityId) { option in
                    Text(option.name).tag(option.entityId)
                }
            }
        }
    }

    private var skyFooter: String {
        var parts: [String] = []
        if let mood = state.background.mood {
            parts.append("Now: \(mood.summary).")
        }
        parts.append("Changes fade in slowly, or instantly with Reduce Motion.")
        return parts.joined(separator: " ")
    }

    private func binding(_ value: Bool, _ set: @escaping (Bool) -> Void) -> Binding<Bool> {
        Binding(get: { value }, set: { set($0) })
    }
}

private extension SkyMood {
    var summary: String {
        let phaseName: String = switch phase {
        case .dawn: "dawn"
        case .dusk: "dusk"
        case .night: "night"
        default: "day"
        }
        let weatherName: String = switch weather {
        case .overcast: "overcast"
        case .rain: "rain"
        default: "clear"
        }
        return "\(phaseName.capitalized), \(weatherName), \(season.name.lowercased())"
    }
}

#Preview {
    NavigationStack {
        BackgroundSettingsScreen(viewModel: MockBackgroundViewModel())
    }
}
