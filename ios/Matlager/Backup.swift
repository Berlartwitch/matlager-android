import Foundation
import ZIPFoundation

final class PreparedBackup: Identifiable {
    let directory: URL
    let inventory: Inventory

    init(directory: URL, inventory: Inventory) {
        self.directory = directory
        self.inventory = inventory
    }

    deinit { try? FileManager.default.removeItem(at: directory) }
}

enum StockBackup {
    private static let inventoryLimit = 20_000_000
    private static let imageLimit = 8_000_000
    private static let totalLimit = 300_000_000

    static func make(inventory: Inventory, images: URL, at destination: URL) throws {
        let json = try JSONEncoder().encode(inventory)
        guard json.count <= inventoryLimit else { throw InventoryError("Lageret er for stort til denne sikkerhetskopien.") }
        let archive = try Archive(url: destination, accessMode: .create)
        try archive.addEntry(with: "inventory.json", type: .file, uncompressedSize: Int64(json.count), compressionMethod: .deflate) { position, count in
            json.subdata(in: Int(position)..<(Int(position) + count))
        }
        var total = json.count
        let names = try inventory.imageNames()
        guard names.count < 15_000 else { throw InventoryError("Sikkerhetskopien inneholder for mange bilder.") }
        for name in names.sorted() {
            let source = images.appendingPathComponent(name)
            let size = try source.resourceValues(forKeys: [.fileSizeKey]).fileSize ?? 0
            guard size > 0, size <= imageLimit, total <= totalLimit - size else {
                throw InventoryError("Sikkerhetskopien har manglende eller for store bilder.")
            }
            total += size
            try archive.addEntry(with: "images/" + name, fileURL: source, compressionMethod: .none)
        }
    }

    static func prepare(_ source: URL) throws -> PreparedBackup {
        let directory = FileManager.default.temporaryDirectory.appendingPathComponent("matlager-restore-" + newID())
        let manager = FileManager.default
        do {
            try manager.createDirectory(at: directory.appendingPathComponent("images"), withIntermediateDirectories: true)
            let archive = try Archive(url: source, accessMode: .read)
            var names = Set<String>()
            var total = 0
            for entry in archive {
                let path = entry.path
                let isInventory = path == "inventory.json"
                let validPath = isInventory || (path.hasPrefix("images/") && validImageName(String(path.dropFirst(7))))
                let limit = isInventory ? inventoryLimit : imageLimit
                guard entry.type == .file, validPath, names.insert(path).inserted, names.count <= 15_000,
                      entry.uncompressedSize <= UInt64(limit) else {
                    throw InventoryError("Sikkerhetskopien inneholder en ugyldig eller for stor fil.")
                }
                let destination = directory.appendingPathComponent(path)
                guard manager.createFile(atPath: destination.path, contents: nil) else {
                    throw InventoryError("Kunne ikke klargjøre sikkerhetskopien.")
                }
                let output = try FileHandle(forWritingTo: destination)
                defer { try? output.close() }
                var size = 0
                let checksum = try archive.extract(entry) { chunk in
                    guard chunk.count <= limit - size, chunk.count <= totalLimit - total else {
                        throw InventoryError("Sikkerhetskopien er for stor.")
                    }
                    size += chunk.count
                    total += chunk.count
                    try output.write(contentsOf: chunk)
                }
                guard checksum == entry.checksum, UInt64(size) == entry.uncompressedSize else {
                    throw InventoryError("Sikkerhetskopien er skadet.")
                }
            }
            guard names.contains("inventory.json") else { throw InventoryError("Sikkerhetskopien mangler lagerdata.") }
            let inventory = try JSONDecoder().decode(Inventory.self, from: Data(contentsOf: directory.appendingPathComponent("inventory.json")))
            try inventory.validate()
            guard try inventory.imageNames().allSatisfy({ names.contains("images/" + $0) }) else {
                throw InventoryError("Sikkerhetskopien mangler et produktbilde.")
            }
            return PreparedBackup(directory: directory, inventory: inventory)
        } catch {
            try? manager.removeItem(at: directory)
            throw error
        }
    }
}

