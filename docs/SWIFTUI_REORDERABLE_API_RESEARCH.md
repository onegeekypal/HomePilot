# SwiftUI Reorderable Elements: iOS 26 vs. iOS 27

Research date: 2026-10-03.

## Summary

iOS 27 adds SwiftUI's first native, general-purpose drag-to-reorder API. It supports `List`, stacks, grids, and custom layouts. iOS 26 has no equivalent iOS API: use `List` with `onMove`, or implement drag and drop manually for other layouts.

## iOS 26

- `List` reordering remains based on `ForEach.onMove(perform:)`, typically enabled by `EditButton` or `editMode`.
- No `reorderable()` or `reorderContainer(...)` API is available on iOS 26.
- For `VStack`, `LazyVStack`, `LazyVGrid`, or custom layouts, use a bespoke gesture/drag-drop implementation if reordering is required.
- WWDC25 added related multi-item drag APIs, including `dragContainer`, but Apple introduced them for macOS 26, not iOS 26. Do not use them as an iOS 26 reorder solution.

## iOS 27

### Single collection

Apply `reorderable()` to dynamic content, normally a `ForEach`. Apply `reorderContainer` to its enclosing `List`, stack, grid, or custom layout. SwiftUI manages drag gesture, drop targeting, gap animation, and reordering interaction. Application code updates owned data in the `move` closure.

```swift
LazyVGrid(columns: columns) {
    ForEach(items) { item in
        ItemView(item: item)
    }
    .reorderable()
}
.reorderContainer(for: Item.self) { difference in
    apply(difference: difference)
}
```

`reorderContainer` has overloads for `Identifiable` items and for a custom item-ID key path. Its `isEnabled` argument enables edit-mode-style gating.

### Sections and cross-collection moves

Use `reorderable(collectionID:)` on each `ForEach` when a container owns multiple collections, such as sections. Pair it with `reorderContainer(for:in:isEnabled:move:)`. The collection ID identifies destination collection, allowing moves within or between sections.

```swift
ForEach(section.items) { item in
    ItemView(item: item)
}
.reorderable(collectionID: section.id)

// On common enclosing container:
.reorderContainer(for: Item.self, in: Section.ID.self) { difference in
    apply(difference: difference)
}
```

### Data model contract

The callback receives `ReorderDifference<ItemID, CollectionID>`, not `IndexSet` plus integer destination. It provides:

- `sources`: moved item IDs, potentially multiple IDs.
- `destination`: target collection and position.
- Destination position: `.before(itemID)` or `.end`.

Persist ordering in view model or store. Do not rely on SwiftUI to mutate app data.

### Related drag-and-drop APIs

iOS 27 also adds `dragContainer`, `dragContainerSelection`, `dragConfiguration`, and `DropSession.reorderDestination`. Use these only when native reorder behavior needs customization: multi-item payloads, previews, external drops, or custom validation. A `reorderContainer` already supplies basic drag-source and drop-target behavior.

### Availability

Reorder modifiers are iOS 27+, iPadOS 27+, macOS 27+, watchOS 27+, and visionOS 27+. They are unavailable on tvOS. Guard adoption with `if #available(iOS 27, *)` if app supports earlier iOS versions.

## HomePurser prototype

The iOS deployment target is now 27.0. `DashboardStudioInspectorView` uses `ForEach.reorderable()` and `List.reorderContainer(for:itemID:isEnabled:move:)` for single-card reorder. Following a reported freeze on opening the inspector, native reordering is disabled until the user taps Reorder; this is a temporary safety gate pending runtime diagnosis. A separate typed drag handle moves cards to tree blocks. The block tree also shows collapsible card children, which can be dragged between blocks. On narrow screens, an in-hierarchy drawer keeps tree targets visible. Hovering an eligible tree block reveals before-card and end drop targets. Nested block reordering retains custom drop slots. Single-card moves return an action-specific result so rejected moves can show an alert.

The implementation compiles against the iOS 27.1 SDK. Handle-vs-row gesture precedence, hovered tree expansion, iPhone drawer drop behavior, and autoscroll still need manual simulator validation. Multi-card selection remains out of scope until native group reordering can be validated; if unsupported, leave selection mode out as planned.

## Sources

- [Apple: Reordering items in lists, stacks, grids, and custom layouts](https://developer.apple.com/documentation/swiftui/reordering-items-in-lists-stacks-grids-and-custom-layouts)
- [Apple: `DynamicViewContent.reorderable()`](https://developer.apple.com/documentation/swiftui/dynamicviewcontent/reorderable())
- [Apple: `DynamicViewContent.reorderable(collectionID:)`](https://developer.apple.com/documentation/swiftui/dynamicviewcontent/reorderable(collectionid:))
- [Apple: `View.reorderContainer(for:itemID:isEnabled:move:)`](https://developer.apple.com/documentation/swiftui/view/reordercontainer(for:itemid:isenabled:move:))
- [WWDC26: Code-along: Build powerful drag and drop in SwiftUI](https://developer.apple.com/videos/play/wwdc2026/271/)
- [WWDC25: What’s new in SwiftUI](https://developer.apple.com/videos/play/wwdc2025/256)
