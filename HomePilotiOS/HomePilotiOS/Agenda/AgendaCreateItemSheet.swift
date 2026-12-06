import SwiftUI
import shared

// ─────────────────────────────────────────────────────────────────────────────
// AgendaCreateItemSheet — sheet for creating a new calendar event or to-do
// ─────────────────────────────────────────────────────────────────────────────
//
// Presents a segmented picker (Event / To-do) at the top and a form
// appropriate for the selected type. Calls back into AgendaViewModel
// once the user taps "Create".
// ─────────────────────────────────────────────────────────────────────────────

struct AgendaCreateItemSheet: View {

    // ── Inputs ─────────────────────────────────────────────────────────────

    let defaultYear: Int
    let defaultMonth: Int
    let defaultDay: Int
    @Binding var calendarEntityIds: [String]
    @Binding var todoEntityIds: [String]
    let onCreateEvent: (
        _ entityId: String,
        _ title: String,
        _ description: String,
        _ year: Int, _ month: Int, _ day: Int,
        _ startHour: Int, _ startMinute: Int,
        _ endHour: Int, _ endMinute: Int
    ) -> Void
    let onCreateTodo: (
        _ entityId: String,
        _ title: String,
        _ description: String,
        _ dueYear: Int, _ dueMonth: Int, _ dueDay: Int,
        _ dueHour: Int, _ dueMinute: Int
    ) -> Void
    let onDismiss: () -> Void

    // ── Local state ────────────────────────────────────────────────────────

    enum ItemType: String, CaseIterable {
        case event = "Event"
        case todo  = "To-do"
    }

    @State private var itemType: ItemType = .event
    @State private var title: String = ""
    @State private var description: String = ""

    // Date (shared)
    @State private var date: Date

    // Event-specific
    @State private var startTime: Date
    @State private var endTime: Date
    @State private var selectedCalendarId: String

    // Todo-specific
    @State private var selectedTodoId: String
    @State private var hasDueDate: Bool = false
    @State private var hasDueTime: Bool = false
    @State private var dueTime: Date

    // ── Init ───────────────────────────────────────────────────────────────

    init(
        defaultYear: Int,
        defaultMonth: Int,
        defaultDay: Int,
        calendarEntityIds: Binding<[String]>,
        todoEntityIds: Binding<[String]>,
        onCreateEvent: @escaping (String, String, String, Int, Int, Int, Int, Int, Int, Int) -> Void,
        onCreateTodo:  @escaping (String, String, String, Int, Int, Int, Int, Int) -> Void,
        onDismiss: @escaping () -> Void,
        initialType: ItemType = .event
    ) {
        _itemType = State(initialValue: initialType)
        self.defaultYear = defaultYear
        self.defaultMonth = defaultMonth
        self.defaultDay = defaultDay
        _calendarEntityIds = calendarEntityIds
        _todoEntityIds = todoEntityIds
        self.onCreateEvent = onCreateEvent
        self.onCreateTodo  = onCreateTodo
        self.onDismiss = onDismiss

        // Build a Date for the default selected day at 09:00
        var dc = DateComponents()
        dc.year = defaultYear
        dc.month = defaultMonth
        dc.day = defaultDay
        dc.hour = 9; dc.minute = 0
        let cal = Calendar.current
        let defaultDate = cal.date(from: dc) ?? Date()

        _date      = State(initialValue: defaultDate)
        _startTime = State(initialValue: defaultDate)
        _endTime   = State(initialValue: cal.date(byAdding: .hour, value: 1, to: defaultDate) ?? defaultDate)
        _dueTime   = State(initialValue: defaultDate)
        _selectedCalendarId = State(initialValue: calendarEntityIds.wrappedValue.first ?? "")
        _selectedTodoId     = State(initialValue: todoEntityIds.wrappedValue.first ?? "")
    }

    // ── Body ───────────────────────────────────────────────────────────────

