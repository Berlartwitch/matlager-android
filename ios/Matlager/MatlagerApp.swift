import SwiftUI

@main
struct MatlagerApp: App {
    @StateObject private var store = StockStore()
    @Environment(\.scenePhase) private var scenePhase

    var body: some Scene {
        WindowGroup {
            TabView {
                NavigationStack { HomeScreen() }
                    .tabItem { Label("Hjem", systemImage: "house") }
                NavigationStack { StockScreen() }
                    .tabItem { Label("Lager", systemImage: "shippingbox") }
                NavigationStack { DatesScreen() }
                    .tabItem { Label("Datoer", systemImage: "calendar") }
                NavigationStack { ShelvesScreen() }
                    .tabItem { Label("Hyller", systemImage: "square.stack.3d.up") }
            }
            .environmentObject(store)
            .tint(.teal)
            .preferredColorScheme(store.inventory.settings.theme == "DARK" ? .dark : store.inventory.settings.theme == "LIGHT" ? .light : nil)
            .task(id: ReminderRefresh(inventory: store.inventory, phase: scenePhase)) {
                guard scenePhase == .active else { return }
                await DateReminders.refresh(store.inventory)
            }
        }
    }

    private struct ReminderRefresh: Equatable {
        var inventory: Inventory
        var phase: ScenePhase
    }
}

struct HomeScreen: View {
    @EnvironmentObject private var store: StockStore
    @State private var entry: StartEntry?
    @State private var error: String?

    var body: some View {
        List {
            if let problem = store.loadError {
                Section { Label(problem, systemImage: "exclamationmark.triangle") }
            }
            Section("Oversikt") {
                LabeledContent("Produkter på lager", value: "\(Set(store.inventory.batches.map(\.productId)).count)")
                LabeledContent("Varer på lager", value: "\(store.inventory.batches.reduce(0) { $0 + $1.quantity })")
                LabeledContent("Innen 7 dager", value: "\(countDates(in: StockDate.today...(StockDate.today + 7)))")
                LabeledContent("Passert dato", value: "\(countDates(in: Int.min...(StockDate.today - 1)))")
            }
            Section {
                Button { entry = .scan } label: {
                    Label("Legg til vare", systemImage: "barcode.viewfinder")
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.vertical, 5)
                        .font(.headline)
                }
                Button { entry = .manual } label: {
                    Label("Legg til uten strekkode", systemImage: "plus")
                }
                Button { entry = .withdraw } label: {
                    Label("Ta ut varer", systemImage: "minus.circle")
                }
                if store.inventory.undo != nil {
                    Button("Angre siste uttak", systemImage: "arrow.uturn.backward") {
                        do { try store.undoWithdrawal() }
                        catch { self.error = error.localizedDescription }
                    }
                }
            }
        }
        .navigationTitle("Matlager")
        .toolbar {
            NavigationLink { SettingsScreen() } label: { Label("Innstillinger", systemImage: "gearshape") }
        }
        .sheet(item: $entry) { start in EntrySheet(start: start) }
        .stockError($error)
    }

    private func countDates(in range: ClosedRange<Int>) -> Int {
        store.inventory.batches.filter { $0.dateEpochDay.map(range.contains) ?? false }.count
    }
}

struct StockScreen: View {
    @EnvironmentObject private var store: StockStore
    @State private var query = ""
    @State private var shelfID = ""
    @State private var order: StockOrder = .name
    @State private var showEmpty = false

    enum StockOrder: String, CaseIterable, Identifiable {
        case name = "Navn", date = "Dato", shelf = "Hylle", count = "Antall"
        var id: Self { self }
    }

    private var matches: [Product] {
        let stock = store.inventory
        let search = query.trimmingCharacters(in: .whitespacesAndNewlines)
        let products = stock.products.filter { product in
            let batches = stock.stock(product.id)
            guard showEmpty || !batches.isEmpty else { return false }
            guard shelfID.isEmpty || batches.contains(where: { $0.locationId == shelfID }) else { return false }
            return search.isEmpty || product.name.localizedCaseInsensitiveContains(search)
                || product.barcode?.localizedCaseInsensitiveContains(search) == true
                || batches.contains { stock.locationName($0.locationId).localizedCaseInsensitiveContains(search) }
        }
        return products.sorted { left, right in
            let leftBatch = stock.stock(left.id).first, rightBatch = stock.stock(right.id).first
            switch order {
            case .name: break
            case .date:
                let a = leftBatch?.dateEpochDay ?? Int.max, b = rightBatch?.dateEpochDay ?? Int.max
                if a != b { return a < b }
            case .shelf:
                let a = stock.locationName(leftBatch?.locationId), b = stock.locationName(rightBatch?.locationId)
                if a != b { return a.localizedStandardCompare(b) == .orderedAscending }
            case .count:
                let a = stock.total(left.id), b = stock.total(right.id)
                if a != b { return a > b }
            }
            return left.name.localizedStandardCompare(right.name) == .orderedAscending
        }
    }

