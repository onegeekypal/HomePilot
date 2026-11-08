import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct LiquidIconSurface: View {
    let isActive: Bool

    var body: some View {
        Circle()
            .fill(DashboardDesign.liquidControlMaterial)
            .overlay {
                Circle().fill(isActive ? DashboardDesign.accent.opacity(0.16) : Color.clear)
            }
            .overlay {
                Circle().stroke(DashboardDesign.liquidHighlight, lineWidth: 1)
            }
            .shadow(color: DashboardDesign.liquidShadow, radius: 5, y: 3)
    }
}

#Preview("Active liquid icon") {
    LiquidIconSurface(isActive: true)
        .frame(width: 44, height: 44)
        .padding()
}
