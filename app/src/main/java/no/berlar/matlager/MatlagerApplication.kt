package no.berlar.matlager

import android.app.Application
import androidx.room.Room
import no.berlar.matlager.data.*
import no.berlar.matlager.reminders.ReminderWorker

class MatlagerApplication : Application() {
    val database by lazy { Room.databaseBuilder(this, MatlagerDatabase::class.java, "matlager.db").build() }
    val repository by lazy { InventoryRepository(database) }
    val photos by lazy { PhotoStore(this) }
    val backup by lazy { BackupService(this, repository, photos) }
    override fun onCreate() { super.onCreate(); ReminderWorker.schedule(this) }
}
