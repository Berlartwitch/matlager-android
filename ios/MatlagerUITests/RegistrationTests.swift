import XCTest

final class RegistrationTests: XCTestCase {
    @MainActor
    func testRegistrationWithoutBarcodeFormatsShortDate() {
        let app = XCUIApplication()
        app.launch()
        XCTAssertTrue(app.buttons["Legg til vare"].waitForExistence(timeout: 15))
        app.buttons["Legg til vare"].tap()

        let manual = app.navigationBars.buttons["Legg til uten strekkode"]
        XCTAssertTrue(manual.waitForExistence(timeout: 10))
        manual.tap()
        let name = app.textFields["Produktnavn"]
        XCTAssertTrue(name.waitForExistence(timeout: 10))
        name.tap()
        name.typeText("Hodelykt")
        let date = app.textFields["stock-date"]
        for _ in 0..<3 where !date.isHittable { app.swipeUp() }
        XCTAssertTrue(date.isHittable)
        date.tap()
        date.typeText("121229")
        XCTAssertEqual(date.value as? String, "12.12.29")

        let shelf = app.buttons["Ny hylle"]
        for _ in 0..<3 where !shelf.isHittable { app.swipeUp() }
        shelf.tap()
        let area = app.textFields["Område, f.eks. Matbod"]
        XCTAssertTrue(area.waitForExistence(timeout: 10))
        area.tap()
        area.typeText("Garasje")
        let shelfName = app.textFields["Hyllenavn"]
        shelfName.tap()
        shelfName.typeText("Hylle 1")
        app.navigationBars.buttons["Lagre hylle"].tap()
        let save = app.navigationBars.buttons["Lagre"]
        XCTAssertTrue(save.waitForExistence(timeout: 10))
        save.tap()
        let stock = app.tabBars.buttons["Lager"]
        let visible = XCTNSPredicateExpectation(predicate: NSPredicate(format: "hittable == true"), object: stock)
        XCTAssertEqual(XCTWaiter.wait(for: [visible], timeout: 10), .completed)
        stock.tap()
        let product = app.staticTexts["Hodelykt"]
        XCTAssertTrue(product.waitForExistence(timeout: 10))
        product.tap()
        XCTAssertTrue(app.staticTexts["Best før 12.12.2029"].waitForExistence(timeout: 10))
    }
}

