import CryptoKit
import Foundation

enum StockCSV {
    static let maximumBytes = 10_000_000
    private static let legacy = ["varegruppe_id", "strekkode", "produktnavn", "antall", "datotype", "dato",
                                 "omrade", "hylle", "kommentar", "registrert_ms"]
    private static let columns = legacy + ["produkt_id"]

    static func export(_ data: Inventory) -> String {
        var rows = [columns]
        for batch in data.batches.sorted(by: Batch.oldestFirst) {
            guard let product = data.products.first(where: { $0.id == batch.productId }),
                  let shelf = data.locations.first(where: { $0.id == batch.locationId }),
                  let area = data.areas.first(where: { $0.id == shelf.areaId }) else { continue }
            let code = product.barcode.map { "'" + $0 } ?? ""
            let date = batch.dateEpochDay.map { StockDate.text($0, iso: true) } ?? ""
            rows.append([batch.id, code, spreadsheetSafe(product.name), String(batch.quantity), batch.dateKind.label,
                         date, spreadsheetSafe(area.name), spreadsheetSafe(shelf.name), spreadsheetSafe(batch.notes),
                         String(batch.createdAt), product.id])
        }
        return "\u{FEFF}" + rows.map { row in
            row.map { "\"" + $0.replacingOccurrences(of: "\"", with: "\"\"") + "\"" }.joined(separator: ";")
        }.joined(separator: "\r\n") + "\r\n"
    }

    private static func spreadsheetSafe(_ value: String) -> String {
        guard let initial = value.first, ["'", "=", "+", "-", "@", "\t", "\r"].contains(initial) else { return value }
        return "'" + value
    }

    private static func unescape(_ value: String) -> String {
        value.hasPrefix("'") ? String(value.dropFirst()) : value
    }

