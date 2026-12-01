import KMPObservableViewModelSwiftUI
import SwiftUI
import UniformTypeIdentifiers
import shared

/// A widget in jiggle mode, as on the iPhone home screen: ⊖ removes it, the size badge picks a
/// shape, and dragging it over another widget reorders the grid live.
struct EditableWidget: View {
    let widget: DashboardWidgetUiState
    let size: WidgetSize
    let sectionId: String
    @StateViewModel var viewModel: DashboardViewModel
    @Binding var draggingId: String?
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var wiggle = false

    var body: some View {
        WidgetView(card: widget.card, size: size, viewModel: viewModel, isInteractive: false, roomName: widget.roomName, history: widget.history)
            .allowsHitTesting(false)
            .opacity(draggingId == widget.id ? 0.35 : 1)
            .rotationEffect(.degrees(reduceMotion ? 0 : (wiggle ? 1.2 : -1.2)))
            .animation(
                reduceMotion ? nil : .easeInOut(duration: 0.13).repeatForever(autoreverses: true).delay(phaseDelay),
                value: wiggle
            )
            .overlay(alignment: .topLeading) { removeButton }
            .overlay(alignment: .bottomTrailing) { sizeBadge }
            .contentShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
            .onDrag {
                draggingId = widget.id
                return NSItemProvider(object: widget.id as NSString)
            }
            .onDrop(
                of: [UTType.text],
                delegate: WidgetReorderDelegate(
                    targetId: widget.id,
                    sectionId: sectionId,
                    viewModel: viewModel,
                    draggingId: $draggingId
                )
            )
            .onAppear { wiggle = true }
            .accessibilityElement(children: .contain)
            .accessibilityLabel("\(widget.card.semanticTitle), editing")
            .accessibilityActions {
                Button("Move earlier") { move(by: -1) }
                Button("Move later") { move(by: 1) }
            }
    }

    /// Neighbouring widgets start their wiggle at different points, so the page doesn't sway as one.
    private var phaseDelay: Double { Double(abs(widget.id.hashValue % 7)) * 0.02 }

    private var removeButton: some View {
        Button {
            viewModel.removeWidget(sectionId: sectionId, widgetId: widget.id)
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
        .accessibilityLabel("Remove \(widget.card.semanticTitle)")
        .accessibilityIdentifier("editRemove_\(widget.id)")
    }

    @ViewBuilder private var sizeBadge: some View {
        if widget.supportedSizes.count > 1 {
            Menu {
                Picker("Size", selection: Binding(
                    get: { widget.size },
                    set: { viewModel.setWidgetSize(sectionId: sectionId, widgetId: widget.id, size: $0) }
                )) {
                    ForEach(widget.supportedSizes, id: \.self) { size in
                        Text(size.displayName).tag(size)
                    }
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
            .accessibilityLabel("Size, \(widget.size.displayName)")
            .accessibilityIdentifier("editSize_\(widget.id)")
        }
    }

    private func move(by delta: Int) {
        guard let section = viewModel.pageState.sections.first(where: { $0.id == sectionId }),
              let index = section.widgets.firstIndex(where: { $0.id == widget.id }) else { return }
        viewModel.moveWidget(sectionId: sectionId, widgetId: widget.id, toIndex: Int32(max(0, index + delta)))
    }
}

/// Live reorder: as a dragged widget enters another, it takes that widget's place and the grid reflows.
private struct WidgetReorderDelegate: DropDelegate {
    let targetId: String
    let sectionId: String
    let viewModel: DashboardViewModel
    @Binding var draggingId: String?

    func dropEntered(info: DropInfo) {
        guard let draggingId, draggingId != targetId,
              let section = viewModel.pageState.sections.first(where: { $0.id == sectionId }),
              section.widgets.contains(where: { $0.id == draggingId }),
              let target = section.widgets.firstIndex(where: { $0.id == targetId }) else { return }
        withAnimation(.snappy(duration: 0.25)) {
            viewModel.moveWidget(sectionId: sectionId, widgetId: draggingId, toIndex: Int32(target))
        }
    }

    func dropUpdated(info: DropInfo) -> DropProposal? { DropProposal(operation: .move) }

    func performDrop(info: DropInfo) -> Bool {
        draggingId = nil
        return true
    }
}

extension WidgetSize {
    var displayName: String {
        switch self {
        case .mini: "Mini"
        case .small: "Small"
        case .wide: "Wide"
        case .large: "Large"
        default: "Hero"
        }
    }
}
