import SwiftUI

public enum Theme {
    /// Spacing steps, named by value. The dashboard grid keeps its own units.
    public enum Space {
        public static let x4: CGFloat = 4
        public static let x8: CGFloat = 8
        public static let x12: CGFloat = 12
        public static let x16: CGFloat = 16
        public static let x24: CGFloat = 24
    }

    /// Corner radii. Pills use `Capsule()`.
    public enum Radius {
        public static let sm: CGFloat = 8
        public static let md: CGFloat = 12
        public static let lg: CGFloat = 18
        public static let xl: CGFloat = 24
    }
}
