import SwiftUI

/// Horizontal paging that follows the finger: the previous, current and next pages sit
/// side by side, a drag moves them, and a release past a third of the width (or a
/// flick) settles on the neighbour before `onPage` moves the model. Vertical drags pass
/// through to scroll views inside the page.
///
/// `step` lets buttons (‹ ›) page with the same slide: set it to ±1 and the pager
/// animates, calls `onPage`, then resets it to 0.
struct AgendaPager<Page: View>: View {
    @Binding var step: Int
    let onPage: (Int) -> Void
    @ViewBuilder let page: (Int) -> Page

    @State private var dragOffset: CGFloat = 0
    @State private var isSettling = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        GeometryReader { geo in
            let width = geo.size.width
            HStack(spacing: 0) {
                ForEach(-1...1, id: \.self) { offset in
                    page(offset)
                        .frame(width: width, height: geo.size.height)
                        // Neighbours are only for looking at mid-swipe.
                        .allowsHitTesting(offset == 0)
                        .accessibilityHidden(offset != 0)
                }
            }
            .offset(x: -width + dragOffset)
            .contentShape(Rectangle())
            .gesture(pan(width: width))
            .onChange(of: step) { _, newStep in
                guard newStep != 0 else { return }
                settle(direction: newStep > 0 ? 1 : -1, width: width)
            }
        }
        .clipped()
        .accessibilityAction(named: "Next") { onPage(1) }
        .accessibilityAction(named: "Previous") { onPage(-1) }
    }

    /// Touch, trackpad and mouse all drive the same pan.
    private func pan(width: CGFloat) -> AgendaHorizontalPan {
        AgendaHorizontalPan(
            onChanged: { translation in
                guard !isSettling else { return }
                dragOffset = translation
            },
            onEnded: { translation, velocity in
                guard !isSettling else { return }
                let projected = translation + velocity * 0.25
                if abs(translation) > width / 3 || abs(projected) > width / 2 {
                    settle(direction: projected < 0 ? 1 : -1, width: width)
                } else {
                    springBack()
                }
            },
            onCancelled: { if !isSettling { springBack() } }
        )
    }

    private func springBack() {
        withAnimation(.interactiveSpring(response: 0.3, dampingFraction: 0.86)) { dragOffset = 0 }
    }

    /// Slide to the neighbour, then swap in the new model without animation so the
    /// new centre page lands exactly where the neighbour was.
    private func settle(direction: Int, width: CGFloat) {
        isSettling = true
        let finish = {
            var transaction = Transaction()
            transaction.disablesAnimations = true
            withTransaction(transaction) {
                onPage(direction)
                dragOffset = 0
                step = 0
                isSettling = false
            }
        }
        if reduceMotion {
            finish()
            return
        }
        withAnimation(.interactiveSpring(response: 0.32, dampingFraction: 0.9)) {
            dragOffset = direction > 0 ? -width : width
        } completion: {
            finish()
        }
    }
}

// ── Horizontal pan (touch, trackpad and mouse) ────────────────────────────────

/// A horizontal pan that also fires for two-finger trackpad swipes and mouse scrolling on
/// iPad, which SwiftUI's `DragGesture` ignores. It only begins when the movement is mostly
/// sideways, and runs alongside vertical scroll views so those keep working.
struct AgendaHorizontalPan: UIGestureRecognizerRepresentable {
    /// Translation so far.
    var onChanged: (CGFloat) -> Void
    /// Final translation and velocity (points per second).
    var onEnded: (CGFloat, CGFloat) -> Void
    var onCancelled: () -> Void = {}

    func makeCoordinator(converter: CoordinateSpaceConverter) -> Coordinator { Coordinator() }

    func makeUIGestureRecognizer(context: Context) -> UIPanGestureRecognizer {
        let recognizer = UIPanGestureRecognizer()
        recognizer.allowedScrollTypesMask = .all
        recognizer.delegate = context.coordinator
        return recognizer
    }

    func handleUIGestureRecognizerAction(_ recognizer: UIPanGestureRecognizer, context: Context) {
        let translation = recognizer.translation(in: recognizer.view).x
        switch recognizer.state {
        case .began, .changed:
            onChanged(translation)
        case .ended:
            onEnded(translation, recognizer.velocity(in: recognizer.view).x)
        case .cancelled, .failed:
            onCancelled()
        default:
            break
        }
    }

    final class Coordinator: NSObject, UIGestureRecognizerDelegate {
        func gestureRecognizerShouldBegin(_ gestureRecognizer: UIGestureRecognizer) -> Bool {
            guard let pan = gestureRecognizer as? UIPanGestureRecognizer else { return true }
            let velocity = pan.velocity(in: pan.view)
            return abs(velocity.x) > abs(velocity.y) * 1.1
        }

        func gestureRecognizer(
            _ gestureRecognizer: UIGestureRecognizer,
            shouldRecognizeSimultaneouslyWith other: UIGestureRecognizer
        ) -> Bool {
            true
        }
    }
}
