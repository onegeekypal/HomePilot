import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

/// How one room card looks and what it does: icon, colour, size, which sensors it reads and
/// which devices get one-tap buttons. Each change applies at once (inside edit mode it joins
/// the page's Undo and Done).
struct RoomCustomiseSheet: View {
    let areaId: String
    @StateViewModel var viewModel: DashboardViewModel
    @Environment(\.dismiss) private var dismiss

    @State private var loaded: DashboardRoomCustomisationUiState?
    @State private var icon: String?
    @State private var accent: RoomAccent?
    @State private var size: WidgetSize = .large
    @State private var temperatureSensor: String?
    @State private var humiditySensor: String?
    @State private var buttons: [String] = []

    private static let maxButtons = 4
    private var lights: String { DashboardPageModelsKt.ROOM_LIGHTS_BUTTON }

    var body: some View {
        NavigationStack {
            Group {
                if let loaded {
                    form(loaded)
                } else {
                    ContentUnavailableView("Room not found", systemImage: "questionmark.square.dashed")
                }
            }
            .navigationTitle(loaded?.title ?? "Room")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { dismiss() }
                        .accessibilityIdentifier("roomCustomiseDone")
                }
            }
        }
        .presentationDetents([.large])
        .onAppear(perform: load)
    }

    private func load() {
        guard let state = viewModel.roomCustomisation(areaId: areaId) else { return }
        loaded = state
        icon = state.options.icon
        accent = state.options.accent
        size = viewModel.pageState.rooms.first { $0.areaId == areaId }?.size ?? .large
        temperatureSensor = state.temperatureSensorEntityId
        humiditySensor = state.humiditySensorEntityId
        buttons = state.buttonEntityIds
    }

    private func form(_ state: DashboardRoomCustomisationUiState) -> some View {
        Form {
            Section("Look") {
                Picker("Size", selection: Binding(get: { size }, set: { new in
                    size = new
                    viewModel.setRoomCardSize(areaId: areaId, size: new)
                })) {
                    ForEach(RoomCard.sizes, id: \.self) { Text($0.displayName).tag($0) }
                }
                .pickerStyle(.segmented)
                .accessibilityIdentifier("roomCustomiseSize")
                colours
                icons
            }

            Section {
                sensorPicker("Temperature", selection: $temperatureSensor, sensors: state.temperatureSensors, kind: .temperature)
                sensorPicker("Humidity", selection: $humiditySensor, sensors: state.humiditySensors, kind: .humidity)
            } header: {
                Text("Readings")
            } footer: {
                Text("Automatic uses the room's first sensor, then its thermostat.")
            }

            Section {
                ForEach(buttons, id: \.self) { id in
                    Label(buttonTitle(id, state), systemImage: buttonSymbol(id, state))
                }
                .onDelete { offsets in
                    buttons.remove(atOffsets: offsets)
                    saveButtons()
                }
                .onMove { from, to in
                    buttons.move(fromOffsets: from, toOffset: to)
                    saveButtons()
                }
                if buttons.count < Self.maxButtons {
                    addButtonMenu(state)
                }
            } header: {
                HStack {
                    Text("Buttons")
                    Spacer()
                    EditButton().font(.hpFootnote)
                }
            } footer: {
                Text("Up to four one-tap buttons. Large cards show three, Wide cards four, Small cards none.")
            }

            Section {
                Button("Reset to Automatic", role: .destructive) {
                    viewModel.resetRoomCard(areaId: areaId)
                    dismiss()
                }
                .accessibilityIdentifier("roomCustomiseReset")
            }
        }
    }

    // MARK: Look

    private var colours: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: Theme.Space.x12) {
                swatch(nil, color: RoomAccent.colors(for: nil).glyph, name: "Automatic")
                ForEach(RoomAccent.all, id: \.self) { option in
                    swatch(option, color: option.colors.glyph, name: option.displayName)
                }
            }
            .padding(.vertical, Theme.Space.x4)
        }
        .accessibilityElement(children: .contain)
        .accessibilityLabel("Colour")
    }

    private func swatch(_ option: RoomAccent?, color: Color, name: String) -> some View {
        let selected = accent == option
        return Button {
            accent = option
            viewModel.setRoomCardAccent(areaId: areaId, accent: option)
        } label: {
            Circle()
                .fill(color)
                .overlay {
                    if option == nil {
                        Image(systemName: "wand.and.stars")
                            .font(.hpFootnote.weight(.bold))
                            .foregroundStyle(Color.hpOnGlyph)
                    }
                }
                .frame(width: 32, height: 32)
                .overlay { if selected { Circle().strokeBorder(Color.hpText, lineWidth: 2.5).padding(-4) } }
                .frame(width: 44, height: 44)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(name)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }

    private var icons: some View {
        LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: Theme.Space.x8), count: 6), spacing: Theme.Space.x8) {
            iconButton(nil, symbol: "wand.and.stars", name: "Automatic")
            ForEach(RoomIcon.choices, id: \.self) { choice in
                iconButton(choice, symbol: RoomIcon.symbol(for: choice), name: choice.replacingOccurrences(of: "mdi:", with: ""))
            }
        }
        .padding(.vertical, Theme.Space.x4)
    }

    private func iconButton(_ choice: String?, symbol: String, name: String) -> some View {
        let selected = icon == choice
        return Button {
            icon = choice
            viewModel.setRoomCardIcon(areaId: areaId, icon: choice)
        } label: {
            Image(systemName: symbol)
                .font(.hpBody.weight(.semibold))
                .foregroundStyle(selected ? Color.hpOnGlyph : RoomAccent.colors(for: accent).glyph)
                .frame(width: 44, height: 44)
                .background(
                    selected ? RoomAccent.colors(for: accent).glyph : Color.hpText.opacity(0.06),
                    in: RoundedRectangle(cornerRadius: Theme.Radius.md, style: .continuous)
                )
        }
        .buttonStyle(.plain)
        .accessibilityLabel(name)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }

    // MARK: Readings

    private func sensorPicker(
        _ title: String,
        selection: Binding<String?>,
        sensors: [DashboardEntityCandidate],
        kind: RoomSensorKind
    ) -> some View {
        Picker(title, selection: Binding(get: { selection.wrappedValue }, set: { new in
            selection.wrappedValue = new
            viewModel.setRoomSensor(areaId: areaId, kind: kind, entityId: new)
        })) {
            Text("Automatic").tag(String?.none)
            ForEach(sensors, id: \.entityId) { sensor in
                Text(sensor.title).tag(Optional(sensor.entityId))
            }
        }
        .disabled(sensors.isEmpty)
    }

    // MARK: Buttons

    private func addButtonMenu(_ state: DashboardRoomCustomisationUiState) -> some View {
        Menu {
            if state.hasLights && !buttons.contains(lights) {
                Button("All Lights", systemImage: "lightbulb.2") { add(lights) }
            }
            ForEach(state.buttonDevices.filter { !buttons.contains($0.entityId) }, id: \.entityId) { device in
                Button(device.title) { add(device.entityId) }
            }
        } label: {
            Label("Add Button", systemImage: "plus.circle.fill")
        }
        .accessibilityIdentifier("roomCustomiseAddButton")
    }

    private func add(_ id: String) {
        buttons.append(id)
        saveButtons()
    }

    private func saveButtons() {
        viewModel.setRoomButtons(areaId: areaId, entityIds: buttons)
    }

    private func buttonTitle(_ id: String, _ state: DashboardRoomCustomisationUiState) -> String {
        if id == lights { return "All Lights" }
        return state.buttonDevices.first { $0.entityId == id }?.title ?? id
    }

    private func buttonSymbol(_ id: String, _ state: DashboardRoomCustomisationUiState) -> String {
        if id == lights { return "lightbulb.2" }
        switch state.buttonDevices.first(where: { $0.entityId == id })?.domain {
        case "light": return "lightbulb"
        case "cover": return "blinds.horizontal.closed"
        case "lock": return "lock"
        case "fan": return "fan"
        default: return "switch.2"
        }
    }
}
