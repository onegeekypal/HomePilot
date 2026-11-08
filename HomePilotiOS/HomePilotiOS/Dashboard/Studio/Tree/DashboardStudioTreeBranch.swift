import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DashboardStudioTreeBranch: View {
    let depth: Int

    var body: some View {
        HStack(spacing: 0) {
            ForEach(0..<depth, id: \.self) { _ in
                Rectangle()
                    .fill(DashboardDesign.editorSeparator)
                    .frame(width: 1)
                    .frame(maxHeight: .infinity)
                    .frame(width: DashboardDesign.editorIndent, alignment: .leading)
            }
        }
        .frame(width: CGFloat(depth) * DashboardDesign.editorIndent, alignment: .leading)
        .accessibilityHidden(true)
    }
}

#Preview("Nested tree branch") {
    DashboardStudioTreeBranch(depth: 2)
        .padding()
}
