import Foundation

enum AppBackgroundPreference {
    static let storageKey = "app.backgroundPreset"
    static let defaultPreset = AppBackgroundPreset.porcelain

    static func resolve(rawValue: String) -> AppBackgroundPreset {
        AppBackgroundPreset(rawValue: rawValue) ?? defaultPreset
    }
}
