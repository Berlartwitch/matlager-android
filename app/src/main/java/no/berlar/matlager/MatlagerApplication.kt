package no.berlar.matlager

import android.app.Application
import androidx.room.Room
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import no.berlar.matlager.data.*
import no.berlar.matlager.reminders.ReminderWorker

class MatlagerApplication : Application() {
    val database by lazy { Room.databaseBuilder(this, MatlagerDatabase::class.java, "matlager.db").addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build() }
    val repository by lazy { InventoryRepository(database) }
    val photos by lazy { PhotoStore(this) }
    val backup by lazy { BackupService(this, repository, photos) }
    override fun onCreate() {
        super.onCreate()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            database.dao().observeSettings().map { settings ->
                settings?.intervalDays?.takeIf { settings.reminders }
            }.distinctUntilChanged().collect { ReminderWorker.schedule(this@MatlagerApplication, it) }
        }
    }
}
