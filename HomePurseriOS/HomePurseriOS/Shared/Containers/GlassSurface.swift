//
//  GlassSurface.swift
//  HomePurser
//
//  Created by onegeekypal on 06/10/2025.
//

import SwiftUI

/// Reusable Liquid Glass background surface.
public struct GlassSurface: View {
    public let cornerRadius: CGFloat
    public let interactive: Bool
    public let tintColor: Color?
	public var tintOpacity: Double = 0.25

    public init(cornerRadius: CGFloat, interactive: Bool = true, tintColor: Color? = nil, tintOpacity: Double = 0.25) {
        self.cornerRadius = cornerRadius
        self.interactive = interactive
        self.tintColor = tintColor
		self.tintOpacity = tintOpacity
    }

    @ViewBuilder
    public var body: some View {
        if let tintColor {
            Color.clear
                .glassEffect(
					.regular.tint(tintColor.opacity(tintOpacity)).interactive(interactive),
                    in: .rect(cornerRadius: cornerRadius)
                )
        } else {
            Color.clear
                .glassEffect(
                    .regular.interactive(interactive),
                    in: .rect(cornerRadius: cornerRadius)
                )
        }
    }
}

public extension View {
    /// Applies a `GlassSurface` as a background to the view, using the provided corner radius and interaction style.
    @ViewBuilder
    func glassSurfaceBackground(cornerRadius: CGFloat, interactive: Bool = true, tintColor: Color? = nil, tintOpacity: Double? = nil) -> some View {
        background(GlassSurface(cornerRadius: cornerRadius, interactive: interactive, tintColor: tintColor, tintOpacity: tintOpacity ?? 0.25))
    }
}

#Preview("GlassSurface") {
    VStack(spacing: Theme.Space.x16) {
        Text("Glass Surface Preview")
            .font(.hpHeadline)
            .padding()
            .glassSurfaceBackground(cornerRadius: Theme.Radius.md, tintColor: .accentColor)

        ZStack {
            Color.accentColor.opacity(0.2)
            Text("Direct use of GlassSurface")
                .padding(Theme.Space.x24)
        }
        .clipShape(RoundedRectangle(cornerRadius: Theme.Radius.md, style: .continuous))
        .background(GlassSurface(cornerRadius: Theme.Radius.md, tintColor: .accentColor))
    }
    .padding()
}
