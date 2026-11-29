package pl.onegeekypal.homepilot.dashboard

// Pure edits on a dashboard definition tree, shared by the dashboard ViewModel's draft mutations.

internal fun moveDraftItem(
    dashboard: DashboardDefinition,
    itemId: String,
    targetContainerId: String,
    beforeItemId: String?,
): DashboardDefinition {
    val item = dashboard.allItems().firstOrNull { it.id == itemId } ?: error("Card not found")
    val targetContainer =
        dashboard.allBlocks().firstOrNull { it.id == targetContainerId } ?: error("Container not found")
    val targetItems = targetContainer.items.filterNot { it.id == itemId }
    require(targetContainer.acceptsCards()) { "This block cannot contain cards" }
    beforeItemId?.let { targetId ->
        require(targetId != itemId) { "Card cannot be moved before itself" }
        require(targetItems.any { it.id == targetId }) { "Drop target not found" }
    }
    targetContainer.cardCapacity()?.let { capacity ->
        require(targetItems.size < capacity) { "${targetContainer.blockType.displayName()} is full" }
    }
    return dashboard.mapBlocks { container ->
        val remaining = container.items.filterNot { it.id == itemId }.toMutableList()
        if (container.id == targetContainerId) {
            val target = beforeItemId?.let { id -> remaining.indexOfFirst { it.id == id } } ?: remaining.size
            remaining.add(target.coerceAtLeast(0), item)
        }
        container.copy(items = normalizeItems(remaining))
    }
}

internal fun reorderBlocks(
    dashboard: DashboardDefinition,
    blockId: String,
    beforeBlockId: String?,
): DashboardDefinition {
    if (blockId == beforeBlockId) return dashboard
    require(dashboard.allBlocks().any { it.id == blockId }) { "Block not found" }
    val parentId = dashboard.directParentId(blockId)
    beforeBlockId?.let { targetId ->
        require(dashboard.directParentId(targetId) == parentId) { "Drop target must be in the same block list" }
    }
    return dashboard.updateSiblingBlocks(parentId) { siblings ->
        val ordered = siblings.toMutableList()
        val moving = ordered.firstOrNull { it.id == blockId } ?: error("Block not found")
        ordered.remove(moving)
        val target = beforeBlockId?.let { id -> ordered.indexOfFirst { it.id == id } } ?: ordered.size
        require(target >= 0) { "Drop target not found" }
        ordered.add(target, moving)
        ordered
    }
}

internal fun normalizeBlocks(dashboard: DashboardDefinition): DashboardDefinition {
    val ordered =
        dashboard.containers
            .map { it.id to it.rank }
            .sortedBy { it.second }
    val ranks = ordered.mapIndexed { index, item -> item.first to index * DASHBOARD_RANK_STEP }.toMap()
    return dashboard.copy(
        containers = dashboard.containers.map { it.copy(rank = ranks.getValue(it.id)) },
    )
}

internal fun normalizeItems(items: List<DashboardItem>): List<DashboardItem> =
    items.mapIndexed { index, item -> item.copy(rank = index * DASHBOARD_RANK_STEP) }

internal fun normalizeBlockList(blocks: List<DashboardContainerDefinition>): List<DashboardContainerDefinition> =
    blocks.mapIndexed { index, block -> block.copy(rank = index * DASHBOARD_RANK_STEP) }

internal fun DashboardDefinition.directParentId(blockId: String): String? =
    allBlocks().firstOrNull { parent -> parent.children.any { it.id == blockId } }?.id

internal fun requireEditableSiblingParent(
    dashboard: DashboardDefinition,
    parentId: String?,
) {
    if (parentId == null) return
    val parent = dashboard.allBlocks().firstOrNull { it.id == parentId } ?: error("Parent block not found")
    require(parent.blockType.isSection) {
        "Parent block cannot contain child blocks"
    }
}

internal fun DashboardDefinition.updateSiblingBlocks(
    parentId: String?,
    transform: (List<DashboardContainerDefinition>) -> List<DashboardContainerDefinition>,
): DashboardDefinition =
    if (parentId == null) {
        copy(containers = normalizeBlockList(transform(containers.sortedBy { it.rank })))
    } else {
        updateBlock(parentId) { parent ->
            require(parent.blockType.isSection) {
                "Parent block cannot contain child blocks"
            }
            parent.copy(children = normalizeBlockList(transform(parent.children.sortedBy { it.rank })))
        }
    }

