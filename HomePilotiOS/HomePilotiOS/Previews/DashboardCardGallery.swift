#if DEBUG
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

/// Local fixtures for comparing every basic card at the supported fixed sizes.
struct DashboardCardGallery: View {
    @StateViewModel private var viewModel = MockDashboardViewModel()
    var size: DashboardCardSize = .medium
    var initialPhase: DashboardCommandPhase = .idle
    var offset = 0
    @State private var phase: DashboardCommandPhase = .idle

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: DashboardDesign.spaceM) {
                Text("Everyday controls").font(.largeTitle.bold())
                Text("Local fixtures · no device commands").foregroundStyle(.secondary)
                Picker("Feedback", selection: $phase) {
                    Text("Reported").tag(DashboardCommandPhase.idle)
                    Text("Sending").tag(DashboardCommandPhase.sending)
                    Text("Waiting").tag(DashboardCommandPhase.awaitingdevice)
                    Text("Failed").tag(DashboardCommandPhase.failed)
                    Text("Unconfirmed").tag(DashboardCommandPhase.unconfirmed)
                }
                LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: DashboardDesign.cardGap) {
                    ForEach(Array(DashboardDevicePreviewFixtures.shared.cards(phase: phase).dropFirst(offset)), id: \.itemId) { card in
                        DashboardCardView(card: card, size: size, viewModel: viewModel)
                    }
                }
            }
            .padding(DashboardDesign.spaceM)
        }
        .background(DashboardDesign.canvas)
        .onAppear { phase = initialPhase }
    }

}

#Preview("Basic cards · medium") { DashboardCardGallery() }
#Preview("Basic cards · small") { DashboardCardGallery(size: .small) }
#Preview("Basic cards · large · dark") { DashboardCardGallery(size: .large).preferredColorScheme(.dark) }
#endif
