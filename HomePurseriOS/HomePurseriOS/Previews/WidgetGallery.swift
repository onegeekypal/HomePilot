#if DEBUG
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

/// Every device kind at every size it supports, on sample data. Widgets here never send commands.
/// Launch with `--widget-gallery` (add `-dark-cards` / `-accessible-cards` for those variants).
struct WidgetGallery: View {
    @StateViewModel private var viewModel = MockDashboardViewModel()
    @State private var phase: DashboardCommandPhase = .idle
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    private var cards: [DashboardCard] { DashboardDevicePreviewFixtures.shared.cards(phase: phase) }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 28) {
                VStack(alignment: .leading, spacing: Theme.Space.x4) {
                    Text("Widgets").font(Font.hpLargeTitle)
                    Text("Sample devices · no commands").font(.subheadline).foregroundStyle(Color.hpTextSecondary)
                }
                Picker("State", selection: $phase) {
                    Text("Reported").tag(DashboardCommandPhase.idle)
                    Text("Sending").tag(DashboardCommandPhase.sending)
                    Text("Failed").tag(DashboardCommandPhase.failed)
                }
                .pickerStyle(.segmented)

                section("A room, as it would look") { mixedRoom }
                ForEach(sizes, id: \.self) { size in
                    section(title(for: size)) {
                        grid(cards.filter { WidgetSpecs.shared.spec(card: $0).supportedSizes.contains(size) }, size: size)
                    }
                }
            }
            .padding(Theme.Space.x16)
        }
        .background(Color.hpCanvas)
    }

    private let sizes: [WidgetSize] = [.mini, .small, .wide, .large, .hero]

    /// A realistic mix: the thermostat large, lights as tiles, blinds wide, readings as minis.
    private var mixedRoom: some View {
        let pick: [(String, WidgetSize)] = [
            ("climate.living", .large),
            ("light.pendant", .large),
            ("sensor.temperature", .wide),
            ("light.desk", .small),
            ("switch.coffee", .small),
            ("cover.window", .wide),
            ("binary_sensor.door", .mini),
            ("lock.front", .mini),
            ("fan.bedroom", .small),
        ]
        let byId = Dictionary(uniqueKeysWithValues: cards.map { ($0.itemId, $0) })
        return WidgetGrid {
            ForEach(pick, id: \.0) { entry in
                if let card = byId[entry.0] {
                    widget(card, size: entry.1)
                }
            }
        }
    }

    private func grid(_ cards: [DashboardCard], size: WidgetSize) -> some View {
        WidgetGrid {
            ForEach(cards, id: \.itemId) { card in
                widget(card, size: size)
            }
        }
    }

    private func widget(_ card: DashboardCard, size: WidgetSize) -> some View {
        let shown = dynamicTypeSize.isAccessibilitySize ? WidgetSpecs.shared.accessible(size: size) : size
        return WidgetView(
            card: card,
            size: shown,
            viewModel: viewModel,
            isInteractive: false,
            history: DashboardDevicePreviewFixtures.shared.history(card: card)
        )
            .widgetSize(shown)
    }

    private func section(_ title: String, @ViewBuilder content: () -> some View) -> some View {
        VStack(alignment: .leading, spacing: Theme.Space.x12) {
            Text(title).font(Font.hpTitle)
            content()
        }
    }

    private func title(for size: WidgetSize) -> String {
        switch size {
        case .mini: "Mini · 1×1"
        case .small: "Small · 2×1"
        case .wide: "Wide · 4×1"
        case .large: "Large · 2×2"
        default: "Hero · 4×2"
        }
    }
}

#Preview("Widgets") { WidgetGallery() }
#Preview("Widgets · dark") { WidgetGallery().preferredColorScheme(.dark) }
#endif