internal fun DashboardDefinition.moveBlockToParent(
    blockId: String,
    destinationParentId: String?,
    beforeBlockId: String?,
): DashboardDefinition {
    val block = allBlocks().firstOrNull { it.id == blockId } ?: error("Block not found")
    val sourceParentId = directParentId(blockId)
    if (sourceParentId == destinationParentId && blockId == beforeBlockId) return this

    val destinationParent =
        destinationParentId?.let { id ->
            allBlocks().firstOrNull { it.id == id } ?: error("Destination block not found")
        }
    require(destinationParentId !in block.allBlocks().map { it.id }) {
        "A block cannot be moved into itself or a descendant"
    }
    when (destinationParent?.blockType) {
        null -> Unit

        DashboardBlockType.VerticalSection,
        DashboardBlockType.HorizontalSection,
        -> Unit

        else -> error("Destination block cannot contain child blocks")
    }
    beforeBlockId?.let { targetId ->
        require(targetId != blockId) { "Drop target cannot be moved block" }
        require(directParentId(targetId) == destinationParentId) { "Drop target is not in destination block list" }
    }

    val withoutSource = updateSiblingBlocks(sourceParentId) { siblings -> siblings.filterNot { it.id == blockId } }
    val updated =
        withoutSource.updateSiblingBlocks(destinationParentId) { siblings ->
            val target = beforeBlockId?.let { id -> siblings.indexOfFirst { it.id == id } } ?: siblings.size
            require(target >= 0) { "Drop target not found" }
            siblings.toMutableList().apply { add(target, block) }
        }
    updated.requireNoConflictingNestedSectionScroll()
    return updated
}

internal fun DashboardDefinition.requireNoConflictingNestedSectionScroll() {
    requireValidDynamicLayoutNesting()
    allBlocks().filter { it.blockType.isSection }.forEach { parent ->
        parent.children
            .filter { it.blockType.isSection }
            .forEach { child ->
                DashboardWindowClass.entries.forEach { windowClass ->
                    val parentFlow = parent.effectiveResponsiveLayout().resolved(windowClass).flow
                    val childFlow = child.effectiveResponsiveLayout().resolved(windowClass).flow
                    require(
                        parentFlow != DashboardLayoutFlow.HorizontalScroll ||
                            childFlow != DashboardLayoutFlow.HorizontalScroll,
                    ) { "Nested Sections cannot scroll horizontally at the same width" }
                }
            }
    }
}

internal fun duplicateLayout(block: DashboardContainerDefinition): DashboardContainerDefinition =
    block.copy(
        id = newDashboardId(),
        items = emptyList(),
        headerItems = block.effectiveHeaderItems().map { it.copy(id = newDashboardId()) },
        children = block.children.sortedBy { it.rank }.map(::duplicateLayout),
    )

internal fun DashboardDefinition.updateBlock(
    blockId: String,
    transform: (DashboardContainerDefinition) -> DashboardContainerDefinition,
): DashboardDefinition = copy(containers = updateBlocks(containers, blockId, transform))

internal fun DashboardDefinition.mapBlocks(
    transform: (DashboardContainerDefinition) -> DashboardContainerDefinition,
): DashboardDefinition = copy(containers = mapBlockTree(containers, transform))

internal fun updateBlocks(
    blocks: List<DashboardContainerDefinition>,
    blockId: String,
    transform: (DashboardContainerDefinition) -> DashboardContainerDefinition,
): List<DashboardContainerDefinition> =
    blocks.map { block ->
        when {
            block.id == blockId -> transform(block)
            block.children.isNotEmpty() -> block.copy(children = updateBlocks(block.children, blockId, transform))
            else -> block
        }
    }

internal fun mapBlockTree(
    blocks: List<DashboardContainerDefinition>,
    transform: (DashboardContainerDefinition) -> DashboardContainerDefinition,
): List<DashboardContainerDefinition> =
    blocks.map { block ->
        transform(block).let { updated ->
            updated.copy(children = mapBlockTree(updated.children, transform))
        }
    }
