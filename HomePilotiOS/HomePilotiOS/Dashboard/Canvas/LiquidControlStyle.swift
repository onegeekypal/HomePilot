import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct LiquidControlStyle: ButtonStyle {
    let tint: Color
    var isPrimary = false

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .foregroundStyle(isPrimary ? Color.white : tint)
            .background {
                Capsule()
                    .fill(DashboardDesign.liquidControlMaterial)
                    .overlay {
                        Capsule().fill(isPrimary ? tint.opacity(configuration.isPressed ? 0.68 : 0.84) : tint.opacity(0.08))
                    }
                    .overlay {
                        Capsule().stroke(
                            isPrimary ? Color.white.opacity(0.24) : DashboardDesign.liquidHighlight,
                            lineWidth: 1
                        )
                    }
            }
            .shadow(color: DashboardDesign.liquidShadow.opacity(configuration.isPressed ? 0.55 : 1), radius: 5, y: 3)
            .scaleEffect(configuration.isPressed ? DashboardDesign.liquidPressScale : 1)
            .opacity(configuration.isPressed ? DashboardDesign.liquidPressedOpacity : 1)
            .animation(DashboardDesign.liquidAnimation, value: configuration.isPressed)
    }
}

