import KMPObservableViewModelSwiftUI
import SwiftUI
import UniformTypeIdentifiers
import shared

/// Home's rooms on the widget grid. Each card opens its room page; its buttons act without
/// leaving Home. Long-press to customise, resize or hide a room; in edit mode cards jiggle,
/// drag to reorder, ⊖ hides, the badge resizes and tapping a card customises it.
struct RoomCardsView: View {
    let rooms: [DashboardRoomUiState]
    let hiddenRooms: [DashboardRoomUiState]
    @StateViewModel var viewModel: DashboardViewModel
    let onOpen: (DashboardRoomUiState) -> Void
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @State private var customising: String?
    @State private var draggingId: String?

    private var isEditing: Bool { viewModel.pageState.isEditing }

    var body: some View {
        VStack(alignment: .leading, spacing: DashboardDesign.spaceS + 4) {
            HStack(alignment: .firstTextBaseline) {
                Text("Rooms").font(DashboardDesign.section)
                Spacer(minLength: DashboardDesign.spaceS)
                if isEditing && !hiddenRooms.isEmpty {
                    Menu {
                        ForEach(hiddenRooms, id: \.areaId) { room in
                            Button(room.title, systemImage: RoomIcon.symbol(for: room.icon)) {
                                viewModel.setRoomHidden(areaId: room.areaId, hidden: false)
                            }
                        }
                    } label: {
                        Label("Show Rooms", systemImage: "plus")
                            .font(.subheadline.weight(.semibold))
                    }
                    .buttonStyle(.bordered)
                    .buttonBorderShape(.capsule)
                    .accessibilityIdentifier("showHiddenRooms")
                }
            }
            WidgetGrid {
                ForEach(rooms, id: \.areaId) { room in
                    let size = shownSize(room.size)
                    Group {
                        if isEditing {
                            editableCard(room, size: size)
                        } else {
                            RoomCard(room: room, size: size, viewModel: viewModel, onOpen: { onOpen(room) })
                                .contextMenu { menu(for: room) }
                        }
                    }
                    .widgetSize(size)
                }
            }
            .animation(.snappy(duration: 0.25), value: rooms.map(\.areaId))
        }
        .onChange(of: isEditing) { _, editing in if !editing { draggingId = nil } }
        .sheet(item: Binding(
            get: { customising.map(IdentifiedArea.init) },
            set: { customising = $0?.id }
        )) { area in
            RoomCustomiseSheet(areaId: area.id, viewModel: viewModel)
        }
    }

    private func shownSize(_ size: WidgetSize) -> WidgetSize {
        dynamicTypeSize.isAccessibilitySize ? WidgetSpecs.shared.accessible(size: size) : size
    }

    @ViewBuilder private func menu(for room: DashboardRoomUiState) -> some View {
        Button("Customise Room…", systemImage: "paintbrush") { customising = room.areaId }
        Picker(selection: Binding(
            get: { room.size },
            set: { viewModel.setRoomCardSize(areaId: room.areaId, size: $0) }
        )) {
            ForEach(RoomCard.sizes, id: \.self) { Text($0.displayName).tag($0) }
        } label: {
            Label("Size", systemImage: "arrow.up.left.and.arrow.down.right")
        }
        .pickerStyle(.menu)
        Button("Hide Room", systemImage: "eye.slash", role: .destructive) {
            viewModel.setRoomHidden(areaId: room.areaId, hidden: true)
        }
        Divider()
        Button("Edit Page", systemImage: "square.grid.2x2") { viewModel.beginPageEditing() }
    }

    private func editableCard(_ room: DashboardRoomUiState, size: WidgetSize) -> some View {
        EditableRoomCard(
            room: room,
            size: size,
            viewModel: viewModel,
            draggingId: $draggingId,
            onCustomise: { customising = room.areaId }
        )
    }
}

private struct IdentifiedArea: Identifiable {
    let id: String
}

// MARK: - Card

struct RoomCard: View {
    static let sizes: [WidgetSize] = [.small, .wide, .large]

