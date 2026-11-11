import SwiftUI

struct ProductScreen: View {
    @EnvironmentObject private var store: StockStore
    @Environment(\.dismiss) private var dismiss
    var productID: String
    @State private var editor: EntryDraft?
    @State private var withdrawal: Withdrawal?
    @State private var deletion: DeleteChoice?
    @State private var error: String?

    private struct Withdrawal: Identifiable {
        var id = newID()
        var batchID: String?
    }

    private struct DeleteChoice: Identifiable {
        var id = newID()
        var batchID: String?
    }

    var body: some View {
        Group {
            if let product = store.inventory.products.first(where: { $0.id == productID }) {
                let stock = store.inventory.stock(productID)
                List {
                    Section {
                        ProductRow(product: product, detail: product.barcode ?? "Uten strekkode")
                        LabeledContent("På lager", value: "\(store.inventory.total(productID)) stk")
                        Button("Legg til", systemImage: "plus") { editor = EntryDraft(product: product) }
                        if !stock.isEmpty {
                            Button("Ta ut", systemImage: "minus") { withdrawal = Withdrawal() }
                        }
                    }
                    Section("Varegrupper") {
                        if stock.isEmpty { Text("Ingen varer på lager").foregroundStyle(.secondary) }
                        ForEach(stock) { batch in
                            Menu {
                                Button("Endre eller flytt", systemImage: "pencil") {
                                    editor = EntryDraft(product: product, batch: batch)
                                }
                                Button("Ta ut fra denne gruppen", systemImage: "minus") {
                                    withdrawal = Withdrawal(batchID: batch.id)
                                }
                                Button("Slett varegruppe", systemImage: "trash", role: .destructive) {
                                    deletion = DeleteChoice(batchID: batch.id)
                                }
                            } label: {
                                VStack(alignment: .leading, spacing: 4) {
                                    Text("\(batch.quantity) stk · \(store.inventory.locationName(batch.locationId))")
                                        .foregroundStyle(.primary)
                                    Text(batch.dateEpochDay.map { "\(batch.dateKind.label) \(StockDate.text($0))" } ?? "Uten dato")
                                        .font(.subheadline)
                                        .foregroundStyle(.secondary)
                                    if !batch.notes.isEmpty { Text(batch.notes).font(.footnote).foregroundStyle(.secondary) }
                                }
                                .frame(maxWidth: .infinity, alignment: .leading)
                            }
                        }
                    }
                    if stock.isEmpty {
                        Button("Slett produkt", role: .destructive) { deletion = DeleteChoice() }
                    }
                }
                .navigationTitle(product.name)
                .toolbar {
                    Button("Endre") { editor = EntryDraft(product: product, productOnly: true) }
                }
            } else {
                ContentUnavailableView("Produktet er slettet", systemImage: "shippingbox")
            }
        }
        .sheet(item: $editor) { draft in
            NavigationStack { EntryForm(draft: draft) }
        }
        .sheet(item: $withdrawal) { item in
            NavigationStack { WithdrawalForm(productID: productID, batchID: item.batchID) }
        }
        .confirmationDialog("Slette fra lageret?", isPresented: Binding(
            get: { deletion != nil }, set: { if !$0 { deletion = nil } }
        ), presenting: deletion) { choice in
            Button("Slett", role: .destructive) {
                do {
                    try store.change { data in
                        if let batchID = choice.batchID {
                            data.markSeen(batchID)
                            data.batches.removeAll { $0.id == batchID }
                        } else {
                            guard data.stock(productID).isEmpty else { throw InventoryError("Ta ut alle varene først.") }
                            data.products.removeAll { $0.id == productID }
                        }
                    }
                    if choice.batchID == nil { dismiss() }
                } catch { self.error = error.localizedDescription }
            }
        }
        .stockError($error)
    }
}

struct WithdrawalForm: View {
    @EnvironmentObject private var store: StockStore
    @Environment(\.dismiss) private var dismiss
    var productID: String
    var batchID: String?
    @State private var quantity = "1"
    @State private var error: String?

    var body: some View {
        let maximum = store.inventory.stock(productID).filter { batchID == nil || $0.id == batchID }.reduce(0) { $0 + $1.quantity }
        Form {
            Section {
                LabeledContent("Tilgjengelig", value: "\(maximum) stk")
                TextField("Antall", text: $quantity).keyboardType(.numberPad)
            } footer: {
                if batchID == nil { Text("Varer med tidligst dato tas ut først. Varer uten dato kommer sist.") }
            }
            if let error { Text(error).foregroundStyle(.red) }
        }
        .navigationTitle("Ta ut vare")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) { Button("Avbryt") { dismiss() } }
            ToolbarItem(placement: .confirmationAction) {
                Button("Ta ut") {
                    do {
                        try store.withdraw(productID: productID, quantity: Int(quantity) ?? 0, batchID: batchID)
                        dismiss()
                    } catch { self.error = error.localizedDescription }
                }
            }
        }
    }
}

