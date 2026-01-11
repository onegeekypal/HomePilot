//
//  GlassSurface.swift
//  Home Pilot
//
//  Created by onegeekypal on 06/10/2025.
//

import SwiftUI

/// Reusable glass-styled background surface that adopts Liquid Glass on supported OS versions
/// and falls back to `.ultraThinMaterial` otherwise.
///
/// - Platforms:
///   - iOS 26+/iPadOS 26+
///   - macOS 15+ (Tahoe)
///   - visionOS 3+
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
        if #available(iOS 26.0, macOS 15.0, visionOS 3.0, *) {
            // Liquid Glass (system-managed blur, light reflection, and interaction)
            if let tintColor {
                RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                    .glassEffect(
						.regular.tint(tintColor.opacity(tintOpacity)).interactive(interactive),
                        in: .rect(cornerRadius: cornerRadius)
                    )
            } else {
                RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                    .glassEffect(
                        .regular.interactive(interactive),
                        in: .rect(cornerRadius: cornerRadius)
                    )
            }
        } else {
            // Fallback: classic frosted material
            RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                .fill(.ultraThinMaterial)
                .overlay {
                    if let tintColor {
                        RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                            .fill(tintColor.opacity(tintOpacity))
                    }
                }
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
    VStack(spacing: 16) {
        Text("Glass Surface Preview")
            .font(.headline)
            .padding()
            .glassSurfaceBackground(cornerRadius: 12, tintColor: .blue)

        ZStack {
            Color.blue.opacity(0.2)
            Text("Direct use of GlassSurface")
                .padding(24)
        }
        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
        .background(GlassSurface(cornerRadius: 12, tintColor: .blue))
    }
    .padding()
}
