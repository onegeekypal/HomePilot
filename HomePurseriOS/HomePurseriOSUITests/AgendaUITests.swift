import XCTest

/// The Agenda's controls on a repository-less view model (`-agenda-ui-test`): no
/// network and no calendars, so these cover navigation and the controls themselves.
/// Runs on iPhone and iPad; the identifiers are the same in both layouts.
final class AgendaUITests: XCTestCase {
    private var app: XCUIApplication!

    override func setUpWithError() throws {
        continueAfterFailure = false
        app = XCUIApplication()
        app.launchArguments = ["-agenda-ui-test"]
        app.launch()
        XCTAssertTrue(picker.waitForExistence(timeout: 5))
    }

    private var picker: XCUIElement { app.segmentedControls["agendaViewPicker"] }
    private var dateButton: XCUIElement { app.buttons["agendaDateButton"] }

    // ── View picker and date ─────────────────────────────────────────────────

    func testViewPickerSwitchesViewsAndTheDateFollows() {
        // List always opens at today, so the views after it show the current period.
        select("List")
        waitForDate("Upcoming")

        select("Year")
        waitForDate(Date().formatted(.dateTime.year()))

        select("Month")
        waitForDate(Date().formatted(.dateTime.month(.abbreviated).year()))
        XCTAssertTrue(picker.buttons["Month"].isSelected)
    }

    func testTodayReturnsToTheCurrentPeriodAfterPaging() {
        select("List")
        select("Year")
        let thisYear = Date().formatted(.dateTime.year())
        waitForDate(thisYear)

        // A deliberate drag across the page: a fast flick is not reliable on iPad.
        let start = app.windows.firstMatch.coordinate(withNormalizedOffset: CGVector(dx: 0.8, dy: 0.5))
        let end = app.windows.firstMatch.coordinate(withNormalizedOffset: CGVector(dx: 0.2, dy: 0.5))
        start.press(forDuration: 0.1, thenDragTo: end)
        let nextYear = Calendar.current.date(byAdding: .year, value: 1, to: Date())!
        waitForDate(nextYear.formatted(.dateTime.year()))

        app.buttons["agendaTodayButton"].tap()
        waitForDate(thisYear)
    }

    func testDateButtonOpensTheDatePicker() {
        dateButton.tap()
        XCTAssertTrue(app.navigationBars["Pick a date"].waitForExistence(timeout: 3))
    }

    // ── iPad layout ──────────────────────────────────────────────────────────

    /// iPad's control row: date far left, view picker centred, calendars and Today far right.
    func testIPadControlRowSpreadsDateCentreAndTodayAcrossTheBar() throws {
        try XCTSkipIf(app.frame.width < 700, "The spread row is the iPad layout only")
        let date = dateButton.frame
        let pickerFrame = picker.frame
        let today = app.buttons["agendaTodayButton"].frame
        let calendars = app.buttons["agendaCalendarsMenu"].frame

        XCTAssertLessThan(date.maxX, pickerFrame.minX, "Date should sit left of the view picker")
        XCTAssertLessThan(pickerFrame.maxX, calendars.minX, "Calendars should sit right of the view picker")
        XCTAssertLessThan(calendars.maxX, today.minX + 1, "Calendars come before Today on the right")
        XCTAssertLessThan(today.minX, app.frame.maxX, "Today should be on screen")
        // The picker is centred within a few points.
        XCTAssertEqual(pickerFrame.midX, app.frame.midX, accuracy: 60, "View picker should be centred")
    }

    // ── Create ───────────────────────────────────────────────────────────────

    func testCreateButtonStartsANewEvent() {
        let create = app.buttons["agendaCreateButton"]
        XCTAssertTrue(create.waitForExistence(timeout: 3))
        create.tap()
        XCTAssertTrue(app.navigationBars["New Event"].waitForExistence(timeout: 3))
    }

    // ── Calendars ────────────────────────────────────────────────────────────

    func testCalendarsMenuOffersRefreshAndManageCalendars() {
        openCalendarsMenu()
        XCTAssertTrue(app.buttons["Refresh"].waitForExistence(timeout: 3))

        app.buttons["Manage Calendars…"].tap()
        let sheet = app.navigationBars["Calendars"]
        XCTAssertTrue(sheet.waitForExistence(timeout: 3))
        XCTAssertTrue(app.staticTexts["Home Assistant"].exists || app.staticTexts["HOME ASSISTANT"].exists)

        sheet.buttons["Done"].tap()
        XCTAssertFalse(sheet.waitForExistence(timeout: 1))
    }

    func testTogglingToDosKeepsTheCalendarsMenuOpen() {
        openCalendarsMenu()
        // A toggle inside a menu is a button with a selected state.
        let todos = app.buttons["To-Dos on Calendar"].firstMatch
        XCTAssertTrue(todos.waitForExistence(timeout: 3))
        let before = todos.isSelected
        todos.tap()
        // The menu stays open so several calendars can be toggled in one go.
        XCTAssertTrue(todos.waitForExistence(timeout: 1))
        XCTAssertNotEqual(todos.isSelected, before)
        // Restore, so the persisted preference is as it was.
        todos.tap()
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private func select(_ view: String) {
        picker.buttons[view].tap()
    }

    private func openCalendarsMenu() {
        let menu = app.buttons["agendaCalendarsMenu"]
        XCTAssertTrue(menu.waitForExistence(timeout: 3))
        menu.tap()
    }

    /// The date button's label updates after the view model publishes the new state.
    private func waitForDate(_ label: String, file: StaticString = #filePath, line: UInt = #line) {
        let matches = NSPredicate(format: "label == %@", label)
        let expectation = XCTNSPredicateExpectation(predicate: matches, object: dateButton)
        let result = XCTWaiter.wait(for: [expectation], timeout: 3)
        XCTAssertEqual(result, .completed, "Date shows \"\(dateButton.label)\", expected \"\(label)\"", file: file, line: line)
    }
}
