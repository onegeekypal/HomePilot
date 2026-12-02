import KMPObservableViewModelSwiftUI
import EventKit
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
        case itemDetail(AgendaItem)

        var id: String {
            switch self {
            case .monthPicker: return "monthPicker"
            case .createItem: return "createItem"
            case .itemDetail(let item): return "item-\(item.id)"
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
    /// Reads EventKit for the window the shared view model asks for and hands it over;
    /// the view model merges device and Home Assistant items.
    @State private var deviceCalendars = AgendaDeviceCalendarFeed()
    @Environment(\.scenePhase) private var scenePhase

    @State private var latchedCreateError: String? = nil
    @State private var swipeForward = true
    @State private var modeTransitionDirection = 1
    @State private var prefetchedWeekAnchorKey: String?
    /// The item in the iPad Day detail pane; nil follows the current or next event.
    @State private var selectedDayItemId: String?
    /// Bumped by "Today" in List mode; the list scrolls to today when it changes.
    @State private var listScrollToTodayToken = 0
    @State private var createItemType: AgendaCreateItemSheet.ItemType = .event
    /// Set to ±1 to page Month or Year with the pager's slide; it resets to 0.
    @State private var pagerStep = 0
    /// "Manage Calendars…": a popover, which becomes a sheet in compact width.
    @State private var showsManageCalendars = false
    /// Height of the tab bar the content runs under (zero where there is none, as in the iPad sidebar).
    @State private var tabBarInset: CGFloat = 0
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    @Environment(\.horizontalSizeClass) private var sizeClass
    /// `.sidebar` when the iPad shows tabs as a sidebar instead of the top tab bar.
    @Environment(\.tabBarPlacement) private var tabBarPlacement

    // ── Computed helpers ───────────────────────────────────────────────────

    /// The selected day in the shared form.
    private var selectedDay: AgendaDay {
        AgendaDay(year: viewModel.selectedYear, month: viewModel.selectedMonth, day: viewModel.selectedDay)
    }

    private var isToday: Bool { AgendaDates.shared.isToday(day: selectedDay) }

    /// The selected day's items (Home Assistant and device), sorted by the view model.
    private var dayItems: [AgendaItem] { viewModel.agendaItems }

    /// The loaded window's items (Home Assistant and device), sorted by the view model.
    private var windowItems: [AgendaItem] { viewModel.agendaListItems }

    private var currentMode: CalendarViewMode { viewModel.viewMode }

    /// Date keys of days that have at least one item in the loaded window.
    private var itemDateKeys: Set<String> {
        Set(windowItems.compactMap { item -> String? in
            switch item {
            case let e as AgendaItem.Event: return "\(e.year)-\(e.month)-\(e.day)"
            case let t as AgendaItem.Todo:  return "\(t.year)-\(t.month)-\(t.day)"
            default: return nil
            }
        })
    }

    // ── Device calendars ───────────────────────────────────────────────────

    /// Loads device events for the window the view model asks for.
    private func refreshAppleEvents() {
        deviceCalendars.load(viewModel.deviceEventWindow, using: appleCalendarService, into: viewModel)
    }

    /// Pull changes made elsewhere: Home Assistant when the last fetch is old, and the
    /// device calendar (cheap, local) every time.
    private func refreshIfStale() {
        viewModel.refreshIfStale()
        appleCalendarService.refreshSources()
        refreshDeviceCalendars()
    }

    /// Device events and the calendar list together: events come from every calendar,
    /// so a calendar added, renamed or recoloured elsewhere must reach the menus too.
    private func refreshDeviceCalendars() {
        appleCalendarService.refreshCalendars()
        refreshAppleEvents()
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
            onDismiss: { activeSheet = nil },
            initialType: createItemType
        )
    }

    private func openCreate(_ type: AgendaCreateItemSheet.ItemType) {
        createItemType = type
        activeSheet = .createItem
    }

    // Day, Week and Month sit in one rounded card like the dashboard; Year and List
    // lay out their own cards on the app background.
    @ViewBuilder private var mainContent: some View {
        switch currentMode {
        case .week:
            // iPhone shows three days, so the whole week sits on top with those days banded.
            timeGridCard(
                dayCount: nil,
                stripHighlight: sizeClass == .compact ? SwipeableWeekView.visibleDays(for: sizeClass) : nil,
                selectedItemId: nil,
                onSelectItem: showDetail
            )
            .padding(.horizontal, DashboardDesign.spaceM)
        case .month:
            AgendaPager(step: $pagerStep, onPage: pageModel) { offset in
                let shown = AgendaDates.shared.shiftedMonth(
                    year: viewModel.selectedYear,
                    month: viewModel.selectedMonth,
                    by: Int32(offset)
                )
                AgendaMonthView(
                    items: windowItems,
                    selectedYear: Int(shown.year),
                    selectedMonth: Int(shown.month),
                    selectedDay: offset == 0 ? Int(viewModel.selectedDay) : 0,
                    onSelectDay: openDay,
                    onSelectItem: showDetail
                )
            }
            .agendaCard()
            .padding(.horizontal, DashboardDesign.spaceM)
        case .year:
            AgendaPager(step: $pagerStep, onPage: pageModel) { offset in
                AgendaYearView(
                    // Only the shown year is loaded; neighbours fill in once paged to.
                    items: offset == 0 ? windowItems : [],
                    selectedYear: Int(viewModel.selectedYear) + offset,
                    onSelectMonth: { y, m in
                        viewModel.selectDate(year: Int32(y), month: Int32(m), day: 1)
                        setAgendaMode(.month)
                    }
                )
            }
        case .agenda:
            AgendaListView(
                items: windowItems,
                onCompleteTodo: completeTodo,
                onSelectDay: openDay,
                onSelectItem: showDetail,
                scrollToTodayToken: listScrollToTodayToken,
                onLoadMorePast:   { viewModel.loadMoreAgendaPast() },
                onLoadMoreFuture: { viewModel.loadMoreAgendaFuture() },
                isLoadingMorePast:   viewModel.isLoadingMorePast,
                isLoadingMoreFuture: viewModel.isLoadingMoreFuture
            )
        default:
            if sizeClass == .regular {
                // iPad: the day and the selected item's details side by side, so a wide
                // screen holds information instead of empty grid.
                HStack(alignment: .top, spacing: DashboardDesign.spaceM) {
                    timeGridCard(dayCount: 1, stripHighlight: 1, selectedItemId: daySelectedItem?.id) { item in
                        withAnimation(.snappy(duration: 0.2)) { selectedDayItemId = item.id }
                    }

                    AgendaDayDetailPane(
                        item: daySelectedItem,
                        // While the day is still loading, don't call it empty.
                        dayHasItems: !dayItems.isEmpty || AgendaSyncStatusView.isSyncing(viewModel.syncState),
                        calendarName: daySelectedItem.flatMap(calendarName(for:)),
                        onCompleteTodo: completeTodo,
                        onAddItem: { openCreate(.event) }
                    )
                    .frame(width: 380)
                    .frame(maxHeight: .infinity, alignment: .top)
                    .agendaCard()
                }
                .padding(.horizontal, DashboardDesign.spaceM)
            } else {
                timeGridCard(dayCount: 1, stripHighlight: 1, selectedItemId: nil, onSelectItem: showDetail)
                    .padding(.horizontal, DashboardDesign.spaceM)
            }
        }
    }

    /// Day and Week share one card: the week strip on top (when shown), overdue to-dos on
    /// today, then the hour grid. The grid follows the finger a day at a time and shares
    /// one vertical scroll, so neighbouring days line up while swiping.
    private func timeGridCard(
        dayCount: Int?,
        stripHighlight: Int?,
        selectedItemId: String?,
        onSelectItem: @escaping (AgendaItem) -> Void
    ) -> some View {
        VStack(spacing: 0) {
            if let stripHighlight {
                dayStrip(highlightedDayCount: stripHighlight)
                    .padding(.horizontal, DashboardDesign.spaceS)
                    .padding(.vertical, 6)
                Rectangle().fill(AgendaDesign.hourLine).frame(height: 0.5)
            }
            if dayCount == 1, isToday, !viewModel.overdueItems.isEmpty {
                DayTopBannerView(
                    overdueItems: viewModel.overdueItems,
                    allDayItems: [],
                    onCompleteTodo: completeTodo,
                    onSelectItem: onSelectItem
                )
                Rectangle().fill(AgendaDesign.hourLine).frame(height: 0.5)
            }
            SwipeableWeekView(
                items: windowItems,
                selectedYear:  Int(viewModel.selectedYear),
                selectedMonth: Int(viewModel.selectedMonth),
                selectedDay:   Int(viewModel.selectedDay),
                onSelectDay: openDay,
                onCompleteTodo: completeTodo,
                onSelectItem: onSelectItem,
                dayCount: dayCount,
                selectedItemId: selectedItemId,
                onShiftDays: { days in
                    shiftSelectedDateBy(days)
                },
                onPrefetchAdjacent: prefetchAdjacentWeekItems
            )
        }
        .agendaCard()
    }

    /// The Mon–Sun week strip.
    private func dayStrip(highlightedDayCount: Int) -> some View {
        InfiniteDayStripView(
            selectedYear:  Int(viewModel.selectedYear),
            selectedMonth: Int(viewModel.selectedMonth),
            selectedDay:   Int(viewModel.selectedDay),
            itemDateKeys: itemDateKeys,
            highlightedDayCount: highlightedDayCount,
            onDaySelected: { y, m, d in
                let cur = Int(viewModel.selectedYear) * 10000 + Int(viewModel.selectedMonth) * 100 + Int(viewModel.selectedDay)
                let tapped = y * 10000 + m * 100 + d
                swipeForward = tapped >= cur
                viewModel.selectDate(year: Int32(y), month: Int32(m), day: Int32(d))
            }
        )
    }

    /// Month and Year pagers call this once the slide has landed.
    private func pageModel(_ direction: Int) {
        swipeForward = direction > 0
        if direction > 0 {
            viewModel.goToNextPage()
        } else {
            viewModel.goToPreviousPage()
        }
    }

    /// The pane's item: only what was tapped. Changing day clears it (see `pageKey()`).
    private var daySelectedItem: AgendaItem? {
        guard let id = selectedDayItemId else { return nil }
        let overdue = viewModel.overdueItems.map { $0 as AgendaItem }
        return (dayItems + overdue).first { $0.id == id }
    }

    /// Under the nav bar: the centred control row, then the sync message only when
    /// something is off.
    @ViewBuilder private var header: some View {
        VStack(alignment: .leading, spacing: DashboardDesign.spaceXS) {
            if !controlsInNavBar {
                AgendaControlRow(
                    mode: currentMode,
                    isRegular: sizeClass == .regular,
                    dateLabel: headerLabel,
                    isSyncing: isSyncing,
                    onOpenDatePicker: { activeSheet = .monthPicker },
                    onSelectMode: { setAgendaMode($0) },
                    onGoToToday: goToToday,
                    calendars: { calendarsControl }
                )
            }
            AgendaSyncStatusView(
                state: viewModel.syncState,
                lastSyncedAt: viewModel.lastSyncedAtFormatted,
                error: viewModel.syncError,
                onRetry: { viewModel.retryRefresh() }
            )
            .padding(.horizontal, DashboardDesign.spaceM)
        }
    }

    private var isSyncing: Bool { AgendaSyncStatusView.isSyncing(viewModel.syncState) }

    /// iPad with the sidebar showing: the nav bar has room, so the controls move up into
    /// it, flush with the avatar, instead of taking a row under it.
    private var controlsInNavBar: Bool {
        sizeClass == .regular && tabBarPlacement == .sidebar
    }

    /// Whether a tab bar floats at the bottom: not in the iPad sidebar or top bar layouts.
    private var hasBottomTabBar: Bool {
        tabBarPlacement != .sidebar && tabBarPlacement != .topBar
    }

    /// Room scrolling content leaves at its bottom so the last rows scroll clear of what
    /// floats over it: the tab bar, when there is one, and the floating buttons. The Day and
    /// Week timelines already end in a blank hour, so without a bottom tab bar (iPad) they
    /// need no extra room.
    private var bottomScrollMargin: CGFloat {
        let isTimeline = currentMode == .singleDay || currentMode == .week
        if !hasBottomTabBar && isTimeline { return 0 }
        return AgendaFloatingActions.contentInset + (hasBottomTabBar ? tabBarInset : 0)
    }

    private var headerLabel: String {
        AgendaDateFormat.label(AgendaDates.shared.headerRange(
            mode: currentMode,
            selected: selectedDay,
            visibleDays: Int32(SwipeableWeekView.visibleDays(for: sizeClass))
        ))
    }

    private var toolbarLayout: AgendaToolbarLayout {
        if sizeClass != .regular { return .compact }
        return controlsInNavBar ? .navBar : .row
    }

    // ── Body ───────────────────────────────────────────────────────────────

    @ViewBuilder private var agendaLayout: some View {
        VStack(spacing: DashboardDesign.spaceM) {
            header
            ZStack {
                mainContent
                    .id(modeTransitionKey)
                    .transition(modeTransition)
            }
            .contentMargins(.bottom, bottomScrollMargin, for: .scrollContent)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            // With a bottom tab bar the content runs under it instead of stopping above it.
            // Ignoring the safe area also drops the scroll views' automatic inset for the bar,
            // so its height is measured here (this view now reaches under it) and added to the
            // margin above. Without the bar (iPad sidebar) nothing changes.
            .ignoresSafeArea(.container, edges: hasBottomTabBar ? .bottom : [])
            .onGeometryChange(for: CGFloat.self) { $0.safeAreaInsets.bottom } action: { tabBarInset = $0 }
            .animation(.snappy(duration: 0.28, extraBounce: 0.04), value: modeTransitionKey)
        }
        // + floats over the calendar at the bottom right; on iPhone Today joins it at the
        // bottom left (on iPad it sits in the top row).
        .overlay(alignment: .bottom) {
            AgendaFloatingActions(
                showsToday: sizeClass != .regular,
                onGoToToday: goToToday,
                onNewEvent: { openCreate(.event) },
                onNewTodo: { openCreate(.todo) }
            )
            .padding(.bottom, DashboardDesign.spaceS)
        }
        .tint(DashboardDesign.accent)
    }

    private func goToToday() {
        if currentMode == .agenda { listScrollToTodayToken += 1 }
        let today = AgendaDates.shared.today()
        swipeForward = AgendaDates.shared.isBeforeToday(day: selectedDay)
        withAnimation(pageAnimation) {
            viewModel.selectDate(year: today.year, month: today.month, day: today.day)
        }
    }

    private func refreshAll() {
        viewModel.refresh()
        appleCalendarService.refreshSources()
        refreshDeviceCalendars()
    }

    private var calendarOptionsMenu: AgendaViewOptionsMenu {
        AgendaViewOptionsMenu(
            showTodos:              viewModel.showTodosOnCalendar,
            homeAssistantCalendars: homeAssistantCalendarOptions,
            appleCalendars:         appleCalendarOptions,
            hasAppleAccess:         appleCalendarService.hasAccess,
            hiddenIds:              hiddenCalendarIds,
            onToggleTodos:          { viewModel.toggleShowTodos() },
            onToggleCalendar:       toggleCalendar,
            onRequestAppleAccess:   requestAppleAccess,
            onRefresh:              refreshAll,
            onManage:               { showsManageCalendars = true }
        )
    }

    /// Popover on iPad, anchored to the calendars button; the system turns it into a
    /// sheet in compact width.
    private var manageCalendarsPopover: some View {
        NavigationStack {
            AgendaManageCalendarsView(
                showTodos:              viewModel.showTodosOnCalendar,
                homeAssistantCalendars: homeAssistantCalendarOptions,
                appleCalendars:         appleCalendarOptions,
                hasAppleAccess:         appleCalendarService.hasAccess,
                hiddenIds:              hiddenCalendarIds,
                onToggleTodos:          { viewModel.toggleShowTodos() },
                onToggleCalendar:       toggleCalendar,
                onRequestAppleAccess:   requestAppleAccess
            )
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { showsManageCalendars = false }
                }
            }
        }
        .frame(minWidth: 360, minHeight: 480)
        .presentationCompactAdaptation(.sheet)
        .presentationDetents([.medium, .large])
    }

    /// The calendars menu where it's shown, carrying the Manage Calendars popover.
    private var calendarsControl: some View {
        calendarOptionsMenu
            // Neutral, like the date beside it; the accent is kept for actions.
            .tint(.primary)
            .popover(isPresented: $showsManageCalendars) { manageCalendarsPopover }
    }

    private var appleCalendarOptions: [AgendaCalendarOption] {
        appleCalendarService.availableCalendars.map {
            AgendaCalendarOption(id: $0.id, name: $0.title, colorHex: $0.colorHex)
        }
    }

    private func requestAppleAccess() {
        Task {
            if await appleCalendarService.requestAccess() {
                await appleCalendarService.loadCalendarsIfNeeded()
            }
        }
    }

    var body: some View {
        agendaLayout
            .onAppear { viewModel.refreshIfStale() }
            .modifier(AgendaSheetsModifier(
                activeSheet:        $activeSheet,
                viewModel:          viewModel,
                createItemSheet:    createItemSheet,
                calendarName:       calendarName(for:),
                onCompleteTodo:     completeTodo
            ))
            .modifier(AgendaObserversModifier(
                viewModel:             viewModel,
                appleService:          appleCalendarService,
                calendarEntityIds:     $calendarEntityIds,
                todoEntityIds:         $todoEntityIds,
                hiddenCalendarIds:     $hiddenCalendarIds,
                latchedCreateError:    $latchedCreateError,
                onRefreshApple:        refreshAppleEvents
            ))
            // The view model says which days to read; device calendars feed its menus.
            .onChange(of: viewModel.deviceEventWindow) { _, _ in refreshAppleEvents() }
            .onChange(of: appleCalendarService.availableCalendars, initial: true) { _, calendars in
                deviceCalendars.publishCalendars(calendars, to: viewModel, hasAccess: appleCalendarService.hasAccess)
            }
            .task { await appleCalendarService.loadCalendarsIfNeeded() }
            .onChange(of: scenePhase) { _, phase in
                if phase == .active { refreshIfStale() }
            }
            // While the agenda is on screen and the app is active, check for outside
            // changes every few minutes. Restarts with the scene phase, ends on disappear.
            .task(id: scenePhase) {
                guard scenePhase == .active else { return }
                while !Task.isCancelled {
                    try? await Task.sleep(for: .seconds(300))
                    guard !Task.isCancelled else { return }
                    viewModel.refreshIfStale()
                }
            }
            // EventKit may post off the main thread; the refresh touches view state.
            .onReceive(NotificationCenter.default.publisher(for: .EKEventStoreChanged).receive(on: DispatchQueue.main)) { _ in
                refreshDeviceCalendars()
            }
            .onChange(of: pageKey()) { _, _ in selectedDayItemId = nil }
            .onDisappear { deviceCalendars.cancel() }
            .toolbar {
                AgendaToolbar(
                    layout: toolbarLayout,
                    mode: currentMode,
                    dateLabel: headerLabel,
                    isSyncing: isSyncing,
                    onOpenDatePicker: { activeSheet = .monthPicker },
                    onSelectMode: { setAgendaMode($0) },
                    onGoToToday: goToToday,
                    profileName: profileName,
                    profileAvatarUrl: profileAvatarUrl,
                    onShowProfile: onShowProfile,
                    calendars: { calendarsControl }
                )
            }
            .focusedSceneValue(\.agendaCommands, AgendaCommandActions(
                selectMode: { setAgendaMode($0) },
                goToToday: goToToday,
                newEvent: { openCreate(.event) },
                refresh: refreshAll
            ))
    }

    // ── Helpers ────────────────────────────────────────────────────────────

    private func completeTodo(_ todo: AgendaItem.Todo) {
        viewModel.completeTodo(
            entityId: todo.entityId,
            itemUid:  todo.uid ?? todo.title
        )
    }

    private func openDay(_ year: Int, _ month: Int, _ day: Int) {
        setAgendaMode(.singleDay)
        viewModel.selectDate(year: Int32(year), month: Int32(month), day: Int32(day))
    }

    private func showDetail(_ item: AgendaItem) {
        activeSheet = .itemDetail(item)
    }

    /// HA calendars and to-do lists, named, with the colour of their items when one has loaded.
    private var homeAssistantCalendarOptions: [AgendaCalendarOption] {
        var colours: [String: String] = [:]
        for item in windowItems {
            let entityId = (item as? AgendaItem.Event)?.entityId ?? (item as? AgendaItem.Todo)?.entityId ?? ""
            if !entityId.isEmpty, colours[entityId] == nil { colours[entityId] = item.agendaColorHex }
        }
        return calendarEntityIds.map {
            AgendaCalendarOption(id: $0, name: AgendaDesign.calendarName(entityId: $0) ?? $0, colorHex: colours[$0])
        }
    }

    /// Same as the old Calendars sheet: the shared VM persists it, the local set updates at once.
    private func toggleCalendar(_ id: String) {
        viewModel.toggleCalendarVisibility(id: id)
        if hiddenCalendarIds.contains(id) {
            hiddenCalendarIds.remove(id)
        } else {
            hiddenCalendarIds.insert(id)
        }
    }

    /// Device events carry their device calendar as `entityId`; HA items their entity.
    private func calendarName(for item: AgendaItem) -> String? {
        switch item {
        case let e as AgendaItem.Event:
            if let device = viewModel.deviceCalendars.first(where: { $0.id == e.entityId }) {
                return device.title
            }
            return AgendaDesign.calendarName(entityId: e.entityId)
        case let t as AgendaItem.Todo: return AgendaDesign.calendarName(entityId: t.entityId)
        default: return nil
        }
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
        // The view model opens the list at today; scroll there too.
        if mode == .agenda { listScrollToTodayToken += 1 }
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

    private var pageAnimation: Animation? {
        reduceMotion ? nil : .snappy(duration: 0.3)
    }

    private func shiftSelectedDateBy(_ days: Int) {
        let shifted = AgendaDates.shared.shifted(day: selectedDay, days: Int32(days))
        swipeForward = days >= 0
        viewModel.selectDate(year: shifted.year, month: shifted.month, day: shifted.day)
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
}
