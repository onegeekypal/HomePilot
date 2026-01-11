//
//  GlassContainer.swift
//  Home Pilot
//
//  Created by onegeekypal on 28/09/2025.
//  Copyright © 2025 orgName. All rights reserved.
//

import SwiftUI

/// Reusable card container with automatic Liquid Glass adoption on supported OSes.
/// - Uses Liquid Glass on iOS 26+/iPadOS 26+/macOS 15+ (Tahoe) / visionOS 3+
/// - Falls back to .ultraThinMaterial with a subtle border & shadow otherwise
public struct GlassCard<Content: View>: View {
	private let cornerRadius: CGFloat
	private let padding: CGFloat
	private let content: Content
	private let interactive: Bool
	private let shadowRadius: CGFloat

	public init(
		cornerRadius: CGFloat = 8,
		padding: CGFloat = 16,
		interactive: Bool = true,
		shadowRadius: CGFloat = 16,
		@ViewBuilder content: () -> Content
	) {
		self.cornerRadius = cornerRadius
		self.padding = padding
		self.interactive = interactive
		self.shadowRadius = shadowRadius
		self.content = content()
	}

	public var body: some View {
		// Content drives the size; background wraps the content with padding
		VStack(alignment: .leading, spacing: 8) {
			content
		}
		.padding(padding)
		.background(
			backgroundSurface
		)
		.shadow(radius: 2)
		.accessibilityElement(children: .contain)
		.accessibilityAddTraits(.isButton, if: interactive)
	}

	/// Reusable background surface for the card, now backed by `GlassSurface`.
	/// Kept public for compatibility; prefer using `GlassSurface` directly elsewhere.
	@ViewBuilder
	public var backgroundSurface: some View {
		GlassSurface(cornerRadius: cornerRadius, interactive: interactive)
	}
}

// Convenience view modifier for conditional traits
private extension View {
	@ViewBuilder
	func accessibilityAddTraits(_ traits: AccessibilityTraits, if condition: Bool) -> some View {
		if condition { accessibilityAddTraits(traits) } else { self }
	}
}

#Preview {
    VStack(spacing: 20) {
        GlassCard {
            Text("This is a GlassCard")
                .font(.headline)
            Text("It adapts to the OS capabilities, using Liquid Glass on supported versions and falling back to frosted material otherwise.")
                .font(.subheadline)
        }
		.padding()
    }
}

