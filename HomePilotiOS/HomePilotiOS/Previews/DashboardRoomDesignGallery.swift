#if DEBUG
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DashboardRoomDesignGallery: View {
    @StateViewModel private var viewModel = MockDashboardViewModel()
    let design: DashboardRoomDesign
    let summary: Bool

    var body: some View {
        GeometryReader { geometry in
            ScrollView {
                VStack(alignment: .leading, spacing: DashboardDesign.spaceM) {
                    Text("Sample devices · not live state").font(.caption).foregroundStyle(.secondary)
                    DashboardDynamicBlockView(
                        state: DashboardDevicePreviewFixtures.shared.roomBlock(design: design, summary: summary),
                        widthClass: geometry.size.width >= 900 ? .wide : geometry.size.width >= 600 ? .regular : .narrow,
                        viewModel: viewModel,
                        isPreview: true
                    )
                }
                .padding(DashboardDesign.spaceM)
            }
            .background(DashboardDesign.canvas)
        }
    }
}
#endif
