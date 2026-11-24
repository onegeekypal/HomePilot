package pl.onegeekypal.homepilot.dashboard

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import pl.onegeekypal.homepilot.connection.ConnectionId
import pl.onegeekypal.homepilot.homeassistant.ActiveConnectionOwner
import pl.onegeekypal.homepilot.homeassistant.HomeAssistantRepository
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelEditTest {
    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun sectionIdentitiesKeepDefaultsAndEveryResponsiveOptionThroughEditingAndSave() =
        runTest {
            for (type in listOf(DashboardBlockType.VerticalSection, DashboardBlockType.HorizontalSection)) {
                val fixture = fixture()
                fixture.viewModel.beginEditing()
                val sectionId = fixture.viewModel.createDashboardBlock(type)
                val gridId =
                    requireNotNull(fixture.viewModel.createSectionBlock(sectionId, DashboardBlockType.CardGrid))
                fixture.viewModel.updateGridCapacity(gridId, 9)
                fixture.viewModel.renameContainer(sectionId, "Rooms")
                fixture.viewModel.updateBlockCollapsible(sectionId, true)
                val headers =
                    listOf(DashboardHeaderItem("status", "sensor.temperature", DashboardHeaderItemKind.Status))
                fixture.viewModel.updateHeaderItems(sectionId, headers)
                runCurrent()

                fun section() =
                    fixture.viewModel.uiState.value.allContainers
                        .first { it.id == sectionId }
                val initial = section().responsiveLayout.phone
                assertEquals(type, section().blockType)
                assertEquals(
                    if (type ==
                        DashboardBlockType.VerticalSection
                    ) {
                        DashboardLayoutFlow.Stack
                    } else {
                        DashboardLayoutFlow.Wrap
                    },
                    initial.flow,
                )
                assertEquals(if (type == DashboardBlockType.VerticalSection) 1 else 2, initial.itemsAcross)

                for (flow in listOf(
                    DashboardLayoutFlow.Stack,
                    DashboardLayoutFlow.Wrap,
                    DashboardLayoutFlow.HorizontalScroll,
                )) {
                    assertTrue(
                        fixture.viewModel.updateBreakpointLayout(sectionId, DashboardWindowClass.Narrow, flow, 2),
                    )
                    runCurrent()
                    assertEquals(type, section().blockType)
                    assertEquals(flow, section().responsiveLayout.resolved(DashboardWindowClass.Wide).flow)
                }
                assertTrue(
                    fixture.viewModel.updateBreakpointLayout(
                        sectionId,
                        DashboardWindowClass.Regular,
                        DashboardLayoutFlow.Wrap,
                        4,
                    ),
                )
                assertTrue(fixture.viewModel.updateBreakpointLayout(sectionId, DashboardWindowClass.Wide, null, 6))
                runCurrent()
                assertEquals(
                    DashboardBreakpointLayout(DashboardLayoutFlow.Wrap, 6),
                    section().responsiveLayout.resolved(DashboardWindowClass.Wide),
                )
                assertTrue(fixture.viewModel.resetBreakpointLayoutOverride(sectionId, DashboardWindowClass.Wide))
                runCurrent()
                assertEquals(4, section().responsiveLayout.resolved(DashboardWindowClass.Wide).itemsAcross)
                fixture.viewModel.undoEditingChange()
                runCurrent()
                assertEquals(6, section().responsiveLayout.resolved(DashboardWindowClass.Wide).itemsAcross)
                val validLayout = section().responsiveLayout
                assertFalse(
                    fixture.viewModel.updateBreakpointLayout(
                        sectionId,
                        DashboardWindowClass.Wide,
                        DashboardLayoutFlow.VerticalScroll,
                        1,
                    ),
                )
                assertFalse(
                    fixture.viewModel.updateBreakpointLayout(
                        sectionId,
                        DashboardWindowClass.Wide,
                        DashboardLayoutFlow.Wrap,
                        7,
                    ),
                )
                runCurrent()
                assertEquals(validLayout, section().responsiveLayout)

                assertTrue(fixture.viewModel.saveEditing())
                val saved =
                    fixture.repository
                        .activeDashboard(fixture.instanceId)
                        .containers
                        .single()
                assertEquals(type, saved.blockType)
                assertEquals(headers, saved.headerItems)
                assertTrue(saved.isCollapsible)
                assertEquals(9, saved.children.single().gridCapacity)
                fixture.viewModel.setBlockCollapsed(sectionId, true)
                assertTrue(fixture.viewModel.isBlockCollapsed(sectionId))

                fixture.viewModel.beginEditing()
                fixture.viewModel.updateBreakpointLayout(
                    sectionId,
                    DashboardWindowClass.Narrow,
                    DashboardLayoutFlow.Stack,
                    1,
                )
                fixture.viewModel.reloadEditing()
                runCurrent()
                assertEquals(saved.responsiveLayout, section().responsiveLayout)
                fixture.viewModel.updateBreakpointLayout(
                    sectionId,
                    DashboardWindowClass.Narrow,
                    DashboardLayoutFlow.Wrap,
                    2,
                )
                fixture.viewModel.cancelEditing()
                runCurrent()
                assertEquals(
                    saved,
                    fixture.repository
                        .activeDashboard(fixture.instanceId)
                        .containers
                        .single(),
                )
                assertEquals(type, section().blockType)
                assertTrue(fixture.viewModel.isBlockCollapsed(sectionId))
            }
        }

    @Test
    fun verticalCollectionCreationNormalizesColumnsAndCanSave() =
        runTest {
            val fixture = fixture()
            fixture.viewModel.beginEditing()
            for (columns in 1..3) {
                fixture.viewModel.createCardCollection(
                    null,
                    DashboardCollectionFlow.VerticalScroll,
                    DashboardCardSize.Small,
                    columns,
                    2,
                )
            }
            assertTrue(fixture.viewModel.saveEditing())
            val collections = fixture.repository.activeDashboard(fixture.instanceId).containers
            assertEquals(3, collections.size)
            collections.forEach { collection ->
                collection.requireValidResponsiveLayout()
                DashboardWindowClass.entries.forEach { window ->
                    assertEquals(1, collection.effectiveResponsiveLayout().resolved(window).itemsAcross)
                }
            }
        }

    @Test
    fun containerDraftChangesStayIsolatedAndUndoCancelRestorePersistedDashboard() =
        runTest {
            val fixture = fixture()
            val original = fixture.repository.activeDashboard(fixture.instanceId)

            fixture.viewModel.beginEditing()
            val draftId = fixture.viewModel.createContainer("Draft", ContainerLayoutPreset.AdaptiveGrid)
            runCurrent()

            assertTrue(
                fixture.viewModel.uiState.value.blocks
                    .any { it.id == draftId },
            )
            assertTrue(
                fixture.repository
                    .activeDashboard(fixture.instanceId)
                    .containers
                    .isEmpty(),
            )
            assertTrue(fixture.viewModel.uiState.value.hasDraftChanges)
            assertTrue(fixture.viewModel.uiState.value.canUndo)

            fixture.viewModel.undoEditingChange()
            runCurrent()
            assertTrue(
                fixture.viewModel.uiState.value.blocks
                    .isEmpty(),
            )

            fixture.viewModel.createContainer("Discard me", ContainerLayoutPreset.StatusList)
            fixture.viewModel.cancelEditing()
            runCurrent()
            assertFalse(fixture.viewModel.uiState.value.isEditing)
            assertEquals(original, fixture.repository.activeDashboard(fixture.instanceId))
        }

    @Test
    fun editApisCannotPersistOutsideEditSession() =
        runTest {
            val fixture = fixture()
            val original = fixture.repository.activeDashboard(fixture.instanceId)

            val duplicateId = fixture.viewModel.duplicateContainerLayout("missing")
            runCurrent()

            assertEquals("", duplicateId)
            assertEquals(original, fixture.repository.activeDashboard(fixture.instanceId))
            assertTrue(
                fixture.viewModel.editorState.value.error
                    ?.contains("not being edited") == true,
            )
        }

    @Test
    fun saveIsSingleFlightAndLocksCancelAndDraftMutations() =
        runTest {
            val started = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            var commits = 0
            val fixture =
                fixture { _, _, _, _ ->
                    commits += 1
                    started.complete(Unit)
                    release.await()
                }
            fixture.viewModel.beginEditing()
            fixture.viewModel.createContainer("Saved once", ContainerLayoutPreset.AdaptiveGrid)

            val first = async { fixture.viewModel.saveEditing() }
            started.await()
            runCurrent()
            assertTrue(fixture.viewModel.uiState.value.isSaving)

            fixture.viewModel.cancelEditing()
            val blockCount = fixture.viewModel.uiState.value.blocks.size
            fixture.viewModel.createContainer("Late change", ContainerLayoutPreset.StatusList)
            runCurrent()
            assertTrue(fixture.viewModel.uiState.value.isEditing)
            assertEquals(blockCount, fixture.viewModel.uiState.value.blocks.size)

            val second = async { fixture.viewModel.saveEditing() }
            release.complete(Unit)
            assertTrue(first.await())
            assertTrue(second.await())
            runCurrent()

            assertEquals(1, commits)
            assertFalse(fixture.viewModel.uiState.value.isEditing)
            assertFalse(fixture.viewModel.uiState.value.isSaving)
        }

    @Test
    fun failedSaveKeepsDraftAndUsesDedicatedSaveError() =
        runTest {
            val fixture =
                fixture { _, _, _, _ ->
                    error("Dashboard changed while editing. Reload before saving.")
                }
            fixture.viewModel.beginEditing()
            val draftId = fixture.viewModel.createContainer("Conflicting draft", ContainerLayoutPreset.AdaptiveGrid)

            assertFalse(fixture.viewModel.saveEditing())
            runCurrent()

            assertTrue(fixture.viewModel.uiState.value.isEditing)
            assertTrue(
                fixture.viewModel.uiState.value.blocks
                    .any { it.id == draftId },
            )
            assertTrue(
                fixture.viewModel.editorState.value.saveError
                    ?.contains("Reload") == true,
            )
            assertEquals(null, fixture.viewModel.editorState.value.error)

            fixture.viewModel.reloadEditing()
            runCurrent()
            assertFalse(fixture.viewModel.uiState.value.hasDraftChanges)
            assertEquals(null, fixture.viewModel.editorState.value.saveError)
        }

    @Test
    fun activeInstanceChangeDiscardsStaleSessionWithNotice() =
        runTest {
            val fixture = fixture()
            fixture.viewModel.beginEditing()
            fixture.viewModel.createContainer("Unsaved", ContainerLayoutPreset.AdaptiveGrid)

            fixture.activeInstanceId.value = "second"
            runCurrent()

            assertFalse(fixture.viewModel.uiState.value.isEditing)
            assertNotNull(fixture.viewModel.editorState.value.sessionNotice)
        }

    @Test
    fun blocksCanMoveToFirstMiddleAndLast() =
        runTest {
            val fixture = fixture()
            fixture.viewModel.beginEditing()
            val first = fixture.viewModel.createContainer("First", ContainerLayoutPreset.AdaptiveGrid)
            val second = fixture.viewModel.createContainer("Second", ContainerLayoutPreset.HorizontalStrip)
            val third = fixture.viewModel.createContainer("Third", ContainerLayoutPreset.StatusList)
            runCurrent()

            fixture.viewModel.moveBlock(
                third,
                fixture.viewModel.uiState.value.blocks
                    .first()
                    .id,
            )
            runCurrent()
            assertEquals(
                third,
                fixture.viewModel.uiState.value.blocks
                    .first()
                    .id,
            )

            fixture.viewModel.moveBlock(third, second)
            runCurrent()
            val middleIds =
                fixture.viewModel.uiState.value.blocks
                    .map { it.id }
            assertEquals(middleIds.indexOf(second) - 1, middleIds.indexOf(third))

            fixture.viewModel.moveBlock(third, null)
            runCurrent()
            assertEquals(
                third,
                fixture.viewModel.uiState.value.blocks
                    .last()
                    .id,
            )

            assertTrue(
                first in
                    fixture.viewModel.uiState.value.blocks
                        .map { it.id },
            )

            fixture.viewModel.undoEditingChange()
            runCurrent()
            assertEquals(
                second,
                fixture.viewModel.uiState.value.blocks
                    .last()
                    .id,
            )
        }

    @Test
    fun duplicateCopiesLayoutBesideSourceWithoutCardsAndUndoRemovesIt() =
        runTest {
            val fixture = fixture()
            fixture.viewModel.beginEditing()
            val sourceId = fixture.viewModel.createContainer("Lights", ContainerLayoutPreset.HorizontalStrip)
            runCurrent()

            val duplicateId = fixture.viewModel.duplicateContainerLayout(sourceId)
            runCurrent()

            assertNotEquals(sourceId, duplicateId)
            val blocks = fixture.viewModel.uiState.value.blocks
            assertEquals(blocks.indexOfFirst { it.id == sourceId } + 1, blocks.indexOfFirst { it.id == duplicateId })
            val source =
                fixture.viewModel.uiState.value.allContainers
                    .first { it.id == sourceId }
            val duplicate =
                fixture.viewModel.uiState.value.allContainers
                    .first { it.id == duplicateId }
            assertEquals(source.title, duplicate.title)
            assertEquals(source.layoutPreset, duplicate.layoutPreset)
            assertTrue(duplicate.cards.isEmpty())

            fixture.viewModel.undoEditingChange()
            runCurrent()
            assertFalse(
                fixture.viewModel.uiState.value.blocks
                    .any { it.id == duplicateId },
            )
        }

    @Test
    fun removeIsOneUndoableDraftChange() =
        runTest {
            val fixture = fixture()
            fixture.viewModel.beginEditing()
            val containerId = fixture.viewModel.createContainer("Temporary", ContainerLayoutPreset.StatusList)
            runCurrent()

            fixture.viewModel.deleteContainer(containerId)
            runCurrent()
            assertFalse(
                fixture.viewModel.uiState.value.blocks
                    .any { it.id == containerId },
            )

            fixture.viewModel.undoEditingChange()
            runCurrent()
            assertTrue(
                fixture.viewModel.uiState.value.blocks
                    .any { it.id == containerId },
            )
        }

    @Test
    fun sectionCreatesReordersMovesAndRemovesChildrenWithUndo() =
        runTest {
            for (sectionType in listOf(DashboardBlockType.VerticalSection, DashboardBlockType.HorizontalSection)) {
                val fixture = fixture()
                fixture.viewModel.beginEditing()
                val sectionId = fixture.viewModel.createDashboardBlock(sectionType)
                val headingId =
                    requireNotNull(fixture.viewModel.createSectionBlock(sectionId, DashboardBlockType.Heading))
                val gridId = fixture.viewModel.createDashboardBlock(DashboardBlockType.CardGrid)
                runCurrent()

                val created =
                    fixture.viewModel.uiState.value.allContainers
                        .first { it.id == sectionId }
                assertEquals(null, created.title)
                assertFalse(created.isCollapsible)
                assertEquals(listOf(headingId), created.children.map { it.id })

                fixture.viewModel.moveBlockIntoSection(gridId, sectionId)
                runCurrent()
                assertEquals(
                    listOf(headingId, gridId),
                    fixture.viewModel.uiState.value.allContainers
                        .first { it.id == sectionId }
                        .children
                        .map { it.id },
                )
                assertFalse(
                    fixture.viewModel.uiState.value.blocks
                        .any { it.id == gridId },
                )

                fixture.viewModel.moveBlock(gridId, headingId)
                runCurrent()
                assertEquals(
                    listOf(gridId, headingId),
                    fixture.viewModel.uiState.value.allContainers
                        .first { it.id == sectionId }
                        .children
                        .map { it.id },
                )

                fixture.viewModel.moveBlockOutOfSection(gridId)
                runCurrent()
                assertEquals(
                    listOf(sectionId, gridId),
                    fixture.viewModel.uiState.value.blocks
                        .map { it.id },
                )

                fixture.viewModel.undoEditingChange()
                runCurrent()
                assertEquals(
                    listOf(gridId, headingId),
                    fixture.viewModel.uiState.value.allContainers
                        .first { it.id == sectionId }
                        .children
                        .map { it.id },
                )

                fixture.viewModel.deleteContainer(headingId)
                runCurrent()
                assertEquals(
                    listOf(gridId),
                    fixture.viewModel.uiState.value.allContainers
                        .first { it.id == sectionId }
                        .children
                        .map { it.id },
                )
                fixture.viewModel.undoEditingChange()
                runCurrent()
                assertEquals(
                    2,
                    fixture.viewModel.uiState.value.allContainers
                        .first { it.id == sectionId }
                        .children.size,
                )
            }
        }

    @Test
    fun wrappedSectionDoesNotLimitChildren() =
        runTest {
            val fixture = fixture()
            fixture.viewModel.beginEditing()
            val sectionId = fixture.viewModel.createSection()
            fixture.viewModel.updateBreakpointLayout(
                blockId = sectionId,
                windowClass = DashboardWindowClass.Narrow,
                flow = DashboardLayoutFlow.Wrap,
                itemsAcross = 1,
            )
            val firstChild =
                requireNotNull(fixture.viewModel.createSectionBlock(sectionId, DashboardBlockType.CardGrid))
            val secondChild =
                requireNotNull(fixture.viewModel.createSectionBlock(sectionId, DashboardBlockType.FeatureCard))
            runCurrent()

            val section =
                fixture.viewModel.uiState.value.allContainers
                    .first { it.id == sectionId }
            assertEquals(listOf(firstChild, secondChild), section.children.map { it.id })
            assertEquals(null, section.sectionChildCapacity)
            assertFalse(section.isSectionChildCapacityReached)
        }

    @Test
    fun wrappedSectionCanHaveMoreChildrenThanItemsAcrossAndSave() =
        runTest {
            val fixture = fixture()
            fixture.viewModel.beginEditing()
            val sectionId = fixture.viewModel.createSection()
            repeat(4) { fixture.viewModel.createSectionBlock(sectionId, DashboardBlockType.CardGrid) }

            fixture.viewModel.updateBreakpointLayout(
                blockId = sectionId,
                windowClass = DashboardWindowClass.Narrow,
                flow = DashboardLayoutFlow.Wrap,
                itemsAcross = 2,
            )
            runCurrent()

            val section =
                fixture.viewModel.uiState.value.allContainers
                    .first { it.id == sectionId }
            assertFalse(section.hasBlockingWarning)
            assertTrue(fixture.viewModel.saveEditing())
        }

    @Test
    fun scrollingSectionPersistsItsBlocksAcrossSetting() =
        runTest {
            val fixture = fixture()
            fixture.viewModel.beginEditing()
            val sectionId = fixture.viewModel.createSection()

            fixture.viewModel.updateSectionLayout(
                blockId = sectionId,
                axis = DashboardSectionAxis.Horizontal,
                horizontalMode = DashboardSectionHorizontalMode.Scroll,
                fixedBlockCount = 3,
                narrowLayout = DashboardSectionNarrowLayout.Scroll,
            )
            assertTrue(fixture.viewModel.saveEditing())
            runCurrent()

            val section =
                fixture.viewModel.uiState.value.allContainers
                    .first { it.id == sectionId }
            assertEquals(DashboardSectionHorizontalMode.Scroll, section.sectionHorizontalMode)
            assertEquals(3, section.sectionFixedBlockCount)
        }

    @Test
    fun breakpointOverridesCascadeAndResetThroughUndoableDraft() =
        runTest {
            val fixture = fixture()
            fixture.viewModel.beginEditing()
            val gridId = fixture.viewModel.createCardGrid(null, 3, 3)

            assertTrue(
                fixture.viewModel.updateBreakpointLayout(
                    blockId = gridId,
                    windowClass = DashboardWindowClass.Regular,
                    flow = null,
                    itemsAcross = 4,
                ),
            )
            assertTrue(
                fixture.viewModel.updateBreakpointLayout(
                    blockId = gridId,
                    windowClass = DashboardWindowClass.Wide,
                    flow = null,
                    itemsAcross = 6,
                ),
            )
            runCurrent()

            var grid =
                fixture.viewModel.uiState.value.allContainers
                    .first { it.id == gridId }
            assertEquals(
                listOf(2, 4, 6),
                listOf(
                    grid.responsiveLayouts.narrow.columns,
                    grid.responsiveLayouts.regular.columns,
                    grid.responsiveLayouts.wide.columns,
                ),
            )
            assertEquals(9, grid.gridCapacity)

            assertTrue(fixture.viewModel.resetBreakpointLayoutOverride(gridId, DashboardWindowClass.Wide))
            runCurrent()
            grid =
                fixture.viewModel.uiState.value.allContainers
                    .first { it.id == gridId }
            assertEquals(4, grid.responsiveLayouts.wide.columns)

            fixture.viewModel.undoEditingChange()
            runCurrent()
            grid =
                fixture.viewModel.uiState.value.allContainers
                    .first { it.id == gridId }
            assertEquals(6, grid.responsiveLayouts.wide.columns)
        }

    @Test
    fun nestedSectionsCannotBothScrollHorizontallyAtTheSameWidth() =
        runTest {
            val fixture = fixture()
            fixture.viewModel.beginEditing()
            val parentId = fixture.viewModel.createSection()
            val childId =
                requireNotNull(fixture.viewModel.createSectionBlock(parentId, DashboardBlockType.HorizontalSection))
            fixture.viewModel.updateSectionLayout(
                blockId = childId,
                axis = DashboardSectionAxis.Horizontal,
                horizontalMode = DashboardSectionHorizontalMode.Scroll,
                fixedBlockCount = 2,
                narrowLayout = DashboardSectionNarrowLayout.Scroll,
            )
            fixture.viewModel.updateSectionLayout(
                blockId = parentId,
                axis = DashboardSectionAxis.Horizontal,
                horizontalMode = DashboardSectionHorizontalMode.Scroll,
                fixedBlockCount = 2,
                narrowLayout = DashboardSectionNarrowLayout.Scroll,
            )
            runCurrent()

            val parent =
                fixture.viewModel.uiState.value.allContainers
                    .first { it.id == parentId }
            assertEquals(DashboardSectionAxis.Vertical, parent.sectionAxis)
            assertTrue(
                fixture.viewModel.editorState.value.error
                    ?.contains("Nested Sections") == true,
            )
        }

    @Test
    fun nestedScrollValidationIsBreakpointSpecificAndResetRollsBack() =
        runTest {
            val fixture = fixture()
            fixture.viewModel.beginEditing()
            val parentId = fixture.viewModel.createSection()
            val childId =
                requireNotNull(fixture.viewModel.createSectionBlock(parentId, DashboardBlockType.HorizontalSection))

            assertTrue(
                fixture.viewModel.updateBreakpointLayout(
                    childId,
                    DashboardWindowClass.Regular,
                    DashboardLayoutFlow.HorizontalScroll,
                    2,
                ),
            )
            assertTrue(
                fixture.viewModel.updateBreakpointLayout(
                    childId,
                    DashboardWindowClass.Wide,
                    DashboardLayoutFlow.Stack,
                    1,
                ),
            )
            assertTrue(
                fixture.viewModel.updateBreakpointLayout(
                    parentId,
                    DashboardWindowClass.Wide,
                    DashboardLayoutFlow.HorizontalScroll,
                    2,
                ),
            )
            assertFalse(fixture.viewModel.resetBreakpointLayoutOverride(childId, DashboardWindowClass.Wide))
            runCurrent()

            val child =
                fixture.viewModel.uiState.value.allContainers
                    .first { it.id == childId }
            assertEquals(DashboardLayoutFlow.Stack, child.responsiveLayout.resolved(DashboardWindowClass.Wide).flow)
            assertTrue(
                fixture.viewModel.editorState.value.error
                    ?.contains("Nested Sections") == true,
            )
        }

    @Test
    fun rootAndFlatContainerViewsStayConsistentForNestedBlocks() =
        runTest {
            val fixture = fixture()
            fixture.viewModel.beginEditing()
            val rootId = fixture.viewModel.createDashboardBlock(DashboardBlockType.VerticalSection)
            val childId =
                requireNotNull(fixture.viewModel.createSectionBlock(rootId, DashboardBlockType.HorizontalSection))
            fixture.viewModel.createSectionBlock(childId, DashboardBlockType.CardGrid)
            fixture.viewModel.createSectionBlock(childId, DashboardBlockType.FeatureCard)
            runCurrent()

            val initialState = fixture.viewModel.uiState.value
            val groupChildren =
                initialState.rootContainers
                    .single()
                    .children
                    .single()
                    .children
                    .map { it.id }
            val initialIds = listOf(rootId, childId) + groupChildren
            assertEquals(listOf(rootId), initialState.rootContainers.map { it.id })
            assertEquals(initialIds, initialState.allContainers.map { it.id })
            assertEquals(initialIds.size, initialIds.toSet().size)
            assertEquals(
                listOf(childId),
                initialState.rootContainers
                    .single()
                    .children
                    .map { it.id },
            )
            assertEquals(
                groupChildren,
                initialState.rootContainers
                    .single()
                    .children
                    .single()
                    .children
                    .map { it.id },
            )

            fixture.viewModel.deleteContainer(childId)
            runCurrent()
            assertEquals(
                listOf(rootId),
                fixture.viewModel.uiState.value.allContainers
                    .map { it.id },
            )

            fixture.viewModel.undoEditingChange()
            runCurrent()
            assertEquals(
                initialIds,
                fixture.viewModel.uiState.value.allContainers
                    .map { it.id },
            )
        }

    @Test
    fun sectionSupportsNestingMovesBetweenSectionsAndDuplicatesTreeWithFreshIds() =
        runTest {
            val fixture = fixture()
            fixture.viewModel.beginEditing()
            val firstSection = fixture.viewModel.createDashboardBlock(DashboardBlockType.VerticalSection)
            val secondSection = fixture.viewModel.createDashboardBlock(DashboardBlockType.HorizontalSection)
            val groupId =
                requireNotNull(fixture.viewModel.createSectionBlock(firstSection, DashboardBlockType.HorizontalSection))
            runCurrent()

            val nestedSection =
                requireNotNull(fixture.viewModel.createSectionBlock(firstSection, DashboardBlockType.VerticalSection))
            runCurrent()
            assertEquals(
                listOf(groupId, nestedSection),
                fixture.viewModel.uiState.value.allContainers
                    .first { it.id == firstSection }
                    .children
                    .map { it.id },
            )
            val nestedGrid =
                requireNotNull(fixture.viewModel.createSectionBlock(nestedSection, DashboardBlockType.CardGrid))
            runCurrent()
            assertEquals(
                listOf(nestedGrid),
                fixture.viewModel.uiState.value.allContainers
                    .first { it.id == nestedSection }
                    .children
                    .map { it.id },
            )

            fixture.viewModel.moveBlockToParent(firstSection, nestedSection, null)
            runCurrent()
            assertTrue(
                fixture.viewModel.editorState.value.error
                    ?.contains("itself or a descendant") == true,
            )

            fixture.viewModel.moveBlockToParent(nestedSection, secondSection, null)
            runCurrent()
            assertEquals(
                listOf(nestedSection),
                fixture.viewModel.uiState.value.allContainers
                    .first { it.id == secondSection }
                    .children
                    .map { it.id },
            )
            assertEquals(
                listOf(nestedGrid),
                fixture.viewModel.uiState.value.allContainers
                    .first { it.id == nestedSection }
                    .children
                    .map { it.id },
            )

            fixture.viewModel.moveBlockIntoSection(groupId, secondSection)
            runCurrent()
            assertEquals(
                emptyList(),
                fixture.viewModel.uiState.value.allContainers
                    .first { it.id == firstSection }
                    .children
                    .map { it.id },
            )
            assertEquals(
                listOf(nestedSection, groupId),
                fixture.viewModel.uiState.value.allContainers
                    .first {
                        it.id ==
                            secondSection
                    }.children
                    .map { it.id },
            )

            val duplicateId = fixture.viewModel.duplicateContainerLayout(secondSection)
            runCurrent()
            val source =
                fixture.viewModel.uiState.value.allContainers
                    .first { it.id == secondSection }
            val duplicate =
                fixture.viewModel.uiState.value.allContainers
                    .first { it.id == duplicateId }
            assertNotEquals(source.id, duplicate.id)
            assertEquals(source.children.map { it.blockType }, duplicate.children.map { it.blockType })
            assertTrue(
                source.children
                    .map { it.id }
                    .toSet()
                    .intersect(duplicate.children.map { it.id }.toSet())
                    .isEmpty(),
            )
            assertTrue(duplicate.children.flatMap { it.children }.all { it.cards.isEmpty() })

            assertTrue(fixture.viewModel.saveEditing())
            runCurrent()
            val persisted = fixture.repository.activeDashboard(fixture.instanceId)
            assertEquals(
                DashboardBlockType.HorizontalSection,
                persisted.containers.first { it.id == duplicateId }.blockType,
            )
        }

    @Test
    fun movesBlocksBetweenRootSectionsInDropOrder() =
        runTest {
            val fixture = fixture()
            fixture.viewModel.beginEditing()
            val firstSection = fixture.viewModel.createDashboardBlock(DashboardBlockType.VerticalSection)
            val secondSection = fixture.viewModel.createDashboardBlock(DashboardBlockType.VerticalSection)
            val firstGrid =
                requireNotNull(fixture.viewModel.createSectionBlock(firstSection, DashboardBlockType.CardGrid))
            val secondGrid =
                requireNotNull(fixture.viewModel.createSectionBlock(secondSection, DashboardBlockType.CardGrid))
            val groupId =
                requireNotNull(
                    fixture.viewModel.createSectionBlock(firstSection, DashboardBlockType.VerticalSection),
                )
            runCurrent()

            fixture.viewModel.moveBlockToParent(firstGrid, groupId, null)
            runCurrent()
            assertTrue(
                fixture.viewModel.uiState.value.allContainers
                    .first { it.id == groupId }
                    .children
                    .any { it.id == firstGrid },
            )

            fixture.viewModel.moveBlockToParent(firstGrid, secondSection, secondGrid)
            runCurrent()
            assertEquals(
                listOf(firstGrid, secondGrid),
                fixture.viewModel.uiState.value.allContainers
                    .first { it.id == secondSection }
                    .children
                    .map { it.id },
            )

            fixture.viewModel.moveBlockToParent(firstGrid, null, secondSection)
            runCurrent()
            assertEquals(
                listOf(firstGrid, secondSection),
                fixture.viewModel.uiState.value.blocks
                    .map { it.id }
                    .takeLast(2),
            )
        }

    @Test
    fun collapseStoreRestoresStateByInstanceDashboardAndBlock() =
        runTest {
            val store = DashboardCollapseStore(null)
            store.setCollapsed("instance-a", "dashboard-a", "section", true)

            assertTrue(store.isCollapsed("instance-a", "dashboard-a", "section"))
            assertFalse(store.isCollapsed("instance-b", "dashboard-a", "section"))
            assertFalse(store.isCollapsed("instance-a", "dashboard-b", "section"))

            store.setCollapsed("instance-a", "dashboard-a", "section", false)
            assertFalse(store.isCollapsed("instance-a", "dashboard-a", "section"))
        }

    @Test
    fun configuredCardsUseOneUndoStepAndRejectFullOrDeletedDestinations() =
        runTest {
            val fixture = fixture()
            fixture.viewModel.beginEditing()
            val targetId = fixture.viewModel.createContainer("Cards", ContainerLayoutPreset.HorizontalStrip)
            runCurrent()
            val target =
                fixture.viewModel.uiState.value.allContainers
                    .first { it.id == targetId }
            val draft =
                DashboardCardCatalog
                    .newDraft(DashboardCardContentType.EntitiesList)
                    .withMode(DashboardSelectionMode.Live)
                    .withDeviceType("Lights")
                    .withTitle("Kitchen")
            val before = fixture.viewModel.uiState.value.cards.size
            val id = assertNotNull(fixture.viewModel.saveConfiguredCard(target.id, "", draft))
            runCurrent()
            assertEquals(before + 1, fixture.viewModel.uiState.value.cards.size)
            assertEquals(
                DashboardCardContentType.EntitiesList,
                fixture.viewModel.uiState.value.cards
                    .first {
                        it.itemId ==
                            id
                    }.contentType,
            )
            fixture.viewModel.undoEditingChange()
            runCurrent()
            assertEquals(before, fixture.viewModel.uiState.value.cards.size)
            assertNull(fixture.viewModel.saveConfiguredCard("deleted", "", draft))
            runCurrent()
            assertTrue(
                fixture.viewModel.editorState.value.error!!
                    .contains("no longer exists"),
            )
            assertEquals(before, fixture.viewModel.uiState.value.cards.size)
        }

    @Test
    fun compositeConfigurationCancelDoesNotChangeDashboardAndSavingRoundTrips() =
        runTest {
            val fixture = fixture()
            fixture.viewModel.beginEditing()
            val targetId = fixture.viewModel.createContainer("Cards", ContainerLayoutPreset.HorizontalStrip)
            runCurrent()
            val target =
                fixture.viewModel.uiState.value.allContainers
                    .first { it.id == targetId }
            val draft =
                DashboardCardCatalog
                    .newDraft(DashboardCardContentType.GroupControl)
                    .withMode(DashboardSelectionMode.Live)
                    .withDeviceType("Lights")
            val changedBeforePreview = fixture.viewModel.uiState.value.hasDraftChanges
            assertNull(fixture.viewModel.configurationError(draft, ""))
            assertNotNull(fixture.viewModel.previewCard(draft))
            assertEquals(changedBeforePreview, fixture.viewModel.uiState.value.hasDraftChanges)
            val id = assertNotNull(fixture.viewModel.saveConfiguredCard(target.id, "", draft))
            runCurrent()
            fixture.viewModel.setGroupOn(id, true)
            runCurrent()
            assertEquals(
                CardActionStatus.Idle,
                fixture.viewModel.uiState.value.cards
                    .first { it.itemId == id }
                    .actionStatus,
            )
            assertTrue(fixture.viewModel.saveEditing())
            runCurrent()
            val stored =
                fixture.repository
                    .activeDashboard(fixture.instanceId)
                    .allItems()
                    .first { it.id == id }
            assertEquals(draft.content(), stored.content)
        }

    @Test
    fun dismissingIncompleteGroupAlertPreservesMemberOutcomes() =
        runTest {
            val fixture = fixture()
            fixture.viewModel.beginEditing()
            val containerId = fixture.viewModel.createContainer("Group", ContainerLayoutPreset.HorizontalStrip)
            assertTrue(fixture.viewModel.saveEditing())
            val dashboard = fixture.repository.activeDashboard(fixture.instanceId)
            fixture.repository.addCard(
                ConnectionId(fixture.instanceId),
                dashboard.id,
                containerId,
                DashboardCardContentDefinition(
                    DashboardCardContentType.GroupControl,
                    groupControl =
                        DashboardGroupControlDefinition(
                            DashboardEntitySelection(entityIds = listOf("light.offline")),
                        ),
                ),
            )
            runCurrent()
            val itemId =
                fixture.repository
                    .activeDashboard(fixture.instanceId)
                    .allItems()
                    .single()
                    .id
            fixture.viewModel.setGroupOn(itemId, true)
            runCurrent()
            val failed =
                fixture.viewModel.uiState.value.cards
                    .single()
            assertEquals(CardActionStatus.Failed, failed.actionStatus)
            val results = assertNotNull(failed.composite).results
            assertEquals(DashboardCommandStatus.Skipped, results.single().status)

            fixture.viewModel.dismissActionError(itemId)
            runCurrent()
            val dismissed =
                fixture.viewModel.uiState.value.cards
                    .single()
            assertEquals(CardActionStatus.Idle, dismissed.actionStatus)
            assertNull(dismissed.actionError)
            assertEquals(results, assertNotNull(dismissed.composite).results)
        }

    @Test
    fun dashboardManagementReturnsSuccessfulResultsAndCreatedSelection() =
        runTest {
            val fixture = fixture()

            val created = fixture.viewModel.createDashboard("Upstairs")
            runCurrent()
            assertTrue(created.succeeded)
            assertNotNull(created.createdId)
            assertNull(created.errorMessage)
            assertEquals(created.createdId, fixture.repository.activeDashboard(fixture.instanceId).id)

            val renamed = fixture.viewModel.renameDashboard(created.createdId, "Bedrooms")
            assertTrue(renamed.succeeded)
            assertEquals("Bedrooms", fixture.repository.activeDashboard(fixture.instanceId).name)

            val homeId =
                fixture.repository.document.value.connections
                    .getValue(fixture.instanceId)
                    .dashboards
                    .first { it.id != created.createdId }
                    .id
            assertTrue(fixture.viewModel.moveDashboard(created.createdId, homeId).succeeded)
            assertEquals(
                created.createdId,
                fixture.repository.document.value.connections
                    .getValue(fixture.instanceId)
                    .dashboards
                    .first()
                    .id,
            )
            assertTrue(fixture.viewModel.deleteDashboard(homeId).succeeded)
        }

    @Test
    fun dashboardManagementFailuresReturnMessagesWithoutChangingSelectionOrOrder() =
        runTest {
            val fixture = fixture()
            val created = assertNotNull(fixture.viewModel.createDashboard("Upstairs").createdId)
            val before =
                fixture.repository.document.value.connections
                    .getValue(fixture.instanceId)

            val rename = fixture.viewModel.renameDashboard(created, "Home")
            assertFalse(rename.succeeded)
            assertNotNull(rename.errorMessage)
            assertEquals(
                before,
                fixture.repository.document.value.connections
                    .getValue(fixture.instanceId),
            )
            assertEquals(rename.errorMessage, fixture.viewModel.editorState.value.error)

            val move = fixture.viewModel.moveDashboard("missing", null)
            assertFalse(move.succeeded)
            assertNotNull(move.errorMessage)
            assertEquals(
                before,
                fixture.repository.document.value.connections
                    .getValue(fixture.instanceId),
            )

            assertTrue(fixture.viewModel.deleteDashboard(created).succeeded)
            val lastDashboard = fixture.repository.activeDashboard(fixture.instanceId)
            val deleteLast = fixture.viewModel.deleteDashboard(lastDashboard.id)
            assertFalse(deleteLast.succeeded)
            assertNotNull(deleteLast.errorMessage)
            assertEquals(lastDashboard, fixture.repository.activeDashboard(fixture.instanceId))
        }

    @Test
    fun overviewPreferencesFollowDraftUndoCancelAndSave() =
        runTest {
            val fixture = fixture()
            val vm = fixture.viewModel
            vm.beginEditing()
            val first = vm.createOverviewSection(DashboardOverviewKind.Favourites)
            val second = vm.createOverviewSection(DashboardOverviewKind.Favourites)
            val ref = DashboardOverviewEntityRef("entity:light.desk", "light.desk")
            val changed =
                DashboardOverviewPreferences(
                    favourites = listOf(ref),
                    attention = DashboardAttentionPreferences(lowBatteryThresholdPercent = 15.0),
                )
            vm.saveOverviewPreferences(changed, false)
            runCurrent()
            assertEquals(changed, vm.uiState.value.overviewPreferences)
            assertEquals(
                2,
                vm.uiState.value.allContainers.count {
                    it.id in listOf(first, second) &&
                        it.overviewKind == DashboardOverviewKind.Favourites
                },
            )
            vm.undoEditingChange()
            runCurrent()
            assertEquals(DashboardOverviewPreferences(), vm.uiState.value.overviewPreferences)
            vm.saveOverviewPreferences(changed, false)
            vm.cancelEditing()
            runCurrent()
            assertEquals(
                DashboardOverviewPreferences(),
                fixture.repository.activeDashboard(fixture.instanceId).overviewPreferences,
            )
            vm.beginEditing()
            vm.saveOverviewPreferences(changed, false)
            assertTrue(vm.saveEditing())
            assertEquals(changed, fixture.repository.activeDashboard(fixture.instanceId).overviewPreferences)
        }

    @Test
    fun overviewSafetyExclusionsRequireConfirmation() =
        runTest {
            val fixture = fixture()
            fixture.viewModel.beginEditing()
            fixture.viewModel.setOverviewAttentionCategoryExcluded(DashboardAttentionCategory.Smoke, true, false)
            runCurrent()
            assertTrue(
                fixture.viewModel.uiState.value.overviewPreferences.attention.excludedCategories
                    .isEmpty(),
            )
            fixture.viewModel.setOverviewAttentionCategoryExcluded(DashboardAttentionCategory.Smoke, true, true)
            runCurrent()
            assertEquals(
                listOf(DashboardAttentionCategory.Smoke),
                fixture.viewModel.uiState.value.overviewPreferences.attention.excludedCategories,
            )
        }

    @Test
    fun sameInstanceAccountSwitchDiscardsDraftAndKeepsSeparateLayouts() =
        runTest {
            val fixture = fixture()
            fixture.viewModel.beginEditing()
            fixture.viewModel.createContainer("Private draft", ContainerLayoutPreset.AdaptiveGrid)
            fixture.owner.value = ActiveConnectionOwner("other-account", 1)
            runCurrent()
            assertEquals("first", fixture.activeInstanceId.value)
            assertFalse(fixture.viewModel.uiState.value.isEditing)
            assertTrue(
                fixture.repository.document.value.connections
                    .containsKey("other-account"),
            )
            assertFalse(
                fixture.viewModel.uiState.value.allContainers
                    .any { it.title == "Private draft" },
            )
            fixture.owner.value = ActiveConnectionOwner("first", 2)
            runCurrent()
            assertFalse(fixture.viewModel.uiState.value.isEditing)
            assertFalse(
                fixture.repository
                    .activeDashboard("first")
                    .containers
                    .any { it.title == "Private draft" },
            )
        }

    private suspend fun kotlinx.coroutines.test.TestScope.fixture(
        commit: (suspend (String, String, DashboardDefinition, DashboardDefinition) -> Unit)? = null,
    ): Fixture {
        val fixtureScope =
            CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler))
        val homeAssistantRepository =
            HomeAssistantRepository(fixtureScope, skipSessionRestore = true)
        val activeInstanceId = MutableStateFlow<String?>("first")
        val instanceId = assertNotNull(activeInstanceId.value)
        val repository = DashboardRepository(fixtureScope, null)
        // Editor unit fixtures deliberately start blank; first-use templates have separate coverage.
        repository.createDashboard(ConnectionId(instanceId), "Home")
        val owner = MutableStateFlow<ActiveConnectionOwner?>(ActiveConnectionOwner(instanceId, 0))
        fixtureScope.launch {
            activeInstanceId.collect { id ->
                if (id !=
                    owner.value?.connectionId
                ) {
                    owner.value =
                        id?.let { ActiveConnectionOwner(it, (owner.value?.generation ?: 0) + 1) }
                }
            }
        }
        val actualCommit: suspend (
            ConnectionId,
            String,
            DashboardDefinition,
            DashboardDefinition,
        ) -> Unit = { id, board, original, draft ->
            if (commit !=
                null
            ) {
                commit(id.value, board, original, draft)
            } else {
                repository.commitDashboardDraft(id, board, original, draft)
            }
        }
        val viewModel =
            DashboardViewModel(
                homeAssistantRepository = homeAssistantRepository,
                dashboardRepository = repository,
                activeInstanceId = activeInstanceId,
                activeOwner = owner,
                ownerGuard = { expected, block ->
                    if (owner.value == expected) {
                        block()
                        true
                    } else {
                        false
                    }
                },
                commitDashboardDraft = actualCommit,
                collapseStore = DashboardCollapseStore(null),
            )
        runCurrent()
        return Fixture(repository, viewModel, activeInstanceId, instanceId, owner)
    }

    private data class Fixture(
        val repository: DashboardRepository,
        val viewModel: DashboardViewModel,
        val activeInstanceId: MutableStateFlow<String?>,
        val instanceId: String,
        val owner: MutableStateFlow<ActiveConnectionOwner?>,
    )

    private fun DashboardRepository.activeDashboard(instanceId: String): DashboardDefinition {
        val instance = document.value.connections.getValue(instanceId)
        return instance.dashboards.first { it.id == instance.activeDashboardId }
    }
}
