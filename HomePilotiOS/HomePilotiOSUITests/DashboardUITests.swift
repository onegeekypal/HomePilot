import XCTest

final class DashboardUITests: XCTestCase {
    override func setUpWithError() throws {
        continueAfterFailure = false
    }

    func testOfflineDashboardShowsConnectionBannerAndRetry() {
        let offlineApp = XCUIApplication()
        offlineApp.launchArguments = ["-dashboard-ui-test", "-offline-dashboard-ui-test"]
        offlineApp.launch()

        XCTAssertTrue(offlineApp.descendants(matching: .any)["dashboardConnectionBanner"].waitForExistence(timeout: 5))
        XCTAssertTrue(offlineApp.buttons["dashboardReconnect"].exists)
        offlineApp.terminate()

        let connectedApp = XCUIApplication()
        connectedApp.launchArguments = ["-dashboard-ui-test"]
        connectedApp.launch()
        XCTAssertTrue(connectedApp.buttons["dashboardEditToggle"].waitForExistence(timeout: 5))
        XCTAssertFalse(connectedApp.descendants(matching: .any)["dashboardConnectionBanner"].exists)
    }

    func testDashboardPickerHandoffAndReturnToTop() {
        let app = XCUIApplication()
        app.launchArguments = ["-dashboard-ui-test"]
        app.launch()
        let chip = app.buttons["dashboardChip-home"]
        XCTAssertTrue(chip.waitForExistence(timeout: 5))
        XCTAssertTrue(chip.isHittable)
        XCTAssertFalse(app.buttons["dashboardPicker"].exists && app.buttons["dashboardPicker"].isHittable)
        let editFrame = app.buttons["dashboardEditToggle"].frame
        let scroll = app.scrollViews["dashboardScroll"]
        scroll.coordinate(withNormalizedOffset: CGVector(dx: 0.9, dy: 0.8))
            .press(forDuration: 0.1, thenDragTo: scroll.coordinate(withNormalizedOffset: CGVector(dx: 0.9, dy: 0.25)))
        let afterScroll = XCTAttachment(screenshot: app.screenshot())
        afterScroll.name = "Dashboard after scrolling"
        afterScroll.lifetime = .keepAlways
        add(afterScroll)
        let picker = app.buttons["dashboardPicker"]
        XCTAssertTrue(picker.waitForExistence(timeout: 3))
        expectation(for: NSPredicate(format: "isHittable == true"), evaluatedWith: picker)
        waitForExpectations(timeout: 5)
        XCTAssertEqual(app.buttons["dashboardEditToggle"].frame.minY, editFrame.minY, accuracy: 1)
        picker.tap()
        XCTAssertTrue(app.buttons["New Dashboard"].waitForExistence(timeout: 3))
        app.collectionViews.buttons["Home"].tap()
        let restored = NSPredicate(format: "isHittable == true")
        expectation(for: restored, evaluatedWith: chip)
        waitForExpectations(timeout: 5)
        let hidden = NSPredicate(format: "exists == false OR isHittable == false")
        expectation(for: hidden, evaluatedWith: picker)
        waitForExpectations(timeout: 5)
    }

    func testDashboardPickerReversesWhenRowReturns() {
        let app = XCUIApplication()
        app.launchArguments = ["-dashboard-ui-test"]
        app.launch()
        XCTAssertTrue(app.buttons["dashboardChip-home"].waitForExistence(timeout: 5))
        let scroll = app.scrollViews["dashboardScroll"]
        for _ in 0..<3 {
            scroll.swipeUp()
            expectation(for: NSPredicate(format: "isHittable == true"), evaluatedWith: app.buttons["dashboardPicker"])
            waitForExpectations(timeout: 5)
            scroll.swipeDown()
            let hidden = NSPredicate(format: "exists == false OR isHittable == false")
            expectation(for: hidden, evaluatedWith: app.buttons["dashboardPicker"])
            waitForExpectations(timeout: 5)
        }
    }

