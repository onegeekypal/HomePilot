import SwiftUI

struct AppBackgroundPalette {
    let base: Color
    let colors: [Color]
    let patternTint: Color

    init(preset: AppBackgroundPreset, colorScheme: ColorScheme) {
        let dark = colorScheme == .dark

        switch preset {
        case .porcelain:
            // The default: the stock iOS grouped background.
            self.init(base: Color(uiColor: .systemGroupedBackground))
        case .warmLinen:
            self.init(base: dark ? .rgb(0x1C1814) : .rgb(0xF2ECE2))
        case .coolMist:
            self.init(base: dark ? .rgb(0x111A1E) : .rgb(0xEAF1F3))
        case .sageWash:
            self.init(base: dark ? .rgb(0x131A16) : .rgb(0xE8EFE9))
        case .softSand:
            self.init(base: dark ? .rgb(0x1C1811) : .rgb(0xF2EBDD))
        case .slateWash:
            self.init(base: dark ? .rgb(0x171B20) : .rgb(0xE4E8EB))
        case .dawnWash:
            self.init(
                base: dark ? .rgb(0x171412) : .rgb(0xF7F1E9),
                colors: dark ? [.rgb(0x171412), .rgb(0x35241F)] : [.rgb(0xF7F1E9), .rgb(0xEBD7CC)]
            )
        case .coastalHaze:
            self.init(
                base: dark ? .rgb(0x10191D) : .rgb(0xE8F1F2),
                colors: dark ? [.rgb(0x10191D), .rgb(0x223630)] : [.rgb(0xE8F1F2), .rgb(0xD8E7E2)]
            )
        case .ambientOrbs:
            self.init(
                base: dark ? .rgb(0x11161A) : .rgb(0xF4F3EF),
                colors: dark
                    ? [.rgb(0x1B526D), .rgb(0x67412F), .rgb(0x335544)]
                    : [.rgb(0x0789D2), .rgb(0xD6A179), .rgb(0x8FAE9B)]
            )
        case .softSpotlight:
            self.init(
                base: dark ? .rgb(0x13171A) : .rgb(0xF2EEE7),
                colors: dark ? [.rgb(0x27323A), .rgb(0x13171A)] : [.rgb(0xFFFFFB), .rgb(0xF2EEE7)]
            )
        case .quietMesh:
            self.init(
                base: dark ? .rgb(0x141719) : .rgb(0xF2EEE7),
                colors: dark
                    ? [.rgb(0x141719), .rgb(0x20332D), .rgb(0x1E303A), .rgb(0x382821)]
                    : [.rgb(0xF2EEE7), .rgb(0xE1ECE8), .rgb(0xDCE8EF), .rgb(0xEEDDD0)]
            )
        case .edgeGlow:
            self.init(
                base: dark ? .rgb(0x12181C) : .rgb(0xEEF2F1),
                colors: dark ? [.rgb(0x1B4860), .rgb(0x12181C)] : [.rgb(0xB9DCEB), .rgb(0xEEF2F1)]
            )
        case .topographicContours:
            self.init(
                base: dark ? .rgb(0x1C1814) : .rgb(0xF2ECE2),
                patternTint: dark ? .rgb(0xA77A64) : .rgb(0x9B6B54)
            )
        case .microDots:
            self.init(
                base: dark ? .rgb(0x111416) : .rgb(0xF6F5F2),
                patternTint: dark ? .rgb(0x87959E) : .rgb(0x62717B)
            )
        case .softArches:
            self.init(
                base: dark ? .rgb(0x131A16) : .rgb(0xE8EFE9),
                patternTint: dark ? .rgb(0x86A08F) : .rgb(0x6F8C7A)
            )
        case .floorplanLines:
            self.init(
                base: dark ? .rgb(0x111A1E) : .rgb(0xEAF1F3),
                patternTint: dark ? .rgb(0x6995AA) : .rgb(0x497B96)
            )
        }
    }

    private init(base: Color, colors: [Color] = [], patternTint: Color = .clear) {
        self.base = base
        self.colors = colors
        self.patternTint = patternTint
    }
}

private extension Color {
    static func rgb(_ value: UInt32) -> Color {
        Color(
            red: Double((value >> 16) & 0xFF) / 255,
            green: Double((value >> 8) & 0xFF) / 255,
            blue: Double(value & 0xFF) / 255
        )
    }
}