    let room: DashboardRoomUiState
    let size: WidgetSize
    @StateViewModel var viewModel: DashboardViewModel
    let onOpen: () -> Void
    var isInteractive = true
    @Environment(\.colorScheme) private var colorScheme

    private var accent: Color { room.accent?.color ?? RoomAccent.automatic }
    private var lightsOn: Bool { room.activeLightCount > 0 }
    private var shape: RoundedRectangle { RoundedRectangle(cornerRadius: 22, style: .continuous) }

    var body: some View {
        content
            .padding(size == .small ? 12 : 14)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            .background(background, in: shape)
            .overlay { if !lightsOn { shape.strokeBorder(DashboardDesign.cardOutline, lineWidth: 0.5) } }
            // Like a filled widget, a lit room is light in both appearances.
            .environment(\.colorScheme, lightsOn ? .light : colorScheme)
            .contentShape(shape)
            .onTapGesture { if isInteractive { onOpen() } }
            .animation(.easeOut(duration: 0.2), value: lightsOn)
            .accessibilityElement(children: .contain)
            .accessibilityLabel(room.title)
            .accessibilityValue(summary)
            .accessibilityAddTraits(.isButton)
            .accessibilityAction(named: "Open \(room.title)") { if isInteractive { onOpen() } }
            .accessibilityIdentifier("roomCard_\(room.areaId)")
    }

    /// A room with lights on is washed in its colour, so a lit room reads at a glance.
    private var background: Color {
        lightsOn ? accent.mix(with: .white, by: colorScheme == .dark ? 0.6 : 0.82) : DashboardDesign.surface
    }

    private var primary: Color { lightsOn ? Color.black.opacity(0.86) : Color.primary }
    private var secondary: Color { lightsOn ? Color.black.opacity(0.58) : Color.secondary }

    @ViewBuilder private var content: some View {
        switch size {
        case .small: small
        case .wide: wide
        default: large
        }
    }

    /// Icon, name and one line of readings.
    private var small: some View {
        HStack(spacing: 10) {
            roomIcon(diameter: 40)
            VStack(alignment: .leading, spacing: 1) {
                Text(room.title)
                    .font(DashboardDesign.cardTitle)
                    .foregroundStyle(primary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.85)
                Text(readingsLine ?? summary)
                    .font(.footnote.monospacedDigit())
                    .foregroundStyle(room.alert != nil ? Color.red : secondary)
                    .lineLimit(1)
            }
            Spacer(minLength: 0)
        }
        .frame(maxHeight: .infinity)
    }