    func testDashboardManagerAvailableFromBothNavigationSurfaces() {
        let app = XCUIApplication()
        app.launchArguments = ["-dashboard-ui-test"]
        app.launch()
        XCTAssertTrue(app.buttons["dashboardManage"].waitForExistence(timeout: 5))
        app.buttons["dashboardManage"].tap()
        XCTAssertTrue(app.navigationBars["Manage Dashboards"].waitForExistence(timeout: 3))
        XCTAssertTrue(app.descendants(matching: .any)["dashboardManagerRow-home"].exists)
        app.navigationBars["Manage Dashboards"].buttons["Done"].tap()
        app.scrollViews["dashboardScroll"].swipeUp()
        XCTAssertTrue(app.buttons["dashboardPicker"].waitForExistence(timeout: 3))
        app.buttons["dashboardPicker"].tap()
        app.buttons["New Dashboard"].tap()
        XCTAssertTrue(app.navigationBars["New Dashboard"].waitForExistence(timeout: 3))
        XCTAssertTrue(app.buttons["dashboardTemplate-Blank"].exists)
    }

    func testBothSectionIdentitiesExposeExistingLayoutControls() {
        for horizontal in [false, true] {
            let app = XCUIApplication()
            app.launchArguments = ["-dashboard-ui-test"]
            if horizontal { app.launchArguments.append("-horizontal-section-ui-test") }
            app.launch()

            let edit = app.buttons["dashboardEditToggle"]
            XCTAssertTrue(edit.waitForExistence(timeout: 5))
            edit.tap()
            let section = app.buttons.matching(identifier: "dashboardStudioBlock_rooms-section")
                .matching(NSPredicate(format: "label BEGINSWITH %@", "Rooms,"))
                .firstMatch
            XCTAssertTrue(section.waitForExistence(timeout: 3))
            section.tap()

            XCTAssertTrue(app.descendants(matching: .any)["dashboardInspectorHeader"].waitForExistence(timeout: 3))
            XCTAssertFalse(app.staticTexts["Select a Block"].exists)

            let inspector = app.descendants(matching: .any)["dashboardStudioInspector"].firstMatch
            let narrowLayout = app.buttons["dashboardResponsiveLayout_Narrow"]
            scroll(inspector, to: narrowLayout)
            XCTAssertEqual(narrowLayout.value as? String, horizontal ? "2 blocks per row" : "One block per row")
            narrowLayout.tap()
            XCTAssertTrue(app.buttons["One block per row"].waitForExistence(timeout: 3))
            XCTAssertTrue(app.buttons["2 blocks per row"].exists)
            XCTAssertTrue(app.buttons["2 blocks visible horizontally"].exists)
            dismissMenu(in: app)

            scroll(inspector, to: app.switches["Collapse this block"])
            app.terminate()
        }
    }

    func testAddBlockOffersSingleSectionType() {
        let app = XCUIApplication()
        app.launchArguments = ["-dashboard-ui-test"]
        app.launch()
        XCTAssertTrue(app.buttons["dashboardEditToggle"].waitForExistence(timeout: 5))
        app.buttons["dashboardEditToggle"].tap()
        openAddSectionSheet(in: app)
        let sections = app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", "Section, Group child blocks"))
        scroll(app, to: sections.firstMatch)
        XCTAssertEqual(sections.count, 1)
    }

    func testBackgroundPickerPersistsSelectionAcrossTabs() {
        let app = XCUIApplication()
        app.launchArguments.append("-global-background-ui-test")
        app.launch()

        openProfile(in: app)

        let backgroundLink = app.descendants(matching: .any)["profileBackgroundPicker"]
        scroll(app, to: backgroundLink)
        backgroundLink.tap()

        XCTAssertTrue(app.navigationBars["Background"].waitForExistence(timeout: 3))
        XCTAssertTrue(app.staticTexts["Plain"].exists)
        XCTAssertTrue(app.staticTexts["Gradients"].exists)

        let linen = app.descendants(matching: .any)["appBackgroundOption.warmLinen"]
        XCTAssertTrue(linen.waitForExistence(timeout: 3))
        linen.tap()
        XCTAssertEqual(linen.value as? String, "Selected")

        app.navigationBars["Background"].buttons.firstMatch.tap()
        app.navigationBars["Profile"].buttons["Done"].tap()
        // iPad shows the adaptable tabs as a sidebar (or a top bar), not as a TabBar.
        let tabBarButton = app.tabBars.buttons["Agenda"]
        let sidebarCell = app.cells["Agenda"]
        if tabBarButton.exists {
            tabBarButton.tap()
        } else if sidebarCell.exists {
            sidebarCell.tap()
        } else {
            app.buttons["Agenda"].firstMatch.tap()
        }

        openProfile(in: app)
        scroll(app, to: backgroundLink)
        backgroundLink.tap()
        XCTAssertEqual(
            app.descendants(matching: .any)["appBackgroundOption.warmLinen"].value as? String,
            "Selected"
        )
    }

