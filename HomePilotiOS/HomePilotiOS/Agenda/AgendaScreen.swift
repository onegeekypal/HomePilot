import KMPObservableViewModelSwiftUI
import Foundation
import SwiftUI
import shared

// ─────────────────────────────────────────────────────────────────────────────
// AgendaDayInfo helpers
// ─────────────────────────────────────────────────────────────────────────────

extension AgendaDayInfo {
    /// Stable, globally unique key suitable for use as a SwiftUI `ForEach` identity.
    var dateKey: String { "\(year)-\(month)-\(day)" }
}

// ─────────────────────────────────────────────────────────────────────────────
// AgendaScreen — root view for the Agenda tab
// ─────────────────────────────────────────────────────────────────────────────

struct AgendaScreen: View {
    enum ActiveSheet: Identifiable {
        case monthPicker
        case createItem
        case calendarPicker

        var id: String {
            switch self {
            case .monthPicker: return "monthPicker"
            case .createItem: return "createItem"
            case .calendarPicker: return "calendarPicker"
            }
        }
    }

    @StateViewModel var viewModel: AgendaViewModel

    // Profile button wired in from MainTabScreen so the avatar
    // can be declared last in the toolbar (rightmost).
    var profileName: String? = nil
    var profileAvatarUrl: URL? = nil
    var connectionState: ConnectionState? = nil
    var onShowProfile: (() -> Void)? = nil

    @State private var activeSheet: ActiveSheet?

    @StateObject private var appleCalendarService = AppleCalendarService()

    @State private var calendarEntityIds: [String] = []
    @State private var todoEntityIds: [String] = []
    @State private var hiddenCalendarIds: Set<String> = []
    @State private var appleEvents: [AppleCalendarEvent] = []
    @State private var mergedAgendaItems: [AgendaItem] = []
    @State private var mergedListItems: [AgendaItem] = []
    @State private var appleRefreshTask: Task<Void, Never>?
    @State private var appleEventWindowKey: String?

    @State private var latchedCreateError: String? = nil
    @State private var swipeForward = true
    @State private var modeTransitionDirection = 1
    @State private var prefetchedWeekAnchorKey: String?

    // ── Computed helpers ───────────────────────────────────────────────────

    private var isToday: Bool {
        let cal = Calendar.current
        let today = cal.dateComponents([.year, .month, .day], from: Date())
        return Int(viewModel.selectedYear)  == today.year  &&
               Int(viewModel.selectedMonth) == today.month &&
               Int(viewModel.selectedDay)   == today.day
    }

    private var currentMode: CalendarViewMode { viewModel.viewMode }

    /// Date keys of days that have at least one item in the loaded window.
    private var itemDateKeys: Set<String> {
        Set(mergedListItems.compactMap { item -> String? in
            switch item {
            case let e as AgendaItem.Event: return "\(e.year)-\(e.month)-\(e.day)"
            case let t as AgendaItem.Todo:  return "\(t.year)-\(t.month)-\(t.day)"
            default: return nil
            }
        })
    }

    // ── Apple-event merging ────────────────────────────────────────────────

    /// Converts an AppleCalendarEvent to a shared AgendaItem.Event.
    private func toAgendaEvent(_ e: AppleCalendarEvent) -> AgendaItem.Event {
        AgendaItem.Event(
            id: e.id,
            title: e.title,
            description: "",
            year: Int32(e.year),
            month: Int32(e.month),
            day: Int32(e.day),
            startHour: Int32(e.startHour),
            startMinute: Int32(e.startMinute),
            endHour: Int32(e.endHour),
            endMinute: Int32(e.endMinute),
            isAllDay: e.isAllDay,
            colorHex: e.colorHex,
            entityId: ""
        )
    }

    /// Updates mergedAgendaItems and mergedListItems after appleEvents changes.
    private func updateMergedItems() {
        let startedAt = agendaTimingNow()
        let year  = Int(viewModel.selectedYear)
        let month = Int(viewModel.selectedMonth)
        let day   = Int(viewModel.selectedDay)
        let appleForDay = appleEvents
            .filter { $0.year == year && $0.month == month && $0.day == day }
            .map { toAgendaEvent($0) as AgendaItem }
        mergedAgendaItems = sortAgendaItems(viewModel.agendaItems + appleForDay)
        mergedListItems = sortAgendaItems(viewModel.agendaListItems + appleEvents.map { toAgendaEvent($0) as AgendaItem })
        agendaTimingLog("updateMergedItems appleEvents=\(appleEvents.count) appleForDay=\(appleForDay.count) haDay=\(viewModel.agendaItems.count) haWindow=\(viewModel.agendaListItems.count) mergedDay=\(mergedAgendaItems.count) mergedWindow=\(mergedListItems.count) elapsed=\(agendaTimingElapsedMs(startedAt))ms")
    }

