import CoreMotion
import KMPObservableViewModelSwiftUI
import SwiftUI
import UIKit
@preconcurrency import shared

/// The app background (DESIGN.md, Backgrounds). State is shared app-wide, so every screen
/// shows the same background.
struct HomeBackgroundView: View {
    @StateViewModel private var viewModel = BackgroundViewModel()

    var body: some View {
        let background = viewModel.state.background
        SceneBackground(style: background.style, palette: background.palette)
            .ignoresSafeArea()
            .allowsHitTesting(false)
            .accessibilityHidden(true)
    }
}

/// Applies the Appearance setting (System, Light or Dark) to everything inside it.
struct AppearanceRoot<Content: View>: View {
    @StateViewModel private var viewModel = BackgroundViewModel()
    @ViewBuilder let content: () -> Content

    var body: some View {
        // Set on the windows: `preferredColorScheme(nil)` doesn't reliably give an open sheet
        // back to the system.
        content().onChange(of: viewModel.state.preferences.appearance, initial: true) { _, appearance in
            for case let scene as UIWindowScene in UIApplication.shared.connectedScenes {
                for window in scene.windows {
                    window.overrideUserInterfaceStyle = appearance.interfaceStyle
                }
            }
        }
    }
}

extension AppAppearance {
    /// `.unspecified` follows the device.
    var interfaceStyle: UIUserInterfaceStyle {
        switch self {
        case .light: .light
        case .dark: .dark
        default: .unspecified
        }
    }

    var title: String {
        switch self {
        case .light: "Light"
        case .dark: "Dark"
        default: "System"
        }
    }
}

extension BackgroundColor {
    /// The ARGB value for the current appearance.
    func value(dark: Bool, increasedContrast: Bool) -> Int64 {
        switch (dark, increasedContrast) {
        case (false, false): light
        case (true, false): self.dark
        case (false, true): lightIncreasedContrast
        case (true, true): darkIncreasedContrast
        }
    }
}

// MARK: - Scene renderer

/// Every background style, drawn from the shared `AbstractScene` in the palette's three
/// colours. A new palette (a new sky, another palette, light/dark) crossfades over three
/// seconds, or instantly with Reduce Motion.
struct SceneBackground: View {
    let style: shared.BackgroundStyle
    let palette: [BackgroundColor]
    var still = false

    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.colorSchemeContrast) private var contrast
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private var colors: [Int64] {
        palette.map { $0.value(dark: colorScheme == .dark, increasedContrast: contrast == .increased) }
    }

    var body: some View {
        let key = "\(style.name)-\(colors.map(String.init).joined(separator: ","))"
        ZStack {
            Color.hpCanvas
            SceneCanvas(style: style, colors: colors.map { Color(agendaArgb: $0) }, still: still)
                .id(key)
                .transition(.opacity)
        }
        .animation(reduceMotion || still ? nil : .easeInOut(duration: 3), value: key)
    }
}

