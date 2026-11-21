import Combine
import Foundation

@MainActor
final class StockStore: ObservableObject {
    @Published private(set) var inventory = Inventory()
    @Published private(set) var loadError: String?
    let directory: URL
    var images: URL { directory.appendingPathComponent("images", isDirectory: true) }
    private var database: URL { directory.appendingPathComponent("inventory.json") }

    init(directory: URL? = nil) {
        self.directory = directory ?? URL.applicationSupportDirectory.appendingPathComponent("Matlager", isDirectory: true)
        do {
            try FileManager.default.createDirectory(at: images, withIntermediateDirectories: true)
            if FileManager.default.fileExists(atPath: database.path) {
                let loaded = try JSONDecoder().decode(Inventory.self, from: Data(contentsOf: database))
                try loaded.validate()
                inventory = loaded
            }
        } catch {
            loadError = "Kunne ikke åpne det lagrede matlageret. Gjenopprett en sikkerhetskopi i Innstillinger."
        }
    }

    func change(_ update: (inout Inventory) throws -> Void) throws {
        if let loadError { throw InventoryError(loadError) }
        var updated = inventory
        try update(&updated)
        try commit(updated)
    }

    private func commit(_ inventory: Inventory) throws {
        var updated = inventory
        updated.version = 2
        try updated.validate()
        let neededImages = try updated.imageNames()
        try JSONEncoder().encode(updated).write(to: database, options: .atomic)
        self.inventory = updated
        loadError = nil
        if let files = try? FileManager.default.contentsOfDirectory(at: images, includingPropertiesForKeys: nil) {
            for file in files where validImageName(file.lastPathComponent) && !neededImages.contains(file.lastPathComponent) {
                try? FileManager.default.removeItem(at: file)
            }
        }
    }

    func save(product: Product, batch: Batch?, photo: Data?) throws {
        var edited = product
        edited.name = try cleanName(edited.name)
        var newImage: URL?
        if let photo {
            let filename = newID() + ".jpg"
            let url = images.appendingPathComponent(filename)
            try photo.write(to: url, options: .atomic)
            newImage = url
            edited.imageFile = filename
        }
        do {
            try change { data in
                if let index = data.products.firstIndex(where: { $0.id == edited.id }) {
                    data.products[index] = edited
                } else {
                    data.products.append(edited)
                }
                if let batch {
                    if let index = data.batches.firstIndex(where: { $0.id == batch.id }) {
                        data.batches[index] = batch
                    } else {
                        data.batches.append(batch)
                        data.settings.lastLocationId = batch.locationId
                    }
                    data.markSeen(batch.id)
                }
            }
        } catch {
            if let newImage { try? FileManager.default.removeItem(at: newImage) }
            throw error
        }
    }

    func withdraw(productID: String, quantity: Int, batchID: String?) throws {
        try change { data in
            let stock = data.stock(productID).filter { batchID == nil || $0.id == batchID }
            guard (1...1_000_000).contains(quantity), stock.reduce(0, { $0 + $1.quantity }) >= quantity else {
                throw InventoryError("Skriv et antall mellom 1 og det du har på lager.")
            }
            var remaining = quantity
            var undo = data
            undo.undo = nil
            undo.batches = []
            undo.products = undo.products.filter { $0.id == productID }
            for batch in stock where remaining > 0 {
                let taken = min(remaining, batch.quantity)
                remaining -= taken
                guard let index = data.batches.firstIndex(where: { $0.id == batch.id }) else { continue }
                var part = batch
                part.quantity = taken
                undo.batches.append(part)
                data.markSeen(batch.id)
                if taken == batch.quantity { data.batches.remove(at: index) }
                else { data.batches[index].quantity -= taken }
            }
            data.undo = String(decoding: try JSONEncoder().encode(undo), as: UTF8.self)
        }
    }