    var body: some View {
        List {
            if matches.isEmpty {
                ContentUnavailableView("Ingen varer å vise", systemImage: "shippingbox",
                                       description: Text("Legg til varer fra Hjem eller endre søket."))
            }
            ForEach(matches) { product in
                NavigationLink { ProductScreen(productID: product.id) } label: {
                    ProductRow(product: product, detail: "\(store.inventory.total(product.id)) på lager")
                }
            }
        }
        .navigationTitle("Lager")
        .searchable(text: $query, prompt: "Søk etter vare, kode eller hylle")
        .toolbar {
            Menu {
                Picker("Hylle", selection: $shelfID) {
                    Text("Alle hyller").tag("")
                    ForEach(store.inventory.locations) { shelf in
                        Text(store.inventory.locationName(shelf.id)).tag(shelf.id)
                    }
                }
                Picker("Sorter etter", selection: $order) {
                    ForEach(StockOrder.allCases) { Text($0.rawValue).tag($0) }
                }
                Toggle("Vis tomme produkter", isOn: $showEmpty)
            } label: { Label("Filtrer og sorter", systemImage: "line.3.horizontal.decrease.circle") }
        }
    }
}

struct DatesScreen: View {
    @EnvironmentObject private var store: StockStore
    @State private var filter: DateFilter = .week

    enum DateFilter: String, CaseIterable, Identifiable {
        case all = "Alle", expired = "Passert", week = "Innen 7 dager", month = "Innen 30 dager"
        case later = "Over 30 dager", undated = "Uten dato"
        var id: Self { self }

        func matches(_ day: Int?, today: Int) -> Bool {
            if self == .all { return true }
            guard let day else { return self == .undated }
            switch self {
            case .expired: return day < today
            case .week: return (today...(today + 7)).contains(day)
            case .month: return (today...(today + 30)).contains(day)
            case .later: return day > today + 30
            default: return false
            }
        }
    }

    var body: some View {
        List {
            Picker("Vis", selection: $filter) {
                ForEach(DateFilter.allCases) { Text($0.rawValue).tag($0) }
            }
            let batches = store.inventory.batches.filter { filter.matches($0.dateEpochDay, today: StockDate.today) }.sorted(by: Batch.oldestFirst)
            if batches.isEmpty { ContentUnavailableView("Ingen varer i denne visningen", systemImage: "calendar") }
            ForEach(batches) { batch in
                if let product = store.inventory.products.first(where: { $0.id == batch.productId }) {
                    NavigationLink { ProductScreen(productID: product.id) } label: {
                        ProductRow(product: product, detail: batch.dateEpochDay.map {
                            "\(batch.dateKind.label) \(StockDate.text($0)) · \(batch.quantity) stk"
                        } ?? "Uten dato · \(batch.quantity) stk")
                    }
                }
            }
        }
        .navigationTitle("Datoer")
    }
}

struct ProductRow: View {
    var product: Product
    var detail: String
    var body: some View {
        HStack(spacing: 12) {
            ProductImage(filename: product.imageFile)
                .frame(width: 48, height: 48)
                .clipShape(.rect(cornerRadius: 10))
            VStack(alignment: .leading, spacing: 4) {
                Text(product.name)
                Text(detail).font(.subheadline).foregroundStyle(.secondary)
            }
        }
    }
}

struct ProductImage: View {
    @EnvironmentObject private var store: StockStore
    var filename: String?
    var preview: Data? = nil
    var body: some View {
        Group {
            if let preview, let image = UIImage(data: preview) {
                Image(uiImage: image).resizable().scaledToFill()
            } else if let filename, let image = UIImage(contentsOfFile: store.images.appendingPathComponent(filename).path) {
                Image(uiImage: image).resizable().scaledToFill()
            } else {
                ZStack {
                    Color.teal.opacity(0.12)
                    Image(systemName: "shippingbox").foregroundStyle(.teal)
                }
            }
        }
        .accessibilityHidden(true)
    }
}

extension View {
    func stockError(_ text: Binding<String?>) -> some View {
        alert("Kunne ikke fullføre", isPresented: Binding(
            get: { text.wrappedValue != nil },
            set: { if !$0 { text.wrappedValue = nil } }
        )) {
            Button("OK", role: .cancel) {}
        } message: {
            Text(text.wrappedValue ?? "")
        }
    }
}