struct ShelvesScreen: View {
    @EnvironmentObject private var store: StockStore
    @State private var newShelf = false
    @State private var editing: Shelf?
    @State private var deleteShelf: Shelf?
    @State private var areaDraft: AreaDraft?
    @State private var deleteArea: Area?
    @State private var error: String?

    private struct AreaDraft: Identifiable {
        var id = newID()
        var area: Area?
    }

    var body: some View {
        List {
            if store.inventory.locations.isEmpty {
                ContentUnavailableView("Ingen hyller ennå", systemImage: "square.stack.3d.up",
                                       description: Text("Lag en hylle i for eksempel matboden eller garasjen."))
            }
            ForEach(store.inventory.areas.sorted { $0.name.localizedStandardCompare($1.name) == .orderedAscending }) { area in
                let shelves = store.inventory.locations.filter { $0.areaId == area.id }
                if !shelves.isEmpty {
                    Section(area.name) {
                        ForEach(shelves) { shelf in
                            Button(shelf.name) { editing = shelf }
                                .foregroundStyle(.primary)
                                .swipeActions {
                                    Button("Slett", role: .destructive) { deleteShelf = shelf }
                                }
                        }
                    }
                }
            }
            Section("Områder") {
                ForEach(store.inventory.areas) { area in
                    Menu(area.name) {
                        Button("Endre navn", systemImage: "pencil") { areaDraft = AreaDraft(area: area) }
                        Button("Slett område", systemImage: "trash", role: .destructive) { deleteArea = area }
                    }
                }
                Button("Nytt område", systemImage: "plus") { areaDraft = AreaDraft() }
            }
        }
        .navigationTitle("Hyller")
        .toolbar { Button("Ny hylle", systemImage: "plus") { newShelf = true } }
        .sheet(isPresented: $newShelf) {
            NavigationStack { ShelfForm() }
        }
        .sheet(item: $editing) { shelf in
            NavigationStack {
                ShelfForm(existing: shelf, areaName: store.inventory.areas.first { $0.id == shelf.areaId }?.name ?? "")
            }
        }
        .sheet(item: $areaDraft) { draft in
            NavigationStack { AreaForm(area: draft.area) }
        }
        .confirmationDialog("Slette hyllen?", isPresented: Binding(
            get: { deleteShelf != nil }, set: { if !$0 { deleteShelf = nil } }
        ), presenting: deleteShelf) { shelf in
            Button("Slett", role: .destructive) {
                do { try store.deleteShelf(shelf) }
                catch { self.error = error.localizedDescription }
            }
        }
        .confirmationDialog("Slette området?", isPresented: Binding(
            get: { deleteArea != nil }, set: { if !$0 { deleteArea = nil } }
        ), presenting: deleteArea) { area in
            Button("Slett", role: .destructive) {
                do { try store.deleteArea(area) }
                catch { self.error = error.localizedDescription }
            }
        }
        .stockError($error)
    }
}

private struct AreaForm: View {
    @EnvironmentObject private var store: StockStore
    @Environment(\.dismiss) private var dismiss
    let area: Area?
    @State private var name: String
    @State private var error: String?

    init(area: Area?) {
        self.area = area
        _name = State(initialValue: area?.name ?? "")
    }

    var body: some View {
        Form {
            TextField("Områdenavn", text: $name)
            if let error { Text(error).foregroundStyle(.red) }
        }
        .navigationTitle(area == nil ? "Nytt område" : "Endre område")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) { Button("Avbryt") { dismiss() } }
            ToolbarItem(placement: .confirmationAction) {
                Button("Lagre") {
                    do {
                        try store.saveArea(name: name, id: area?.id)
                        dismiss()
                    } catch { self.error = error.localizedDescription }
                }
            }
        }
    }
}

struct ShelfForm: View {
    @EnvironmentObject private var store: StockStore
    @Environment(\.dismiss) private var dismiss
    var existing: Shelf?
    var onSave: (String) -> Void
    @State private var areaName: String
    @State private var shelfName: String
    @State private var error: String?

    init(existing: Shelf? = nil, areaName: String = "", onSave: @escaping (String) -> Void = { _ in }) {
        self.existing = existing
        self.onSave = onSave
        _areaName = State(initialValue: areaName)
        _shelfName = State(initialValue: existing?.name ?? "")
    }

    var body: some View {
        Form {
            TextField("Område, f.eks. Matbod", text: $areaName)
            if !store.inventory.areas.isEmpty {
                Menu("Velg eksisterende område") {
                    ForEach(store.inventory.areas) { area in
                        Button(area.name) { areaName = area.name }
                    }
                }
            }
            TextField("Hyllenavn", text: $shelfName)
            if let error { Text(error).foregroundStyle(.red) }
        }
        .navigationTitle(existing == nil ? "Ny hylle" : "Endre hylle")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) { Button("Avbryt") { dismiss() } }
            ToolbarItem(placement: .confirmationAction) {
                Button("Lagre hylle") {
                    do {
                        let id = try store.saveShelf(areaName: areaName, shelfName: shelfName, existing: existing)
                        onSave(id)
                        dismiss()
                    } catch { self.error = error.localizedDescription }
                }
            }
        }
    }
}

