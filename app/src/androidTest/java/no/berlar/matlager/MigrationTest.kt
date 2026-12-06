package no.berlar.matlager

import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import no.berlar.matlager.data.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @get:Rule val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(),
        MatlagerDatabase::class.java.canonicalName!!, FrameworkSQLiteOpenHelperFactory())

    @Test fun upgradePreservesInventoryImagesPreferencesUndoAndImportHistory() = runBlocking<Unit> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "upgrade-${newId()}.db"
        val old = Inventory(listOf(Area("area", "Matbod")), listOf(Location("shelf", "area", "Hylle 1")),
            listOf(Product("product", "00123456", "Makrell", "photo.jpg", DateKind.BEST_BEFORE.name, "shelf")),
            listOf(Batch("batch", "product", 3, DateKind.BEST_BEFORE.name, 20984L, "shelf", "Behold meg", 123L)))
        val undo = InventoryJson.encode(old).replace("\"version\":2", "\"version\":1")
        helper.createDatabase(name, 1).apply {
            execSQL("INSERT INTO areas VALUES ('area','Matbod')")
            execSQL("INSERT INTO locations VALUES ('shelf','area','Hylle 1')")
            execSQL("INSERT INTO products VALUES ('product','00123456','Makrell','photo.jpg','BEST_BEFORE','shelf')")
            execSQL("INSERT INTO batches VALUES ('batch','product',3,'BEST_BEFORE',20984,'shelf','Behold meg',123)")
            execSQL("INSERT INTO settings VALUES (1,'DARK',1,30)")
            execSQL("INSERT INTO seen_batches VALUES ('batch'),('consumed')")
            execSQL("INSERT INTO undo_withdrawal VALUES (1,?)", arrayOf(undo))
            close()
        }
        helper.runMigrationsAndValidate(name, 2, true, MIGRATION_1_2).close()
        val upgraded = Room.databaseBuilder(context, MatlagerDatabase::class.java, name).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5).build()
        try {
            val snapshot = upgraded.dao().snapshot()
            assertEquals(old.products, snapshot.products); assertEquals(old.batches, snapshot.batches)
            assertEquals(old.areas, snapshot.areas); assertEquals(old.locations, snapshot.locations)
            assertEquals(undo, snapshot.undo?.payload)
            assertEquals(listOf("batch", "consumed"), snapshot.seenBatchIds)
            assertEquals(AppSettings(theme = "DARK", reminders = true, warningDays = 30), snapshot.settings)
            val repo = InventoryRepository(upgraded)
            val manual = repo.saveProductAndBatch(null, "Ris", null, DateKind.BEST_BEFORE, "shelf", null, 2, "")
            assertNull(repo.dao.product(manual)?.barcode); assertNull(repo.dao.stock(manual).single().dateEpochDay)
        } finally { upgraded.close() }
        context.deleteDatabase(name)
    }
}
