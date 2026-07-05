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
// AgendaView — root view for the Agenda tab
// ─────────────────────────────────────────────────────────────────────────────

struct AgendaView: View {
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

    // Profile button wired in from MainPageView so the avatar
    // can be declared last in the toolbar (rightmost).
    var profileName: String? = nil
    var profileAvatarUrl: URL? = nil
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
                agendaTimingLog("AgendaView onAppear mode=\(viewModel.viewMode) selected=\(viewModel.selectedYear)-\(viewModel.selectedMonth)-\(viewModel.selectedDay) haDay=\(viewModel.agendaItems.count) haWindow=\(viewModel.agendaListItems.count) apple=\(appleEvents.count)")
            }
            .modifier(AgendaSheets(
                activeSheet:        $activeSheet,
                viewModel:          viewModel,
                createItemSheet:    createItemSheet,
                calendarEntityIds:  calendarEntityIds,
                hiddenCalendarIds:  $hiddenCalendarIds,
                appleService:       appleCalendarService,
                onToggle:           { viewModel.toggleCalendarVisibility(id: $0) }
            ))
            .modifier(AgendaObservers(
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
                agendaTimingLog("AgendaView onDisappear cancel appleRefreshTask=\(appleRefreshTask != nil)")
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
                ToolbarItem(placement: .topBarTrailing) {
                    Button { activeSheet = .createItem } label: {
                        Image(systemName: "plus").fontWeight(.semibold)
                    }
                }
                if let onShowProfile {
                    ToolbarItem(placement: .topBarTrailing) {
                        Button(action: onShowProfile) {
                            UserAvatarView(
                                name: profileName,
                                imageUrl: profileAvatarUrl,
                                size: 34
                            )
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel("Profile")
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
    NSLog("[TIMING] AgendaView \(message)")
}

private struct AgendaSyncStatusView: View {
    let state: AgendaSyncState
    let lastSyncedAt: String?
    let error: String?
    let onRetry: () -> Void

    private var message: String? {
        switch state {
        case .loadingCache:
            return "Loading saved agenda..."
        case .showingCachedData:
            return lastSyncedAt.map { "Showing saved agenda · \($0)" } ?? "Showing saved agenda"
        case .refreshing:
            return lastSyncedAt.map { "Updating agenda... · \($0)" } ?? "Updating agenda..."
        case .refreshFailed:
            return error ?? "Could not update agenda"
        case .refreshed:
            return lastSyncedAt
        default:
            return nil
        }
    }

    private var isError: Bool { state == .refreshFailed }
    private var isLoading: Bool { state == .loadingCache || state == .refreshing }

    var body: some View {
        if let message {
            HStack(spacing: 8) {
                if isLoading {
                    ProgressView()
                        .controlSize(.mini)
                } else {
                    Image(systemName: isError ? "exclamationmark.triangle.fill" : "checkmark.circle.fill")
                        .font(.caption)
                        .foregroundStyle(isError ? Color.orange : Color.secondary)
                }

                Text(message)
                    .font(.caption)
                    .foregroundStyle(isError ? Color.orange : Color.secondary)
                    .lineLimit(1)

                Spacer(minLength: 8)

                if isError {
                    Button("Retry", action: onRetry)
                        .font(.caption.weight(.semibold))
                }
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 6)
            .background(isError ? Color.orange.opacity(0.10) : Color(uiColor: .secondarySystemBackground))
            Divider()
        }
    }
}

// ── AgendaSheets ───────────────────────────────────────────────────────────────
// Holds all three sheet presentations to reduce type-checker burden in body.

private struct AgendaSheets: ViewModifier {
    @Binding var activeSheet: AgendaView.ActiveSheet?
    let viewModel:          AgendaViewModel
    let createItemSheet:    AgendaCreateItemSheet
    let calendarEntityIds:  [String]
    @Binding var hiddenCalendarIds: Set<String>
    let appleService:       AppleCalendarService
    let onToggle:           (String) -> Void

    func body(content: Content) -> some View {
        content
            .sheet(item: $activeSheet) { sheet in
                switch sheet {
                case .monthPicker:
                    AgendaMonthPickerSheet(
                        selectedYear:  viewModel.selectedYear,
                        selectedMonth: viewModel.selectedMonth,
                        selectedDay:   viewModel.selectedDay,
                        onSelectDate: { y, m, d in
                            viewModel.selectDate(year: Int32(y), month: Int32(m), day: Int32(d))
                            activeSheet = nil
                        }
                    )
                case .createItem:
                    createItemSheet
                case .calendarPicker:
                    AgendaCalendarPickerSheet(
                        haCalendarIds: calendarEntityIds,
                        hiddenIds:     $hiddenCalendarIds,
                        onToggle:      onToggle,
                        appleService:  appleService
                    )
                }
            }
    }
}

// ── AgendaObservers ────────────────────────────────────────────────────────────
// Holds all onChange/onAppear observers to reduce type-checker burden in body.

private struct AgendaObservers: ViewModifier {
    let viewModel:          AgendaViewModel
    let appleService:       AppleCalendarService
    @Binding var calendarEntityIds:  [String]
    @Binding var todoEntityIds:      [String]
    @Binding var hiddenCalendarIds:  Set<String>
    @Binding var latchedCreateError: String?
    let onRefreshApple: () -> Void
    let onUpdateMerged: () -> Void

    private var createErrorPresented: Binding<Bool> {
        Binding(
            get: { latchedCreateError != nil },
            set: { isPresented in
                if !isPresented {
                    latchedCreateError = nil
                    viewModel.clearCreateError()
                }
            }
        )
    }

    func body(content: Content) -> some View {
        content
            .onAppear {
                calendarEntityIds = viewModel.calendarEntityIds
                todoEntityIds     = viewModel.todoEntityIds
                hiddenCalendarIds = Set(viewModel.hiddenCalendarIds)
                onRefreshApple()
            }
            .onChange(of: viewModel.createError) { _, newValue in
                if let msg = newValue { latchedCreateError = msg }
            }
            .onChange(of: viewModel.calendarEntityIds) { _, ids in calendarEntityIds = ids }
            .onChange(of: viewModel.todoEntityIds)     { _, ids in todoEntityIds     = ids }
            .onChange(of: viewModel.hiddenCalendarIds)  { _, ids in hiddenCalendarIds = Set(ids) }
            .onChange(of: viewModel.selectedYear)      { _, _ in onRefreshApple() }
            .onChange(of: viewModel.selectedMonth)     { _, _ in onRefreshApple() }
            .onChange(of: viewModel.selectedDay)       { _, _ in onRefreshApple() }
            .onChange(of: viewModel.viewMode)          { _, _ in onRefreshApple() }
            .onChange(of: hiddenCalendarIds)           { _, _ in onRefreshApple() }
            .onChange(of: viewModel.agendaItems)       { _, _ in onUpdateMerged() }
            .onChange(of: viewModel.agendaListItems)   { _, _ in onUpdateMerged() }
            .onChange(of: appleService.authorizationStatus) { _, status in
                if appleService.hasAccess { onRefreshApple() }
            }
            .alert(
                "Could not complete action",
                isPresented: createErrorPresented,
                presenting: latchedCreateError
            ) { _ in
                Button("OK") { latchedCreateError = nil; viewModel.clearCreateError() }
            } message: { msg in
                Text(msg)
            }
    }
}

// ── Year mode wrapper (adds prev/next year nav above the grid) ─────────────────

private struct YearModeWrapper: View {
    let items: [AgendaItem]
    let selectedYear: Int
    let onPreviousYear: () -> Void
    let onNextYear: () -> Void
    let onSelectMonth: (Int, Int) -> Void

    var body: some View {
        VStack(spacing: 0) {
            // Year navigation header
            HStack {
                Button(action: onPreviousYear) {
                    Image(systemName: "chevron.left")
                        .font(.system(size: 17, weight: .medium))
                        .frame(width: 36, height: 36)
                }
                Spacer()
                // Use verbatim string to prevent locale-specific grouping separators (e.g. "2.026")
                Text(verbatim: String(selectedYear))
                    .font(.title2)
                    .fontWeight(.semibold)
                Spacer()
                Button(action: onNextYear) {
                    Image(systemName: "chevron.right")
                        .font(.system(size: 17, weight: .medium))
                        .frame(width: 36, height: 36)
                }
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 8)

            Divider()

            AgendaYearView(
                items: items,
                selectedYear: selectedYear,
                onSelectMonth: onSelectMonth
            )
        }
    }
}

// ── Animated timeline container ────────────────────────────────────────────────

private struct AnimatedTimelineContent: View {
    let key: String
    let swipeForward: Bool
    let agendaItems: [AgendaItem]
    let overdueItems: [AgendaItem.Todo]
    let selectedYear: Int32
    let selectedMonth: Int32
    let selectedDay: Int32
    let onCompleteTodo: (AgendaItem.Todo) -> Void

    var body: some View {
        ZStack {
            TimelineWithOverdue(
                agendaItems: agendaItems,
                overdueItems: overdueItems,
                selectedYear: selectedYear,
                selectedMonth: selectedMonth,
                selectedDay: selectedDay,
                onCompleteTodo: onCompleteTodo
            )
            .id(key)
            .transition(.asymmetric(
                insertion: .move(edge: swipeForward ? .trailing : .leading),
                removal:   .move(edge: swipeForward ? .leading  : .trailing)
            ))
        }
        .clipped()
    }
}

// ── Timeline + combined top banner ────────────────────────────────────────────

private struct TimelineWithOverdue: View {
    let agendaItems: [AgendaItem]
    let overdueItems: [AgendaItem.Todo]
    let selectedYear: Int32
    let selectedMonth: Int32
    let selectedDay: Int32
    let onCompleteTodo: (AgendaItem.Todo) -> Void

    private var allDayItems: [AgendaItem] {
        agendaItems.filter { item in
            switch item {
            case let e as AgendaItem.Event: return e.isAllDay
            case let t as AgendaItem.Todo:  return t.isAllDay
            default: return false
            }
        }
    }

    var body: some View {
        VStack(spacing: 0) {
            if !overdueItems.isEmpty || !allDayItems.isEmpty {
                DayTopBannerView(
                    overdueItems: overdueItems,
                    allDayItems: allDayItems,
                    onCompleteTodo: onCompleteTodo
                )
                Divider()
            }
            AgendaDayTimelineView(
                agendaItems: agendaItems,
                selectedYear:  selectedYear,
                selectedMonth: selectedMonth,
                selectedDay:   selectedDay,
                onCompleteTodo: onCompleteTodo,
                showAllDayBanner: false
            )
        }
    }
}

// ── Combined top banner (overdue first, then all-day; max 2 visible) ──────────

private enum DayTopItemKind { case overdue, allDay }
private struct DayTopEntry: Identifiable {
    let id: String
    let item: AgendaItem
    let kind: DayTopItemKind

    var todo: AgendaItem.Todo? { item as? AgendaItem.Todo }

    var title: String {
        switch item {
        case let e as AgendaItem.Event: return e.title
        case let t as AgendaItem.Todo:  return t.title
        default: return ""
        }
    }

    var colorHex: String {
        switch item {
        case let e as AgendaItem.Event: return e.colorHex
        case let t as AgendaItem.Todo:  return t.colorHex
        default: return "#4A90D9"
        }
    }

    var isCompleted: Bool { todo?.isCompleted == true }
}

private struct DayTopBannerView: View {
    let overdueItems: [AgendaItem.Todo]
    let allDayItems:  [AgendaItem]
    let onCompleteTodo: (AgendaItem.Todo) -> Void

    @State private var isExpanded = false

    private var combined: [DayTopEntry] {
        overdueItems.map { DayTopEntry(id: "o-\($0.id)", item: $0, kind: .overdue) } +
        allDayItems .map { DayTopEntry(id: "a-\($0.id)", item: $0, kind: .allDay)  }
    }
    private var isCollapsible: Bool { combined.count > 2 }
    private var visible: [DayTopEntry] { isCollapsible && !isExpanded ? Array(combined.prefix(2)) : combined }
    private var hasOverdue: Bool { !overdueItems.isEmpty }

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            ForEach(visible) { entry in
                HStack(spacing: 6) {
                    if let todo = entry.todo {
                        Image(systemName: todo.isCompleted ? "checkmark.square.fill" : "square")
                            .font(.system(size: 14))
                            .foregroundStyle(entry.kind == .overdue ? Color.red : Color(hex: todo.colorHex))
                            .onTapGesture { if !todo.isCompleted { onCompleteTodo(todo) } }
                    } else {
                        RoundedRectangle(cornerRadius: 2)
                            .fill(Color(hex: entry.colorHex))
                            .frame(width: 14, height: 14)
                    }
                    VStack(alignment: .leading, spacing: 1) {
                        Text(entry.title)
                            .font(.subheadline)
                            .strikethrough(entry.isCompleted)
                            .foregroundStyle(entry.isCompleted ? .secondary : .primary)
                        if entry.kind == .overdue, let todo = entry.todo, !todo.isAllDay {
                            Text(String(format: "%02d:%02d", todo.dueHour, todo.dueMinute))
                                .font(.caption2)
                                .foregroundStyle(.red.opacity(0.8))
                        }
                    }
                    Spacer()
                    if entry.kind == .overdue {
                        Text("overdue")
                            .font(.caption2)
                            .foregroundStyle(.red.opacity(0.7))
                    }
                }
                .padding(.horizontal, 12)
            }
            if isCollapsible {
                Button(action: { isExpanded.toggle() }) {
                    Text(isExpanded ? "Show less" : "+ \(combined.count - 2) more")
                        .font(.caption)
                        .foregroundStyle(hasOverdue ? Color.red : Color.secondary)
                }
                .padding(.horizontal, 12)
                .padding(.top, 2)
            }
        }
        .padding(.vertical, 8)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(hasOverdue
            ? Color(uiColor: .systemRed).opacity(0.08)
            : Color(uiColor: .secondarySystemBackground))
    }
}

// ── Date navigation header ─────────────────────────────────────────────────────
//
// Chevrons are only shown when showChevrons == true (Month and Year modes).
// Day/Week/Agenda use swipe / infinite strip for navigation instead.

private struct AgendaDateHeaderView: View {
    let label: String
    let isToday: Bool
    let showTodayButton: Bool
    var showChevrons: Bool = true
    let onPrevious: () -> Void
    let onNext: () -> Void
    let onGoToToday: () -> Void
    let onOpenMonthPicker: () -> Void

    var body: some View {
        HStack(spacing: 4) {
            if showChevrons {
                Button(action: onPrevious) {
                    Image(systemName: "chevron.left")
                        .font(.system(size: 17, weight: .medium))
                        .frame(width: 36, height: 36)
                }
            }

            Text(label)
                .font(.headline)
                .lineLimit(1)
                .minimumScaleFactor(0.8)
                .frame(maxWidth: .infinity)

            Button(action: onOpenMonthPicker) {
                Image(systemName: "calendar")
                    .font(.system(size: 17))
                    .frame(width: 36, height: 36)
            }

            if showTodayButton {
                Button("Today", action: onGoToToday)
                    .font(.system(size: 14, weight: .medium))
                    .disabled(isToday)
                    .opacity(isToday ? 0.35 : 1)
            }

            if showChevrons {
                Button(action: onNext) {
                    Image(systemName: "chevron.right")
                        .font(.system(size: 17, weight: .medium))
                        .frame(width: 36, height: 36)
                }
            }
        }
        .padding(.horizontal, 8)
        .padding(.vertical, 6)
    }
}

// ── Infinite scrollable day strip ──────────────────────────────────────────────
//
// Renders ±365 days from today as a horizontally scrollable row of chips.
// Automatically scrolls to the selected date whenever it changes.
// Item-presence dots are shown for dates that have loaded data.

private struct InfiniteDayStripView: View {
    let selectedYear: Int
    let selectedMonth: Int
    let selectedDay: Int
    /// Date keys ("year-month-day") of days that have at least one item.
    let itemDateKeys: Set<String>
    let onDaySelected: (Int, Int, Int) -> Void

    // ±365 days centred on today
    private static let range = -365...365
    private let todayDate = Calendar.current.startOfDay(for: Date())

    private var selectedId: String { "iday-\(selectedYear)-\(selectedMonth)-\(selectedDay)" }

    private func date(for offset: Int) -> Date {
        Calendar.current.date(byAdding: .day, value: offset, to: todayDate) ?? todayDate
    }

    private func components(for offset: Int) -> (year: Int, month: Int, day: Int, weekday: String) {
        let d = date(for: offset)
        let cal = Calendar.current
        let c = cal.dateComponents([.year, .month, .day], from: d)
        let fmt = DateFormatter()
        fmt.dateFormat = "EEE"
        return (c.year ?? 0, c.month ?? 0, c.day ?? 0, fmt.string(from: d))
    }

    var body: some View {
        ScrollViewReader { proxy in
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 4) {
                    ForEach(Self.range, id: \.self) { offset in
                        let c = components(for: offset)
                        let isSelected = c.year == selectedYear && c.month == selectedMonth && c.day == selectedDay
                        let isToday = offset == 0
                        let dateKey = "\(c.year)-\(c.month)-\(c.day)"
                        let hasItems = itemDateKeys.contains(dateKey)

                        InfiniteDayChip(
                            weekday: c.weekday,
                            day: c.day,
                            isSelected: isSelected,
                            isToday: isToday,
                            hasItems: hasItems
                        )
                        .id("iday-\(c.year)-\(c.month)-\(c.day)")
                        .onTapGesture { onDaySelected(c.year, c.month, c.day) }
                    }
                }
                .padding(.horizontal, 8)
            }
            .frame(height: 72)
            .onAppear {
                proxy.scrollTo(selectedId, anchor: .center)
            }
            .onChange(of: selectedId) { _, newId in
                withAnimation(.easeInOut(duration: 0.25)) {
                    proxy.scrollTo(newId, anchor: .center)
                }
            }
        }
    }
}

