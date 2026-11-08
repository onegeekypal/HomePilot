import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DashboardLoadingView: View {
    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: DashboardDesign.spaceXL) {
                RoundedRectangle(cornerRadius: 8, style: .continuous)
                    .fill(DashboardDesign.surface)
                    .frame(width: 160, height: 34)
                RoundedRectangle(cornerRadius: DashboardDesign.controlRadius, style: .continuous)
                    .fill(DashboardDesign.surface)
                    .frame(height: 68)
                LazyVGrid(
                    columns: [GridItem(.flexible()), GridItem(.flexible())],
                    spacing: DashboardDesign.spaceM
                ) {
                    ForEach(0..<4, id: \.self) { _ in
                        RoundedRectangle(cornerRadius: DashboardDesign.cardRadius, style: .continuous)
                            .fill(DashboardDesign.surface)
                            .frame(height: 146)
                    }
                }
            }
            .redacted(reason: .placeholder)
            .padding(DashboardDesign.spaceM)
        }
        .accessibilityLabel("Loading dashboard")
    }
}

#Preview("Loading dashboard") {
    DashboardLoadingView()
}
