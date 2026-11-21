import AVFoundation
import ImageIO
import PhotosUI
import SwiftUI
import Vision
import VisionKit

enum StartEntry: String, Identifiable {
    case scan, manual, withdraw
    var id: Self { self }
}

struct EntryDraft: Identifiable {
    var id = newID()
    var product: Product
    var batch: Batch?
    var productOnly = false
}

struct EntrySheet: View {
    @EnvironmentObject private var store: StockStore
    @Environment(\.dismiss) private var dismiss
    var start: StartEntry
    @State private var draft: EntryDraft?
    @State private var withdrawalProduct: Product?
    @State private var manualCode = ""
    @State private var error: String?
    @State private var cameraMessage: String?
    @State private var cameraReady = false
    @State private var canRetryScan = false

    var body: some View {
        NavigationStack {
            if let withdrawalProduct {
                WithdrawalForm(productID: withdrawalProduct.id)
            } else if let draft {
                EntryForm(draft: draft)
            } else if start == .manual {
                EntryForm(draft: EntryDraft(product: Product(name: "")))
            } else {
                VStack(spacing: 16) {
                    if cameraReady {
                        BarcodeCamera(onCode: { openForm(code: $0) }, onError: { message in
                            cameraMessage = message
                            cameraReady = false
                        })
                        .clipShape(.rect(cornerRadius: 14))
                        .frame(minHeight: 150)
                        .accessibilityLabel("Strekkodeskanner")
                    } else if let cameraMessage {
                        if canRetryScan {
                            ContentUnavailableView {
                                Label("Fant ingen varer på lager", systemImage: "shippingbox")
                            } description: {
                                Text(cameraMessage)
                            } actions: {
                                Button("Skann på nytt") {
                                    canRetryScan = false
                                    cameraReady = true
                                }
                            }
                        } else {
                            ContentUnavailableView("Kameraet er utilgjengelig", systemImage: "camera",
                                                   description: Text(cameraMessage))
                        }
                    } else {
                        ProgressView("Åpner kameraet").frame(maxHeight: .infinity)
                    }
                    TextField("Skriv inn strekkode", text: $manualCode)
                        .textFieldStyle(.roundedBorder)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                        .submitLabel(.go)
                        .onSubmit { openForm(code: manualCode) }
                    Button("Bruk strekkode") { openForm(code: manualCode) }
                        .buttonStyle(.borderedProminent)
                        .disabled(manualCode.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                }
                .padding()
                .navigationTitle(start == .withdraw ? "Ta ut varer" : "Legg til vare")
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) { Button("Avbryt") { dismiss() } }
                    if start != .withdraw {
                        ToolbarItem(placement: .primaryAction) {
                            Button("Legg til uten strekkode") {
                                draft = EntryDraft(product: Product(name: ""))
                            }
                            .font(.subheadline)
                        }
                    }
                }
                .task {
                    guard DataScannerViewController.isSupported else {
                        cameraMessage = "Skriv inn koden eller legg til varen uten strekkode."
                        return
                    }
                    let allowed = await AVCaptureDevice.requestAccess(for: .video)
                    guard !Task.isCancelled else { return }
                    cameraReady = allowed && DataScannerViewController.isAvailable
                    if !cameraReady { cameraMessage = "Gi Matlager kameratilgang i Innstillinger, eller skriv inn koden." }
                }
                .stockError($error)
            }
        }
    }

    private func openForm(code: String) {
        do {
            let normalized = try normalizedBarcode(code)
            let existing = store.inventory.products.first { $0.barcode == normalized }
            if start == .withdraw {
                guard let existing, store.inventory.total(existing.id) > 0 else {
                    if cameraReady {
                        canRetryScan = true
                        cameraReady = false
                        cameraMessage = "Ingen varer med denne strekkoden er på lager."
                    } else {
                        error = "Ingen varer med denne strekkoden er på lager."
                    }
                    return
                }
                withdrawalProduct = existing
            } else {
                draft = EntryDraft(product: existing ?? Product(barcode: normalized, name: ""))
            }
        } catch {
            self.error = error.localizedDescription
        }
    }
}

private struct BarcodeCamera: UIViewControllerRepresentable {
    var onCode: (String) -> Void
    var onError: (String) -> Void

