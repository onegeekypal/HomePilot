//
//  GlassButton.swift
//  Home Pilot
//
//  Created by onegeekypal on 20/10/2025.
//  Copyright © 2025 orgName. All rights reserved.
//

import SwiftUI

/// A Liquid Glass button.
struct GlassButton<Content: View>: View {
    let content: () -> Content
    let action: () -> Void
    var cornerRadius: CGFloat = Theme.Radius.md
    var horizontalPadding: CGFloat = 16
    var verticalPadding: CGFloat = 10
    var expandHorizontally: Bool = false
    var tint: Color = .accentColor

    init(
        cornerRadius: CGFloat = Theme.Radius.md,
        horizontalPadding: CGFloat = 16,
        verticalPadding: CGFloat = 10,
        expandHorizontally: Bool = false,
        tint: Color = .accentColor,
        action: @escaping () -> Void,
        @ViewBuilder content: @escaping () -> Content
    ) {
        self.cornerRadius = cornerRadius
        self.horizontalPadding = horizontalPadding
        self.verticalPadding = verticalPadding
        self.expandHorizontally = expandHorizontally
        self.tint = tint
        self.action = action
        self.content = content
    }

    var body: some View {
        Button(action: action) {
            content()
                .padding(.horizontal, horizontalPadding)
                .padding(.vertical, verticalPadding)
                .frame(maxWidth: expandHorizontally ? .infinity : nil, alignment: .center)
        }
        .glassEffect(
            .regular.tint(tint).interactive(),
            in: .rect(cornerRadius: cornerRadius)
        )
        .contentShape(RoundedRectangle(cornerRadius: cornerRadius, style: .continuous))
        .foregroundStyle(Color.hpOnAccent)
    }
}

#Preview("Glass Button Variants") {
    VStack(spacing: Theme.Space.x16) {
        GlassButton(action: { print("Tapped Continue") }) {
            Label("Continue", systemImage: "arrow.right")
                .fontWeight(.semibold)
        }
        GlassButton(action: { print("Tapped Primary") }) {
            Label("Primary Action", systemImage: "star.fill")
                .fontWeight(.semibold)
        }
        GlassButton(action: { print("Tapped Text Only") }) {
            Text("Text Only")
                .fontWeight(.semibold)
        }
        GlassButton(expandHorizontally: true, action: { print("Tapped Full Width") }) {
            Label("Full Width", systemImage: "arrow.forward")
                .fontWeight(.semibold)
        }
    }
    .padding()
}