    /// Fetches Apple events for the current view-mode window and stores them.
    private func refreshAppleEvents() {
        let startedAt = agendaTimingNow()
        agendaTimingLog("refreshAppleEvents start mode=\(viewModel.viewMode) selected=\(viewModel.selectedYear)-\(viewModel.selectedMonth)-\(viewModel.selectedDay) status=\(appleCalendarService.authorizationStatus.rawValue)")
        appleRefreshTask?.cancel()
        guard appleCalendarService.hasAccess else {
            appleEventWindowKey = nil
            if !appleEvents.isEmpty {
                appleEvents = []
                updateMergedItems()
            }
            agendaTimingLog("refreshAppleEvents skipped status=\(appleCalendarService.authorizationStatus.rawValue) elapsed=\(agendaTimingElapsedMs(startedAt))ms")
            return
        }

        let cal = Calendar.current
        let y = Int(viewModel.selectedYear)
        let m = Int(viewModel.selectedMonth)
        let d = Int(viewModel.selectedDay)

        // Build a window that matches what the ViewModel fetches
        guard let anchor = cal.date(from: DateComponents(year: y, month: m, day: d)) else { return }
        let (start, end): (Date, Date)
        switch viewModel.viewMode {
        case .singleDay:
            let s = cal.date(byAdding: .day, value: -3, to: anchor) ?? anchor
            let e = cal.date(byAdding: .day, value:  4, to: anchor) ?? anchor
            start = s; end = e
        case .week:
            let s = cal.date(byAdding: .day, value: -21, to: anchor) ?? anchor
            let e = cal.date(byAdding: .day, value:  22, to: anchor) ?? anchor
            start = s; end = e
        case .month:
            let first = cal.date(from: DateComponents(year: y, month: m, day: 1)) ?? anchor
            let nextMonth = cal.date(byAdding: .month, value: 1, to: first) ?? anchor
            start = first; end = nextMonth
        case .year:
            let jan1 = cal.date(from: DateComponents(year: y, month: 1, day: 1)) ?? anchor
            let nextYear = cal.date(from: DateComponents(year: y + 1, month: 1, day: 1)) ?? anchor
            start = jan1; end = nextYear
        default: // .agenda
            let s = cal.date(byAdding: .day, value: -30, to: anchor) ?? anchor
            let e = cal.date(byAdding: .day, value:  91, to: anchor) ?? anchor
            start = s; end = e
        }

        let hiddenIds = hiddenCalendarIds
        let windowKey = AppleCalendarService.cacheKey(
            from: start,
            to: end,
            hiddenCalendarIds: hiddenIds
        )
        appleEventWindowKey = windowKey
        agendaTimingLog("refreshAppleEvents window=\(start)..\(end) hidden=\(hiddenIds.count) keyHash=\(windowKey.hashValue) setupElapsed=\(agendaTimingElapsedMs(startedAt))ms")

        appleRefreshTask = Task {
            let taskStartedAt = agendaTimingNow()
            agendaTimingLog("apple refresh task start keyHash=\(windowKey.hashValue)")
            let cached = await appleCalendarService.cachedEvents(
                from: start,
                to: end,
                hiddenCalendarIds: hiddenIds
            )
            agendaTimingLog("apple cachedEvents returned count=\(cached.count) elapsed=\(agendaTimingElapsedMs(taskStartedAt))ms")
            guard !Task.isCancelled, appleEventWindowKey == windowKey else { return }
            if cached != appleEvents {
                let applyStartedAt = agendaTimingNow()
                appleEvents = cached
                updateMergedItems()
                agendaTimingLog("apple cachedEvents applied count=\(cached.count) elapsed=\(agendaTimingElapsedMs(applyStartedAt))ms total=\(agendaTimingElapsedMs(taskStartedAt))ms")
            } else {
                agendaTimingLog("apple cachedEvents unchanged total=\(agendaTimingElapsedMs(taskStartedAt))ms")
            }

            let fresh = await appleCalendarService.refreshEvents(
                from: start,
                to: end,
                hiddenCalendarIds: hiddenIds
            )
            agendaTimingLog("apple freshEvents returned count=\(fresh.count) elapsed=\(agendaTimingElapsedMs(taskStartedAt))ms")
            guard !Task.isCancelled, appleEventWindowKey == windowKey else { return }
            if fresh != appleEvents {
                let applyStartedAt = agendaTimingNow()
                appleEvents = fresh
                updateMergedItems()
                agendaTimingLog("apple freshEvents applied count=\(fresh.count) elapsed=\(agendaTimingElapsedMs(applyStartedAt))ms total=\(agendaTimingElapsedMs(taskStartedAt))ms")
            } else {
                agendaTimingLog("apple freshEvents unchanged total=\(agendaTimingElapsedMs(taskStartedAt))ms")
            }
        }
    }