    /// Identity and readings on the left, up to four buttons on the right.
    private var wide: some View {
        HStack(spacing: 12) {
            roomIcon(diameter: 40)
            VStack(alignment: .leading, spacing: 1) {
                Text(room.title)
                    .font(.headline)
                    .foregroundStyle(primary)
                    .lineLimit(1)
                Text([readingsLine, summary].compactMap { $0 }.joined(separator: " · "))
                    .font(.footnote.monospacedDigit())
                    .foregroundStyle(room.alert != nil ? Color.red : secondary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.85)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            buttons(limit: 4)
        }
        .frame(maxHeight: .infinity)
    }

    /// Icon and readings on top, then the name, what's going on, and the room's buttons.
    private var large: some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack(alignment: .top) {
                roomIcon(diameter: 44)
                Spacer(minLength: 4)
                VStack(alignment: .trailing, spacing: 0) {
                    if let temperature = room.temperature?.doubleValue {
                        Text("\(temperature.formatted(.number.precision(.fractionLength(0...1))))°")
                            .font(.title3.weight(.semibold).monospacedDigit())
                            .foregroundStyle(primary)
                    }
                    if let humidity = room.humidity?.doubleValue {
                        Label("\(humidity.formatted(.number.precision(.fractionLength(0))))%", systemImage: "humidity.fill")
                            .labelStyle(.titleAndIcon)
                            .font(.caption.monospacedDigit())
                            .foregroundStyle(secondary)
                    }
                }
            }
            Spacer(minLength: 0)
            Text(room.title)
                .font(.headline)
                .foregroundStyle(primary)
                .lineLimit(room.buttons.isEmpty ? 2 : 1)
                .minimumScaleFactor(0.85)
            Text(summary)
                .font(.footnote)
                .foregroundStyle(room.alert != nil ? Color.red : secondary)
                .lineLimit(1)
                .minimumScaleFactor(0.85)
            if !room.buttons.isEmpty {
                buttons(limit: 3)
                    .padding(.top, 4)
            }
        }
    }

    private func roomIcon(diameter: CGFloat) -> some View {
        Image(systemName: RoomIcon.symbol(for: room.icon))
            .font(.system(size: diameter * 0.45, weight: .semibold))
            .foregroundStyle(lightsOn ? Color.white : accent)
            .frame(width: diameter, height: diameter)
            .background(lightsOn ? accent : accent.opacity(0.14), in: Circle())
            .accessibilityHidden(true)
    }

    private func buttons(limit: Int) -> some View {
        HStack(spacing: 8) {
            ForEach(Array(room.buttons.prefix(limit)), id: \.id) { button in
                RoomQuickButton(button: button, room: room, viewModel: viewModel, isInteractive: isInteractive, onFilled: lightsOn)
            }
        }
    }

    /// "21.5° · 47%", or nil when the room has no readings.
    private var readingsLine: String? {
        let parts = [
            room.temperature.map { "\($0.doubleValue.formatted(.number.precision(.fractionLength(0...1))))°" },
            room.humidity.map { "\($0.doubleValue.formatted(.number.precision(.fractionLength(0))))%" },
        ].compactMap { $0 }
        return parts.isEmpty ? nil : parts.joined(separator: " · ")
    }

    /// The alert if there is one; otherwise lights and open doors or windows.
    private var summary: String {
        if let alert = room.alert { return alert }
        var parts: [String] = []
        if room.lightCount > 0 {
            parts.append(lightsOn ? "\(room.activeLightCount) \(room.activeLightCount == 1 ? "light" : "lights") on" : "Lights off")
        }
        if room.openCount > 0 { parts.append("\(room.openCount) open") }
        if parts.isEmpty { return "\(room.deviceCount) \(room.deviceCount == 1 ? "device" : "devices")" }
        return parts.joined(separator: " · ")
    }
}

/// One round button on a room card: all the room's lights, or one device's quick action.
private struct RoomQuickButton: View {
    let button: DashboardRoomButtonUiState
    let room: DashboardRoomUiState
    @StateViewModel var viewModel: DashboardViewModel
    let isInteractive: Bool
    let onFilled: Bool
    @State private var confirmUnlock = false

    private var card: DashboardCard? { button.widget?.card }
    private var action: DashboardCardActionDescriptor? { card.flatMap { WidgetSpecs.shared.spec(card: $0).quickAction } }
    private var isActive: Bool { button.isRoomLights ? room.activeLightCount > 0 : card?.widgetIsActive == true }
    private var tint: Color { button.isRoomLights ? Color("CardAmber") : card?.widgetTint ?? .secondary }

    private var canCommand: Bool {
        isInteractive && viewModel.pageState.isConnected && !viewModel.pageState.isEditing &&
            card?.actionStatus != .pending && (button.isRoomLights || action != nil)
    }