/// Draws one style. Redraws at most 30 times a second; holds a still frame with Reduce Motion,
/// Low Power Mode, in the background, or when `still` is set (previews).
private struct SceneCanvas: View {
    let style: shared.BackgroundStyle
    let colors: [Color]
    let still: Bool

    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.scenePhase) private var scenePhase
    @State private var lowPower = ProcessInfo.processInfo.isLowPowerModeEnabled
    @StateObject private var tilt = TiltReader()

    private var frozen: Bool { still || reduceMotion || lowPower || scenePhase != .active }
    private var followsTilt: Bool { style == .tilt && !frozen }

    var body: some View {
        let scene = AbstractScene.shared
        let fps = Double(scene.FRAMES_PER_SECOND)
        TimelineView(.animation(minimumInterval: 1 / fps, paused: frozen)) { context in
            let seconds = frozen ? scene.STILL_SECONDS : context.date.timeIntervalSinceReferenceDate
            Canvas { graphics, size in
                let frame = scene.frame(
                    style: style,
                    seconds: seconds,
                    aspect: size.width > 0 ? Double(size.height / size.width) : 2,
                    tiltX: followsTilt ? tilt.x : 0,
                    tiltY: followsTilt ? tilt.y : 0
                )
                draw(frame, in: &graphics, size: size)
            }
        }
        .onReceive(NotificationCenter.default.publisher(for: .NSProcessInfoPowerStateDidChange)) { _ in
            lowPower = ProcessInfo.processInfo.isLowPowerModeEnabled
        }
        .onAppear { tilt.setRunning(followsTilt) }
        .onDisappear { tilt.setRunning(false) }
        .onChange(of: followsTilt) { _, running in tilt.setRunning(running) }
    }

    private func draw(_ frame: SceneFrame, in graphics: inout GraphicsContext, size: CGSize) {
        let bounds = Path(CGRect(origin: .zero, size: size))
        graphics.fill(bounds, with: .color(.hpCanvas))
        guard colors.count == 3 else { return }

        if let wash = frame.washColorIndex {
            graphics.fill(bounds, with: .color(colors[Int(wash.int32Value)].opacity(Double(frame.washAlpha))))
        }
        for blob in frame.blobs {
            let color = colors[Int(blob.colorIndex)]
            let center = CGPoint(x: CGFloat(blob.x) * size.width, y: CGFloat(blob.y) * size.height)
            let radius = CGFloat(blob.radius) * size.width
            graphics.fill(
                Path(ellipseIn: CGRect(x: center.x - radius, y: center.y - radius, width: radius * 2, height: radius * 2)),
                with: .radialGradient(
                    Gradient(colors: [color.opacity(Double(blob.alpha)), color.opacity(0)]),
                    center: center, startRadius: 0, endRadius: radius
                )
            )
        }
        let clear = Color.hpCanvas.opacity(0)
        let stops: [Gradient.Stop] = frame.fadeFromBottom
            ? [.init(color: .hpCanvas, location: CGFloat(frame.fadeStart)), .init(color: clear, location: CGFloat(frame.fadeEnd))]
            : [.init(color: clear, location: CGFloat(frame.fadeStart)), .init(color: .hpCanvas, location: CGFloat(frame.fadeEnd))]
        graphics.fill(
            bounds,
            with: .linearGradient(Gradient(stops: stops), startPoint: .zero, endPoint: CGPoint(x: 0, y: size.height))
        )
    }
}

/// The device's tilt in -1...1, smoothed, from Core Motion gravity. Runs only while Tilt light
/// is on screen and allowed to move.
final class TiltReader: ObservableObject {
    @Published private(set) var x: Double = 0
    @Published private(set) var y: Double = 0

    private let motion = CMMotionManager()
    private static let smoothing = 0.15

    /// How far the interface is rotated from the device's natural orientation.
    @MainActor private static func quarterTurns() -> Int32 {
        let scene = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first
        return switch scene?.effectiveGeometry.interfaceOrientation {
        case .landscapeRight: 1
        case .portraitUpsideDown: 2
        case .landscapeLeft: 3
        default: 0
        }
    }

    func setRunning(_ running: Bool) {
        guard motion.isDeviceMotionAvailable else { return }
        if running, !motion.isDeviceMotionActive {
            motion.deviceMotionUpdateInterval = 1 / Double(AbstractScene.shared.FRAMES_PER_SECOND)
            motion.startDeviceMotionUpdates(to: .main) { [weak self] data, _ in
                guard let self, let gravity = data?.gravity else { return }
                let target = AbstractScene.shared.screenTilt(
                    gravityX: gravity.x, gravityY: gravity.y, quarterTurns: MainActor.assumeIsolated { Self.quarterTurns() }
                )
                x += (target.x - x) * Self.smoothing
                y += (target.y - y) * Self.smoothing
            }
        } else if !running, motion.isDeviceMotionActive {
            motion.stopDeviceMotionUpdates()
            x = 0
            y = 0
        }
    }
}

#Preview("Aurora, Heather") {
    NavigationStack {
        List { Text("Living room") }
            .scrollContentBackground(.hidden)
            .navigationTitle("Home")
            .containerBackground(for: .navigation) {
                SceneBackground(style: .aurora, palette: AbstractPalettes.shared.colors(palette: .heather))
            }
    }
}

#Preview("Sky at dusk") {
    NavigationStack {
        List { Text("Living room") }
            .scrollContentBackground(.hidden)
            .navigationTitle("Home")
            .containerBackground(for: .navigation) {
                SceneBackground(style: .sky, palette: MockBackgroundViewModel().state.background.palette)
            }
    }
}