    func testMockDashboardNavigationAndCards() {
        let app = XCUIApplication()
        app.launchArguments.append("-dashboard-ui-test")
        app.launch()

        XCTAssertTrue(app.buttons["dashboardChip-home"].waitForExistence(timeout: 5))
        XCTAssertTrue(app.descendants(matching: .any)["dashboardCard_light"].waitForExistence(timeout: 5))
        XCTAssertTrue(app.descendants(matching: .any)["dashboardContainer_favorites"].waitForExistence(timeout: 5))
        XCTAssertTrue(app.descendants(matching: .any)["dashboardCollapsibleSection_rooms-section"].waitForExistence(timeout: 5))
        XCTAssertFalse(app.buttons["dashboardCardEdit_light"].exists)
        XCTAssertFalse(app.buttons["dashboardArrangeBlocks"].exists)

        let gridRegion = app.descendants(matching: .any)["dashboardCardRegion_favorites"]
        let featureRegion = app.descendants(matching: .any)["dashboardCardRegion_climate-controls"]
        XCTAssertTrue(gridRegion.waitForExistence(timeout: 3))
        XCTAssertTrue(featureRegion.waitForExistence(timeout: 3))
        XCTAssertEqual(gridRegion.frame.height, 360, accuracy: 1)
        XCTAssertEqual(featureRegion.frame.height, gridRegion.frame.height, accuracy: 1)

        let lightCard = app.descendants(matching: .any)["dashboardCard_light"]
        lightCard.press(forDuration: 0.7)
        XCTAssertTrue(app.descendants(matching: .any)["dashboardCardControls_light"].waitForExistence(timeout: 3))
        app.buttons["Done"].tap()

        app.buttons["dashboardCardPrimary_lock"].tap()
        XCTAssertTrue(app.alerts["Unlock Front Door?"].waitForExistence(timeout: 3))
        app.alerts.buttons["Cancel"].tap()

        app.buttons["dashboardEditToggle"].tap()
        XCTAssertTrue(app.descendants(matching: .any)["dashboardStudio"].waitForExistence(timeout: 3))
        XCTAssertTrue(app.buttons["dashboardEditDone"].waitForExistence(timeout: 3))
        XCTAssertFalse(app.buttons["dashboardArrangeBlocks"].exists)
        let favorites = app.descendants(matching: .any)["dashboardStudioBlock_favorites"]
        XCTAssertTrue(favorites.waitForExistence(timeout: 3))
        XCTAssertFalse(app.buttons["dashboardCardEdit_light"].exists)
        XCTAssertFalse(app.buttons["dashboardCardPrimary_light"].isEnabled)
        let section = app.descendants(matching: .any)["dashboardStudioBlock_rooms-section"]
        XCTAssertTrue(section.waitForExistence(timeout: 3))
        XCTAssertTrue(app.descendants(matching: .any)["dashboardSectionChild_room-lights"].exists)
        XCTAssertTrue(app.descendants(matching: .any)["dashboardSectionAddBlock_rooms-section"].exists)

        let climate = app.descendants(matching: .any)["dashboardStudioBlock_climate-controls"]
        XCTAssertTrue(climate.waitForExistence(timeout: 3))
        drag(climate, above: favorites)
        XCTAssertLessThan(climate.frame.minY, favorites.frame.minY)
        XCTAssertTrue(app.buttons["dashboardEditUndo"].isEnabled)

        app.buttons["dashboardEditUndo"].tap()
        XCTAssertLessThan(favorites.frame.minY, climate.frame.minY)
        drag(climate, above: favorites)
        XCTAssertLessThan(climate.frame.minY, favorites.frame.minY)

        app.buttons["dashboardEditCancel"].tap()
        XCTAssertTrue(app.buttons["Discard Changes"].waitForExistence(timeout: 3))
        app.buttons["Discard Changes"].tap()
        XCTAssertTrue(app.buttons["dashboardEditToggle"].waitForExistence(timeout: 3))

        app.buttons["dashboardEditToggle"].tap()
        XCTAssertTrue(favorites.waitForExistence(timeout: 3))
        XCTAssertLessThan(
            app.descendants(matching: .any)["dashboardStudioBlock_favorites"].frame.minY,
            app.descendants(matching: .any)["dashboardStudioBlock_climate-controls"].frame.minY
        )

        favorites.tap()
        XCTAssertTrue(app.descendants(matching: .any)["dashboardInspectorHeader"].waitForExistence(timeout: 3))
        let inspector = app.descendants(matching: .any)["dashboardStudioInspector"].firstMatch
        XCTAssertTrue(app.descendants(matching: .any)["dashboardInspectorContentSummary"].exists)
        XCTAssertTrue(app.buttons["dashboardInspectorAddCards"].exists)

        expandInspectorSheetIfPresented(in: app)
        let light = app.descendants(matching: .any)["dashboardInspectorCard_light"]
        scroll(inspector, to: light)
        light.tap()
        XCTAssertTrue(app.descendants(matching: .any)["dashboardStudioCardEditor"].waitForExistence(timeout: 3))
        app.buttons["Move to another block"].tap()
        let roomLightsTargets = app.buttons.matching(identifier: "dashboardCardMoveTarget_room-lights")
        let roomLightsTarget = roomLightsTargets.firstMatch
        XCTAssertTrue(roomLightsTarget.waitForExistence(timeout: 3))
        XCTAssertEqual(roomLightsTargets.count, 1)
        dismissMenu(in: app)
        app.navigationBars["Living Room"].buttons["Done"].tap()

        dismissInspectorSheetIfPresented(in: app)
        climate.tap()
        scroll(inspector, to: app.descendants(matching: .any)["dashboardCardHeightPicker"].firstMatch)
        dismissInspectorSheetIfPresented(in: app)

        app.buttons["dashboardEditCancel"].tap()
        XCTAssertTrue(app.buttons["dashboardEditToggle"].waitForExistence(timeout: 3))
        XCTAssertFalse(app.buttons["dashboardCardEdit_light"].exists)

        app.buttons["dashboardEditToggle"].tap()
        openAddSectionSheet(in: app)
        app.navigationBars["Add Section or Layout"].buttons["Cancel"].tap()
        app.buttons["dashboardEditDone"].tap()

        app.buttons["dashboardManage"].tap()
        XCTAssertTrue(app.navigationBars["Manage Dashboards"].waitForExistence(timeout: 3))
    }

