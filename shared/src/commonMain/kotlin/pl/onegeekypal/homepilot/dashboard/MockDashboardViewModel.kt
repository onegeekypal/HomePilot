package pl.onegeekypal.homepilot.dashboard

import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import pl.onegeekypal.homepilot.homeassistant.HomeAssistantRepository
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow as KmpMutableStateFlow

class MockDashboardViewModel(
    private val sectionType: DashboardBlockType,
) : DashboardViewModel(
        homeAssistantRepository =
            HomeAssistantRepository(
                scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
                skipSessionRestore = true,
            ),
        dashboardRepository = DashboardRepository(CoroutineScope(SupervisorJob() + Dispatchers.Default), null),
    ) {
    constructor() : this(DashboardBlockType.VerticalSection)

    private val sectionLayout =
        DashboardResponsiveLayout(
            DashboardBreakpointLayout(
                flow =
                    if (sectionType ==
                        DashboardBlockType.HorizontalSection
                    ) {
                        DashboardLayoutFlow.Wrap
                    } else {
                        DashboardLayoutFlow.Stack
                    },
                itemsAcross = if (sectionType == DashboardBlockType.HorizontalSection) 2 else 1,
            ),
        )

    private fun fixedLayouts(spec: ContainerLayoutSpec) = ResponsiveContainerLayouts(spec, spec, spec)

    private val threeRowGridLayouts =
        fixedLayouts(
            ContainerLayoutSpec(
                columns = 3,
                flow = ContainerFlow.Wrap,
                cardSize = DashboardCardSize.Small,
                widthPolicy = ContainerWidthPolicy.Adaptive,
                reservedRows = 3,
            ),
        )

    private val largeFeatureLayouts =
        fixedLayouts(
            ContainerLayoutSpec(
                columns = 1,
                flow = ContainerFlow.Feature,
                cardSize = DashboardCardSize.Large,
                widthPolicy = ContainerWidthPolicy.Fill,
            ),
        )

    private val mockCards =
        listOf(
            DashboardCard(
                "light",
                "light.living_room",
                DashboardCardKind.Light,
                "Living Room",
                displayState = "on",
                variant = CardVariant.Brightness,
                isOn = true,
                percentage = 72,
            ),
            DashboardCard(
                "lock",
                "lock.front_door",
                DashboardCardKind.Lock,
                "Front Door",
                displayState = "locked",
                variant = CardVariant.Toggle,
                isOn = true,
            ),
            DashboardCard(
                "temperature",
                "sensor.temperature",
                DashboardCardKind.Sensor,
                "Temperature",
                displayState = "22.5",
                variant = CardVariant.Value,
                value = 22.5,
                unit = "°C",
            ),
            DashboardCard(
                "climate",
                "climate.bedroom",
                DashboardCardKind.Climate,
                "Bedroom",
                displayState = "heat",
                variant = CardVariant.Thermostat,
                value = 21.0,
                unit = "°C",
            ),
        )

    private val mockSectionChild =
        DashboardContainerUiState(
            id = "room-lights",
            title = "Room lights",
            rank = 0,
            layoutPreset = ContainerLayoutPreset.AdaptiveGrid,
            fragmentType = DashboardFragmentType.AtAGlance,
            responsiveLayouts = DashboardResponsiveResolver.resolve(ContainerLayoutPreset.AdaptiveGrid),
            cards = emptyList(),
            blockType = DashboardBlockType.CardGrid,
        )

    private val mockRootContainers =
        listOf(
            DashboardContainerUiState(
                id = "favorites",
                title = "Favorites",
                rank = 0,
                layoutPreset = ContainerLayoutPreset.AdaptiveGrid,
                fragmentType = DashboardFragmentType.AtAGlance,
                responsiveLayouts = threeRowGridLayouts,
                cards = mockCards.take(3),
                blockType = DashboardBlockType.CardGrid,
                gridRows = 3,
                gridColumns = 3,
            ),
            DashboardContainerUiState(
                id = "climate-controls",
                title = "Climate",
                rank = DASHBOARD_RANK_STEP,
                layoutPreset = ContainerLayoutPreset.ControlRow,
                fragmentType = DashboardFragmentType.QuickActions,
                responsiveLayouts = largeFeatureLayouts,
                cards = mockCards.drop(3),
                blockType = DashboardBlockType.FeatureCard,
                cardSize = DashboardCardSize.Large,
            ),
            DashboardContainerUiState(
                id = "rooms-section",
                title = "Rooms",
                rank = DASHBOARD_RANK_STEP * 2,
                layoutPreset = ContainerLayoutPreset.StatusList,
                fragmentType = DashboardFragmentType.Browse,
                responsiveLayouts =
                    DashboardResponsiveResolver.resolve(
                        DashboardContainerDefinition(
                            id = "rooms-section",
                            rank = 0,
                            blockType = sectionType,
                            responsiveLayout = sectionLayout,
                        ),
                    ),
                responsiveLayout = sectionLayout,
                cards = emptyList(),
                blockType = sectionType,
                isCollapsible = true,
                children = listOf(mockSectionChild),
            ),
        )

    private fun flatten(container: DashboardContainerUiState): List<DashboardContainerUiState> =
        listOf(container) + container.children.flatMap(::flatten)

    private fun blockState(container: DashboardContainerUiState): DashboardBlockUiState =
        DashboardBlockUiState(
            id = container.id,
            rank = container.rank,
            kind = DashboardBlockKind.Container,
            typeLabel = container.blockType.displayName(),
            container = container,
            blockType = container.blockType,
        )

    private fun DashboardUiState.withRootContainers(
        rootContainers: List<DashboardContainerUiState>,
    ): DashboardUiState {
        val orderedRoots = rootContainers.sortedBy(DashboardContainerUiState::rank)
        return copy(
            rootContainers = orderedRoots,
            allContainers = orderedRoots.flatMap(::flatten),
            blocks = orderedRoots.map(::blockState),
        )
    }

    private val mockState =
        KmpMutableStateFlow(
            viewModelScope,
            DashboardUiState(
                dashboards = listOf(DashboardSummary("home", "Home", 0, mockCards.size)),
                activeDashboardId = "home",
                cards = mockCards,
                isLoading = false,
                isConnected = true,
            ).withRootContainers(mockRootContainers),
        )
    private var editingOriginalRootContainers = mockState.value.rootContainers
    private var undoRootContainers: List<DashboardContainerUiState>? = null

    @NativeCoroutinesState
    override val uiState: StateFlow<DashboardUiState> = mockState.asStateFlow()

    @NativeCoroutinesState
    override val editorState: StateFlow<DashboardEditorState> =
        KmpMutableStateFlow(viewModelScope, DashboardEditorState()).asStateFlow()

    override fun beginEditing() {
        editingOriginalRootContainers = mockState.value.rootContainers
        undoRootContainers = null
        mockState.value = mockState.value.copy(isEditing = true)
    }

    override fun cancelEditing() {
        mockState.value =
            mockState.value
                .copy(
                    isEditing = false,
                    hasDraftChanges = false,
                    canUndo = false,
                ).withRootContainers(editingOriginalRootContainers)
        undoRootContainers = null
    }

    override fun undoEditingChange() {
        val previous = undoRootContainers ?: return
        mockState.value =
            mockState.value
                .copy(
                    canUndo = false,
                    hasDraftChanges = previous != editingOriginalRootContainers,
                ).withRootContainers(previous)
        undoRootContainers = null
    }

    override fun moveBlock(
        blockId: String,
        beforeBlockId: String?,
    ) {
        applyBlockMove(blockId, null, beforeBlockId)
    }

    override suspend fun moveBlockToParent(
        blockId: String,
        parentId: String?,
        beforeBlockId: String?,
    ) {
        applyBlockMove(blockId, parentId, beforeBlockId)
    }

    private fun applyBlockMove(
        blockId: String,
        parentId: String?,
        beforeBlockId: String?,
    ) {
        val roots = mockState.value.rootContainers
        val updated = roots.moveBlockToParent(blockId, parentId, beforeBlockId)
        if (updated == roots) return
        undoRootContainers = roots
        mockState.value =
            mockState.value
                .copy(
                    hasDraftChanges = updated != editingOriginalRootContainers,
                    canUndo = true,
                ).withRootContainers(updated)
    }

    override suspend fun saveEditing(): Boolean {
        editingOriginalRootContainers = mockState.value.rootContainers
        undoRootContainers = null
        mockState.value = mockState.value.copy(isEditing = false, hasDraftChanges = false, canUndo = false)
        return true
    }

    private fun List<DashboardContainerUiState>.moveBlockToParent(
        blockId: String,
        destinationParentId: String?,
        beforeBlockId: String?,
    ): List<DashboardContainerUiState> {
        val block = flatMap(::flatten).firstOrNull { it.id == blockId } ?: return this
        val sourceParentId = directParentId(blockId)
        if (sourceParentId == destinationParentId && blockId == beforeBlockId) return this

        val destination = destinationParentId?.let { id -> flatMap(::flatten).firstOrNull { it.id == id } }
        if (destinationParentId != null && destination == null) return this
        val destinationAcceptsBlock =
            destination == null ||
                destination.blockType.isSection
        if (!destinationAcceptsBlock || flatten(block).any { it.id == destinationParentId }) return this
        if (beforeBlockId != null && directParentId(beforeBlockId) != destinationParentId) return this

        val withoutSource = updateSiblings(sourceParentId) { siblings -> siblings.filterNot { it.id == blockId } }
        return withoutSource.updateSiblings(destinationParentId) { siblings ->
            val target = beforeBlockId?.let { id -> siblings.indexOfFirst { it.id == id } } ?: siblings.size
            if (target < 0) siblings else normalizeRanks(siblings.toMutableList().apply { add(target, block) })
        }
    }

    private fun List<DashboardContainerUiState>.directParentId(blockId: String): String? =
        flatMap(::flatten).firstOrNull { parent -> parent.children.any { it.id == blockId } }?.id

    private fun List<DashboardContainerUiState>.updateSiblings(
        parentId: String?,
        transform: (List<DashboardContainerUiState>) -> List<DashboardContainerUiState>,
    ): List<DashboardContainerUiState> =
        if (parentId == null) {
            normalizeRanks(transform(sortedBy(DashboardContainerUiState::rank)))
        } else {
            map { container ->
                when {
                    container.id == parentId -> {
                        container.copy(
                            children =
                                normalizeRanks(
                                    transform(container.children.sortedBy(DashboardContainerUiState::rank)),
                                ),
                        )
                    }

                    else -> {
                        container.copy(children = container.children.updateSiblings(parentId, transform))
                    }
                }
            }
        }

    private fun normalizeRanks(containers: List<DashboardContainerUiState>): List<DashboardContainerUiState> =
        containers.mapIndexed { index, container -> container.copy(rank = index * DASHBOARD_RANK_STEP) }
}