    static func add(_ bytes: Data, to data: inout Inventory) throws -> Int {
        guard bytes.count <= maximumBytes, let text = String(data: bytes, encoding: .utf8) else {
            throw InventoryError("Velg en UTF-8 CSV-fil på maks 10 MB.")
        }
        let rows = try parse(text.first == "\u{FEFF}" ? String(text.dropFirst()) : text)
        guard let header = rows.first, header == columns || header == legacy else {
            throw InventoryError("Bruk en CSV-fil eksportert fra Matlager.")
        }
        var imported = 0
        var idsInFile = Set<String>()
        for (index, row) in rows.dropFirst().enumerated() {
            if row.allSatisfy({ $0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }) { continue }
            do {
                guard row.count == header.count,
                      let quantity = Int(row[3]), (1...1_000_000).contains(quantity),
                      let kind = DateKind.allCases.first(where: { $0.rawValue == row[4] || $0.label.caseInsensitiveCompare(row[4]) == .orderedSame }),
                      let created = Int64(row[9].isEmpty ? "0" : row[9]), created >= 0 else {
                    throw InventoryError("Ugyldig antall, datotype eller registreringstid.")
                }
                let codeText = unescape(row[1]).trimmingCharacters(in: .whitespacesAndNewlines)
                let code = codeText.isEmpty ? nil : try normalizedBarcode(codeText)
                let productID = row.count == columns.count && !row[10].isEmpty ? row[10] : nil
                guard (productID.map(validID) ?? true), code != nil || productID != nil else {
                    throw InventoryError("En vare uten strekkode må ha produkt_id.")
                }
                let name = try cleanName(unescape(row[2])), areaName = try cleanName(unescape(row[6]))
                let shelfName = try cleanName(unescape(row[7])), date = try StockDate.parse(row[5])
                let notes = unescape(row[8])
                guard notes.utf16.count <= 4000 else { throw InventoryError("Kommentaren er for lang.") }
                let id = row[0].isEmpty
                    ? batchID([code ?? productID ?? "", date.map { String($0) } ?? "null", kind.rawValue,
                               areaName, shelfName, String(quantity), notes, String(created)])
                    : row[0]
                guard validID(id), row[0].isEmpty || idsInFile.insert(id).inserted else {
                    throw InventoryError("Ugyldig eller duplikat varegruppe-ID.")
                }
                if data.seenBatchIds?.contains(id) == true || data.batches.contains(where: { $0.id == id }) {
                    if let existing = data.batches.first(where: { $0.id == id }) {
                        let item = data.products.first { $0.id == existing.productId }
                        guard item?.barcode == code, code != nil || item?.id == productID else {
                            throw InventoryError("Varegruppe-ID tilhører en annen vare.")
                        }
                    }
                    continue
                }
                let area = data.areas.first { $0.name.caseInsensitiveCompare(areaName) == .orderedSame } ?? Area(name: areaName)
                if !data.areas.contains(where: { $0.id == area.id }) { data.areas.append(area) }
                let shelf = data.locations.first {
                    $0.areaId == area.id && $0.name.caseInsensitiveCompare(shelfName) == .orderedSame
                } ?? Shelf(areaId: area.id, name: shelfName)
                if !data.locations.contains(where: { $0.id == shelf.id }) { data.locations.append(shelf) }
                var product = data.products.first { code == nil ? $0.id == productID : $0.barcode == code }
                    ?? Product(id: productID ?? newID(), barcode: code, name: name)
                guard product.barcode == code,
                      !data.products.contains(where: { $0.id == product.id && $0.barcode != code }) else {
                    throw InventoryError("Produkt-ID tilhører en annen vare.")
                }
                let batch = Batch(id: id, productId: product.id, quantity: quantity, dateKind: kind, dateEpochDay: date,
                                  locationId: shelf.id, notes: notes, createdAt: created)
                let alreadyExists = data.stock(product.id).contains { existing in
                    var copy = existing
                    copy.id = id
                    return copy == batch
                }
                data.markSeen(id)
                if alreadyExists { continue }
                product.defaultDateKind = kind
                product.preferredLocationId = shelf.id
                if let i = data.products.firstIndex(where: { $0.id == product.id }) { data.products[i] = product }
                else { data.products.append(product) }
                data.batches.append(batch)
                imported += 1
            } catch {
                throw InventoryError("CSV-rad \(index + 2): \(error.localizedDescription)")
            }
        }
        return imported
    }

    private static func batchID(_ fields: [String]) -> String {
        var hash = Array(Insecure.MD5.hash(data: Data(fields.joined(separator: "\u{0}").utf8)))
        hash[6] = (hash[6] & 0x0f) | 0x30
        hash[8] = (hash[8] & 0x3f) | 0x80
        return UUID(uuid: (hash[0], hash[1], hash[2], hash[3], hash[4], hash[5], hash[6], hash[7],
                           hash[8], hash[9], hash[10], hash[11], hash[12], hash[13], hash[14], hash[15])).uuidString.lowercased()
    }

    private static func parse(_ text: String) throws -> [[String]] {
        enum State { case plain, quoted, afterQuote }
        var state = State.plain
        var rows: [[String]] = [], row: [String] = []
        var field = ""
        func endField() {
            row.append(field)
            field = ""
            state = .plain
        }
        for character in text {
            if state == .quoted {
                if character == "\"" { state = .afterQuote }
                else { field.append(character) }
                continue
            }
            switch character {
            case "\"":
                if state == .afterQuote { field.append(character); state = .quoted }
                else if field.isEmpty { state = .quoted }
                else { throw InventoryError("Ugyldige anførselstegn i CSV-filen.") }
            case ";": endField()
            case "\r", "\n", "\r\n":
                endField()
                rows.append(row)
                row = []
            default:
                guard state != .afterQuote else { throw InventoryError("Ugyldig tekst etter anførselstegn.") }
                field.append(character)
            }
        }
        guard state != .quoted else { throw InventoryError("CSV-filen har et uavsluttet tekstfelt.") }
        if !row.isEmpty || !field.isEmpty || state == .afterQuote { endField(); rows.append(row) }
        return rows
    }
}

