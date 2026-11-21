import Foundation

struct InventoryError: LocalizedError {
    let errorDescription: String?
    init(_ message: String) { errorDescription = message }
}

func newID() -> String { UUID().uuidString.lowercased() }
func cleanName(_ value: String) throws -> String {
    let name = value.trimmingCharacters(in: .whitespacesAndNewlines)
    guard !name.isEmpty, name.utf16.count <= 200 else {
        throw InventoryError("Navnet må ha 1–200 tegn.")
    }
    return name
}

func normalizedBarcode(_ value: String) throws -> String {
    let code = value.trimmingCharacters(in: .whitespacesAndNewlines).replacingOccurrences(of: " ", with: "")
    guard (1...128).contains(code.utf16.count),
          code.unicodeScalars.allSatisfy({ !CharacterSet.controlCharacters.contains($0) }) else {
        throw InventoryError("Skriv en gyldig strekkode.")
    }
    return code.utf16.count == 12 && code.utf8.allSatisfy { (48...57).contains($0) } ? "0" + code : code
}

func validID(_ value: String) -> Bool {
    value.range(of: #"\A[A-Za-z0-9_-]{1,100}\z"#, options: .regularExpression) != nil
}
func validImageName(_ value: String) -> Bool {
    value.hasSuffix(".jpg") && validID(String(value.dropLast(4)))
}

enum DateKind: String, Codable, CaseIterable, Identifiable {
    case bestBefore = "BEST_BEFORE"
    case useBy = "USE_BY"
    var id: Self { self }
    var label: String { self == .bestBefore ? "Best før" : "Siste forbruksdag" }
}

enum StockDate {
    static let allowed = -25_567...84_370

    static var utcCalendar: Calendar {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = TimeZone(secondsFromGMT: 0)!
        return calendar
    }

    static var localCalendar: Calendar {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = .current
        return calendar
    }

    static func day(_ date: Date) -> Int {
        let components = localCalendar.dateComponents([.year, .month, .day], from: date)
        let utcDate = utcCalendar.date(from: components)!
        return Int(utcDate.timeIntervalSince1970 / 86_400)
    }

    static var today: Int { day(Date()) }

    static func localDate(_ day: Int) -> Date {
        let utcDate = Date(timeIntervalSince1970: Double(day) * 86_400)
        let components = utcCalendar.dateComponents([.year, .month, .day], from: utcDate)
        return localCalendar.date(from: components)!
    }

    static func entryText(_ day: Int) -> String {
        let fullDate = text(day)
        return fullDate.dropFirst(6).hasPrefix("20")
            ? String(fullDate.prefix(6)) + String(fullDate.suffix(2))
            : fullDate
    }

    static func keyboardText(_ input: String) -> String {
        let digits = input.filter { $0.isASCII && $0.isNumber }
        let isCompact = digits == input
        let isDotted = input.range(of: #"\A[0-9]{0,2}(?:\.[0-9]{0,2}(?:\.[0-9]{0,4})?)?\z"#,
                                   options: .regularExpression) != nil
        if isCompact || isDotted {
            guard digits.count <= 8 else { return input }
            return digits.enumerated().map { index, digit in
                (index == 2 || index == 4 ? "." : "") + String(digit)
            }.joined()
        }
        if let day = try? parse(input) { return entryText(day) }
        return input.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? "" : input
    }

    static func parse(_ text: String) throws -> Int? {
        let value = text.trimmingCharacters(in: .whitespacesAndNewlines)
        if value.isEmpty { return nil }
        let parts: [String]
        if value.range(of: #"\A(?:[0-9]{6}|[0-9]{2}\.[0-9]{2}\.[0-9]{2})\z"#, options: .regularExpression) != nil {
            let digits = value.replacingOccurrences(of: ".", with: "")
            parts = [String(digits.prefix(2)), String(digits.dropFirst(2).prefix(2)), "20" + String(digits.suffix(2))]
        } else if value.range(of: #"\A[0-9]{8}\z"#, options: .regularExpression) != nil {
            parts = [String(value.prefix(2)), String(value.dropFirst(2).prefix(2)), String(value.suffix(4))]
        } else if value.range(of: #"\A[0-9]{4}-[0-9]{2}-[0-9]{2}\z"#, options: .regularExpression) != nil {
            parts = Array(value.components(separatedBy: "-").reversed())
        } else {
            parts = value.components(separatedBy: CharacterSet(charactersIn: "./-"))
        }
        guard parts.count == 3, parts[2].count == 4,
              parts.allSatisfy({ !$0.isEmpty && $0.utf8.allSatisfy { (48...57).contains($0) } }),
              let day = Int(parts[0]), let month = Int(parts[1]), let year = Int(parts[2]),
              (1900...2200).contains(year), (1...12).contains(month), (1...31).contains(day),
              let date = utcCalendar.date(from: DateComponents(year: year, month: month, day: day)) else {
            throw InventoryError("Skriv en gyldig dato, for eksempel 15.06.27.")
        }
        let actual = utcCalendar.dateComponents([.year, .month, .day], from: date)
        guard actual.day == day, actual.month == month, actual.year == year else {
            throw InventoryError("Skriv en gyldig dato, for eksempel 15.06.27.")
        }
        return Int(date.timeIntervalSince1970 / 86_400)
    }

    static func text(_ day: Int, iso: Bool = false) -> String {
        let date = Date(timeIntervalSince1970: Double(day) * 86_400)
        let parts = utcCalendar.dateComponents([.day, .month, .year], from: date)
        let d = parts.day ?? 1, m = parts.month ?? 1, y = parts.year ?? 1970
        return iso ? String(format: "%04d-%02d-%02d", y, m, d) : String(format: "%02d.%02d.%04d", d, m, y)
    }
}

struct Area: Codable, Identifiable, Equatable {
    var id = newID()
    var name: String
}

struct Shelf: Codable, Identifiable, Equatable {
    var id = newID()
    var areaId: String
    var name: String
}

struct Product: Codable, Identifiable, Equatable {
    var id = newID()
    var barcode: String?
    var name: String
    var imageFile: String?
    var defaultDateKind: DateKind = .bestBefore
    var preferredLocationId: String?
}

struct Batch: Codable, Identifiable, Equatable {
    var id = newID()
    var productId: String
    var quantity: Int
    var dateKind: DateKind
    var dateEpochDay: Int?
    var locationId: String
    var notes: String
    var createdAt = Int64(Date().timeIntervalSince1970 * 1000)

    static func oldestFirst(_ lhs: Self, _ rhs: Self) -> Bool {
        (lhs.dateEpochDay ?? Int.max, lhs.createdAt, lhs.id) < (rhs.dateEpochDay ?? Int.max, rhs.createdAt, rhs.id)
    }
}

struct StockSettings: Codable, Equatable {
    var theme = "SYSTEM"
    var reminders = false
    var warningDays = 7
    var intervalDays = 1
    var lastLocationId: String?
    var notifyBestBefore = true
    var notifyUseBy = true
    var notifyExpired = true

    init() {}
    init(from decoder: Decoder) throws {
        let values = try decoder.container(keyedBy: CodingKeys.self)
        theme = try values.decode(String.self, forKey: .theme)
        reminders = try values.decode(Bool.self, forKey: .reminders)
        warningDays = try values.decode(Int.self, forKey: .warningDays)
        intervalDays = try values.decodeIfPresent(Int.self, forKey: .intervalDays) ?? 1
        lastLocationId = try values.decodeIfPresent(String.self, forKey: .lastLocationId)
        notifyBestBefore = try values.decodeIfPresent(Bool.self, forKey: .notifyBestBefore) ?? true
        notifyUseBy = try values.decodeIfPresent(Bool.self, forKey: .notifyUseBy) ?? true
        notifyExpired = try values.decodeIfPresent(Bool.self, forKey: .notifyExpired) ?? true
    }

    func includes(_ batch: Batch, on day: Int) -> Bool {
        guard let due = batch.dateEpochDay else { return false }
        let kindEnabled = batch.dateKind == .bestBefore ? notifyBestBefore : notifyUseBy
        return kindEnabled && due <= day + warningDays && (notifyExpired || due >= day)
    }
}

struct Inventory: Codable, Equatable {
    var format = "matlager"
    var version = 2
    var areas: [Area] = []
    var locations: [Shelf] = []
    var products: [Product] = []
    var batches: [Batch] = []
    var undo: String?
    var settings = StockSettings()
    var seenBatchIds: [String]? = []

    func registrationLocation(for product: Product) -> String? {
        let last = settings.lastLocationId ?? batches.max(by: { $0.createdAt < $1.createdAt })?.locationId
        if let last, locations.contains(where: { $0.id == last }) { return last }
        return product.preferredLocationId
    }

    func locationName(_ id: String?) -> String {
        guard let shelf = locations.first(where: { $0.id == id }) else { return "Velg lagerplass" }
        return [areas.first(where: { $0.id == shelf.areaId })?.name, shelf.name].compactMap { $0 }.joined(separator: " / ")
    }

    func stock(_ id: String) -> [Batch] { batches.filter { $0.productId == id }.sorted(by: Batch.oldestFirst) }
    func total(_ id: String) -> Int { batches.lazy.filter { $0.productId == id }.reduce(0) { $0 + $1.quantity } }

    mutating func markSeen(_ id: String) {
        if seenBatchIds == nil { seenBatchIds = [] }
        if seenBatchIds?.contains(id) == false { seenBatchIds?.append(id) }
    }

    func validate(allowUndo: Bool = true) throws {
        guard format == "matlager", (1...2).contains(version),
              ["SYSTEM", "LIGHT", "DARK"].contains(settings.theme), (1...365).contains(settings.warningDays),
              [1, 3, 7].contains(settings.intervalDays), allowUndo || undo == nil else {
            throw InventoryError("Ugyldig Matlager-format eller innstillinger.")
        }
        for ids in [areas.map(\.id), locations.map(\.id), products.map(\.id), batches.map(\.id), seenBatchIds ?? []] {
            guard Set(ids).count == ids.count, ids.allSatisfy(validID) else {
                throw InventoryError("Ugyldige eller duplikate ID-er.")
            }
        }
        let areaIDs = Set(areas.map(\.id)), shelfIDs = Set(locations.map(\.id)), productIDs = Set(products.map(\.id))
        let barcodes = products.compactMap(\.barcode)
        guard Set(barcodes).count == barcodes.count,
              Set(areas.map { $0.name.lowercased() }).count == areas.count,
              Set(locations.map { $0.areaId + "\u{0}" + $0.name.lowercased() }).count == locations.count else {
            throw InventoryError("Lageret inneholder duplikate strekkoder, områder eller hyller.")
        }
        for area in areas { _ = try cleanName(area.name) }
        for shelf in locations {
            _ = try cleanName(shelf.name)
            guard areaIDs.contains(shelf.areaId) else { throw InventoryError("En hylle mangler område.") }
        }
        for product in products {
            _ = try cleanName(product.name)
            if let code = product.barcode, try normalizedBarcode(code) != code { throw InventoryError("Ugyldig strekkode.") }
            if let image = product.imageFile, !validImageName(image) { throw InventoryError("Ugyldig bildefil.") }
            if let shelf = product.preferredLocationId, !shelfIDs.contains(shelf) { throw InventoryError("En vare mangler hylle.") }
        }
        for batch in batches {
            guard productIDs.contains(batch.productId), shelfIDs.contains(batch.locationId),
                  (1...1_000_000).contains(batch.quantity), batch.notes.utf16.count <= 4000, batch.createdAt >= 0,
                  batch.dateEpochDay.map(StockDate.allowed.contains) ?? true else {
                throw InventoryError("En varegruppe har ugyldig innhold.")
            }
        }
        _ = try undoInventory()
    }

    func undoInventory() throws -> Inventory? {
        guard let undo else { return nil }
        let inventory = try JSONDecoder().decode(Inventory.self, from: Data(undo.utf8))
        try inventory.validate(allowUndo: false)
        return inventory
    }

    func imageNames() throws -> Set<String> {
        let undoProducts = try undoInventory()?.products ?? []
        return Set((products + undoProducts).compactMap(\.imageFile))
    }
}