    // ── Helpers ────────────────────────────────────────────────────────────

    private var createItemSheet: AgendaCreateItemSheet {
        AgendaCreateItemSheet(
            defaultYear:       Int(viewModel.selectedYear),
            defaultMonth:      Int(viewModel.selectedMonth),
            defaultDay:        Int(viewModel.selectedDay),
            calendarEntityIds: $calendarEntityIds,
            todoEntityIds:     $todoEntityIds,
            onCreateEvent: { entityId, title, desc, yr, mo, dy, sh, sm, eh, em in
                viewModel.createEvent(
                    calendarEntityId: entityId,
                    title: title, description: desc,
                    year: Int32(yr), month: Int32(mo), day: Int32(dy),
                    startHour: Int32(sh), startMinute: Int32(sm),
                    endHour: Int32(eh), endMinute: Int32(em)
                )
            },
            onCreateTodo: { entityId, title, desc, yr, mo, dy, dh, dm in
                viewModel.createTodo(
                    todoEntityId: entityId,
                    title: title, description: desc,
                    dueYear: Int32(yr), dueMonth: Int32(mo), dueDay: Int32(dy),
                    dueHour: Int32(dh), dueMinute: Int32(dm)
                )
            },
            onDismiss: { activeSheet = nil }
        )
    }

    @ViewBuilder private var mainContent: some View {
        let pageKey = pageKey()
        switch currentMode {
        case .singleDay:
            AnimatedTimelineContent(
                key: pageKey,
                swipeForward: swipeForward,
                agendaItems: mergedAgendaItems,
                overdueItems: viewModel.overdueItems,
                selectedYear:  viewModel.selectedYear,
                selectedMonth: viewModel.selectedMonth,
                selectedDay:   viewModel.selectedDay,
                onCompleteTodo: completeTodo
            )
            .simultaneousGesture(daySwipeGesture())
        case .week:
            SwipeableWeekView(
                items: mergedListItems,
                selectedYear:  Int(viewModel.selectedYear),
                selectedMonth: Int(viewModel.selectedMonth),
                selectedDay:   Int(viewModel.selectedDay),
                onSelectDay: { y, m, d in
                    setAgendaMode(.singleDay)
                    viewModel.selectDate(year: Int32(y), month: Int32(m), day: Int32(d))
                },
                onCompleteTodo: completeTodo,
                onShiftDays: { days in
                    shiftSelectedDateBy(days)
                },
                onPrefetchAdjacent: prefetchAdjacentWeekItems
            )
        case .month:
            AgendaMonthView(
                items: mergedListItems,
                selectedYear:  Int(viewModel.selectedYear),
                selectedMonth: Int(viewModel.selectedMonth),
                selectedDay:   Int(viewModel.selectedDay),
                onSelectDay: { y, m, d in
                    setAgendaMode(.singleDay)
                    viewModel.selectDate(year: Int32(y), month: Int32(m), day: Int32(d))
                }
            )
        case .year:
            YearModeWrapper(
                items: mergedListItems,
                selectedYear: Int(viewModel.selectedYear),
                onPreviousYear: { viewModel.goToPreviousPage() },
                onNextYear:     { viewModel.goToNextPage() },
                onSelectMonth: { y, m in
                    viewModel.selectDate(year: Int32(y), month: Int32(m), day: 1)
                    setAgendaMode(.month)
                }
            )
        case .agenda:
            AgendaListView(
                items: mergedListItems,
                onCompleteTodo: completeTodo,
                onSelectDay: { y, m, d in
                    setAgendaMode(.singleDay)
                    viewModel.selectDate(year: Int32(y), month: Int32(m), day: Int32(d))
                },
                onLoadMorePast:   { viewModel.loadMoreAgendaPast() },
                onLoadMoreFuture: { viewModel.loadMoreAgendaFuture() },
                isLoadingMorePast:   viewModel.isLoadingMorePast,
                isLoadingMoreFuture: viewModel.isLoadingMoreFuture
            )
        default:
            AnimatedTimelineContent(
                key: pageKey,
                swipeForward: swipeForward,
                agendaItems: mergedAgendaItems,
                overdueItems: viewModel.overdueItems,
                selectedYear:  viewModel.selectedYear,
                selectedMonth: viewModel.selectedMonth,
                selectedDay:   viewModel.selectedDay,
                onCompleteTodo: completeTodo
            )
        }
    }