    func makeCoordinator() -> Coordinator { Coordinator(onCode: onCode, onError: onError) }

    func makeUIViewController(context: Context) -> DataScannerViewController {
        let scanner = DataScannerViewController(
            recognizedDataTypes: [.barcode(symbologies: [.ean13, .ean8, .upce, .code128])],
            qualityLevel: .balanced,
            recognizesMultipleItems: false,
            isHighlightingEnabled: true
        )
        scanner.delegate = context.coordinator
        let coordinator = context.coordinator
        Task { @MainActor [weak scanner, weak coordinator] in
            guard let scanner, let coordinator, coordinator.active else { return }
            do { try scanner.startScanning() }
            catch { coordinator.onError("Skriv inn koden eller legg til varen uten strekkode.") }
        }
        return scanner
    }

    func updateUIViewController(_ scanner: DataScannerViewController, context: Context) {}

    static func dismantleUIViewController(_ scanner: DataScannerViewController, coordinator: Coordinator) {
        coordinator.active = false
        scanner.stopScanning()
    }

    @MainActor
    final class Coordinator: NSObject, DataScannerViewControllerDelegate {
        let onCode: (String) -> Void
        let onError: (String) -> Void
        var active = true

        init(onCode: @escaping (String) -> Void, onError: @escaping (String) -> Void) {
            self.onCode = onCode
            self.onError = onError
        }

        func dataScanner(_ scanner: DataScannerViewController, didAdd addedItems: [RecognizedItem], allItems: [RecognizedItem]) {
            guard active else { return }
            for item in addedItems {
                if case .barcode(let barcode) = item, let code = barcode.payloadStringValue,
                   (try? normalizedBarcode(code)) != nil {
                    active = false
                    scanner.stopScanning()
                    onCode(code)
                    return
                }
            }
        }

        func dataScanner(_ scanner: DataScannerViewController, becameUnavailableWithError error: DataScannerViewController.ScanningUnavailable) {
            if active { onError("Skriv inn koden eller legg til varen uten strekkode.") }
        }
    }
}

struct EntryForm: View {
    @EnvironmentObject private var store: StockStore
    @Environment(\.dismiss) private var dismiss
    let draft: EntryDraft
    @State private var product: Product
    @State private var kind: DateKind
    @State private var quantity: String
    @State private var dateText: String
    @State private var location: String
    @State private var notes: String
    @State private var locationInitialized = false
    @State private var nameEdited = false
    @State private var lookupMessage = ""
    @State private var calendarDate = Date()
    @State private var showCalendar = false
    @State private var newShelf = false
    @State private var showCamera = false
    @State private var pickerItem: PhotosPickerItem?
    @State private var photo: Data?
    @State private var loadingPhoto = false
    @State private var error: String?

    init(draft: EntryDraft) {
        self.draft = draft
        let batch = draft.batch
        _product = State(initialValue: draft.product)
        _kind = State(initialValue: batch?.dateKind ?? draft.product.defaultDateKind)
        _quantity = State(initialValue: String(batch?.quantity ?? 1))
        _dateText = State(initialValue: batch?.dateEpochDay.map(StockDate.entryText) ?? "")
        _location = State(initialValue: batch?.locationId ?? draft.product.preferredLocationId ?? "")
        _notes = State(initialValue: batch?.notes ?? "")
    }

