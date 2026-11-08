import SwiftUI

struct DashboardHeaderLanePreferenceKey: PreferenceKey {
    static let defaultValue: CGFloat = 0

    static func reduce(value: inout CGFloat, nextValue: () -> CGFloat) {
        value = max(value, nextValue())
    }
}

extension View {
    @ViewBuilder
    func dashboardClipped(when condition: Bool) -> some View {
        if condition {
            clipped()
        } else {
            self
        }
    }

    func dashboardHeaderLane(minHeight: CGFloat?) -> some View {
        frame(minHeight: minHeight, alignment: .topLeading)
            .background {
                GeometryReader { geometry in
                    Color.clear.preference(
                        key: DashboardHeaderLanePreferenceKey.self,
                        value: geometry.size.height
                    )
                }
            }
    }
}
