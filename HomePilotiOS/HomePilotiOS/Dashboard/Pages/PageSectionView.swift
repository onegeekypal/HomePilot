import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

/// One titled group of widgets on the shared grid, with an optional section-wide action.
///
/// Normally a long-press offers size, Show on Home, Remove and Edit Page. While the page is being
/// edited, widgets jiggle and can be dragged, resized and removed, and an Add tile ends the grid.
struct PageSectionView: View {
    let section: DashboardPageSectionUiState
    @StateViewModel var viewModel: DashboardViewModel
    var emptyMessage: String? = nil
    var onAdd: ((DashboardPageSectionUiState) -> Void)? = nil
    @Binding var draggingId: String?
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    private var isEditing: Bool { viewModel.pageState.isEditing }

    var body: some View {
        VStack(alignment: .leading, spacing: DashboardDesign.spaceS + 4) {
            header
            if section.widgets.isEmpty && !isEditing {
                if let emptyMessage {
                    Text(emptyMessage)
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                        .frame(maxWidth: .infinity, minHeight: 72, alignment: .leading)
                }
            } else {
                WidgetGrid {
                    ForEach(section.widgets, id: \.id) { widget in
                        let size = shownSize(widget.size)
                        Group {
                            if isEditing {
                                EditableWidget(widget: widget, size: size, sectionId: section.id, viewModel: viewModel, draggingId: $draggingId)
                            } else {
                                WidgetView(card: widget.card, size: size, viewModel: viewModel, roomName: widget.roomName, history: widget.history)
                                    .contextMenu { menu(for: widget) }
                            }
                        }
                        .widgetSize(size)
                    }
                    if isEditing, let onAdd {
                        addTile { onAdd(section) }
                            .widgetSize(shownSize(.small))
                    }
                }
                .animation(.snappy(duration: 0.25), value: section.widgets.map(\.id))
            }
        }
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("pageSection_\(section.id)")
    }

    @ViewBuilder private var header: some View {
        if section.title != nil || (section.bulkAction != nil && !isEditing) {
            HStack(alignment: .firstTextBaseline) {
                if let title = section.title {
                    Text(title).font(DashboardDesign.section)
                }
                Spacer(minLength: DashboardDesign.spaceS)
                if let action = section.bulkAction, !isEditing {
                    Button(action.label, systemImage: action.turnOn ? "power" : "lightbulb.slash") {
                        viewModel.runBulkAction(sectionId: section.id)
                    }
                    .font(.subheadline.weight(.semibold))
                    .buttonStyle(.bordered)
                    .buttonBorderShape(.capsule)
                    .disabled(!viewModel.pageState.isConnected)
                    .accessibilityIdentifier("bulkAction_\(section.id)")
                }
            }
        }
    }

    private func shownSize(_ size: WidgetSize) -> WidgetSize {
        dynamicTypeSize.isAccessibilitySize ? WidgetSpecs.shared.accessible(size: size) : size
    }

    /// The long-press menu: everyday layout changes without entering edit mode.
    @ViewBuilder private func menu(for widget: DashboardWidgetUiState) -> some View {
        if widget.supportedSizes.count > 1 {
            Picker(selection: Binding(
                get: { widget.size },
                set: { viewModel.setWidgetSize(sectionId: section.id, widgetId: widget.id, size: $0) }
            )) {
                ForEach(widget.supportedSizes, id: \.self) { size in
                    Text(size.displayName).tag(size)
                }
            } label: {
                Label("Size", systemImage: "arrow.up.left.and.arrow.down.right")
            }
            .pickerStyle(.menu)
        }
        if viewModel.pageState.route.kind != .home {
            Button(widget.isOnHome ? "Remove from Home" : "Show on Home", systemImage: widget.isOnHome ? "house.slash" : "house") {
                viewModel.setOnHome(entityId: widget.card.entityId, onHome: !widget.isOnHome)
            }
        }
        Button(removeTitle, systemImage: "minus.circle", role: .destructive) {
            viewModel.removeWidget(sectionId: section.id, widgetId: widget.id)
        }
        Divider()
        Button("Edit Page", systemImage: "square.grid.2x2") {
            viewModel.beginPageEditing()
        }
    }

    private var removeTitle: String {
        switch viewModel.pageState.route.kind {
        case .home: "Remove from Home"
        case .room, .category: "Hide on This Page"
        default: "Remove"
        }
    }

    private func addTile(action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Label("Add", systemImage: "plus")
                .font(.headline)
                .foregroundStyle(DashboardDesign.accent)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background {
                    RoundedRectangle(cornerRadius: 22, style: .continuous)
                        .strokeBorder(DashboardDesign.accent.opacity(0.5), style: StrokeStyle(lineWidth: 1.5, dash: [6, 5]))
                }
                .contentShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
        }
        .buttonStyle(.plain)
        .accessibilityLabel("Add devices")
        .accessibilityIdentifier("editAdd_\(section.id)")
    }
}
