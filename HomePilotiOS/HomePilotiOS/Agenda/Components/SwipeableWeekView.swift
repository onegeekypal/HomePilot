import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct SwipeableWeekView: View {
    let items: [AgendaItem]
    let selectedYear: Int
    let selectedMonth: Int
    let selectedDay: Int
    let onSelectDay: (Int, Int, Int) -> Void
    let onCompleteTodo: (AgendaItem.Todo) -> Void
    let onSelectItem: (AgendaItem) -> Void
    /// Day mode passes 1 (and hides the per-column headers); Week leaves it nil.
    var dayCount: Int? = nil
    var selectedItemId: String? = nil
    let onShiftDays: (Int) -> Void
    let onPrefetchAdjacent: () -> Void

    @State private var dragOffset: CGFloat = 0
    @State private var isSettlingSwipe = false
    @State private var isPinching = false
    @State private var swipeWasSuppressed = false
    /// Set while our own swipe hands the new date to the model, so that change isn't
    /// animated a second time.
    @State private var isApplyingOwnShift = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.horizontalSizeClass) private var sizeClass

    /// iPhone shows three days, swiping a day at a time like Apple Calendar; iPad shows the week.
    static func visibleDays(for sizeClass: UserInterfaceSizeClass?) -> Int {
        sizeClass == .compact ? 3 : 7
    }

    private var visibleDays: Int { dayCount ?? Self.visibleDays(for: sizeClass) }

    private var focusedDate: LocalDate_ {
        LocalDate_(year: Int32(selectedYear), monthNumber: Int32(selectedMonth), dayOfMonth: Int32(selectedDay))
    }

    /// The selected day is the left-most column, so the grid opens on today.
    private var centeredWindowStart: LocalDate_ {
        focusedDate
    }

    private var centeredWindowKey: String {
        "\(centeredWindowStart.year)-\(centeredWindowStart.monthNumber)-\(centeredWindowStart.dayOfMonth)"
    }

    var body: some View {
        GeometryReader { geo in
            let width = max(1, geo.size.width - AgendaWeekView.timeColWidth)
            let dayWidth = width / CGFloat(visibleDays)

            AgendaWeekView(
                items: items,
                weekStart: centeredWindowStart,
                selectedYear: selectedYear,
                selectedMonth: selectedMonth,
                selectedDay: selectedDay,
                highlightsSelectedDay: true,
                dragOffset: dragOffset,
                onSelectDay: onSelectDay,
                onCompleteTodo: onCompleteTodo,
                onSelectItem: onSelectItem,
                visibleDays: visibleDays,
                showsDayHeaders: dayCount != 1,
                selectedItemId: selectedItemId,
                isPinching: $isPinching
            )
            .contentShape(Rectangle())
            .onAppear { onPrefetchAdjacent() }
            .onChange(of: centeredWindowKey) { oldKey, newKey in
                onPrefetchAdjacent()
                slideFromPreviousWindow(oldKey: oldKey, newKey: newKey, dayWidth: dayWidth)
            }
            .onChange(of: isPinching) { _, isPinching in
                if isPinching {
                    swipeWasSuppressed = true
                    cancelSwipe()
                }
            }
            // Touch, two-finger trackpad swipes and mouse scrolling all page the grid.
            .gesture(weekSwipeGesture(dayWidth: dayWidth))
        }
    }

    private func weekSwipeGesture(dayWidth: CGFloat) -> AgendaHorizontalPan {
        AgendaHorizontalPan(
            onChanged: { translation in
                guard !isSettlingSwipe else { return }
                guard !isPinching, !swipeWasSuppressed else {
                    swipeWasSuppressed = true
                    cancelSwipe()
                    return
                }
                onPrefetchAdjacent()
                dragOffset = rubberBand(translation, dayWidth: dayWidth)
            },
            onEnded: { translation, velocity in
                defer { swipeWasSuppressed = false }
                guard !isSettlingSwipe else { return }
                guard !isPinching, !swipeWasSuppressed else {
                    cancelSwipe()
                    return
                }
                let predicted = translation + velocity * 0.2
                let effectiveWidth = abs(predicted) > abs(translation) ? predicted : translation
                let dayCount = settledDayCount(for: effectiveWidth, actualTranslation: translation, dayWidth: dayWidth)

                guard dayCount > 0 else {
                    resetDrag()
                    return
                }

                settleSwipe(days: effectiveWidth < 0 ? dayCount : -dayCount, dayWidth: dayWidth)
            },
            onCancelled: {
                swipeWasSuppressed = false
                if !isSettlingSwipe { resetDrag() }
            }
        )
    }

    private func resetDrag() {
        withAnimation(.interactiveSpring(response: 0.24, dampingFraction: 0.88)) {
            dragOffset = 0
        }
    }

    private func cancelSwipe() {
        var transaction = Transaction()
        transaction.disablesAnimations = true
        withTransaction(transaction) {
            dragOffset = 0
        }
    }

    private func settledDayCount(for effectiveWidth: CGFloat, actualTranslation: CGFloat, dayWidth: CGFloat) -> Int {
        guard abs(effectiveWidth) > dayWidth * 0.45 || abs(actualTranslation) > 28 else { return 0 }
        let projectedDays = Int((abs(effectiveWidth) / dayWidth).rounded())
        return min(max(projectedDays, 1), visibleDays)
    }

    private func settleSwipe(days: Int, dayWidth: CGFloat) {
        isSettlingSwipe = true
        // Swap in the new dates once the slide has (logically) landed.
        withAnimation(.interactiveSpring(response: 0.28, dampingFraction: 0.9)) {
            dragOffset = -CGFloat(days) * dayWidth
        } completion: {
            isApplyingOwnShift = true
            onShiftDays(days)

            var transaction = Transaction()
            transaction.disablesAnimations = true
            withTransaction(transaction) {
                dragOffset = 0
                isSettlingSwipe = false
            }
        }
    }

    /// The date changed from outside (week strip, Today, date picker): the grid is already
    /// anchored on the new date, so start it offset at the old position and slide it in.
    /// Jumps further than the rendered buffer just appear.
    private func slideFromPreviousWindow(oldKey: String, newKey: String, dayWidth: CGFloat) {
        if isApplyingOwnShift {
            isApplyingOwnShift = false
            return
        }
        guard !reduceMotion, !isSettlingSwipe,
              let days = Self.daysBetween(oldKey, newKey), days != 0, abs(days) <= 14 else { return }
        var transaction = Transaction()
        transaction.disablesAnimations = true
        withTransaction(transaction) {
            dragOffset = CGFloat(days) * dayWidth
        }
        withAnimation(.snappy(duration: 0.32)) {
            dragOffset = 0
        }
    }

    private static func daysBetween(_ fromKey: String, _ toKey: String) -> Int? {
        let cal = Calendar(identifier: .iso8601)
        func date(_ key: String) -> Date? {
            let parts = key.split(separator: "-").compactMap { Int($0) }
            guard parts.count == 3 else { return nil }
            return cal.date(from: DateComponents(year: parts[0], month: parts[1], day: parts[2]))
        }
        guard let from = date(fromKey), let to = date(toKey) else { return nil }
        return cal.dateComponents([.day], from: from, to: to).day
    }

    private func rubberBand(_ value: CGFloat, dayWidth: CGFloat) -> CGFloat {
        let limit = dayWidth * CGFloat(visibleDays)
        let clamped = min(abs(value), limit)
        return value < 0 ? -clamped : clamped
    }
}

#Preview("Empty swipeable week") {
    SwipeableWeekView(
        items: [],
        selectedYear: 2026,
        selectedMonth: 8,
        selectedDay: 20,
        onSelectDay: { _, _, _ in },
        onCompleteTodo: { _ in },
        onSelectItem: { _ in },
        onShiftDays: { _ in },
        onPrefetchAdjacent: {}
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// Previews
// ─────────────────────────────────────────────────────────────────────────────
