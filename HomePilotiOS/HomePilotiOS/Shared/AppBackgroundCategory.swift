import Foundation

enum AppBackgroundCategory: String, CaseIterable, Identifiable {
    case plain
    case gradient
    case pattern

    var id: String { rawValue }

    var title: String {
        switch self {
        case .plain: return "Plain"
        case .gradient: return "Gradients"
        case .pattern: return "Patterns"
        }
    }
}
