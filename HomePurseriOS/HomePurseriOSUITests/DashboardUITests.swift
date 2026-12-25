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
        XCTAssertTrue(connectedApp.buttons["pageEditToggle"].waitForExistence(timeout: 5))
        XCTAssertFalse(connectedApp.descendants(matching: .any)["dashboardConnectionBanner"].exists)
    }


    func testBackgroundStylePersistsAcrossTabs() {
        let app = XCUIApplication()
        app.launchArguments.append("-global-background-ui-test")
        app.launch()

        openProfile(in: app)

        let backgroundLink = app.descendants(matching: .any)["profileBackgroundPicker"]
        scroll(app, to: backgroundLink)
        backgroundLink.tap()

        XCTAssertTrue(app.navigationBars["Background"].waitForExistence(timeout: 3))
        let settings = app.collectionViews.firstMatch
        let plain = settings.buttons["backgroundStyle.plain"]
        let sky = settings.buttons["backgroundStyle.sky"]
        XCTAssertTrue(plain.waitForExistence(timeout: 3))
        // A previous run may have left Sky light selected.
        plain.tap()
        XCTAssertEqual(plain.value as? String, "Selected")

        sky.tap()
        XCTAssertEqual(sky.value as? String, "Selected")
        for label in ["Time of day", "Weather", "Season"] {
            scroll(settings, to: settings.switches[label])
        }

        goBack(from: "Background", in: app)
        app.navigationBars["Profile"].buttons["Done"].tap()
        selectTab("Agenda", in: app)
        XCTAssertTrue(app.buttons["agendaDateButton"].waitForExistence(timeout: 5))

        openProfile(in: app)
        scroll(app, to: backgroundLink)
        backgroundLink.tap()
        XCTAssertTrue(sky.waitForExistence(timeout: 3))
        XCTAssertEqual(sky.value as? String, "Selected")

        plain.tap()
        XCTAssertEqual(plain.value as? String, "Selected")
        scroll(settings, to: settings.buttons["backgroundStyle.tilt"])
        settings.swipeUp()
        XCTAssertFalse(settings.staticTexts["Sky follows"].exists)
        XCTAssertFalse(settings.switches["Time of day"].exists)
    }


    func testConnectionsAreReachedOnlyFromTheProfile() {
        let app = XCUIApplication()
        app.launchArguments.append("-global-background-ui-test")
        app.launch()

        XCTAssertTrue(app.buttons["accountToolbarButton"].waitForExistence(timeout: 5))
        XCTAssertFalse(app.buttons["Connections"].exists, "Connections should not be in the toolbar")

        openProfile(in: app)
        let section = app.staticTexts.matching(NSPredicate(format: "label ==[c] %@", "Connections")).firstMatch
        scroll(app, to: section)
    }


    func testProfileAddConnectionKeepsManualHTTPConsent() {
        let app = XCUIApplication()
        app.launchArguments.append("-global-background-ui-test")
        app.launch()

        openProfile(in: app)
        let addConnection = app.buttons["Add connection"]
        scroll(app, to: addConnection)
        addConnection.tap()

        XCTAssertTrue(app.navigationBars["Discover Servers"].waitForExistence(timeout: 5))
        let connect = app.buttons["Connect"]
        XCTAssertFalse(connect.isEnabled)
        let address = app.textFields.firstMatch
        address.tap()
        address.typeText("http://home.example:8123")
        connect.tap()

        XCTAssertTrue(app.buttons["Allow HTTP for this address"].waitForExistence(timeout: 5))
    }

    func testSampleRegistriesAndMessagesAreReachableFromTabs() {
        let app = XCUIApplication()
        app.launchArguments.append("-global-background-ui-test")
        app.launch()

        selectTab("Registries", in: app)
        let livingRoom = app.staticTexts["Living Room"]
        XCTAssertTrue(livingRoom.waitForExistence(timeout: 5))
        livingRoom.tap()
        XCTAssertTrue(app.staticTexts["Hue Bridge"].waitForExistence(timeout: 5))
        goBack(from: "Living Room", in: app)

        let registryPicker = app.segmentedControls["registriesPicker"]
        let devices = registryPicker.buttons["Devices"]
        XCTAssertTrue(devices.wait(for: \.isHittable, toEqual: true, timeout: 5))
        devices.tap()
        XCTAssertTrue(app.staticTexts["Thermostat"].waitForExistence(timeout: 5))
        registryPicker.buttons["Entities"].tap()
        XCTAssertTrue(app.staticTexts["Living Room Light"].waitForExistence(timeout: 5))

        selectTab("Messages", in: app)
        XCTAssertTrue(app.staticTexts["Messages aren't available yet."].waitForExistence(timeout: 5))
    }

    func testOpenSourceLicencesOpenFromTheProfile() {
        let app = XCUIApplication()
        app.launchArguments.append("-global-background-ui-test")
        app.launch()

        openProfile(in: app)
        let link = app.descendants(matching: .any)["openSourceLicencesButton"].firstMatch
        scroll(app, to: link)
        link.tap()

        XCTAssertTrue(app.navigationBars["Open source licences"].waitForExistence(timeout: 3))
        let search = app.searchFields.firstMatch
        XCTAssertTrue(search.waitForExistence(timeout: 3))
        search.tap()
        search.typeText("RxSwift")
        // The bundled licence text, in full, on the component's own page.
        let row = app.descendants(matching: .any)["licence.rxswift"].firstMatch
        XCTAssertTrue(row.waitForExistence(timeout: 3))
        row.tap()
        XCTAssertTrue(app.navigationBars["RxSwift"].waitForExistence(timeout: 3))
        let text = app.staticTexts.matching(NSPredicate(format: "label CONTAINS %@", "Permission is hereby granted"))
        XCTAssertTrue(text.firstMatch.waitForExistence(timeout: 3))
    }


    private func openProfile(in app: XCUIApplication) {
        let accountButton = app.buttons["accountToolbarButton"]
        XCTAssertTrue(accountButton.waitForExistence(timeout: 5))
        accountButton.tap()
    }

    private func selectTab(_ title: String, in app: XCUIApplication) {
        // Adaptive tabs can be sidebar rows or buttons outside a TabBar.
        let sidebarRow = app.cells[title].firstMatch
        if sidebarRow.exists && sidebarRow.isHittable {
            sidebarRow.tap()
            return
        }

        let button = app.buttons.matching(NSPredicate(format: "label == %@", title)).firstMatch
        XCTAssertTrue(button.wait(for: \.isHittable, toEqual: true, timeout: 5), "Tab is unavailable: \(title)")
        button.tap()
    }

    private func goBack(from title: String, in app: XCUIApplication) {
        // iPhone Duo exposes its floating back button outside the navigation bar.
        let floatingBack = app.buttons["BackButton"].firstMatch
        if floatingBack.exists && floatingBack.isHittable {
            floatingBack.tap()
        } else {
            app.navigationBars[title].buttons.firstMatch.tap()
        }
    }


    private func scroll(_ container: XCUIElement, to element: XCUIElement) {
        _ = element.waitForExistence(timeout: 1)
        for _ in 0..<5 where !(element.exists && element.isHittable) {
            container.swipeUp()
        }
        XCTAssertTrue(element.exists && element.isHittable, "Not found by scrolling: \(element)")
    }

    /// A tap outside an open menu only closes it.

    func testHomeNavigatesToRoomsAndCategories() {
        let app = XCUIApplication()
        app.launchArguments = ["-pages-ui-test"]
        app.launch()
        XCTAssertTrue(app.descendants(matching: .any)["statusChip_Lights"].waitForExistence(timeout: 5))
        app.descendants(matching: .any)["statusChip_Lights"].tap()
        XCTAssertTrue(app.buttons["pageBackHome"].waitForExistence(timeout: 3))
        XCTAssertTrue(app.buttons["bulkAction_category:Lights"].exists)
        app.buttons["pageBackHome"].tap()
        let room = app.descendants(matching: .any)["roomCard_living_room"]
        XCTAssertTrue(room.waitForExistence(timeout: 3))
        app.swipeUp()
        room.tap()
        XCTAssertTrue(app.descendants(matching: .any)["pageSection_room:living_room"].waitForExistence(timeout: 3))
    }

    func testEditingRemovesUndoesAndAddsOnHome() {
        let app = XCUIApplication()
        app.launchArguments = ["-pages-ui-test"]
        app.launch()
        let edit = app.buttons["pageEditToggle"]
        XCTAssertTrue(edit.waitForExistence(timeout: 5))
        edit.tap()
        XCTAssertTrue(app.buttons["pageEditDone"].waitForExistence(timeout: 3))
        XCTAssertFalse(app.buttons["pageEditUndo"].isEnabled)

        let remove = app.buttons.matching(NSPredicate(format: "identifier BEGINSWITH 'editRemove_'")).firstMatch
        XCTAssertTrue(remove.waitForExistence(timeout: 3))
        let before = app.buttons.matching(NSPredicate(format: "identifier BEGINSWITH 'editRemove_'")).count
        remove.tap()
        XCTAssertEqual(app.buttons.matching(NSPredicate(format: "identifier BEGINSWITH 'editRemove_'")).count, before - 1)
        app.buttons["pageEditUndo"].tap()
        XCTAssertEqual(app.buttons.matching(NSPredicate(format: "identifier BEGINSWITH 'editRemove_'")).count, before)

        app.buttons["editAdd_favourites"].tap()
        XCTAssertTrue(app.descendants(matching: .any)["addWidgetSheet"].waitForExistence(timeout: 3))
        let candidate = app.buttons.matching(NSPredicate(format: "identifier BEGINSWITH 'addCandidate_'")).firstMatch
        XCTAssertTrue(candidate.waitForExistence(timeout: 3))
        candidate.tap()
        app.buttons["addWidgetsConfirm"].tap()
        XCTAssertEqual(app.buttons.matching(NSPredicate(format: "identifier BEGINSWITH 'editRemove_'")).count, before + 1)

        app.buttons["pageEditDone"].tap()
        XCTAssertTrue(edit.waitForExistence(timeout: 3))
    }

    func testCreatingACustomDashboardAndAddingADevice() {
        let app = XCUIApplication()
        app.launchArguments = ["-pages-ui-test"]
        app.launch()
        let newButton = app.buttons["newDashboardButton"]
        XCTAssertTrue(app.buttons["pageEditToggle"].waitForExistence(timeout: 5))
        for _ in 0..<4 where !newButton.isHittable { app.swipeUp() }
        newButton.tap()

        let name = app.textFields["newDashboardName"]
        XCTAssertTrue(name.waitForExistence(timeout: 3))
        name.typeText("Evening")
        app.buttons["newDashboardCreate"].tap()

        XCTAssertTrue(app.buttons["customDashboardAddDevices"].waitForExistence(timeout: 3))
        app.buttons["customDashboardAddDevices"].tap()
        let add = app.buttons.matching(NSPredicate(format: "identifier BEGINSWITH 'editAdd_'")).firstMatch
        XCTAssertTrue(add.waitForExistence(timeout: 3))
        add.tap()
        let candidate = app.buttons.matching(NSPredicate(format: "identifier BEGINSWITH 'addCandidate_'")).firstMatch
        XCTAssertTrue(candidate.waitForExistence(timeout: 3))
        candidate.tap()
        app.buttons["addWidgetsConfirm"].tap()
        app.buttons["pageEditDone"].tap()

        XCTAssertTrue(app.buttons["pageEditToggle"].waitForExistence(timeout: 3))
        // The dashboard is no longer empty: its section shows, and the empty-state button is gone.
        XCTAssertFalse(app.buttons["customDashboardAddDevices"].exists)
        XCTAssertTrue(app.descendants(matching: .any).matching(NSPredicate(format: "identifier BEGINSWITH 'pageSection_'")).firstMatch.exists)
    }

    func testRoomCardsCanBeHiddenShownAndCustomised() {
        let app = XCUIApplication()
        app.launchArguments = ["-pages-ui-test"]
        app.launch()
        let edit = app.buttons["pageEditToggle"]
        XCTAssertTrue(edit.waitForExistence(timeout: 5))
        edit.tap()

        let hide = app.buttons["roomHide_bathroom"]
        for _ in 0..<4 where !hide.isHittable { app.swipeUp() }
        hide.tap()
        XCTAssertFalse(app.buttons["roomHide_bathroom"].exists)
        let show = app.buttons["showHiddenRooms"]
        XCTAssertTrue(show.waitForExistence(timeout: 3))
        show.tap()
        app.buttons["Bathroom"].firstMatch.tap()
        XCTAssertTrue(app.buttons["roomHide_bathroom"].waitForExistence(timeout: 3))

        // Tapping a card in edit mode customises it.
        let kitchen = app.descendants(matching: .any)["roomCard_kitchen"]
        for _ in 0..<3 where !kitchen.isHittable { app.swipeUp() }
        kitchen.tap()
        XCTAssertTrue(app.buttons["roomCustomiseDone"].waitForExistence(timeout: 3))
        app.segmentedControls["roomCustomiseSize"].buttons["Wide"].tap()
        app.buttons["roomCustomiseDone"].tap()
        XCTAssertEqual(app.buttons["roomSize_kitchen"].label, "Size, Wide")

        app.buttons["pageEditDone"].tap()
        XCTAssertTrue(edit.waitForExistence(timeout: 3))
    }
}