    var body: some View {
        Button(action: tap) {
            ZStack {
                Circle().fill(isActive ? tint : (onFilled ? Color.black.opacity(0.08) : Color.primary.opacity(0.07)))
                if card?.actionStatus == .pending {
                    ProgressView().controlSize(.small)
                } else {
                    Image(systemName: symbol)
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundStyle(isActive ? Color.white : tint)
                }
            }
            .frame(width: 40, height: 40)
            .frame(minWidth: 44, minHeight: 44)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .disabled(!canCommand)
        .accessibilityLabel(label)
        .accessibilityValue(button.isRoomLights ? "\(room.activeLightCount) on" : card?.widgetStateText ?? "")
        .accessibilityIdentifier("roomButton_\(room.areaId)_\(button.id)")
        .alert("Unlock \(card?.semanticTitle ?? "")?", isPresented: $confirmUnlock) {
            Button("Cancel", role: .cancel) {}
            Button("Unlock", role: .destructive) {
                if let card, canCommand { viewModel.setPower(itemId: card.itemId, on: false) }
            }
        }
    }

    private var symbol: String {
        if button.isRoomLights { return isActive ? "lightbulb.2.fill" : "lightbulb.2" }
        return card?.widgetSymbol ?? "circle"
    }

    private var label: String {
        if button.isRoomLights { return isActive ? "Turn off lights in \(room.title)" : "Turn on lights in \(room.title)" }
        return "\(action?.label ?? "Control") \(card?.semanticTitle ?? "")"
    }

    private func tap() {
        guard canCommand else { return }
        if button.isRoomLights {
            viewModel.setRoomLights(areaId: room.areaId, on: room.activeLightCount == 0)
        } else if let card, let action {
            if action.requiresConfirmation { confirmUnlock = true } else { viewModel.primaryAction(itemId: card.itemId) }
        }
    }
}

// MARK: - Editing

private struct EditableRoomCard: View {
    let room: DashboardRoomUiState
    let size: WidgetSize
    @StateViewModel var viewModel: DashboardViewModel
    @Binding var draggingId: String?
    let onCustomise: () -> Void
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var wiggle = false

    var body: some View {
        RoomCard(room: room, size: size, viewModel: viewModel, onOpen: {}, isInteractive: false)
            .allowsHitTesting(false)
            .opacity(draggingId == room.areaId ? 0.35 : 1)
            .rotationEffect(.degrees(reduceMotion ? 0 : (wiggle ? 1.0 : -1.0)))
            .animation(
                reduceMotion ? nil : .easeInOut(duration: 0.13).repeatForever(autoreverses: true)
                    .delay(Double(abs(room.areaId.hashValue % 7)) * 0.02),
                value: wiggle
            )
            .contentShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
            .onTapGesture(perform: onCustomise)
            .overlay(alignment: .topLeading) { hideButton }
            .overlay(alignment: .bottomTrailing) { sizeBadge }
            .onDrag {
                draggingId = room.areaId
                return NSItemProvider(object: room.areaId as NSString)
            }
            .onDrop(of: [UTType.text], delegate: RoomReorderDelegate(targetId: room.areaId, viewModel: viewModel, draggingId: $draggingId))
            .onAppear { wiggle = true }
            .accessibilityElement(children: .contain)
            .accessibilityLabel("\(room.title), editing")
            .accessibilityAction(named: "Customise") { onCustomise() }
            .accessibilityActions {
                Button("Move earlier") { move(by: -1) }
                Button("Move later") { move(by: 1) }
            }
    }

    private var hideButton: some View {
        Button {
            viewModel.setRoomHidden(areaId: room.areaId, hidden: true)
        } label: {
            Image(systemName: "minus.circle.fill")
                .font(.title2)
                .symbolRenderingMode(.palette)
                .foregroundStyle(.white, Color(white: 0.35))
                .shadow(color: .black.opacity(0.2), radius: 2, y: 1)
                .frame(width: 44, height: 44)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .offset(x: -14, y: -14)
        .accessibilityLabel("Hide \(room.title)")
        .accessibilityIdentifier("roomHide_\(room.areaId)")
    }

    private var sizeBadge: some View {
        Menu {
            Picker("Size", selection: Binding(
                get: { room.size },
                set: { viewModel.setRoomCardSize(areaId: room.areaId, size: $0) }
            )) {
                ForEach(RoomCard.sizes, id: \.self) { Text($0.displayName).tag($0) }
            }
        } label: {
            Image(systemName: "arrow.up.left.and.arrow.down.right")
                .font(.footnote.weight(.bold))
                .foregroundStyle(.white)
                .frame(width: 30, height: 30)
                .background(Color(white: 0.35), in: Circle())
                .shadow(color: .black.opacity(0.2), radius: 2, y: 1)
                .frame(width: 44, height: 44)
                .contentShape(Rectangle())
        }
        .offset(x: 10, y: 10)
        .accessibilityLabel("Size, \(room.size.displayName)")
        .accessibilityIdentifier("roomSize_\(room.areaId)")
    }

    private func move(by delta: Int) {
        guard let index = viewModel.pageState.rooms.firstIndex(where: { $0.areaId == room.areaId }) else { return }
        viewModel.moveRoom(areaId: room.areaId, toIndex: Int32(max(0, index + delta)))
    }
}

private struct RoomReorderDelegate: DropDelegate {
    let targetId: String
    let viewModel: DashboardViewModel
    @Binding var draggingId: String?

