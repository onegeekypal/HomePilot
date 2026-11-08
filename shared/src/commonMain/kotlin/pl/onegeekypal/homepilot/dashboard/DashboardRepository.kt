package pl.onegeekypal.homepilot.dashboard

import io.github.xxfast.kstore.KStore
import io.github.xxfast.kstore.file.storeOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.io.files.Path
import pl.onegeekypal.homepilot.store.files

internal class DashboardRepository(
    private val scope: CoroutineScope,
    private val store: KStore<DashboardStoreDocument>? =
        files?.let { storeOf(file = Path("$it/dashboard_definitions.json")) },
) {
    private val mutationMutex = Mutex()
    private val initialized = CompletableDeferred<Unit>()
    private val _document = MutableStateFlow(DashboardStoreDocument())
    val document: StateFlow<DashboardStoreDocument> = _document.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    init {
        scope.launch {
            try {
                store?.get()?.let { document ->
                    when {
                        document.schemaVersion == DASHBOARD_SCHEMA_VERSION -> {
                            val migrated = document.copy(migratedFromVersion = null)
                            _document.value = migrated
                            if (document.migratedFromVersion != null) store.update { migrated }
                        }

                        document.schemaVersion > DASHBOARD_SCHEMA_VERSION -> {
                            _error.value = "Dashboard data uses a newer schema and was left unchanged."
                        }

                        else -> {
                            _error.value = "Dashboard data uses an unsupported schema and was left unchanged."
                        }
                    }
                }
            } catch (error: CancellationException) {
                initialized.cancel(error)
                throw error
            } catch (error: Exception) {
                _error.value = "Dashboard data could not be loaded or migrated. Existing layouts were preserved."
            } finally {
                initialized.complete(Unit)
            }
            store?.updates?.collect { stored ->
                if (stored != null && stored.schemaVersion == DASHBOARD_SCHEMA_VERSION) {
                    val migrated = stored.copy(migratedFromVersion = null)
                    _document.value = migrated
                    if (stored.migratedFromVersion != null) store.update { migrated }
                }
            }
        }
    }

    fun observe(instanceId: String): Flow<InstanceDashboards?> = document.map { it.instances[instanceId] }

    suspend fun awaitReady() {
        initialized.await()
        check(_error.value == null) { _error.value ?: "Dashboard store unavailable" }
    }

    suspend fun ensureDefaultDashboard(instanceId: String) {
        mutate { document ->
            document.instances[instanceId]?.let { instance ->
                if (instance.dashboards.isNotEmpty()) {
                    val ordered = instance.dashboards.sortedBy { it.rank }
                    val activeId =
                        instance.activeDashboardId.takeIf { id -> ordered.any { it.id == id } }
                            ?: ordered.first().id
                    if (activeId == instance.activeDashboardId) return@mutate document
                    return@mutate document.copy(
                        instances = document.instances + (instanceId to instance.copy(activeDashboardId = activeId)),
                    )
                }
            }
            val dashboard = defaultDashboard()
            document.copy(
                instances = document.instances + (instanceId to InstanceDashboards(dashboard.id, listOf(dashboard))),
            )
        }
    }

    suspend fun selectDashboard(
        instanceId: String,
        dashboardId: String,
    ) = updateInstance(instanceId) { instance ->
        require(instance.dashboards.any { it.id == dashboardId }) { "Dashboard not found" }
        instance.copy(activeDashboardId = dashboardId)
    }

    suspend fun createDashboard(
        instanceId: String,
        name: String,
    ): String = createDashboard(instanceId, dashboardFromTemplate(DashboardTemplate.Blank, name))

    /** Insertion and selection are one persisted transaction; first creation has no incidental Home. */
    suspend fun createDashboard(
        instanceId: String,
        definition: DashboardDefinition,
        validateTarget: () -> Unit = {},
    ): String {
        val normalizedName = validateName(definition.name)
        mutate { document ->
            validateTarget()
            val instance = document.instances[instanceId] ?: InstanceDashboards("", emptyList())
            require(instance.dashboards.none { it.name.trim().equals(normalizedName, ignoreCase = true) }) {
                "Dashboard name already exists"
            }
            require(instance.dashboards.none { it.id == definition.id }) { "Dashboard was already added" }
            val dashboard =
                validateDraft(
                    normalizeBlocks(
                        definition.copy(
                            name = normalizedName,
                            rank = instance.dashboards.size * DASHBOARD_RANK_STEP,
                        ),
                    ),
                )
            document.copy(
                instances =
                    document.instances + (
                        instanceId to
                            instance.copy(
                                activeDashboardId = dashboard.id,
                                dashboards = normalizeDashboards(instance.dashboards + dashboard),
                            )
                    ),
            )
        }
        return definition.id
    }

    suspend fun renameDashboard(
        instanceId: String,
        dashboardId: String,
        name: String,
    ) {
        val normalizedName = validateName(name)
        updateInstance(instanceId) { instance ->
            require(
                instance.dashboards.none {
                    it.id != dashboardId && it.name.trim().equals(normalizedName, ignoreCase = true)
                },
            ) { "Dashboard name already exists" }
            instance.copy(
                dashboards =
                    instance.dashboards.map { dashboard ->
                        if (dashboard.id == dashboardId) {
                            dashboard.copy(name = normalizedName)
                        } else {
                            dashboard
                        }
                    },
            )
        }
    }

    suspend fun deleteDashboard(
        instanceId: String,
        dashboardId: String,
    ) = updateInstance(instanceId) { instance ->
        require(instance.dashboards.size > 1) { "At least one dashboard is required" }
        val ordered = instance.dashboards.sortedBy { it.rank }
        val index = ordered.indexOfFirst { it.id == dashboardId }
        require(index >= 0) { "Dashboard not found" }
        val remaining = ordered.filterNot { it.id == dashboardId }
        val activeId =
            if (instance.activeDashboardId == dashboardId) {
                remaining.getOrNull(index)?.id ?: remaining.last().id
            } else {
                instance.activeDashboardId
            }
        instance.copy(activeDashboardId = activeId, dashboards = normalizeDashboards(remaining))
    }

    suspend fun moveDashboard(
        instanceId: String,
        dashboardId: String,
        beforeDashboardId: String?,
    ) = updateInstance(instanceId) { instance ->
        require(instance.dashboards.any { it.id == dashboardId }) { "Dashboard not found" }
        require(beforeDashboardId == null || instance.dashboards.any { it.id == beforeDashboardId }) {
            "Destination dashboard not found"
        }
        if (beforeDashboardId == dashboardId) return@updateInstance instance
        instance.copy(
            dashboards = moveRanked(instance.dashboards, dashboardId, beforeDashboardId, DashboardDefinition::id),
        )
    }

    suspend fun createContainer(
        instanceId: String,
        dashboardId: String,
        title: String?,
        layoutPreset: ContainerLayoutPreset,
    ): String {
        val id = newDashboardId()
        updateDashboard(instanceId, dashboardId) { dashboard ->
            normalizeBlocks(
                dashboard.copy(
                    containers =
                        dashboard.containers +
                            DashboardContainerDefinition(
                                id = id,
                                title = normalizeContainerTitle(title),
                                rank =
                                    dashboard.allBlockRanks().maxOrNull()?.plus(DASHBOARD_RANK_STEP)
                                        ?: DASHBOARD_RANK_STEP,
                                layoutPreset = layoutPreset,
                            ),
                ),
            )
        }
        return id
    }

    suspend fun renameContainer(
        instanceId: String,
        dashboardId: String,
        containerId: String,
        title: String?,
    ) = updateContainer(instanceId, dashboardId, containerId) { it.copy(title = normalizeContainerTitle(title)) }

    suspend fun deleteContainer(
        instanceId: String,
        dashboardId: String,
        containerId: String,
    ) = updateDashboard(instanceId, dashboardId) { dashboard ->
        require(dashboard.containers.any { it.id == containerId }) { "Container not found" }
        normalizeBlocks(dashboard.copy(containers = dashboard.containers.filterNot { it.id == containerId }))
    }

    suspend fun moveContainer(
        instanceId: String,
        dashboardId: String,
        containerId: String,
        beforeContainerId: String?,
    ) = updateDashboard(instanceId, dashboardId) { dashboard ->
        moveBlock(dashboard, containerId, beforeContainerId)
    }

    suspend fun commitDashboardDraft(
        instanceId: String,
        dashboardId: String,
        original: DashboardDefinition,
        draft: DashboardDefinition,
    ) = updateInstance(instanceId) { instance ->
        val current = instance.dashboards.firstOrNull { it.id == dashboardId } ?: error("Dashboard not found")
        check(current == original) { "Dashboard changed while editing. Reload before saving." }
        require(draft.id == original.id && draft.name == original.name && draft.scope == original.scope) {
            "Draft cannot change dashboard identity"
        }
        val normalized = validateDraft(normalizeBlocks(draft.copy(rank = original.rank)))
        instance.copy(dashboards = instance.dashboards.map { if (it.id == dashboardId) normalized else it })
    }

    suspend fun updateContainerLayout(
        instanceId: String,
        dashboardId: String,
        containerId: String,
        layoutPreset: ContainerLayoutPreset,
    ) = updateContainer(instanceId, dashboardId, containerId) { it.copy(layoutPreset = layoutPreset) }

    suspend fun updateContainerFragment(
        instanceId: String,
        dashboardId: String,
        containerId: String,
        fragmentType: DashboardFragmentType,
    ) = updateContainer(instanceId, dashboardId, containerId) {
        it.copy(layoutPreset = fragmentType.canonicalLayoutPreset(), fragmentType = fragmentType)
    }

    suspend fun addEntity(
        instanceId: String,
        dashboardId: String,
        containerId: String,
        entityId: String,
        variant: CardVariant,
    ) = addCard(
        instanceId,
        dashboardId,
        containerId,
        DashboardCardContentDefinition.entity(entityId, variant),
    )

    suspend fun addCard(
        instanceId: String,
        dashboardId: String,
        containerId: String,
        content: DashboardCardContentDefinition,
    ) = updateDashboard(instanceId, dashboardId) { dashboard ->
        val target = dashboard.containers.firstOrNull { it.id == containerId } ?: error("Container not found")
        val entityContent = content.entity
        content.requireValidContent()
        target.fragmentType?.let { fragment ->
            entityContent?.let { entity ->
                require(
                    DashboardFragmentRules.supports(fragment, entity.entityId),
                ) { "Entity is not supported by ${fragment.name}" }
            }
            require(
                DashboardFragmentRules.allowsMore(fragment, target.items.size),
            ) { "Device Spotlight supports one device" }
        }
        dashboard.copy(
            containers =
                dashboard.containers.map { container ->
                    if (container.id == containerId) {
                        container.copy(
                            items =
                                container.items +
                                    DashboardItem(
                                        id = newDashboardId(),
                                        rank = container.items.size * DASHBOARD_RANK_STEP,
                                        content = content,
                                    ),
                        )
                    } else {
                        container
                    }
                },
        )
    }

    suspend fun removeItem(
        instanceId: String,
        dashboardId: String,
        itemId: String,
    ) = updateDashboard(instanceId, dashboardId) { dashboard ->
        require(dashboard.containers.any { container -> container.items.any { it.id == itemId } }) { "Card not found" }
        dashboard.copy(
            containers =
                dashboard.containers.map { container ->
                    container.copy(items = normalizeItems(container.items.filterNot { it.id == itemId }))
                },
        )
    }

    suspend fun moveItem(
        instanceId: String,
        dashboardId: String,
        itemId: String,
        targetContainerId: String,
        beforeItemId: String?,
    ) = updateDashboard(instanceId, dashboardId) { dashboard ->
        val item = dashboard.containers.flatMap { it.items }.firstOrNull { it.id == itemId } ?: error("Card not found")
        val targetContainer =
            dashboard.containers.firstOrNull { it.id == targetContainerId } ?: error("Container not found")
        targetContainer.fragmentType?.let { fragment ->
            item.entityContent?.let { entity ->
                require(
                    DashboardFragmentRules.supports(fragment, entity.entityId),
                ) { "Card is not supported by ${fragment.name}" }
            }
            require(
                DashboardFragmentRules.allowsMore(fragment, targetContainer.items.count { it.id != itemId }),
            ) { "Device Spotlight supports one device" }
        }
        var containers =
            dashboard.containers.map { container ->
                container.copy(items = normalizeItems(container.items.filterNot { it.id == itemId }))
            }
        containers =
            containers.map { container ->
                if (container.id == targetContainerId) {
                    val ordered = container.items.toMutableList()
                    val targetIndex = beforeItemId?.let { id -> ordered.indexOfFirst { it.id == id } } ?: ordered.size
                    ordered.add(targetIndex.coerceAtLeast(0), item)
                    container.copy(items = normalizeItems(ordered))
                } else {
                    container
                }
            }
        dashboard.copy(containers = containers)
    }

    suspend fun changeVariant(
        instanceId: String,
        dashboardId: String,
        itemId: String,
        variant: CardVariant,
    ) = updateItem(instanceId, dashboardId, itemId) { it.withEntityVariant(variant) }

    suspend fun updateOptions(
        instanceId: String,
        dashboardId: String,
        itemId: String,
        options: CardOptions,
    ) = updateItem(instanceId, dashboardId, itemId) { it.withEntityOptions(options) }

    private suspend fun updateItem(
        instanceId: String,
        dashboardId: String,
        itemId: String,
        transform: (DashboardItem) -> DashboardItem,
    ) = updateDashboard(instanceId, dashboardId) { dashboard ->
        require(dashboard.containers.any { container -> container.items.any { it.id == itemId } }) { "Card not found" }
        dashboard.copy(
            containers =
                dashboard.containers.map { container ->
                    container.copy(items = container.items.map { if (it.id == itemId) transform(it) else it })
                },
        )
    }

    private suspend fun updateContainer(
        instanceId: String,
        dashboardId: String,
        containerId: String,
        transform: (DashboardContainerDefinition) -> DashboardContainerDefinition,
    ) = updateDashboard(instanceId, dashboardId) { dashboard ->
        require(dashboard.containers.any { it.id == containerId }) { "Container not found" }
        dashboard.copy(
            containers = dashboard.containers.map { if (it.id == containerId) transform(it) else it },
        )
    }

    private suspend fun updateDashboard(
        instanceId: String,
        dashboardId: String,
        transform: (DashboardDefinition) -> DashboardDefinition,
    ) = updateInstance(instanceId) { instance ->
        require(instance.dashboards.any { it.id == dashboardId }) { "Dashboard not found" }
        instance.copy(dashboards = instance.dashboards.map { if (it.id == dashboardId) transform(it) else it })
    }

    private suspend fun updateInstance(
        instanceId: String,
        transform: (InstanceDashboards) -> InstanceDashboards,
    ) = mutate { document ->
        val instance =
            document.instances[instanceId] ?: run {
                val dashboard = defaultDashboard()
                InstanceDashboards(dashboard.id, listOf(dashboard))
            }
        document.copy(instances = document.instances + (instanceId to transform(instance)))
    }

    private suspend fun mutate(transform: (DashboardStoreDocument) -> DashboardStoreDocument) {
        awaitReady()
        mutationMutex.withLock {
            check(_error.value == null) { _error.value ?: "Dashboard store unavailable" }
            if (store == null) {
                _document.value = transform(_document.value)
                return
            }
            store.update { current ->
                val document = current ?: DashboardStoreDocument()
                check(document.schemaVersion == DASHBOARD_SCHEMA_VERSION) {
                    "Dashboard data uses a newer schema and was left unchanged."
                }
                transform(document.copy(migratedFromVersion = null))
            }
            store.get()?.let { _document.value = it.copy(migratedFromVersion = null) }
        }
    }

    private fun normalizeDashboards(dashboards: List<DashboardDefinition>): List<DashboardDefinition> =
        dashboards.mapIndexed { index, dashboard -> dashboard.copy(rank = index * DASHBOARD_RANK_STEP) }

    private fun normalizeContainers(
        containers: List<DashboardContainerDefinition>,
    ): List<DashboardContainerDefinition> =
        containers.mapIndexed { index, container -> container.copy(rank = index * DASHBOARD_RANK_STEP) }

    private fun normalizeBlocks(dashboard: DashboardDefinition): DashboardDefinition =
        dashboard.copy(containers = normalizeBlockTree(dashboard.containers))

    private fun normalizeBlockTree(blocks: List<DashboardContainerDefinition>): List<DashboardContainerDefinition> {
        val ordered = blocks.map { BlockRank(it.id, it.rank) }.sortedBy(BlockRank::rank)
        val ranks = ordered.mapIndexed { index, block -> block.id to index * DASHBOARD_RANK_STEP }.toMap()
        return blocks.map { block ->
            val normalized =
                block.copy(
                    rank = ranks.getValue(block.id),
                    children = normalizeBlockTree(block.children),
                )
            normalized.migrateLegacyBlockGroup().canonicalSectionIdentity()
        }
    }

    private fun moveBlock(
        dashboard: DashboardDefinition,
        blockId: String,
        beforeBlockId: String?,
    ): DashboardDefinition {
        if (blockId == beforeBlockId) return dashboard
        val ordered =
            dashboard.containers
                .map { BlockRank(it.id, it.rank) }
                .sortedBy(BlockRank::rank)
                .toMutableList()
        val moving = ordered.firstOrNull { it.id == blockId } ?: return dashboard
        ordered.remove(moving)
        val target = beforeBlockId?.let { id -> ordered.indexOfFirst { it.id == id } } ?: ordered.size
        ordered.add(target.coerceAtLeast(0), moving)
        val ranks = ordered.mapIndexed { index, block -> block.id to index * DASHBOARD_RANK_STEP }.toMap()
        return dashboard.copy(
            containers = dashboard.containers.map { it.copy(rank = ranks.getValue(it.id)) },
        )
    }

    private fun validateDraft(dashboard: DashboardDefinition): DashboardDefinition {
        dashboard.overviewPreferences.requireValid()
        val blocks = dashboard.allBlocks()
        val ids = blocks.map { it.id }
        require(ids.size == ids.distinct().size) { "Dashboard block IDs must be unique" }
        blocks.forEach { container ->
            container.requireValidOverviewContent()
            container.dynamicDefinition?.let { definition ->
                definition.requireValid()
                require(
                    container.blockType == DashboardBlockType.CardCollection && container.items.isEmpty() &&
                        container.children.isEmpty(),
                ) {
                    "Dynamic blocks contain generated cards only"
                }
            }
            require(
                container.gridRows in 1..3 && container.gridColumns in 1..3,
            ) { "Grid rows and columns must be between 1 and 3" }
            require(container.visibleRows in 1..3) { "Visible rows must be between 1 and 3" }
            container.requireValidResponsiveLayout()
            when (container.blockType) {
                DashboardBlockType.Heading -> {
                    require(
                        container.items.isEmpty() && container.children.isEmpty(),
                    ) { "Heading cannot contain cards or blocks" }
                }

                DashboardBlockType.CardGrid -> {
                    require(container.children.isEmpty()) { "Card Grid cannot contain blocks" }
                    container.gridCapacity?.let { require(it in 1..9) { "Card Grid capacity must be between 1 and 9" } }
                }

                DashboardBlockType.CardCollection -> {
                    require(container.children.isEmpty()) { "Card Collection cannot contain blocks" }
                }

                DashboardBlockType.FeatureCard -> {
                    require(container.children.isEmpty()) { "Feature Card cannot contain blocks" }
                }

                DashboardBlockType.BlockGroup -> {
                    error("Block Group must be migrated to Section before validation")
                }

                DashboardBlockType.VerticalSection,
                DashboardBlockType.HorizontalSection,
                DashboardBlockType.CollapsibleHeaderSection,
                -> {
                    require(container.items.isEmpty()) { "Section cannot contain cards directly" }
                }
            }
            container.cardCapacity()?.let { capacity ->
                require(container.items.size <= capacity) { "${container.blockType.displayName()} is full" }
            }
            container.items.forEach { item ->
                requireNotNull(item.canonicalizedContent().content) { "Card content is missing" }.requireValidContent()
            }
            require(
                !container.isCollapsible || container.blockType != DashboardBlockType.Heading,
            ) { "Heading cannot collapse" }
            require(
                !container.isCollapsible || !container.title.isNullOrBlank(),
            ) { "A collapsible block needs a title" }
            val headerItems = container.effectiveHeaderItems()
            require(headerItems.size <= DASHBOARD_HEADER_ITEM_LIMIT) {
                "A block supports at most $DASHBOARD_HEADER_ITEM_LIMIT header items"
            }
            require(headerItems.map(DashboardHeaderItem::id).distinct().size == headerItems.size) {
                "Header item IDs must be unique"
            }
            headerItems.forEach { item ->
                require(item.entityId.isNotBlank()) { "Header item entity is required" }
                when (item.kind) {
                    DashboardHeaderItemKind.Status -> {
                        require(item.action == null) { "Status items cannot perform actions" }
                    }

                    DashboardHeaderItemKind.Action -> {
                        val action = requireNotNull(item.action) { "Action items require an action" }
                        require(
                            action.supports(item.entityId.substringBefore('.')),
                        ) { "Header action is not supported by this entity" }
                    }
                }
            }
        }
        dashboard.requireNoConflictingNestedSectionScroll()
        dashboard.requireValidDynamicLayoutNesting()
        // Legacy fragment validation stays for data written before schema v5.
        blocks.filter { it.fragmentType != null }.forEach { container ->
            val fragment = container.effectiveFragmentType()
            require(
                container.items.all { item ->
                    item.entityContent?.let { DashboardFragmentRules.supports(fragment, it.entityId) } ?: true
                },
            ) {
                "${fragment.name} contains an incompatible entity"
            }
            require(DashboardFragmentRules.allowsMore(fragment, container.items.size)) {
                "Device Spotlight supports one device"
            }
        }
        return dashboard
    }

    private fun DashboardContainerDefinition.migrateLegacyBlockGroup(): DashboardContainerDefinition {
        if (blockType != DashboardBlockType.BlockGroup) return this
        val childCount = children.size
        return copy(
            blockType = DashboardBlockType.CollapsibleHeaderSection,
            sectionAxis = DashboardSectionAxis.Horizontal,
            sectionHorizontalMode =
                if (childCount in
                    1..3
                ) {
                    DashboardSectionHorizontalMode.Fixed
                } else {
                    DashboardSectionHorizontalMode.Scroll
                },
            sectionFixedBlockCount = childCount.coerceIn(1, 3),
            sectionNarrowLayout = DashboardSectionNarrowLayout.Stack,
            responsiveLayout =
                DashboardResponsiveLayout(
                    phone = DashboardBreakpointLayout(DashboardLayoutFlow.Stack),
                    smallTablet =
                        DashboardBreakpointOverride(
                            flow = DashboardLayoutFlow.Wrap,
                            itemsAcross = childCount.coerceIn(1, 4),
                        ),
                ),
        )
    }

    private fun DashboardDefinition.requireNoConflictingNestedSectionScroll() {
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

    private fun DashboardDefinition.allBlockRanks(): List<Long> = containers.map { it.rank }

    private fun DashboardFragmentType.canonicalLayoutPreset(): ContainerLayoutPreset =
        when (this) {
            DashboardFragmentType.QuickActions -> ContainerLayoutPreset.ControlRow
            DashboardFragmentType.AtAGlance -> ContainerLayoutPreset.AdaptiveGrid
            DashboardFragmentType.DeviceSpotlight -> ContainerLayoutPreset.FeaturePanel
            DashboardFragmentType.Metrics -> ContainerLayoutPreset.StatusList
            DashboardFragmentType.Browse -> ContainerLayoutPreset.HorizontalStrip
        }

    private data class BlockRank(
        val id: String,
        val rank: Long,
    )

    private fun normalizeItems(items: List<DashboardItem>): List<DashboardItem> =
        items.mapIndexed { index, item -> item.copy(rank = index * DASHBOARD_RANK_STEP) }

    private fun <T> moveRanked(
        items: List<T>,
        id: String,
        beforeId: String?,
        idOf: (T) -> String,
    ): List<T> {
        val ordered =
            items
                .sortedBy {
                    when (it) {
                        is DashboardDefinition -> it.rank
                        is DashboardContainerDefinition -> it.rank
                        else -> 0L
                    }
                }.toMutableList()
        val moving = ordered.firstOrNull { idOf(it) == id } ?: return items
        ordered.remove(moving)
        val target = beforeId?.let { before -> ordered.indexOfFirst { idOf(it) == before } } ?: ordered.size
        ordered.add(target.coerceAtLeast(0), moving)
        @Suppress("UNCHECKED_CAST")
        return when (moving) {
            is DashboardDefinition -> {
                normalizeDashboards(ordered as List<DashboardDefinition>) as List<T>
            }

            is DashboardContainerDefinition -> {
                normalizeContainers(ordered as List<DashboardContainerDefinition>) as List<T>
            }

            else -> {
                ordered
            }
        }
    }

    private fun validateName(name: String): String {
        val normalized = name.trim()
        require(normalized.length in 1..50) { "Dashboard name must contain 1 to 50 characters" }
        return normalized
    }

    private fun normalizeContainerTitle(title: String?): String? =
        title?.trim()?.takeIf(String::isNotEmpty)?.also {
            require(it.length <= 50) { "Container title must contain at most 50 characters" }
        }

    private fun defaultDashboard(): DashboardDefinition = dashboardFromTemplate(DashboardTemplate.HomeOverview, "Home")
}
