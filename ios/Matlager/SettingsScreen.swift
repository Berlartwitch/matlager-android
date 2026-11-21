import SwiftUI
import UniformTypeIdentifiers
import UserNotifications

struct SettingsScreen: View {
    @EnvironmentObject private var store: StockStore
    @State private var message: String?
    @State private var filePicker = false
    @State private var importBackup = true
    @State private var pendingRestore: PreparedBackup?
    @State private var exported: ExportFile?
    @State private var working = false

    var body: some View {
        Form {
            Section("Utseende") {
                Picker("Tema", selection: setting(\.theme)) {
                    Text("Som telefonen").tag("SYSTEM")
                    Text("Lyst").tag("LIGHT")
                    Text("Mørkt").tag("DARK")
                }
            }
            Section("Varsler") {
                Toggle("Påminnelser om dato", isOn: Binding(
                    get: { store.inventory.settings.reminders },
                    set: { enabled in
                        if enabled { requestNotifications() }
                        else { change { $0.reminders = false } }
                    }
                ))
                Picker("Hvor ofte", selection: setting(\.intervalDays)) {
                    Text("Hver dag").tag(1)
                    Text("Hver tredje dag").tag(3)
                    Text("Hver uke").tag(7)
                }
                Toggle("Best før", isOn: setting(\.notifyBestBefore))
                Toggle("Siste forbruksdag", isOn: setting(\.notifyUseBy))
                Toggle("Ta med varer med passert dato", isOn: setting(\.notifyExpired))
                Stepper("Varsle \(store.inventory.settings.warningDays) dager før", value: setting(\.warningDays), in: 1...365)
                if store.inventory.settings.reminders {
                    Button("Gi tillatelse til varsler") { requestNotifications() }
                }
            }
            Section {
                Button("Lag sikkerhetskopi", systemImage: "archivebox") { export(backup: true) }
                Button("Gjenopprett sikkerhetskopi", systemImage: "arrow.clockwise") {
                    importBackup = true
                    filePicker = true
                }
            } header: {
                Text("Sikkerhetskopi")
            } footer: {
                Text("Du kan åpne ZIP-sikkerhetskopier fra Matlager på Android.")
            }
            Section("CSV") {
                Button("Lag CSV-fil", systemImage: "tablecells") { export(backup: false) }
                Button("Importer CSV", systemImage: "square.and.arrow.down") {
                    importBackup = false
                    filePicker = true
                }
            }
            if let exported {
                Section {
                    ShareLink(item: exported.url) { Label("Del eller lagre fil", systemImage: "square.and.arrow.up") }
                    Text(exported.url.lastPathComponent).font(.footnote).foregroundStyle(.secondary)
                }
            }
        }
        .navigationTitle("Innstillinger")
        .disabled(working)
        .overlay { if working { ProgressView().padding(22).background(.regularMaterial, in: .rect(cornerRadius: 12)) } }
        .fileImporter(isPresented: $filePicker, allowedContentTypes: importBackup ? [.zip] : [.commaSeparatedText]) { result in
            do { read(try result.get(), backup: importBackup) }
            catch { message = error.localizedDescription }
        }
        .confirmationDialog("Erstatte lageret med sikkerhetskopien?", isPresented: Binding(
            get: { pendingRestore != nil }, set: { if !$0 { pendingRestore = nil } }
        ), titleVisibility: .visible, presenting: pendingRestore) { backup in
            Button("Gjenopprett", role: .destructive) {
                do {
                    try store.restore(backup)
                    message = "Sikkerhetskopien er gjenopprettet."
                } catch { message = error.localizedDescription }
            }
        } message: { backup in
            Text("Kopien inneholder \(backup.inventory.products.count) produkter. Det nåværende lageret erstattes.")
        }
        .alert("Matlager", isPresented: Binding(
            get: { message != nil }, set: { if !$0 { message = nil } }
        )) {
            Button("OK", role: .cancel) {}
        } message: { Text(message ?? "") }
    }

    private func setting<T>(_ key: WritableKeyPath<StockSettings, T>) -> Binding<T> {
        Binding(get: { store.inventory.settings[keyPath: key] },
                set: { value in change { $0[keyPath: key] = value } })
    }

    private func change(_ action: (inout StockSettings) -> Void) {
        do { try store.change { action(&$0.settings) } }
        catch { message = error.localizedDescription }
    }

