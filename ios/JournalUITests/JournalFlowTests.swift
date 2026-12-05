// SPDX-License-Identifier: GPL-3.0-only
import XCTest

final class JournalFlowTests: XCTestCase {
    @MainActor
    func testCreateExperienceWithIntakeAndReopen() {
        let app = XCUIApplication()
        app.launchArguments += ["-AppleLanguages", "(en)", "-AppleLocale", "en_US"]
        app.launch()
        let newExperience = app.buttons["journal.newExperience"]
        XCTAssertTrue(newExperience.waitForExistence(timeout: 15))
        newExperience.tap()

        let title = app.textFields["experience.title"]
        XCTAssertTrue(title.waitForExistence(timeout: 10))
        title.tap()
        title.typeText("Simulator journal sample")

        let addIntake = app.buttons["experience.newIntake"]
        if !addIntake.isHittable { app.swipeUp() }
        XCTAssertTrue(addIntake.isHittable)
        addIntake.tap()
        let substance = app.textFields["intake.substance"]
        XCTAssertTrue(substance.waitForExistence(timeout: 10))
        substance.tap()
        substance.typeText("Sample substance")
        app.buttons["intake.save"].tap()

        let save = app.buttons["experience.save"]
        XCTAssertTrue(save.waitForExistence(timeout: 10))
        save.tap()
        let entry = app.buttons.matching(NSPredicate(format: "label CONTAINS %@", "Simulator journal sample")).firstMatch
        XCTAssertTrue(entry.waitForExistence(timeout: 12))
        entry.tap()
        XCTAssertTrue(app.navigationBars["Simulator journal sample"].waitForExistence(timeout: 10))
        XCTAssertTrue(app.staticTexts["Substance timeline"].exists)

        app.terminate()
        app.launch()
        XCTAssertTrue(entry.waitForExistence(timeout: 15), "The journal record should survive app restart.")
    }
}