    func undoWithdrawal() throws {
        try change { data in
            guard let undo = try data.undoInventory() else { return }
            for var part in undo.batches {
                guard let oldShelf = undo.locations.first(where: { $0.id == part.locationId }),
                      let oldArea = undo.areas.first(where: { $0.id == oldShelf.areaId }),
                      var oldProduct = undo.products.first(where: { $0.id == part.productId }) else {
                    throw InventoryError("Uttaket kan ikke angres.")
                }
                let area = data.areas.first { $0.id == oldArea.id || $0.name.caseInsensitiveCompare(oldArea.name) == .orderedSame }
                if area == nil { data.areas.append(oldArea) }
                var shelf = oldShelf
                shelf.areaId = area?.id ?? oldArea.id
                if let existing = data.locations.first(where: {
                    $0.id == shelf.id || ($0.areaId == shelf.areaId && $0.name.caseInsensitiveCompare(shelf.name) == .orderedSame)
                }) { shelf = existing }
                else { data.locations.append(shelf) }
                part.locationId = shelf.id
                if !data.products.contains(where: { $0.id == oldProduct.id }) {
                    oldProduct.preferredLocationId = shelf.id
                    data.products.append(oldProduct)
                }
                if let index = data.batches.firstIndex(where: { $0.id == part.id }) {
                    var equivalent = data.batches[index]
                    equivalent.quantity = part.quantity
                    if equivalent == part { data.batches[index].quantity += part.quantity }
                    else { part.id = newID(); data.batches.append(part) }
                } else { data.batches.append(part) }
                data.markSeen(part.id)
            }
            data.undo = nil
        }
    }

    @discardableResult
    func saveShelf(areaName: String, shelfName: String, existing: Shelf? = nil) throws -> String {
        let areaName = try cleanName(areaName), shelfName = try cleanName(shelfName)
        let id = existing?.id ?? newID()
        try change { data in
            let area = data.areas.first { $0.name.caseInsensitiveCompare(areaName) == .orderedSame }
                ?? Area(name: areaName)
            if !data.areas.contains(where: { $0.id == area.id }) { data.areas.append(area) }
            let shelf = Shelf(id: id, areaId: area.id, name: shelfName)
            if let index = data.locations.firstIndex(where: { $0.id == id }) { data.locations[index] = shelf }
            else { data.locations.append(shelf) }
        }
        return id
    }

    func deleteShelf(_ shelf: Shelf) throws {
        try change { data in
            guard !data.batches.contains(where: { $0.locationId == shelf.id }) else {
                throw InventoryError("Flytt varene før du sletter hyllen.")
            }
            data.locations.removeAll { $0.id == shelf.id }
            for index in data.products.indices where data.products[index].preferredLocationId == shelf.id {
                data.products[index].preferredLocationId = nil
            }
        }
    }

    func saveArea(name: String, id: String? = nil) throws {
        let name = try cleanName(name)
        try change { data in
            if let id {
                guard let index = data.areas.firstIndex(where: { $0.id == id }) else {
                    throw InventoryError("Området finnes ikke lenger.")
                }
                data.areas[index].name = name
            } else { data.areas.append(Area(name: name)) }
        }
    }

    func deleteArea(_ area: Area) throws {
        try change { data in
            guard !data.locations.contains(where: { $0.areaId == area.id }) else {
                throw InventoryError("Flytt eller slett hyllene før du sletter området.")
            }
            data.areas.removeAll { $0.id == area.id }
        }
    }

    func restore(_ prepared: PreparedBackup) throws {
        try FileManager.default.createDirectory(at: images, withIntermediateDirectories: true)
        var written: [URL] = []
        do {
            var updated = prepared.inventory
            let oldImages = try updated.imageNames()
            var names: [String: String] = [:]
            for oldName in oldImages {
                let newName = newID() + ".jpg"
                let destination = images.appendingPathComponent(newName)
                try FileManager.default.copyItem(at: prepared.directory.appendingPathComponent("images/" + oldName), to: destination)
                written.append(destination)
                names[oldName] = newName
            }
            func remap(_ products: [Product]) -> [Product] {
                products.map { product in
                    var copy = product
                    copy.imageFile = product.imageFile.flatMap { names[$0] }
                    return copy
                }
            }
            updated.products = remap(updated.products)
            if var undo = try updated.undoInventory() {
                undo.products = remap(undo.products)
                updated.undo = String(decoding: try JSONEncoder().encode(undo), as: UTF8.self)
            }
            try commit(updated)
        } catch {
            for file in written { try? FileManager.default.removeItem(at: file) }
            throw error
        }
    }
}