    // Navigation header is shown for all modes except YEAR (which has its own).
    // Chevrons are only shown in MONTH mode — other modes use swipe/scroll for navigation.
    @ViewBuilder private var navHeaderIfNeeded: some View {
        if currentMode != .year {
            AgendaDateHeaderView(
                label: viewModel.viewModeHeader,
                isToday: isToday,
                showTodayButton: currentMode == .singleDay || currentMode == .week || currentMode == .agenda,
                showChevrons: currentMode == .month,
                onPrevious: {
                    swipeForward = false
                    viewModel.goToPreviousPage()
                },
                onNext: {
                    swipeForward = true
                    viewModel.goToNextPage()
                },
                onGoToToday: {
                    let today = Calendar.current.dateComponents([.year, .month, .day], from: Date())
                    swipeForward = isDateBeforeToday(
                        year: Int(viewModel.selectedYear),
                        month: Int(viewModel.selectedMonth),
                        day: Int(viewModel.selectedDay)
                    )
                    let y = Int32(today.year ?? 2026)
                    let m = Int32(today.month ?? 1)
                    let d = Int32(today.day ?? 1)
                    viewModel.selectDate(year: y, month: m, day: d)
                },
                onOpenMonthPicker: { activeSheet = .monthPicker }
            )
            Divider()
        }
    }

    @ViewBuilder private var syncStatusIfNeeded: some View {
        AgendaSyncStatusView(
            state: viewModel.syncState,
            lastSyncedAt: viewModel.lastSyncedAtFormatted,
            error: viewModel.syncError,
            onRetry: { viewModel.retryRefresh() }
        )
    }

    // Infinite scrollable day strip — shown only in SINGLE_DAY mode.
    // In WEEK mode the day headers are embedded in the week grid itself.
    @ViewBuilder private var dayStripIfNeeded: some View {
        if currentMode == .singleDay {
            InfiniteDayStripView(
                selectedYear:  Int(viewModel.selectedYear),
                selectedMonth: Int(viewModel.selectedMonth),
                selectedDay:   Int(viewModel.selectedDay),
                itemDateKeys: itemDateKeys,
                onDaySelected: { y, m, d in
                    let cur = Int(viewModel.selectedYear) * 10000 + Int(viewModel.selectedMonth) * 100 + Int(viewModel.selectedDay)
                    let tapped = y * 10000 + m * 100 + d
                    swipeForward = tapped >= cur
                    viewModel.selectDate(year: Int32(y), month: Int32(m), day: Int32(d))
                }
            )
            Divider()
        }
    }

    // ── Body ───────────────────────────────────────────────────────────────

    @ViewBuilder private var agendaLayout: some View {
        VStack(spacing: 0) {
            navHeaderIfNeeded
            syncStatusIfNeeded
            dayStripIfNeeded
            ZStack {
                mainContent
                    .id(modeTransitionKey)
                    .transition(modeTransition)
            }
            .animation(.snappy(duration: 0.28, extraBounce: 0.04), value: modeTransitionKey)
        }
    }