    func dropEntered(info: DropInfo) {
        guard let draggingId, draggingId != targetId,
              viewModel.pageState.rooms.contains(where: { $0.areaId == draggingId }),
              let target = viewModel.pageState.rooms.firstIndex(where: { $0.areaId == targetId }) else { return }
        withAnimation(.snappy(duration: 0.25)) {
            viewModel.moveRoom(areaId: draggingId, toIndex: Int32(target))
        }
    }

    func dropUpdated(info: DropInfo) -> DropProposal? { DropProposal(operation: .move) }

    func performDrop(info: DropInfo) -> Bool {
        draggingId = nil
        return true
    }
}

// MARK: - Icons and colours

extension RoomAccent {
    static let all: [RoomAccent] = [.amber, .sage, .blue, .terracotta, .teal, .plum, .graphite]

    /// With no colour chosen a room uses warm amber, the colour of its lights.
    static let automatic = Color("CardAmber")

    var color: Color {
        switch self {
        case .amber: Color("CardAmber")
        case .sage: Color("CardSage")
        case .blue: Color("CardBlue")
        case .terracotta: Color("CardTerracotta")
        case .teal: Color("CardTeal")
        case .plum: Color(red: 0.55, green: 0.38, blue: 0.56)
        default: Color(white: 0.42)
        }
    }

    var displayName: String {
        switch self {
        case .amber: "Amber"
        case .sage: "Sage"
        case .blue: "Blue"
        case .terracotta: "Terracotta"
        case .teal: "Teal"
        case .plum: "Plum"
        default: "Graphite"
        }
    }
}

/// Maps a Home Assistant area icon (`mdi:…`) to the closest SF Symbol.
enum RoomIcon {
    static let fallback = "square.split.bottomrightquarter"

    /// The icons offered when customising a room, as `mdi:` names so Android shows the same.
    static let choices: [String] = [
        "mdi:sofa", "mdi:bed", "mdi:silverware-fork-knife", "mdi:stove", "mdi:shower", "mdi:toilet",
        "mdi:desk", "mdi:television", "mdi:baby", "mdi:washing-machine", "mdi:garage", "mdi:car",
        "mdi:door", "mdi:stairs", "mdi:flower", "mdi:tree", "mdi:dumbbell", "mdi:home",
    ]

    static func symbol(for icon: String?) -> String {
        icon.flatMap(symbol(mdiIcon:)) ?? fallback
    }

    static func symbol(mdiIcon: String) -> String? {
        switch mdiIcon.replacingOccurrences(of: "mdi:", with: "") {
        case "sofa": return "sofa"
        case "bed": return "bed.double"
        case "silverware-fork-knife": return "fork.knife"
        case "stove": return "oven"
        case "shower": return "shower"
        case "toilet": return "toilet"
        case "car": return "car"
        case "home": return "house"
        case "office-building": return "building.2"
        case "tree": return "tree"
        case "door", "door-open", "door-closed": return "door.left.hand.closed"
        case "fridge", "fridge-outline", "countertop": return "refrigerator"
        case "garage", "garage-variant": return "door.garage.closed"
        case "desk", "laptop", "monitor": return "desktopcomputer"
        case "baby", "baby-carriage", "teddy-bear": return "teddybear"
        case "washing-machine": return "washer"
        case "stairs": return "stairs"
        case "flower", "sprout", "balcony": return "leaf"
        case "dumbbell": return "dumbbell"
        case "television", "tv": return "tv"
        default: return nil
        }
    }
}
