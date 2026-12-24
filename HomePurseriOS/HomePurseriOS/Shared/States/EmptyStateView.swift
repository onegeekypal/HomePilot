import SwiftUI

/// The inventory's empty and error state (DESIGN.md): an icon, a title, a message, an optional
/// error line and an optional action. `.screen` fills the available space; `.section` sits inside
/// a list section and has no title of its own.
struct EmptyStateView<Action: View>: View {
    enum Size {
        case screen
        case section
    }

    @ScaledMetric(relativeTo: .largeTitle) private var screenIconSize: CGFloat = 56
    @ScaledMetric(relativeTo: .largeTitle) private var sectionIconSize: CGFloat = 40

    private let systemImage: String
    private let title: String?
    private let message: LocalizedStringKey?
    private let errorText: String?
    private let size: Size
    private let action: Action

    init(
        systemImage: String,
        title: String? = nil,
        message: LocalizedStringKey? = nil,
        errorText: String? = nil,
        size: Size = .screen,
        @ViewBuilder action: () -> Action
    ) {
        self.systemImage = systemImage
        self.title = title
        self.message = message
        self.errorText = errorText
        self.size = size
        self.action = action()
    }

    var body: some View {
        VStack(spacing: size == .screen ? Theme.Space.x16 : Theme.Space.x12) {
            Image(systemName: systemImage)
                .font(.system(size: size == .screen ? screenIconSize : sectionIconSize))
                .foregroundStyle(Color.hpTextSecondary)
                .accessibilityHidden(true)

            VStack(spacing: Theme.Space.x8) {
                if let title {
                    Text(title)
                        .font(.hpTitle)
                        .foregroundStyle(Color.hpText)
                }
                if let message {
                    Text(message)
                        .font(size == .screen ? .hpCallout : .hpFootnote)
                        .foregroundStyle(Color.hpTextSecondary)
                }
                if let errorText {
                    Text(errorText)
                        .font(.hpFootnote)
                        .foregroundStyle(Color.hpAttentionText)
                }
            }
            .multilineTextAlignment(.center)

            action
        }
        .padding(.horizontal, Theme.Space.x24)
        .padding(.vertical, size == .section ? Theme.Space.x24 : 0)
        .frame(maxWidth: .infinity, maxHeight: size == .screen ? .infinity : nil)
        .accessibilityElement(children: .contain)
    }
}

extension EmptyStateView where Action == EmptyView {
    init(
        systemImage: String,
        title: String? = nil,
        message: LocalizedStringKey? = nil,
        errorText: String? = nil,
        size: Size = .screen
    ) {
        self.init(systemImage: systemImage, title: title, message: message, errorText: errorText, size: size) {
            EmptyView()
        }
    }
}

#Preview("Screen with action") {
    EmptyStateView(
        systemImage: "square.grid.2x2",
        title: "No Areas",
        message: "Tap the button below to load areas from Home Assistant",
        errorText: "Failed to connect to Home Assistant"
    ) {
        Button("Load Areas") {}
            .prominentAccentButton()
    }
}

#Preview("Section") {
    List {
        Section("Devices (0)") {
            EmptyStateView(systemImage: "app.connected.to.app.below.fill", message: "No devices in this area", size: .section)
                .listRowBackground(Color.clear)
        }
    }
}
