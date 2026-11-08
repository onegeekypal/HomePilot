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
        XCTAssertTrue(app.navigationBars["Manage Dashboards"].waitForExistence(timeout: 3))
        XCTAssertTrue(app.keyboards.firstMatch.waitForExistence(timeout: 3))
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

            let inspector = app.descendants(matching: .any)["dashboardStudioInspector"]
            XCTAssertTrue(inspector.waitForExistence(timeout: 3))
            XCTAssertFalse(inspector.staticTexts["Select a Block"].exists)
            XCTAssertFalse(app.buttons["dashboardStudioInspectorButton"].exists)
            XCTAssertTrue(app.switches["Allow collapse"].waitForExistence(timeout: 3))
            let advanced = app.buttons["Advanced"]
            XCTAssertTrue(advanced.waitForExistence(timeout: 3))
            advanced.tap()
            inspector.swipeUp()
            XCTAssertTrue(
                app.descendants(matching: .any)["dashboardResponsiveLayoutInspector"].waitForExistence(timeout: 3)
            )
            XCTAssertTrue(app.descendants(matching: .any)["dashboardResponsiveBreakpointPicker"].exists)
            XCTAssertEqual(app.descendants(matching: .any)["dashboardResponsiveAcrossStepper"].exists, horizontal)

            let flow = app.descendants(matching: .any)["dashboardResponsiveFlowPicker"]
            XCTAssertTrue(flow.waitForExistence(timeout: 3))
            flow.tap()
            XCTAssertTrue(app.buttons["Stack"].waitForExistence(timeout: 3))
            XCTAssertTrue(app.buttons["Wrap"].exists)
            XCTAssertTrue(app.buttons["Horizontal Scroll"].exists)
            app.terminate()
        }
    }

    func testAddBlockOffersTwoSectionIdentities() {
        let app = XCUIApplication()
        app.launchArguments = ["-dashboard-ui-test"]
        app.launch()
        XCTAssertTrue(app.buttons["dashboardEditToggle"].waitForExistence(timeout: 5))
        app.buttons["dashboardEditToggle"].tap()
        app.buttons["dashboardStudioAddBlock"].tap()
        XCTAssertTrue(app.navigationBars["Add to Dashboard"].waitForExistence(timeout: 3))
        XCTAssertTrue(app.staticTexts["Stacked Section"].exists)
        XCTAssertTrue(app.staticTexts["Side-by-side Section"].exists)
        XCTAssertFalse(app.staticTexts["Section"].exists)
    }

    func testBackgroundPickerPersistsSelectionAcrossTabs() {
        let app = XCUIApplication()
        app.launchArguments.append("-global-background-ui-test")
        app.launch()

        openProfile(in: app)

        let backgroundLink = app.descendants(matching: .any)["profileBackgroundPicker"]
        XCTAssertTrue(backgroundLink.waitForExistence(timeout: 5))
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
        app.tabBars.buttons["Agenda"].tap()

        openProfile(in: app)
        app.descendants(matching: .any)["profileBackgroundPicker"].tap()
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
        XCTAssertFalse(app.descendants(matching: .any)["dashboardBlock_title"].exists)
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

        app.descendants(matching: .any)["dashboardCard_lock"].tap()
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
        climate.coordinate(withNormalizedOffset: CGVector(dx: 0.95, dy: 0.5))
            .press(
                forDuration: 1,
                thenDragTo: favorites.coordinate(withNormalizedOffset: CGVector(dx: 0.95, dy: 0.5))
            )
        XCTAssertLessThan(climate.frame.minY, favorites.frame.minY)
        XCTAssertTrue(app.buttons["dashboardEditUndo"].isEnabled)

        app.buttons["dashboardEditUndo"].tap()
        XCTAssertLessThan(favorites.frame.minY, climate.frame.minY)
        climate.coordinate(withNormalizedOffset: CGVector(dx: 0.95, dy: 0.5))
            .press(
                forDuration: 1,
                thenDragTo: favorites.coordinate(withNormalizedOffset: CGVector(dx: 0.95, dy: 0.5))
            )
        XCTAssertLessThan(climate.frame.minY, favorites.frame.minY)

        app.buttons["dashboardEditCancel"].tap()
        XCTAssertTrue(app.buttons["Discard Changes"].waitForExistence(timeout: 3))
        app.buttons["Discard Changes"].tap()
        XCTAssertTrue(app.buttons["dashboardEditToggle"].waitForExistence(timeout: 3))

        app.buttons["dashboardEditToggle"].tap()
        XCTAssertLessThan(
            app.descendants(matching: .any)["dashboardStudioBlock_favorites"].frame.minY,
            app.descendants(matching: .any)["dashboardStudioBlock_climate-controls"].frame.minY
        )

        favorites.tap()
        XCTAssertTrue(app.descendants(matching: .any)["dashboardStudioInspector"].waitForExistence(timeout: 3))
        XCTAssertTrue(app.descendants(matching: .any)["dashboardInspectorHeader"].exists)
        XCTAssertTrue(app.descendants(matching: .any)["dashboardInspectorContentSummary"].exists)
        XCTAssertTrue(app.buttons["dashboardInspectorAddCards"].exists)

        let light = app.descendants(matching: .any)["dashboardInspectorCard_light"]
        XCTAssertTrue(light.waitForExistence(timeout: 3))
        light.tap()
        XCTAssertTrue(app.descendants(matching: .any)["dashboardStudioCardEditor"].waitForExistence(timeout: 3))
        app.buttons["Move to another block"].tap()
        let roomLightsTargets = app.buttons.matching(identifier: "dashboardCardMoveTarget_room-lights")
        let roomLightsTarget = roomLightsTargets.firstMatch
        XCTAssertTrue(roomLightsTarget.waitForExistence(timeout: 3))
        XCTAssertEqual(roomLightsTargets.count, 1)
        app.buttons["Done"].tap()

        app.buttons["Close inspector"].tap()
        climate.tap()
        XCTAssertTrue(app.descendants(matching: .any)["dashboardCardHeightPicker"].waitForExistence(timeout: 3))

        app.buttons["Close inspector"].tap()
        XCTAssertFalse(app.descendants(matching: .any)["dashboardInspectorHeader"].exists)

        app.buttons["dashboardEditCancel"].tap()
        XCTAssertTrue(app.buttons["dashboardEditToggle"].waitForExistence(timeout: 3))
        XCTAssertFalse(app.buttons["dashboardCardEdit_light"].exists)

        app.buttons["dashboardEditToggle"].tap()
        app.buttons["dashboardStudioAddBlock"].tap()
        XCTAssertTrue(app.navigationBars["Add to Dashboard"].waitForExistence(timeout: 3))
        app.buttons["Cancel"].tap()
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
        for route in ["home", "gallery"] {
            let button = app.buttons["dashboardCatalogRoute_\(route)"]
            XCTAssertTrue(button.waitForExistence(timeout: 3))
            button.tap()
            XCTAssertTrue(app.buttons["Back"].waitForExistence(timeout: 3))
            app.buttons["Back"].tap()
        }
        app.buttons["dashboardCatalogRoute_gallery"].tap()
        app.buttons["dashboardCatalog_gauge"].tap()
        XCTAssertTrue(app.descendants(matching: .any)["dashboardCardConfiguration"].waitForExistence(timeout: 3))
        app.buttons["Back"].tap()
        app.buttons["Cancel"].tap()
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
}
