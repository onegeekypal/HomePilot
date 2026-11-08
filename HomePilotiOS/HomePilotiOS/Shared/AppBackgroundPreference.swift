import Foundation

enum AppBackgroundPreference {
    static let storageKey = "app.backgroundPreset"
    static let legacyStorageKey = "app.backgroundStyle"
    static let defaultPreset = AppBackgroundPreset.porcelain

    static func resolve(rawValue: String, legacyValue: String) -> AppBackgroundPreset {
        if let preset = AppBackgroundPreset(rawValue: rawValue) {
            return preset
        }
        guard rawValue.isEmpty else { return defaultPreset }

        switch legacyValue {
        case "paper": return .warmLinen
        case "grid": return .floorplanLines
        case "halos": return .ambientOrbs
        case "systemCanvas", "": return .porcelain
        default: return defaultPreset
        }
    }
}