    var body: some View {
        Form {
            if draft.batch == nil {
                Section("Produkt") {
                    TextField("Produktnavn", text: Binding(get: { product.name }, set: {
                        nameEdited = true
                        product.name = $0
                    }))
                    if !nameEdited && !lookupMessage.isEmpty {
                        Text(lookupMessage).font(.footnote).foregroundStyle(.secondary)
                    }
                    if let code = product.barcode { LabeledContent("Strekkode", value: code) }
                    ProductImage(filename: product.imageFile, preview: photo)
                        .frame(width: 96, height: 96)
                        .clipShape(.rect(cornerRadius: 12))
                    PhotosPicker(selection: $pickerItem, matching: .images) {
                        Label("Velg bilde", systemImage: "photo")
                    }
                    if UIImagePickerController.isSourceTypeAvailable(.camera) {
                        Button("Ta bilde", systemImage: "camera") {
                            Task {
                                if await AVCaptureDevice.requestAccess(for: .video) { showCamera = true }
                                else { error = "Gi Matlager kameratilgang i iPhone-innstillingene." }
                            }
                        }
                    }
                    if photo != nil || product.imageFile != nil {
                        Button("Fjern bilde", role: .destructive) {
                            pickerItem = nil
                            photo = nil
                            product.imageFile = nil
                        }
                    }
                }
            }
            if !draft.productOnly {
                Section("Varegruppe") {
                    TextField("Antall", text: $quantity).keyboardType(.numberPad)
                    Picker("Datotype", selection: $kind) {
                        ForEach(DateKind.allCases) { Text($0.label).tag($0) }
                    }
                    HStack {
                        StockDateField(text: $dateText)
                            .onChange(of: dateText) { _, _ in error = nil }
                        if !dateText.isEmpty {
                            Button {
                                dateText = ""
                            } label: { Image(systemName: "xmark.circle.fill") }
                                .buttonStyle(.borderless)
                                .accessibilityLabel("Fjern dato")
                        }
                    }
                    Button("Kalender", systemImage: "calendar") {
                        calendarDate = (try? StockDate.parse(dateText)).map(StockDate.localDate) ?? Date()
                        showCalendar = true
                    }
                    Picker("Lagerplass", selection: $location) {
                        Text("Velg lagerplass").tag("")
                        ForEach(store.inventory.locations) { shelf in
                            Text(store.inventory.locationName(shelf.id)).tag(shelf.id)
                        }
                    }
                    Button("Ny hylle", systemImage: "plus") { newShelf = true }
                    TextField("Kommentar (valgfritt)", text: $notes, axis: .vertical)
                }
            } else {
                Section("Standardvalg") {
                    Picker("Datotype", selection: $kind) {
                        ForEach(DateKind.allCases) { Text($0.label).tag($0) }
                    }
                    Picker("Foretrukket lagerplass", selection: $location) {
                        Text("Ingen standard").tag("")
                        ForEach(store.inventory.locations) { shelf in
                            Text(store.inventory.locationName(shelf.id)).tag(shelf.id)
                        }
                    }
                }
            }
            if let error { Text(error).foregroundStyle(.red) }
        }
        .navigationTitle(draft.productOnly ? "Endre produkt" : draft.batch == nil ? "Legg til vare" : "Endre varegruppe")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) { Button("Avbryt") { dismiss() } }
            ToolbarItem(placement: .confirmationAction) {
                Button("Lagre", action: save).disabled(loadingPhoto)
            }
        }
        .sheet(isPresented: $newShelf) {
            NavigationStack { ShelfForm { location = $0 } }
        }
        .sheet(isPresented: $showCalendar) {
            NavigationStack {
                DatePicker("Velg dato", selection: $calendarDate,
                           in: StockDate.localDate(StockDate.allowed.lowerBound)...StockDate.localDate(StockDate.allowed.upperBound),
                           displayedComponents: .date)
                    .datePickerStyle(.graphical)
                    .padding()
                    .navigationTitle("Kalender")
                    .navigationBarTitleDisplayMode(.inline)
                    .toolbar {
                        ToolbarItem(placement: .cancellationAction) { Button("Avbryt") { showCalendar = false } }
                        ToolbarItem(placement: .confirmationAction) {
                            Button("Bruk dato") {
                                dateText = StockDate.entryText(StockDate.day(calendarDate))
                                showCalendar = false
                            }
                        }
                    }
            }
            .presentationDetents([.large])
        }
        .fullScreenCover(isPresented: $showCamera) {
            ProductCamera { image in
                showCamera = false
                if let image { photo = jpegThumbnail(image) }
            }
            .ignoresSafeArea()
        }
        .onAppear {
            if !locationInitialized, draft.batch == nil, !draft.productOnly {
                location = store.inventory.registrationLocation(for: draft.product) ?? ""
            }
            locationInitialized = true
        }
        .task(id: product.barcode) {
            guard draft.batch == nil, !draft.productOnly, product.name.isEmpty, !nameEdited,
                  let code = product.barcode, RemoteProductName.supports(code),
                  !store.inventory.products.contains(where: { $0.barcode == code }) else { return }
            lookupMessage = "Søker etter produktnavn …"
            let found = await RemoteProductName.lookup(code)
            guard !Task.isCancelled, !nameEdited, product.name.isEmpty else { return }
            if let found { product.name = found }
            lookupMessage = found == nil ? "Fant ikke navn på nett. Skriv inn navnet selv." : "Navn fra Open Food Facts"
        }
        .task(id: pickerItem) {
            guard let pickerItem else { loadingPhoto = false; return }
            loadingPhoto = true
            defer { if !Task.isCancelled { loadingPhoto = false } }
            do {
                guard let data = try await pickerItem.loadTransferable(type: Data.self),
                      let source = CGImageSourceCreateWithData(data as CFData, nil),
                      let thumbnail = CGImageSourceCreateThumbnailAtIndex(source, 0, [
                        kCGImageSourceCreateThumbnailFromImageAlways: true,
                        kCGImageSourceCreateThumbnailWithTransform: true,
                        kCGImageSourceThumbnailMaxPixelSize: 1200
                      ] as CFDictionary),
                      let jpeg = UIImage(cgImage: thumbnail).jpegData(compressionQuality: 0.82) else {
                    throw InventoryError("Kunne ikke åpne bildet.")
                }
                if !Task.isCancelled { photo = jpeg }
            } catch {
                if !Task.isCancelled { self.error = error.localizedDescription }
            }
        }
    }

    private func save() {
        do {
            var updated = product
            updated.defaultDateKind = kind
            updated.preferredLocationId = location.isEmpty ? nil : location
            var batch: Batch?
            if !draft.productOnly {
                guard let count = Int(quantity), (1...1_000_000).contains(count) else {
                    throw InventoryError("Antall må være mellom 1 og 1 000 000.")
                }
                guard store.inventory.locations.contains(where: { $0.id == location }) else {
                    throw InventoryError("Velg eller opprett en lagerplass.")
                }
                batch = Batch(id: draft.batch?.id ?? newID(), productId: product.id, quantity: count,
                              dateKind: kind, dateEpochDay: try StockDate.parse(dateText), locationId: location,
                              notes: notes.trimmingCharacters(in: .whitespacesAndNewlines),
                              createdAt: draft.batch?.createdAt ?? Int64(Date().timeIntervalSince1970 * 1000))
            }
            try store.save(product: updated, batch: batch, photo: photo)
            dismiss()
        } catch {
            self.error = error.localizedDescription
        }
    }
}

