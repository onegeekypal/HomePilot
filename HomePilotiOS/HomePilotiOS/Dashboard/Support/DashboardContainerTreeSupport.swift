import shared

extension DashboardContainerUiState {
    func containsBlock(_ id: String) -> Bool {
        self.id == id || children.contains { $0.containsBlock(id) }
    }

    func containsDescendantBlock(_ id: String) -> Bool {
        children.contains { $0.id == id || $0.containsDescendantBlock(id) }
    }
}
