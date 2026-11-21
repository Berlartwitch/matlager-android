import XCTest
import UIKit
@testable import Matlager

final class InventoryTests: XCTestCase {
    @MainActor
    func testDatedWithdrawalAndUndoSurviveRelaunch() throws {
        let directory = FileManager.default.temporaryDirectory.appendingPathComponent(newID())
        defer { try? FileManager.default.removeItem(at: directory) }
        let store = StockStore(directory: directory)
        let shelf = try store.saveShelf(areaName: "Matbod", shelfName: "Hylle 1")
        let product = Product(name: "Ris", preferredLocationId: shelf)
        let undated = Batch(productId: product.id, quantity: 2, dateKind: .bestBefore, locationId: shelf, notes: "")
        let dated = Batch(productId: product.id, quantity: 3, dateKind: .bestBefore,
                          dateEpochDay: try StockDate.parse("15.06.2027"), locationId: shelf, notes: "")
        try store.save(product: product, batch: undated, photo: nil)
        try store.save(product: product, batch: dated, photo: nil)
        XCTAssertThrowsError(try store.withdraw(productID: product.id, quantity: 6, batchID: nil))
        try store.withdraw(productID: product.id, quantity: 3, batchID: nil)
        let reopened = StockStore(directory: directory)
        XCTAssertEqual(reopened.inventory.stock(product.id), [undated])
        try reopened.undoWithdrawal()
        XCTAssertEqual(reopened.inventory.stock(product.id), [dated, undated])
    }

    @MainActor
    func testAndroidZipRestoresImagesShelvesAndOptionalFields() throws {
        let directory = FileManager.default.temporaryDirectory.appendingPathComponent(newID())
        try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        defer { try? FileManager.default.removeItem(at: directory) }
        let source = directory.appendingPathComponent("Android.zip")
        try XCTUnwrap(Data(base64Encoded: "UEsDBBQAAAAIAK2ta11baEERJwEAAC4CAAAOAAAAaW52ZW50b3J5Lmpzb251UcFKw0AQ/ZWyZxFaD4I3Q1MNKoLpRaTINDtJtm5242aihNJ/d2YbiLV4SubNe2/ezO5V6UMDpG5mij8WKgzqYqa+MHTGO4YXXEFA6Pj/ba+MFioIx0GDUtxBgG6H6rBh0PoCiJUn9FqNJtm5+n6wFmfzo7oNXvcFnYhbYW8hFF6LwPXW/pYzaocPEpJpOP7K2NgQ8HLXVtLQWEJvaQmED8ZF1yTN1+9Junp+SVUcjCWGgPpxzJ+NwWOsLVBR40mqrZriZlPOzx4cGRrGw+n/J0orbX1RL2GY1rJ/xsumnuJoJUXBRyTUt/Jg88VVTNc77SeHDomMq0SxV1Tj8Uz5a75On8QhYMOB+HkZLsF2yNg3BMcaTiLo9SHaoEtk7UzHvXnhzeEHUEsDBBQAAAAIAK2ta11lGpDuvAEAAHgCAAAPAAAAaW1hZ2VzL2x5a3QuanBn+3/j/wMGAS83TzcGRkYGBkYgZPh/m8GZgYONjZ2NlYOdnZ2Tk4OLR4SXh5ubR1JImF9EVkpeTlZKRkZBRU9dQUlHWUZGw1xTx8DQxMREXt3S1sLIRs/YxAhkCCMnJycPN48EL6+EkaKMohHJ4P8BBkEOBiBkZlRiYBJkZBZk/H+EQR7oTlZGMGCAAkYmZhZWNnYOTi5uoIKtAgxMjMzMTCzMrKwsLEDZWqA8A4sgq5CioSObcGAiu1KhiFHjxIUcyk4bD4oGXfygYpxU1MTJJSYuISmlqqauoallYmpmbmFp5ezi6ubu4ekVHBIaFh4RGZWckpqWnpGZVVxSWlZeUVnV3NLa1t7R2TVp8pSp06bPmDlr0eIlS5ctX7Fy1abNW7Zu275j565Dh48cPXb8xMlTly5fuXrt+o2btx4+evzk6bPnL16++vjp85ev377/+PkL5C9GBmZGGMDqL0Ggv5hYWJhZ2EH+YmQqBykQZGFVNGQTcgxkTywUVjJq5BBxmrhw40FOZeOgD6JJRRe5xFRMHqp+BHkN7DPiPNZEls/gHkP46xYDDzMjMPKYBRnsGZ6uWNR15uP5/zcBUEsBAhQAFAAAAAgAra1rXVtoQREnAQAALgIAAA4AAAAAAAAAAAAAAIABAAAAAGludmVudG9yeS5qc29uUEsBAhQAFAAAAAgAra1rXWUakO68AQAAeAIAAA8AAAAAAAAAAAAAAIABUwEAAGltYWdlcy9seWt0LmpwZ1BLBQYAAAAAAgACAHkAAAA8AwAAAAA=")).write(to: source)
        let prepared = try StockBackup.prepare(source)
        let store = StockStore(directory: directory.appendingPathComponent("store"))
        try store.restore(prepared)
        let product = try XCTUnwrap(store.inventory.products.first)
        let batch = try XCTUnwrap(store.inventory.batches.first)
        XCTAssertEqual(product.name, "Hodelykt")
        XCTAssertNil(product.barcode)
        XCTAssertNil(batch.dateEpochDay)
        XCTAssertEqual(batch.quantity, 2)
        XCTAssertEqual(store.inventory.locationName(batch.locationId), "Garasje / Hylle 1")
        let image = store.images.appendingPathComponent(try XCTUnwrap(product.imageFile))
        XCTAssertNotNil(UIImage(contentsOfFile: image.path))

        let exported = directory.appendingPathComponent("iPhone.zip")
        try StockBackup.make(inventory: store.inventory, images: store.images, at: exported)
        let roundTrip = try StockBackup.prepare(exported)
        XCTAssertEqual(roundTrip.inventory, store.inventory)
    }

