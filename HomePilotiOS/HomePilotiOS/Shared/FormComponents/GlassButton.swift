//
//  GlassButton.swift
//  Home Pilot
//
//  Created by onegeekypal on 20/10/2025.
//  Copyright © 2025 orgName. All rights reserved.
//

import SwiftUI

extension View {
    @ViewBuilder
    func `if`<Content: View>(_ condition: Bool, @ViewBuilder transform: (Self) -> Content, else elseTransform: (Self) -> Content) -> some View {
        if condition {
            transform(self)
        } else {
            elseTransform(self)
        }
    }
}

/// A universal button that adopts Liquid Glass on iOS 26+ and falls back gracefully on earlier versions.
struct GlassButton<Content: View>: View {
    let content: () -> Content
    let action: () -> Void
    var isProminent: Bool = false
    var cornerRadius: CGFloat = 14
    var horizontalPadding: CGFloat = 16
    var verticalPadding: CGFloat = 10
    var expandHorizontally: Bool = false
    var tint: Color = .accentColor

    init(
        isProminent: Bool = false,
        cornerRadius: CGFloat = 14,
        horizontalPadding: CGFloat = 16,
        verticalPadding: CGFloat = 10,
        expandHorizontally: Bool = false,
        tint: Color = .accentColor,
        action: @escaping () -> Void,
        @ViewBuilder content: @escaping () -> Content
    ) {
        self.isProminent = isProminent
        self.cornerRadius = cornerRadius
        self.horizontalPadding = horizontalPadding
        self.verticalPadding = verticalPadding
        self.expandHorizontally = expandHorizontally
        self.tint = tint
        self.action = action
        self.content = content
    }

    var body: some View {
        if #available(iOS 26.0, *) {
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
            .foregroundStyle(.white)
        } else {
            Button(action: action) {
                content()
                    .padding(.horizontal, horizontalPadding)
                    .padding(.vertical, verticalPadding)
                    .frame(maxWidth: expandHorizontally ? .infinity : nil, alignment: .center)
                    .background(
                        Group {
                            if #available(iOS 15.0, *) {
                                ZStack {
                                    RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                                        .fill(.regularMaterial)
                                    RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                                        .fill(tint.opacity(0.25))
                                }
                            } else {
                                RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                                    .fill(tint.opacity(isProminent ? 0.35 : 0.25))
                            }
                        }
                    )
                    .overlay(
                        RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                            .strokeBorder(Color.white.opacity(0.25), lineWidth: 0.5)
                    )
                    .shadow(color: Color.black.opacity(0.12), radius: 8, x: 0, y: 4)
                    .foregroundStyle(.white)
            }
            .contentShape(RoundedRectangle(cornerRadius: cornerRadius, style: .continuous))
        }
    }
}

#Preview("Glass Button Variants") {
    VStack(spacing: 16) {
        GlassButton(isProminent: true, action: { print("Tapped Continue") }) {
            Label("Continue", systemImage: "arrow.right")
                .fontWeight(.semibold)
        }
        GlassButton(isProminent: true, tint: .pink, action: { print("Tapped Primary") }) {
            Label("Primary Action", systemImage: "star.fill")
                .fontWeight(.semibold)
        }
        GlassButton(action: { print("Tapped Text Only") }) {
            Text("Text Only")
                .fontWeight(.semibold)
        }
        GlassButton(expandHorizontally: true, tint: .blue, action: { print("Tapped Full Width") }) {
            Label("Full Width", systemImage: "arrow.forward")
                .fontWeight(.semibold)
        }
    }
    .padding()
}

