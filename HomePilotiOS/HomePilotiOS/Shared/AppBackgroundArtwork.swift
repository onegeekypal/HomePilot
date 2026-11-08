import SwiftUI

struct AppBackgroundArtwork: View {
    let preset: AppBackgroundPreset

    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.colorSchemeContrast) private var colorSchemeContrast

    private var palette: AppBackgroundPalette {
        AppBackgroundPalette(preset: preset, colorScheme: colorScheme)
    }

    var body: some View {
        ZStack {
            palette.base

            switch preset {
            case .porcelain, .warmLinen, .coolMist, .sageWash, .softSand, .slateWash:
                EmptyView()
            case .dawnWash, .coastalHaze:
                LinearGradient(
                    colors: palette.colors,
                    startPoint: .topLeading,
                    endPoint: .bottomTrailing
                )
            case .ambientOrbs:
                ambientOrbs
            case .softSpotlight:
                RadialGradient(
                    colors: palette.colors,
                    center: UnitPoint(x: 0.18, y: 0.12),
                    startRadius: 0,
                    endRadius: 720
                )
            case .quietMesh:
                quietMesh
            case .edgeGlow:
                RadialGradient(
                    colors: palette.colors,
                    center: UnitPoint(x: 1.04, y: 0.42),
                    startRadius: 0,
                    endRadius: 640
                )
            case .topographicContours, .microDots, .softArches, .floorplanLines:
                AppBackgroundPatternArtwork(
                    preset: preset,
                    tint: palette.patternTint,
                    opacity: colorSchemeContrast == .increased ? 0.18 : 0.11
                )
            }
        }
    }

    private var ambientOrbs: some View {
        Canvas { context, size in
            context.addFilter(.blur(radius: 54))
            let opacity = colorScheme == .dark ? 0.28 : 0.20
            let fields: [(CGPoint, CGSize, Color)] = [
                (CGPoint(x: size.width * 0.05, y: size.height * 0.14), CGSize(width: 300, height: 230), palette.colors[0]),
                (CGPoint(x: size.width * 0.96, y: size.height * 0.48), CGSize(width: 260, height: 360), palette.colors[1]),
                (CGPoint(x: size.width * 0.30, y: size.height * 0.96), CGSize(width: 360, height: 240), palette.colors[2])
            ]

            for (center, fieldSize, color) in fields {
                let rect = CGRect(
                    x: center.x - fieldSize.width / 2,
                    y: center.y - fieldSize.height / 2,
                    width: fieldSize.width,
                    height: fieldSize.height
                )
                context.fill(Path(ellipseIn: rect), with: .color(color.opacity(opacity)))
            }
        }
    }

    private var quietMesh: some View {
        MeshGradient(
            width: 3,
            height: 3,
            points: [
                SIMD2<Float>(0, 0), SIMD2<Float>(0.5, 0), SIMD2<Float>(1, 0),
                SIMD2<Float>(0, 0.5), SIMD2<Float>(0.52, 0.46), SIMD2<Float>(1, 0.5),
                SIMD2<Float>(0, 1), SIMD2<Float>(0.5, 1), SIMD2<Float>(1, 1)
            ],
            colors: [
                palette.colors[0], palette.colors[1], palette.colors[0],
                palette.colors[2], palette.colors[3], palette.colors[1],
                palette.colors[0], palette.colors[2], palette.colors[0]
            ],
            smoothsColors: true
        )
    }
}
