package no.berlar.matlager

import android.app.Application
import androidx.room.Room
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import no.berlar.matlager.data.*
import no.berlar.matlager.reminders.ReminderWorker

class MatlagerApplication : Application() {
    val database by lazy { Room.databaseBuilder(this, MatlagerDatabase::class.java, "matlager.db").addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5).build() }
    val repository by lazy { InventoryRepository(database) }
    val photos by lazy { PhotoStore(this) }
    val backup by lazy { BackupService(this, repository, photos) }
    val sharing by lazy { no.berlar.matlager.sync.StockSharing(this) }
    val sync by lazy { no.berlar.matlager.sync.SyncRuntime(this) }
    override fun onCreate() {
        super.onCreate()
        sync.start()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            backup.refresh()
            repository.write { repository.profileName() }
            repository.inventory.distinctUntilChanged().conflate().collect {
                try { backup.automatic() }
                catch (e: CancellationException) { throw e }
                catch (e: Exception) { backup.notice.value = "Automatisk kopi mislyktes. Sjekk ledig plass og lag en manuell kopi." }
                delay(3000)
            }
        }
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            database.dao().observeSettings().map { settings ->
                settings?.intervalDays?.takeIf { settings.reminders }
            }.distinctUntilChanged().collect { ReminderWorker.schedule(this@MatlagerApplication, it) }
        }
    }
}
