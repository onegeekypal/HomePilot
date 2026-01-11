//
//  AnimatedTitle.swift
//  HomePilotiOS
//
//  Created by onegeekypal on 31/03/2025.
//  Copyright © 2025 orgName. All rights reserved.
//

import SwiftUI

struct AnimatedTitleView: View {
    let mainTitle: String
    let subtitle: String
    let animationDuration: Double
    let delayBetweenTitles: Double
    var spacing: CGFloat = 8
    var onAnimationCompleted: (() -> Void)? = nil
    var initialMainOffsetY: CGFloat = 50
    var initialSubtitleOffsetY: CGFloat = 50

    @State private var mainOffsetY: CGFloat
    @State private var mainOpacity: Double = 0
    @State private var subtitleOffsetY: CGFloat
    @State private var subtitleOpacity: Double = 0

    init(mainTitle: String,
         subtitle: String,
         animationDuration: Double,
         delayBetweenTitles: Double,
         spacing: CGFloat = 8,
         onAnimationCompleted: (() -> Void)? = nil,
         initialMainOffsetY: CGFloat = 50,
         initialSubtitleOffsetY: CGFloat = 50) {
        self.mainTitle = mainTitle
        self.subtitle = subtitle
        self.animationDuration = animationDuration
        self.delayBetweenTitles = delayBetweenTitles
        self.spacing = spacing
        self.onAnimationCompleted = onAnimationCompleted
        self.initialMainOffsetY = initialMainOffsetY
        self.initialSubtitleOffsetY = initialSubtitleOffsetY
        _mainOffsetY = State(initialValue: initialMainOffsetY)
        _subtitleOffsetY = State(initialValue: initialSubtitleOffsetY)
    }

    var body: some View {
        VStack(alignment: .leading, spacing: spacing) {
            Text(mainTitle)
                .font(.title)
                .opacity(mainOpacity)
                .offset(y: mainOffsetY)

            Text(subtitle)
                .font(.largeTitle)
                .fontWeight(.bold)
                .foregroundStyle(Asset.appPrimary.swiftUIColor)
                .opacity(subtitleOpacity)
                .offset(y: subtitleOffsetY)
        }
        .onAppear {
            // Animate the main title immediately
            withAnimation(.easeOut(duration: animationDuration)) {
                mainOffsetY = 0
                mainOpacity = 1
            }
            
            // Animate the subtitle after a delay
            DispatchQueue.main.asyncAfter(deadline: .now() + delayBetweenTitles) {
                withAnimation(.easeOut(duration: animationDuration)) {
                    subtitleOffsetY = 0
                    subtitleOpacity = 1
                }
                
                // Call the completion handler after the subtitle animation completes
                DispatchQueue.main.asyncAfter(deadline: .now() + animationDuration) {
                    onAnimationCompleted?()
                }
            }
        }
    }
}

#Preview {
    AnimatedTitleView(
        mainTitle: "Welcome to your",
        subtitle: "Home Pilot",
        animationDuration: 1,
        delayBetweenTitles: 0.3
    )
}
