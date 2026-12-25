import SwiftUI

/// DESIGN.md type roles on system text styles, so they follow Dynamic Type.
extension Font {
    static let hpLargeTitle = Font.system(.largeTitle, design: .rounded).weight(.bold)
    static let hpTitle = Font.system(.title2).weight(.bold)
    static let hpHeadline = Font.headline
    static let hpBody = Font.body
    static let hpCallout = Font.callout
    static let hpLabel = Font.subheadline.weight(.semibold)
    static let hpFootnote = Font.footnote
    static let hpCaption = Font.caption
    static let hpCaption2 = Font.caption2
    /// Readings: thermostats and sensors.
    static let hpNumeric = Font.system(.title2, design: .rounded).weight(.semibold).monospacedDigit()
}
