import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DashboardLoadingView: View {
    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: DashboardDesign.spaceXL) {
                RoundedRectangle(cornerRadius: Theme.Radius.sm, style: .continuous)
                    .fill(Color.hpCard)
                    .frame(width: 160, height: 34)
                RoundedRectangle(cornerRadius: Theme.Radius.md, style: .continuous)
                    .fill(Color.hpCard)
                    .frame(height: 68)
                LazyVGrid(
                    columns: [GridItem(.flexible()), GridItem(.flexible())],
                    spacing: Theme.Space.x16
                ) {
                    ForEach(0..<4, id: \.self) { _ in
                        RoundedRectangle(cornerRadius: Theme.Radius.lg, style: .continuous)
                            .fill(Color.hpCard)
                            .frame(height: 146)
                    }
                }
            }
            .redacted(reason: .placeholder)
            .padding(Theme.Space.x16)
        }
        .accessibilityLabel("Loading dashboard")
    }
}

#Preview("Loading dashboard") {
    DashboardLoadingView()
}