    var body: some View {
        NavigationStack {
            Form {
                // ── Type picker ────────────────────────────────────────────
                Section {
                    Picker("Type", selection: $itemType) {
                        ForEach(ItemType.allCases, id: \.self) { type in
                            Text(type.rawValue).tag(type)
                        }
                    }
                    .pickerStyle(.segmented)
                }

                // ── Common fields ──────────────────────────────────────────
                Section("Details") {
                    TextField("Title", text: $title)
                    TextField("Description (optional)", text: $description, axis: .vertical)
                        .lineLimit(3)
                }

                if itemType == .event {
                    eventFields
                } else {
                    todoFields
                }
            }
            .navigationTitle(itemType == .event ? "New Event" : "New To-do")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel", action: onDismiss)
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Create") { handleCreate() }
                        .disabled(title.trimmingCharacters(in: .whitespaces).isEmpty || entitySelectionInvalid || endBeforeStart)
                        .fontWeight(.semibold)
                }
            }
            .safeAreaInset(edge: .bottom) {
                if endBeforeStart {
                    Text("End time must be after start time")
                        .font(.hpFootnote)
                        .foregroundStyle(Color.hpAttentionText)
                        .padding(.horizontal)
                        .padding(.bottom, Theme.Space.x8)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(.regularMaterial)
                }
            }
        }
        .presentationDetents([.large])
        .presentationDragIndicator(.visible)
        // If entity IDs arrive after the sheet opens (WebSocket handshake completed),
        // seed the picker selection if it is still empty.
        .onChange(of: calendarEntityIds) { _, ids in
            if selectedCalendarId.isEmpty, let first = ids.first {
                selectedCalendarId = first
            }
        }
        .onChange(of: todoEntityIds) { _, ids in
            if selectedTodoId.isEmpty, let first = ids.first {
                selectedTodoId = first
            }
        }
    }

    // ── Event-specific form rows ───────────────────────────────────────────

    @ViewBuilder
    private var eventFields: some View {
        Section("When") {
            DatePicker("Date", selection: $date, in: Date()..., displayedComponents: .date)
            DatePicker("Start", selection: $startTime, displayedComponents: .hourAndMinute)
            DatePicker("End",   selection: $endTime,   displayedComponents: .hourAndMinute)
        }

        Section("Calendar") {
            if calendarEntityIds.isEmpty {
                Text("No calendar entities found in Home Assistant.")
                    .font(.hpFootnote)
                    .foregroundStyle(Color.hpTextSecondary)
            } else {
                Picker("Calendar", selection: $selectedCalendarId) {
                    ForEach(calendarEntityIds, id: \.self) { id in
                        Text(id).tag(id)
                    }
                }
            }
        }
    }

    // ── Todo-specific form rows ────────────────────────────────────────────

    @ViewBuilder
    private var todoFields: some View {
        Section("Due date") {
            Toggle("Set due date", isOn: $hasDueDate)
                .onChange(of: hasDueDate) { _, on in if !on { hasDueTime = false } }
            if hasDueDate {
                DatePicker("Due", selection: $date, displayedComponents: .date)
                Toggle("Set due time", isOn: $hasDueTime)
                if hasDueTime {
                    DatePicker("Time", selection: $dueTime, displayedComponents: .hourAndMinute)
                }
            }
        }

        Section("To-do list") {
            if todoEntityIds.isEmpty {
                Text("No to-do list entities found in Home Assistant.")
                    .font(.hpFootnote)
                    .foregroundStyle(Color.hpTextSecondary)
            } else {
                Picker("List", selection: $selectedTodoId) {
                    ForEach(todoEntityIds, id: \.self) { id in
                        Text(id).tag(id)
                    }
                }
            }
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────

    private var entitySelectionInvalid: Bool {
        switch itemType {
        case .event: return selectedCalendarId.isEmpty
        case .todo:  return selectedTodoId.isEmpty
        }
    }

    /// True when the selected end time is not strictly after the start time.
    private var endBeforeStart: Bool {
        guard itemType == .event else { return false }
        let cal = Calendar.current
        let startComps = cal.dateComponents([.hour, .minute], from: startTime)
        let endComps   = cal.dateComponents([.hour, .minute], from: endTime)
        let s = (startComps.hour ?? 0) * 60 + (startComps.minute ?? 0)
        let e = (endComps.hour   ?? 0) * 60 + (endComps.minute   ?? 0)
        return e <= s
    }

    private func handleCreate() {
        let cleanTitle = title.trimmingCharacters(in: .whitespaces)
        guard !cleanTitle.isEmpty else { return }

        let cal = Calendar.current

        switch itemType {
        case .event:
            let dateComps  = cal.dateComponents([.year, .month, .day], from: date)
            let startComps = cal.dateComponents([.hour, .minute], from: startTime)
            let endComps   = cal.dateComponents([.hour, .minute], from: endTime)
            onCreateEvent(
                selectedCalendarId,
                cleanTitle,
                description,
                dateComps.year  ?? defaultYear,
                dateComps.month ?? defaultMonth,
                dateComps.day   ?? defaultDay,
                startComps.hour ?? 9,
                startComps.minute ?? 0,
                endComps.hour   ?? 10,
                endComps.minute ?? 0
            )

        case .todo:
            let dateComps = hasDueDate ? cal.dateComponents([.year, .month, .day], from: date) : nil
            let timeComps = (hasDueDate && hasDueTime) ? cal.dateComponents([.hour, .minute], from: dueTime) : nil
            onCreateTodo(
                selectedTodoId,
                cleanTitle,
                description,
                dateComps?.year   ?? 0,
                dateComps?.month  ?? 0,
                dateComps?.day    ?? 0,
                timeComps?.hour   ?? -1,
                timeComps?.minute ?? -1
            )
        }

        onDismiss()
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Previews
// ─────────────────────────────────────────────────────────────────────────────

#Preview("Event form") {
    AgendaCreateItemSheet(
        defaultYear: 2026, defaultMonth: 5, defaultDay: 30,
        calendarEntityIds: .constant(["calendar.personal", "calendar.home"]),
        todoEntityIds: .constant(["todo.shopping_list"]),
        onCreateEvent: { _, _, _, _, _, _, _, _, _, _ in },
        onCreateTodo:  { _, _, _, _, _, _, _, _ in },
        onDismiss:     {}
    )
}

#Preview("No entities") {
    AgendaCreateItemSheet(
        defaultYear: 2026, defaultMonth: 5, defaultDay: 30,
        calendarEntityIds: .constant([]),
        todoEntityIds: .constant([]),
        onCreateEvent: { _, _, _, _, _, _, _, _, _, _ in },
        onCreateTodo:  { _, _, _, _, _, _, _, _ in },
        onDismiss:     {}
    )
}
