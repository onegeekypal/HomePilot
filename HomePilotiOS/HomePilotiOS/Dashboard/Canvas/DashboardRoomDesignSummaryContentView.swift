import SwiftUI
import shared

struct DashboardRoomDesignSummaryContentView: View {
    let title: String
    let summary: String
    let icon: String
    let design: DashboardRoomDesign
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    var body: some View {
        Group {
            switch design {
            case .ledger:
                if dynamicTypeSize.isAccessibilitySize {
                    summaryStack(icon: icon)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.vertical, DashboardDesign.spaceS)
                } else {
                    HStack(alignment: .firstTextBaseline, spacing: DashboardDesign.spaceS) {
                        Image(systemName: icon)
                            .foregroundStyle(.secondary)
                        Text(title).font(.headline).lineLimit(1)
                        Spacer(minLength: 0)
                        Text(summary).font(.caption).foregroundStyle(.secondary).lineLimit(1)
                        Image(systemName: "chevron.right").font(.caption.weight(.semibold)).foregroundStyle(.tertiary)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.vertical, DashboardDesign.spaceS)
                }
            case .panels:
                summaryStack(icon: icon)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(DashboardDesign.spaceM)
                    .background(DashboardDesign.surface, in: RoundedRectangle(cornerRadius: DashboardDesign.controlRadius, style: .continuous))
            case .devicegrid:
                summaryStack(icon: icon)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(DashboardDesign.spaceS)
                    .background(DashboardDesign.surface, in: RoundedRectangle(cornerRadius: DashboardDesign.controlRadius, style: .continuous))
            default:
                EmptyView()
            }
        }
    }

    private func summaryStack(icon: String) -> some View {
        VStack(alignment: .leading, spacing: DashboardDesign.spaceXS) {
            HStack(alignment: .firstTextBaseline, spacing: DashboardDesign.spaceS) {
                Image(systemName: icon).foregroundStyle(.secondary)
                Text(title).font(.headline).lineLimit(dynamicTypeSize.isAccessibilitySize ? nil : 2)
                Spacer(minLength: 0)
                Image(systemName: "chevron.right").font(.caption.weight(.semibold)).foregroundStyle(.tertiary)
            }
            Text(summary).font(.caption).foregroundStyle(.secondary).lineLimit(dynamicTypeSize.isAccessibilitySize ? nil : 2)
        }
        .fixedSize(horizontal: false, vertical: true)
    }
}