    func testCardCatalogRoutesAndConfigurationCancel() {
        let app = XCUIApplication()
        app.launchArguments = ["-dashboard-ui-test"]
        app.launch()
        XCTAssertTrue(app.buttons["dashboardEditToggle"].waitForExistence(timeout: 5))
        app.buttons["dashboardEditToggle"].tap()
        app.descendants(matching: .any)["dashboardStudioBlock_favorites"].tap()
        XCTAssertTrue(app.buttons["dashboardInspectorAddCards"].waitForExistence(timeout: 3))
        app.buttons["dashboardInspectorAddCards"].tap()
        let gallery = app.buttons["dashboardCatalogRoute_gallery"]
        scroll(app, to: gallery)
        gallery.tap()
        XCTAssertTrue(app.buttons["Back"].waitForExistence(timeout: 3))
        app.buttons["Back"].tap()
        XCTAssertTrue(gallery.waitForExistence(timeout: 3))
        gallery.tap()
        // Group Control configures without a source entity, which the mock doesn't provide.
        let groupControl = app.buttons["dashboardCatalog_group"]
        XCTAssertTrue(groupControl.waitForExistence(timeout: 3))
        groupControl.tap()
        XCTAssertTrue(app.descendants(matching: .any)["dashboardCardConfiguration"].waitForExistence(timeout: 3))
        app.buttons["Back"].tap()
        app.navigationBars["Card Gallery"].buttons["Cancel"].tap()
        XCTAssertTrue(app.descendants(matching: .any)["dashboardStudioInspector"].waitForExistence(timeout: 3))
    }