private struct InfiniteDayChip: View {
    let weekday: String
    let day: Int
    let isSelected: Bool
    let isToday: Bool
    let hasItems: Bool

    var body: some View {
        VStack(spacing: 2) {
            Text(isToday ? "Today" : weekday)
                .font(.system(size: 11, weight: isToday ? .semibold : .regular))
                .foregroundStyle(isSelected ? .white : isToday ? Color.accentColor : .secondary)

            Text("\(day)")
                .font(.system(size: 18, weight: isSelected || isToday ? .bold : .regular))
                .foregroundStyle(isSelected ? .white : isToday ? Color.accentColor : .primary)

            Circle()
                .fill(
                    isSelected
                        ? (isToday || hasItems ? Color.white : Color.clear)
                        : (hasItems ? Color.accentColor : Color.clear)
                )
                .frame(width: 5, height: 5)
        }
        .frame(width: 52)
        .padding(.vertical, 6)
        .background(isSelected ? Color.accentColor : Color.clear)
        .overlay(
            RoundedRectangle(cornerRadius: 12)
                .stroke(isToday && !isSelected ? Color.accentColor : Color.clear, lineWidth: 1.25)
        )
        .clipShape(RoundedRectangle(cornerRadius: 12))
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// SwipeableWeekView — day-stepped 7-day canvas for week navigation
// ─────────────────────────────────────────────────────────────────────────────

private struct SwipeableWeekView: View {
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
            let width = max(1, geo.size.width)
            let dayWidth = max(1, width / 7.0)

            AgendaWeekView(
                items: items,
                weekStart: centeredWindowStart,
                selectedYear: selectedYear,
                selectedMonth: selectedMonth,
                selectedDay: selectedDay,
                highlightsSelectedDay: true,
                dragOffset: dragOffset,
                onSelectDay: onSelectDay,
                onCompleteTodo: onCompleteTodo
            )
            .contentShape(Rectangle())
            .onAppear { onPrefetchAdjacent() }
            .onChange(of: centeredWindowKey) { _, _ in onPrefetchAdjacent() }
            .simultaneousGesture(weekSwipeGesture(dayWidth: dayWidth))
        }
    }

    private func weekSwipeGesture(dayWidth: CGFloat) -> some Gesture {
        DragGesture(minimumDistance: 10)
            .onChanged { value in
                guard !isSettlingSwipe else { return }
                guard abs(value.translation.width) > abs(value.translation.height) * 1.1 else { return }
                onPrefetchAdjacent()
                dragOffset = rubberBand(value.translation.width, dayWidth: dayWidth)
            }
            .onEnded { value in
                guard !isSettlingSwipe else { return }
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

// ─────────────────────────────────────────────────────────────────────────────
// Previews
// ─────────────────────────────────────────────────────────────────────────────

#Preview {
    NavigationStack {
        AgendaView(viewModel: MockAgendaViewModel())
            .navigationTitle("Agenda")
            .navigationBarTitleDisplayMode(.large)
    }
}