    var body: some View {
        agendaLayout
            .onAppear {
                agendaTimingLog("AgendaScreen onAppear mode=\(viewModel.viewMode) selected=\(viewModel.selectedYear)-\(viewModel.selectedMonth)-\(viewModel.selectedDay) haDay=\(viewModel.agendaItems.count) haWindow=\(viewModel.agendaListItems.count) apple=\(appleEvents.count)")
            }
            .modifier(AgendaSheetsModifier(
                activeSheet:        $activeSheet,
                viewModel:          viewModel,
                createItemSheet:    createItemSheet,
                calendarEntityIds:  calendarEntityIds,
                hiddenCalendarIds:  $hiddenCalendarIds,
                appleService:       appleCalendarService,
                onToggle:           { viewModel.toggleCalendarVisibility(id: $0) }
            ))
            .modifier(AgendaObserversModifier(
                viewModel:             viewModel,
                appleService:          appleCalendarService,
                calendarEntityIds:     $calendarEntityIds,
                todoEntityIds:         $todoEntityIds,
                hiddenCalendarIds:     $hiddenCalendarIds,
                latchedCreateError:    $latchedCreateError,
                onRefreshApple:        refreshAppleEvents,
                onUpdateMerged:        updateMergedItems
            ))
            .onDisappear {
                agendaTimingLog("AgendaScreen onDisappear cancel appleRefreshTask=\(appleRefreshTask != nil)")
                appleRefreshTask?.cancel()
            }
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    AgendaViewOptionsMenu(
                        currentMode:          viewModel.viewMode,
                        showTodos:            viewModel.showTodosOnCalendar,
                        onSelectMode:         { setAgendaMode($0) },
                        onToggleTodos:        { viewModel.toggleShowTodos() },
                        onShowCalendarPicker: { activeSheet = .calendarPicker }
                    )
                }
                ToolbarItemGroup(placement: .topBarTrailing) {
                    Button("Add Item", systemImage: "plus") {
                        activeSheet = .createItem
                    }
                    .labelStyle(.iconOnly)
                    if let onShowProfile {
                        ProfileAvatarButton(
                            name: profileName,
                            imageUrl: profileAvatarUrl,
                            size: 34,
                            action: onShowProfile
                        )
                    }
                }
            }
    }

    // ── Helpers ────────────────────────────────────────────────────────────

    private func completeTodo(_ todo: AgendaItem.Todo) {
        viewModel.completeTodo(
            entityId: todo.entityId,
            itemUid:  todo.uid ?? todo.title
        )
    }

    private var modeTransitionKey: String {
        switch currentMode {
        case .singleDay: return "singleDay"
        case .week: return "week"
        case .month: return "month"
        case .year: return "year"
        case .agenda: return "agenda"
        default: return "other"
        }
    }

    private var modeTransition: AnyTransition {
        let insertionEdge: Edge = modeTransitionDirection >= 0 ? .trailing : .leading
        let removalEdge: Edge = modeTransitionDirection >= 0 ? .leading : .trailing
        return .asymmetric(
            insertion: .move(edge: insertionEdge).combined(with: .opacity),
            removal: .move(edge: removalEdge).combined(with: .opacity)
        )
    }

    private func setAgendaMode(_ mode: CalendarViewMode) {
        let newRank = modeRank(mode)
        let currentRank = modeRank(currentMode)
        guard newRank != currentRank else { return }
        modeTransitionDirection = newRank >= currentRank ? 1 : -1
        withAnimation(.snappy(duration: 0.28, extraBounce: 0.04)) {
            viewModel.setViewMode(mode: mode)
        }
    }

    private func modeRank(_ mode: CalendarViewMode) -> Int {
        switch mode {
        case .singleDay: return 0
        case .week: return 1
        case .month: return 2
        case .year: return 3
        case .agenda: return 4
        default: return 0
        }
    }

    private func pageKey() -> String {
        switch currentMode {
        case .singleDay: return "\(viewModel.selectedYear)-\(viewModel.selectedMonth)-\(viewModel.selectedDay)"
        case .week:      return "week-\(viewModel.selectedYear)-\(viewModel.selectedMonth)-\(viewModel.selectedDay)"
        case .month:     return "month-\(viewModel.selectedYear)-\(viewModel.selectedMonth)"
        case .year:      return "year-\(viewModel.selectedYear)"
        case .agenda:    return "agenda-\(viewModel.selectedYear)-\(viewModel.selectedMonth)"
        default:         return "\(viewModel.selectedYear)-\(viewModel.selectedMonth)-\(viewModel.selectedDay)"
        }
    }

    private func daySwipeGesture() -> some Gesture {
        DragGesture(minimumDistance: 10)
            .onEnded { value in
                guard abs(value.translation.width) > abs(value.translation.height) * 1.15 else { return }
                let projectedWidth = value.predictedEndTranslation.width
                let effectiveWidth = abs(projectedWidth) > abs(value.translation.width)
                    ? projectedWidth
                    : value.translation.width
                guard abs(effectiveWidth) > 36 else { return }

                withAnimation(.easeInOut(duration: 0.25)) {
                    if effectiveWidth < 0 {
                        swipeForward = true
                        viewModel.goToNextDay()
                    } else {
                        swipeForward = false
                        viewModel.goToPreviousDay()
                    }
                }
            }
    }

    private func shiftSelectedDateBy(_ days: Int) {
        let cal = Calendar(identifier: .iso8601)
        guard let current = cal.date(from: DateComponents(
            year: Int(viewModel.selectedYear),
            month: Int(viewModel.selectedMonth),
            day: Int(viewModel.selectedDay)
        )), let shifted = cal.date(byAdding: .day, value: days, to: current) else { return }

        let c = cal.dateComponents([.year, .month, .day], from: shifted)
        swipeForward = days >= 0
        viewModel.selectDate(
            year: Int32(c.year ?? Int(viewModel.selectedYear)),
            month: Int32(c.month ?? Int(viewModel.selectedMonth)),
            day: Int32(c.day ?? Int(viewModel.selectedDay))
        )
    }

    private func prefetchAdjacentWeekItems() {
        guard currentMode == .week else { return }
        let key = "\(viewModel.selectedYear)-\(viewModel.selectedMonth)-\(viewModel.selectedDay)"
        guard prefetchedWeekAnchorKey != key else { return }
        prefetchedWeekAnchorKey = key

        if !viewModel.isLoadingMorePast {
            viewModel.loadMoreAgendaPast()
        }
        if !viewModel.isLoadingMoreFuture {
            viewModel.loadMoreAgendaFuture()
        }
    }

    private func isDateBeforeToday(year: Int, month: Int, day: Int) -> Bool {
        let cal = Calendar.current
        let today = cal.dateComponents([.year, .month, .day], from: Date())
        let cur = year * 10000 + month * 100 + day
        let tod = (today.year ?? 0) * 10000 + (today.month ?? 0) * 100 + (today.day ?? 0)
        return cur < tod
    }

    private func sortAgendaItems(_ items: [AgendaItem]) -> [AgendaItem] {
        items.sorted { lhs, rhs in
            let left = sortKey(lhs)
            let right = sortKey(rhs)
            if left.date != right.date { return left.date < right.date }
            if left.allDayRank != right.allDayRank { return left.allDayRank < right.allDayRank }
            if left.time != right.time { return left.time < right.time }
            return left.title.localizedCaseInsensitiveCompare(right.title) == .orderedAscending
        }
    }

    private func sortKey(_ item: AgendaItem) -> (date: Int, allDayRank: Int, time: Int, title: String) {
        switch item {
        case let e as AgendaItem.Event:
            return (
                Int(e.year) * 10000 + Int(e.month) * 100 + Int(e.day),
                e.isAllDay ? 0 : 1,
                Int(e.startHour) * 60 + Int(e.startMinute),
                e.title
            )
        case let t as AgendaItem.Todo:
            return (
                Int(t.year) * 10000 + Int(t.month) * 100 + Int(t.day),
                t.isAllDay ? 0 : 1,
                t.isAllDay ? 0 : Int(t.dueHour) * 60 + Int(t.dueMinute),
                t.title
            )
        default:
            return (0, 1, 0, "")
        }
    }
}

private func agendaTimingNow() -> CFAbsoluteTime {
    CFAbsoluteTimeGetCurrent()
}

private func agendaTimingElapsedMs(_ startedAt: CFAbsoluteTime) -> Int {
    Int((CFAbsoluteTimeGetCurrent() - startedAt) * 1000)
}

private func agendaTimingLog(_ message: String) {
    #if DEBUG
    NSLog("AgendaScreen operation_event")
    #endif
}
