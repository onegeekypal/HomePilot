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
    let onShiftDays: (Int) -> Void
    let onPrefetchAdjacent: () -> Void

    @State private var dragOffset: CGFloat = 0
    @State private var isSettlingSwipe = false
    @State private var isPinching = false
    @State private var swipeWasSuppressed = false
    @GestureState private var isWeekDragActive = false

    private var focusedDate: LocalDate_ {
        LocalDate_(year: Int32(selectedYear), monthNumber: Int32(selectedMonth), dayOfMonth: Int32(selectedDay))
    }

    private var centeredWindowStart: LocalDate_ {
        focusedDate.plus(-3)
    }

    private var centeredWindowKey: String {
        "\(centeredWindowStart.year)-\(centeredWindowStart.monthNumber)-\(centeredWindowStart.dayOfMonth)"
    }

    var body: some View {
        GeometryReader { geo in
            let width = max(1, geo.size.width - AgendaWeekView.timeColWidth)
            let dayWidth = width / 7.0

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
                isPinching: $isPinching
            )
            .contentShape(Rectangle())
            .onAppear { onPrefetchAdjacent() }
            .onChange(of: centeredWindowKey) { _, _ in onPrefetchAdjacent() }
            .onChange(of: isPinching) { _, isPinching in
                if isPinching {
                    swipeWasSuppressed = true
                    cancelSwipe()
                } else if !isWeekDragActive {
                    swipeWasSuppressed = false
                }
            }
            .onChange(of: isWeekDragActive) { wasActive, isActive in
                guard wasActive, !isActive, swipeWasSuppressed else { return }
                if !isSettlingSwipe {
                    cancelSwipe()
                }
                swipeWasSuppressed = false
            }
            .simultaneousGesture(weekSwipeGesture(dayWidth: dayWidth))
        }
    }

    private func weekSwipeGesture(dayWidth: CGFloat) -> some Gesture {
        DragGesture(minimumDistance: 10)
            .updating($isWeekDragActive) { _, state, _ in
                state = true
            }
            .onChanged { value in
                guard !isSettlingSwipe else { return }
                guard !isPinching, !swipeWasSuppressed else {
                    swipeWasSuppressed = true
                    cancelSwipe()
                    return
                }
                guard abs(value.translation.width) > abs(value.translation.height) * 1.1 else { return }
                onPrefetchAdjacent()
                dragOffset = rubberBand(value.translation.width, dayWidth: dayWidth)
            }
            .onEnded { value in
                guard !isSettlingSwipe else { return }
                guard !isPinching, !swipeWasSuppressed else {
                    cancelSwipe()
                    swipeWasSuppressed = false
                    return
                }
                guard abs(value.translation.width) > abs(value.translation.height) * 1.1 else {
                    resetDrag()
                    return
                }

                let predicted = value.predictedEndTranslation.width
                let translation = value.translation.width
                let effectiveWidth = abs(predicted) > abs(translation) ? predicted : translation
                let dayCount = settledDayCount(for: effectiveWidth, actualTranslation: translation, dayWidth: dayWidth)

                guard dayCount > 0 else {
                    resetDrag()
                    return
                }

                settleSwipe(days: effectiveWidth < 0 ? dayCount : -dayCount, dayWidth: dayWidth)
            }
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
        return min(max(projectedDays, 1), 7)
    }

    private func settleSwipe(days: Int, dayWidth: CGFloat) {
        isSettlingSwipe = true
        withAnimation(.interactiveSpring(response: 0.28, dampingFraction: 0.9)) {
            dragOffset = -CGFloat(days) * dayWidth
        }

        DispatchQueue.main.asyncAfter(deadline: .now() + 0.18) {
            onShiftDays(days)

            var transaction = Transaction()
            transaction.disablesAnimations = true
            withTransaction(transaction) {
                dragOffset = 0
                isSettlingSwipe = false
            }
        }
    }

    private func rubberBand(_ value: CGFloat, dayWidth: CGFloat) -> CGFloat {
        let limit = dayWidth * 7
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
        onShiftDays: { _ in },
        onPrefetchAdjacent: {}
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// Previews
// ─────────────────────────────────────────────────────────────────────────────
