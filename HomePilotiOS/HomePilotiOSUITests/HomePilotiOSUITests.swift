//
//  HomePilotiOSUITests.swift
//  HomePilotiOSUITests
//
//  UI tests for the Home Pilot iOS application.
//  Each test launches the app fresh and verifies key interface elements
//  using the accessibility identifiers that are set on the SwiftUI views.
//

import XCTest

final class HomePilotiOSUITests: XCTestCase {

    private var app: XCUIApplication!

    // MARK: - Setup / Teardown

    override func setUpWithError() throws {
        continueAfterFailure = false
        app = XCUIApplication()
        // Launch with a flag so the app can skip network calls in UI-test mode if desired.
        app.launchArguments = ["--uitesting"]
        app.launch()
    }

    override func tearDownWithError() throws {
        app = nil
    }

    // MARK: - App launch

    /// Verifies that the application starts and is in the foreground.
    func testAppLaunchesSuccessfully() throws {
        XCTAssertEqual(app.state, .runningForeground)
    }

    // MARK: - Tab bar

    /// Verifies the tab bar is present on launch.
    func testTabBarExists() throws {
        XCTAssertTrue(app.tabBars.firstMatch.exists)
    }

    /// Verifies all expected tabs are present in the tab bar.
    func testAllTabsPresent() throws {
        let tabBar = app.tabBars.firstMatch
        XCTAssertTrue(tabBar.buttons["Home"].exists, "Home tab should be visible")
        XCTAssertTrue(tabBar.buttons["Registries"].exists, "Registries tab should be visible")
        XCTAssertTrue(tabBar.buttons["Servers"].exists, "Servers tab should be visible")
        XCTAssertTrue(tabBar.buttons["Messages"].exists, "Messages tab should be visible")
        XCTAssertTrue(tabBar.buttons["Profile"].exists, "Profile tab should be visible")
    }

    // MARK: - Home tab

    /// Verifies the Home tab is selected by default on launch.
    func testHomeTabIsSelectedOnLaunch() throws {
        let homeTab = app.tabBars.buttons["Home"]
        XCTAssertTrue(homeTab.isSelected, "Home tab should be selected on launch")
    }

    /// Verifies the 'Add Favourite' button exists on the Home screen.
    func testHomeAddFavouriteButtonExists() throws {
        // Home tab is already selected on launch, so no tap needed.
        let addButton = app.buttons["addFavouriteButton"]
        XCTAssertTrue(addButton.exists, "'Add Favourite' button should be visible on the Home screen")
    }

    // MARK: - Registries tab

    /// Verifies navigation to the Registries tab shows the segmented picker.
    func testNavigateToRegistriesTab() throws {
        app.tabBars.buttons["Registries"].tap()
        let picker = app.segmentedControls["registriesPicker"]
        XCTAssertTrue(picker.exists, "Registries segmented control should be visible")
    }

    /// Verifies the Registries segmented control has Areas, Devices and Entities segments.
    func testRegistriesSegmentsPresent() throws {
        app.tabBars.buttons["Registries"].tap()
        let picker = app.segmentedControls["registriesPicker"]
        XCTAssertTrue(picker.buttons["Areas"].exists, "Areas segment should exist")
        XCTAssertTrue(picker.buttons["Devices"].exists, "Devices segment should exist")
        XCTAssertTrue(picker.buttons["Entities"].exists, "Entities segment should exist")
    }

    /// Verifies tapping the Devices segment selects it.
    func testRegistriesSwitchToDevices() throws {
        app.tabBars.buttons["Registries"].tap()
        let picker = app.segmentedControls["registriesPicker"]
        picker.buttons["Devices"].tap()
        XCTAssertTrue(picker.buttons["Devices"].isSelected, "Devices segment should be selected after tapping")
    }

    /// Verifies tapping the Entities segment selects it.
    func testRegistriesSwitchToEntities() throws {
        app.tabBars.buttons["Registries"].tap()
        let picker = app.segmentedControls["registriesPicker"]
        picker.buttons["Entities"].tap()
        XCTAssertTrue(picker.buttons["Entities"].isSelected, "Entities segment should be selected after tapping")
    }

    // MARK: - Servers (Discovery) tab

    /// Verifies navigation to the Servers tab shows the Discover Servers navigation title.
    func testNavigateToServersTab() throws {
        app.tabBars.buttons["Servers"].tap()
        XCTAssertTrue(
            app.navigationBars["Discover Servers"].exists,
            "Navigation bar titled 'Discover Servers' should be visible"
        )
    }

    /// Verifies the Discover button is present on the Servers screen.
    func testDiscoverButtonExists() throws {
        app.tabBars.buttons["Servers"].tap()
        let discoverButton = app.buttons["discoverButton"]
        XCTAssertTrue(discoverButton.exists, "'Discover' button should be present in the Servers tab")
    }

    // MARK: - Messages tab

    /// Verifies navigation to the Messages tab.
    func testNavigateToMessagesTab() throws {
        app.tabBars.buttons["Messages"].tap()
        XCTAssertTrue(
            app.staticTexts["Messages"].exists,
            "Messages placeholder text should be visible"
        )
    }

    // MARK: - Profile tab

    /// Verifies navigation to the Profile tab.
    func testNavigateToProfileTab() throws {
        app.tabBars.buttons["Profile"].tap()
        XCTAssertTrue(
            app.staticTexts["Profile"].exists,
            "Profile placeholder text should be visible"
        )
    }
}