private func jpegThumbnail(_ image: UIImage) -> Data? {
    let longest = max(image.size.width, image.size.height)
    guard longest > 0 else { return nil }
    let scale = min(1, 1200 / longest)
    let size = CGSize(width: image.size.width * scale, height: image.size.height * scale)
    let format = UIGraphicsImageRendererFormat()
    format.scale = 1
    let scaled = UIGraphicsImageRenderer(size: size, format: format).image { _ in
        image.draw(in: CGRect(origin: .zero, size: size))
    }
    return scaled.jpegData(compressionQuality: 0.82)
}

private struct ProductCamera: UIViewControllerRepresentable {
    var complete: (UIImage?) -> Void

    func makeCoordinator() -> Coordinator { Coordinator(complete: complete) }

    func makeUIViewController(context: Context) -> UIImagePickerController {
        let picker = UIImagePickerController()
        picker.sourceType = .camera
        picker.delegate = context.coordinator
        return picker
    }

    func updateUIViewController(_ picker: UIImagePickerController, context: Context) {}

    @MainActor
    final class Coordinator: NSObject, UIImagePickerControllerDelegate, UINavigationControllerDelegate {
        let complete: (UIImage?) -> Void
        init(complete: @escaping (UIImage?) -> Void) { self.complete = complete }
        func imagePickerControllerDidCancel(_ picker: UIImagePickerController) { complete(nil) }
        func imagePickerController(_ picker: UIImagePickerController, didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey: Any]) {
            complete(info[.originalImage] as? UIImage)
        }
    }
}



