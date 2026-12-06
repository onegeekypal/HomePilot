import SwiftUI

private struct CardSurfaceModifier: ViewModifier {
    let radius: CGFloat

    func body(content: Content) -> some View {
        let shape = RoundedRectangle(cornerRadius: radius, style: .continuous)
        content
            .background(Color.hpCard, in: shape)
            .clipShape(shape)
            .overlay { shape.strokeBorder(Color.hpOutline, lineWidth: 0.5) }
    }
}

extension View {
    /// The quiet card every surface sits on.
    func cardSurface(radius: CGFloat = Theme.Radius.lg) -> some View {
        modifier(CardSurfaceModifier(radius: radius))
    }

    /// A filled accent button. The system draws its label white, which fails on the dark accent.
    func prominentAccentButton() -> some View {
        buttonStyle(.borderedProminent).foregroundStyle(Color.hpOnAccent)
    }
}
