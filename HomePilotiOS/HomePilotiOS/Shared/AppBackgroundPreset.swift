import Foundation

enum AppBackgroundPreset: String, CaseIterable, Identifiable {
    case porcelain
    case warmLinen
    case coolMist
    case sageWash
    case softSand
    case slateWash
    case dawnWash
    case coastalHaze
    case ambientOrbs
    case softSpotlight
    case quietMesh
    case edgeGlow
    case topographicContours
    case microDots
    case softArches
    case floorplanLines

    var id: String { rawValue }

    var category: AppBackgroundCategory {
        switch self {
        case .porcelain, .warmLinen, .coolMist, .sageWash, .softSand, .slateWash:
            return .plain
        case .dawnWash, .coastalHaze, .ambientOrbs, .softSpotlight, .quietMesh, .edgeGlow:
            return .gradient
        case .topographicContours, .microDots, .softArches, .floorplanLines:
            return .pattern
        }
    }

    var title: String {
        switch self {
        case .porcelain: return "Porcelain"
        case .warmLinen: return "Warm Linen"
        case .coolMist: return "Cool Mist"
        case .sageWash: return "Sage Wash"
        case .softSand: return "Soft Sand"
        case .slateWash: return "Slate Wash"
        case .dawnWash: return "Dawn Wash"
        case .coastalHaze: return "Coastal Haze"
        case .ambientOrbs: return "Ambient Orbs"
        case .softSpotlight: return "Soft Spotlight"
        case .quietMesh: return "Quiet Mesh"
        case .edgeGlow: return "Edge Glow"
        case .topographicContours: return "Topographic Contours"
        case .microDots: return "Micro Dots"
        case .softArches: return "Soft Arches"
        case .floorplanLines: return "Floorplan Lines"
        }
    }

    var detail: String {
        switch self {
        case .porcelain: return "Balanced neutral canvas"
        case .warmLinen: return "Soft warm natural tone"
        case .coolMist: return "Quiet blue-grey surface"
        case .sageWash: return "Muted botanical neutral"
        case .softSand: return "Comfortable sun-warmed tone"
        case .slateWash: return "Calm architectural grey"
        case .dawnWash: return "Warm, restrained linear wash"
        case .coastalHaze: return "Sea-glass and mist"
        case .ambientOrbs: return "Soft blurred colour fields"
        case .softSpotlight: return "Off-centre radial light"
        case .quietMesh: return "Layered native colour mesh"
        case .edgeGlow: return "Subtle light from the edge"
        case .topographicContours: return "Flowing contour lines"
        case .microDots: return "Precise low-contrast dots"
        case .softArches: return "Measured repeating curves"
        case .floorplanLines: return "Abstract architectural plan"
        }
    }

    var symbol: String {
        switch category {
        case .plain: return "paintbrush.fill"
        case .gradient: return "circle.lefthalf.filled"
        case .pattern: return "square.grid.3x3.fill"
        }
    }

    static func presets(in category: AppBackgroundCategory) -> [Self] {
        allCases.filter { $0.category == category }
    }
}