    @MainActor
    func testCSVReimportCannotRestoreConsumedItems() throws {
        let directory = FileManager.default.temporaryDirectory.appendingPathComponent(newID())
        defer { try? FileManager.default.removeItem(at: directory) }
        let store = StockStore(directory: directory)
        let shelf = try store.saveShelf(areaName: "Bod", shelfName: "Øverst")
        let product = Product(name: "Del; \"spesial\"", preferredLocationId: shelf)
        let batch = Batch(productId: product.id, quantity: 2, dateKind: .bestBefore, locationId: shelf, notes: "Linje 1\nLinje 2")
        try store.save(product: product, batch: batch, photo: nil)
        let csv = Data(StockCSV.export(store.inventory).utf8)
        var imported = Inventory()
        XCTAssertEqual(try StockCSV.add(csv, to: &imported), 1)
        XCTAssertEqual(imported.products.first?.name, product.name)
        XCTAssertEqual(imported.batches.first?.notes, batch.notes)
        try store.withdraw(productID: product.id, quantity: 2, batchID: nil)
        try store.change { XCTAssertEqual(try StockCSV.add(csv, to: &$0), 0) }
        XCTAssertTrue(store.inventory.batches.isEmpty)
    }

    @MainActor
    func testReminderCadenceAndFiltering() {
        var inventory = Inventory()
        inventory.settings.intervalDays = 3
        inventory.settings.notifyBestBefore = false
        inventory.settings.notifyExpired = false
        inventory.batches = [
            Batch(productId: "one", quantity: 1, dateKind: .useBy, dateEpochDay: 106, locationId: "a", notes: ""),
            Batch(productId: "two", quantity: 1, dateKind: .bestBefore, dateEpochDay: 106, locationId: "b", notes: "")
        ]
        let reminders = DateReminders.schedule(inventory, from: 100)
        XCTAssertEqual(reminders.map { $0.0 }, [100, 103, 106])
        XCTAssertTrue(reminders.allSatisfy { $0.1 == 1 })
        XCTAssertTrue(DateReminders.schedule(inventory, from: 107).isEmpty)
    }

    func testDateEntryValidatesCalendarAndAllowsBlank() throws {
        XCTAssertNil(try StockDate.parse(""))
        let expected = try StockDate.parse("12.12.2029")
        for input in ["121229", "12.12.29", "12122029", "2029-12-12"] {
            XCTAssertEqual(try StockDate.parse(input), expected)
        }
        XCTAssertEqual(StockDate.keyboardText("121229"), "12.12.29")
        XCTAssertEqual(StockDate.keyboardText("12121"), "12.12.1")
        XCTAssertEqual(StockDate.keyboardText("12.12.1999"), "12.12.1999")
        XCTAssertEqual(StockDate.entryText(try XCTUnwrap(expected)), "12.12.29")
        XCTAssertThrowsError(try StockDate.parse("310229"))
        XCTAssertEqual(try StockDate.parse("29022028"), try StockDate.parse("29.02.2028"))
        XCTAssertThrowsError(try StockDate.parse("31.02.2027"))
        XCTAssertEqual(try StockDate.parse("31.12.2200"), StockDate.allowed.upperBound)
    }
}