private struct StockDateField: UIViewRepresentable {
    @Binding var text: String

    func makeCoordinator() -> Coordinator { Coordinator(text: $text) }

    func makeUIView(context: Context) -> UITextField {
        let field = UITextField()
        field.placeholder = "DD.MM.ÅÅ"
        field.accessibilityLabel = "Dato (valgfritt)"
        field.accessibilityIdentifier = "stock-date"
        field.keyboardType = .numberPad
        field.font = .preferredFont(forTextStyle: .body)
        field.adjustsFontForContentSizeCategory = true
        field.setContentHuggingPriority(.defaultLow, for: .horizontal)
        field.setContentCompressionResistancePriority(.defaultLow, for: .horizontal)
        field.delegate = context.coordinator
        field.text = text
        return field
    }

    func updateUIView(_ field: UITextField, context: Context) {
        context.coordinator.text = $text
        if field.text != text { field.text = text }
    }

    final class Coordinator: NSObject, UITextFieldDelegate {
        var text: Binding<String>
        init(text: Binding<String>) { self.text = text }

        func textField(_ field: UITextField, shouldChangeCharactersIn range: NSRange, replacementString replacement: String) -> Bool {
            let value = (field.text ?? "") as NSString
            guard NSMaxRange(range) <= value.length else { return false }
            var editRange = range
            if replacement.isEmpty, range.location > 0, value.substring(with: range) == "." {
                editRange = NSRange(location: range.location - 1, length: range.length + 1)
            }
            let input = value.replacingCharacters(in: editRange, with: replacement)
            let compactEdit = replacement.utf8.count <= 1
                && input.utf8.allSatisfy { (48...57).contains($0) || $0 == 46 }
            let formattingInput = compactEdit ? input.replacingOccurrences(of: ".", with: "") : input
            let formatted = StockDate.keyboardText(formattingInput)
            let digits = formatted.filter { $0.isASCII && $0.isNumber }
            guard formatted.count <= 20, digits.count <= 8 else { return false }

            let cursor = editRange.location + replacement.utf16.count
            let digitsBeforeCursor = (input as NSString).substring(to: cursor).filter { $0.isASCII && $0.isNumber }.count
            field.text = formatted
            text.wrappedValue = formatted
            if cursor < input.utf16.count {
                var remaining = digitsBeforeCursor
                var offset = 0
                for character in formatted {
                    if remaining == 0 && character != "." { break }
                    if character.isASCII && character.isNumber { remaining -= 1 }
                    offset += String(character).utf16.count
                }
                if let position = field.position(from: field.beginningOfDocument, offset: offset) {
                    field.selectedTextRange = field.textRange(from: position, to: position)
                }
            } else {
                let end = field.endOfDocument
                field.selectedTextRange = field.textRange(from: end, to: end)
            }
            if !replacement.isEmpty, [6, 8].contains(digits.count), (try? StockDate.parse(formatted)) != nil {
                field.resignFirstResponder()
            }
            return false
        }
    }
}

enum RemoteProductName {
    static let fields = ["product_name_nb", "product_name_no", "product_name_nn", "product_name", "product_name_en"]

    static func supports(_ code: String) -> Bool {
        [8, 12, 13, 14].contains(code.utf8.count) && code.utf8.allSatisfy { (48...57).contains($0) }
    }

    static func lookup(_ code: String) async -> String? {
        guard supports(code), let url = URL(string: "https://world.openfoodfacts.org/api/v2/product/\(code).json?product_type=all&fields=\(fields.joined(separator: ","))") else { return nil }
        var request = URLRequest(url: url, timeoutInterval: 5)
        request.setValue("Matlager/1.3 (https://github.com/Berlartwitch/matlager-android)", forHTTPHeaderField: "User-Agent")
        guard let (bytes, response) = try? await URLSession.shared.data(for: request),
              (response as? HTTPURLResponse)?.statusCode == 200,
              let object = try? JSONSerialization.jsonObject(with: bytes) as? [String: Any],
              object["status"] as? Int == 1, let product = object["product"] as? [String: Any] else { return nil }
        for key in fields {
            if let name = product[key] as? String, let clean = try? cleanName(name) { return clean }
        }
        return nil
    }
}