    func testCollapsibleDashboardSectionTogglesItsContent() {
        let app = XCUIApplication()
        app.launchArguments.append("-dashboard-ui-test")
        app.launch()

        let collapseButton = app.buttons["Collapse Rooms"]
        let expandButton = app.buttons["Expand Rooms"]
        if expandButton.waitForExistence(timeout: 1) {
            expandButton.tap()
        }

        XCTAssertTrue(collapseButton.waitForExistence(timeout: 3))
        let titleButton = app.buttons["Rooms"]
        XCTAssertTrue(titleButton.waitForExistence(timeout: 3))
        titleButton.tap()

        XCTAssertTrue(expandButton.waitForExistence(timeout: 3))

        expandButton.tap()
        XCTAssertTrue(collapseButton.waitForExistence(timeout: 3))
    }

    private func openProfile(in app: XCUIApplication) {
        let accountButton = app.buttons["accountToolbarButton"]
        XCTAssertTrue(accountButton.waitForExistence(timeout: 5))
        accountButton.tap()
    }

    private func openAddSectionSheet(in app: XCUIApplication) {
        app.buttons["dashboardStudioAddBlock"].tap()
        let section = app.buttons["Section or Layout"]
        XCTAssertTrue(section.waitForExistence(timeout: 3))
        section.tap()
        XCTAssertTrue(app.navigationBars["Add Section or Layout"].waitForExistence(timeout: 3))
    }

    /// Lists are lazy, so rows below the fold don't exist until scrolled into view.
    private func scroll(_ container: XCUIElement, to element: XCUIElement) {
        _ = element.waitForExistence(timeout: 1)
        for _ in 0..<5 where !(element.exists && element.isHittable) {
            container.swipeUp()
        }
        XCTAssertTrue(element.exists && element.isHittable, "Not found by scrolling: \(element)")
    }

    /// A tap outside an open menu only closes it.
    private func dismissMenu(in app: XCUIApplication) {
        app.coordinate(withNormalizedOffset: CGVector(dx: 0.02, dy: 0.5)).tap()
    }

    /// Wide layouts show the inspector as a permanent pane; narrow ones use a sheet.
    /// The sheet is not exposed as an XCUI sheet, so it is dismissed by dragging its grabber
    /// to the bottom of the screen. A short swipe only drops it from expanded to medium.
    private func dismissInspectorSheetIfPresented(in app: XCUIApplication) {
        for _ in 0..<3 {
            let grabber = app.buttons["Sheet Grabber"].firstMatch
            guard grabber.exists else { return }
            grabber.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5))
                .press(forDuration: 0.1, thenDragTo: app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.98)))
        }
    }

    /// On iPhone the inspector opens at medium height, which clips the rows below the header.
    private func expandInspectorSheetIfPresented(in app: XCUIApplication) {
        let grabber = app.buttons["Sheet Grabber"].firstMatch
        if grabber.exists {
            grabber.swipeUp()
        }
    }

    /// Blocks reorder by dropping on the insertion slot just above a row, not on the row.
    /// The drag is slow and holds on the slot so SwiftUI registers the hover before the drop.
    private func drag(_ block: XCUIElement, above target: XCUIElement) {
        let slot = target.coordinate(withNormalizedOffset: CGVector(dx: 0.95, dy: 0))
            .withOffset(CGVector(dx: 0, dy: -8))
        block.coordinate(withNormalizedOffset: CGVector(dx: 0.95, dy: 0.5))
            .press(forDuration: 1, thenDragTo: slot, withVelocity: .slow, thenHoldForDuration: 0.5)
    }
}
