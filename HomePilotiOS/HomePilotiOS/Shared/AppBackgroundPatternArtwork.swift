import SwiftUI

struct AppBackgroundPatternArtwork: View {
    let preset: AppBackgroundPreset
    let tint: Color
    let opacity: Double

    var body: some View {
        Canvas { context, size in
            switch preset {
            case .topographicContours:
                drawContours(context: &context, size: size)
            case .microDots:
                drawDots(context: &context, size: size)
            case .softArches:
                drawArches(context: &context, size: size)
            case .floorplanLines:
                drawFloorplan(context: &context, size: size)
            default:
                break
            }
        }
    }

    private func drawContours(context: inout GraphicsContext, size: CGSize) {
        for index in 0..<9 {
            let inset = CGFloat(index * 18) - 24
            let rect = CGRect(
                x: size.width * 0.12 + inset,
                y: size.height * 0.18 + inset * 0.55,
                width: size.width * 0.76 - inset * 1.25,
                height: size.height * 0.42 - inset * 0.72
            )
            context.stroke(
                Path(ellipseIn: rect),
                with: .color(tint.opacity(opacity)),
                lineWidth: index.isMultiple(of: 3) ? 1.25 : 0.75
            )
        }

        for index in 0..<7 {
            let inset = CGFloat(index * 22) - 36
            let rect = CGRect(
                x: size.width * 0.52 + inset,
                y: size.height * 0.66 + inset * 0.4,
                width: size.width * 0.58 - inset,
                height: size.height * 0.30 - inset * 0.55
            )
            context.stroke(Path(ellipseIn: rect), with: .color(tint.opacity(opacity)), lineWidth: 0.8)
        }
    }

    private func drawDots(context: inout GraphicsContext, size: CGSize) {
        let spacing: CGFloat = 22
        for x in stride(from: spacing / 2, through: size.width, by: spacing) {
            for y in stride(from: spacing / 2, through: size.height, by: spacing) {
                let dot = CGRect(x: x - 1.15, y: y - 1.15, width: 2.3, height: 2.3)
                context.fill(Path(ellipseIn: dot), with: .color(tint.opacity(opacity)))
            }
        }
    }

    private func drawArches(context: inout GraphicsContext, size: CGSize) {
        let spacing: CGFloat = 84
        for x in stride(from: -spacing, through: size.width + spacing, by: spacing) {
            for y in stride(from: CGFloat(0), through: size.height + spacing, by: spacing) {
                var path = Path()
                path.addArc(
                    center: CGPoint(x: x + spacing / 2, y: y + spacing / 2),
                    radius: spacing / 2,
                    startAngle: .degrees(180),
                    endAngle: .degrees(0),
                    clockwise: false
                )
                context.stroke(path, with: .color(tint.opacity(opacity)), lineWidth: 1)
            }
        }
    }

    private func drawFloorplan(context: inout GraphicsContext, size: CGSize) {
        let spacing: CGFloat = 56
        var path = Path()

        for x in stride(from: CGFloat(0), through: size.width, by: spacing) {
            path.move(to: CGPoint(x: x, y: 0))
            path.addLine(to: CGPoint(x: x, y: size.height))
        }
        for y in stride(from: CGFloat(0), through: size.height, by: spacing) {
            path.move(to: CGPoint(x: 0, y: y))
            path.addLine(to: CGPoint(x: size.width, y: y))
        }
        context.stroke(path, with: .color(tint.opacity(opacity * 0.72)), lineWidth: 0.7)

        for x in stride(from: spacing, through: size.width, by: spacing * 2) {
            for y in stride(from: spacing, through: size.height, by: spacing * 2) {
                let room = CGRect(x: x - 18, y: y - 14, width: 36, height: 28)
                context.stroke(Path(room), with: .color(tint.opacity(opacity)), lineWidth: 1.2)
            }
        }
    }
}