    private func requestNotifications() {
        Task {
            do {
                if try await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound]) {
                    change { $0.reminders = true }
                } else { message = "Slå på varsler for Matlager i iPhone-innstillingene." }
            } catch { message = error.localizedDescription }
        }
    }

    private func export(backup: Bool) {
        guard store.loadError == nil else { message = store.loadError; return }
        let inventory = store.inventory, images = store.images
        working = true
        Task {
            defer { working = false }
            do {
                exported = try await Task.detached(priority: .userInitiated) {
                    let file = ExportFile(backup: backup)
                    try FileManager.default.createDirectory(at: file.url.deletingLastPathComponent(), withIntermediateDirectories: true)
                    if backup { try StockBackup.make(inventory: inventory, images: images, at: file.url) }
                    else { try Data(StockCSV.export(inventory).utf8).write(to: file.url) }
                    return file
                }.value
            } catch { message = error.localizedDescription }
        }
    }

    private func read(_ url: URL, backup: Bool) {
        working = true
        Task {
            defer { working = false }
            do {
                if backup {
                    pendingRestore = try await Task.detached(priority: .userInitiated) {
                        let accessing = url.startAccessingSecurityScopedResource()
                        defer { if accessing { url.stopAccessingSecurityScopedResource() } }
                        return try StockBackup.prepare(url)
                    }.value
                } else {
                    let bytes = try await Task.detached(priority: .userInitiated) {
                        let accessing = url.startAccessingSecurityScopedResource()
                        defer { if accessing { url.stopAccessingSecurityScopedResource() } }
                        let handle = try FileHandle(forReadingFrom: url)
                        defer { try? handle.close() }
                        return try handle.read(upToCount: StockCSV.maximumBytes + 1) ?? Data()
                    }.value
                    var count = 0
                    try store.change { count = try StockCSV.add(bytes, to: &$0) }
                    message = "Importerte \(count) nye varegrupper."
                }
            } catch { message = error.localizedDescription }
        }
    }

    private final class ExportFile {
        let url: URL
        init(backup: Bool) {
            url = FileManager.default.temporaryDirectory.appendingPathComponent("matlager-export-" + newID())
                .appendingPathComponent(backup ? "Matlager-sikkerhetskopi.zip" : "Matlager.csv")
        }
        deinit { try? FileManager.default.removeItem(at: url.deletingLastPathComponent()) }
    }
}

@MainActor
enum DateReminders {
    static func refresh(_ inventory: Inventory) async {
        let center = UNUserNotificationCenter.current()
        let pending = await center.pendingNotificationRequests()
        guard !Task.isCancelled else { return }
        center.removePendingNotificationRequests(withIdentifiers: pending.map(\.identifier).filter { $0.hasPrefix("matlager-date-") })
        guard inventory.settings.reminders else { return }

        let permission = await center.notificationSettings().authorizationStatus
        guard !Task.isCancelled else { return }
        guard permission == .authorized || permission == .provisional else { return }
        let calendar = StockDate.localCalendar
        let now = Date(), today = StockDate.today
        let todayAtNine = calendar.date(byAdding: .hour, value: 9, to: calendar.startOfDay(for: now)) ?? now
        let firstDay = now < todayAtNine ? today : today + 1
        for (day, count) in schedule(inventory, from: firstDay) {
            guard !Task.isCancelled else { return }
            let content = UNMutableNotificationContent()
            content.title = "Sjekk datoene i Matlager"
            content.body = count == 1 ? "Ett produkt har passert eller nærmer seg datoen." : "\(count) produkter har passert eller nærmer seg datoen."
            content.sound = .default
            var components = calendar.dateComponents([.year, .month, .day], from: StockDate.localDate(day))
            components.hour = 9
            let trigger = UNCalendarNotificationTrigger(dateMatching: components, repeats: false)
            let request = UNNotificationRequest(identifier: "matlager-date-\(day)", content: content, trigger: trigger)
            try? await center.add(request)
        }
    }

    static func schedule(_ inventory: Inventory, from firstDay: Int) -> [(Int, Int)] {
        let settings = inventory.settings
        let step = settings.intervalDays
        guard [1, 3, 7].contains(step) else { return [] }
        let eligible = inventory.batches.filter { batch in
            guard let due = batch.dateEpochDay else { return false }
            return settings.includes(batch, on: due) && (settings.notifyExpired || due >= firstDay)
        }.sorted { ($0.dateEpochDay ?? 0) < ($1.dateEpochDay ?? 0) }

        var days = Set<Int>()
        for batch in eligible {
            guard let due = batch.dateEpochDay else { continue }
            let start = max(firstDay, due - settings.warningDays)
            // A fixed phase preserves the chosen cadence when the app reopens.
            var day = start + ((4 - start) % step + step) % step
            while days.count < 60 && (settings.notifyExpired || day <= due) {
                days.insert(day)
                day += step
            }
            if days.count == 60 { break }
        }
        return days.sorted().map { day in
            let products = Set(eligible.filter { settings.includes($0, on: day) }.map(\.productId))
            return (day, products.count)
        }
    }
}
