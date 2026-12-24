import SwiftUI

/// DESIGN.md button variants. Same names on Android (`HPButtonVariant`).
enum HPButtonVariant {
    /// The one main action on a surface: accent fill.
    case primary
    /// Alternatives next to a primary action: quiet card with an outline.
    case secondary
    /// Actions on glass or a coloured surface: native glass on iOS, tonal fill on Android.
    case tonal
    /// Deletes, resets and removals: attention red. Confirm before acting.
    case destructive
}

/// A pill-shaped button in one of the DESIGN.md variants, at least 44 pt tall.
struct HPButtonStyle: ButtonStyle {
    let variant: HPButtonVariant
    var expands = false
    @Environment(\.isEnabled) private var isEnabled

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.hpLabel)
            .fixedSize(horizontal: false, vertical: true)
            .multilineTextAlignment(.center)
            .padding(.horizontal, Theme.Space.x16)
            .padding(.vertical, Theme.Space.x8)
            .frame(minWidth: 44, maxWidth: expands ? .infinity : nil, minHeight: 44)
            .foregroundStyle(foreground)
            .background { background }
            .overlay {
                if variant == .secondary { Capsule().strokeBorder(Color.hpOutline, lineWidth: 1) }
            }
            .contentShape(Capsule())
            .opacity(isEnabled ? (configuration.isPressed ? 0.7 : 1) : 0.45)
    }

    private var foreground: Color {
        switch variant {
        case .primary: .hpOnAccent
        case .secondary: .accentColor
        case .tonal: .hpText
        case .destructive: .hpAttentionInk
        }
    }

    @ViewBuilder private var background: some View {
        switch variant {
        case .primary: Capsule().fill(Color.accentColor)
        case .secondary: Capsule().fill(Color.hpCard)
        case .tonal: Color.clear.glassEffect(.regular.interactive(), in: .capsule)
        case .destructive: Capsule().fill(Color.hpAttentionFill)
        }
    }
}

extension ButtonStyle where Self == HPButtonStyle {
    /// `.buttonStyle(.hp(.primary))` for a button whose label is built by hand.
    static func hp(_ variant: HPButtonVariant, expands: Bool = false) -> HPButtonStyle {
        HPButtonStyle(variant: variant, expands: expands)
    }
}

/// A text button, with an optional SF Symbol, in one of the DESIGN.md variants.
struct HPButton: View {
    let title: String
    var systemImage: String? = nil
    var variant: HPButtonVariant = .primary
    var expands = false
    let action: () -> Void

    init(
        _ title: String,
        systemImage: String? = nil,
        variant: HPButtonVariant = .primary,
        expands: Bool = false,
        action: @escaping () -> Void
    ) {
        self.title = title
        self.systemImage = systemImage
        self.variant = variant
        self.expands = expands
        self.action = action
    }

    var body: some View {
        Button(role: variant == .destructive ? .destructive : nil, action: action) {
            if let systemImage {
                Label(title, systemImage: systemImage)
            } else {
                Text(title)
            }
        }
        .buttonStyle(.hp(variant, expands: expands))
    }
}

#Preview("HPButton variants") {
    VStack(spacing: Theme.Space.x12) {
        HPButton("Add Devices", systemImage: "plus") {}
        HPButton("Dismiss", variant: .secondary) {}
        HPButton("Show Rooms", variant: .tonal) {}
        HPButton("Reset Page Layouts", variant: .destructive) {}
        HPButton("Disabled") {}.disabled(true)
        HPButton("Full width", expands: true) {}
    }
    .padding()
    .background(Color.hpCanvas)
}
