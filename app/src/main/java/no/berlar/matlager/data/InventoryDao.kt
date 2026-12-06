package no.berlar.matlager.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Dao
abstract class InventoryDao {
    @Query("SELECT * FROM areas ORDER BY name COLLATE NOCASE") abstract suspend fun areas(): List<Area>
    @Query("SELECT * FROM locations ORDER BY name COLLATE NOCASE") abstract suspend fun locations(): List<Location>
    @Query("SELECT * FROM products ORDER BY name COLLATE NOCASE") abstract suspend fun products(): List<Product>
    @Query("SELECT * FROM batches WHERE quantity > 0 ORDER BY dateEpochDay IS NULL, dateEpochDay, createdAt") abstract suspend fun batches(): List<Batch>
    @Query("SELECT * FROM undo_withdrawal WHERE id=1") abstract suspend fun undo(): UndoWithdrawal?
    @Query("SELECT * FROM settings WHERE id=1") abstract suspend fun settings(): AppSettings?
    @Query("SELECT * FROM settings WHERE id=1") abstract fun observeSettings(): Flow<AppSettings?>
    @Query("SELECT * FROM sync_session WHERE id=1") abstract suspend fun syncSession(): SyncSession?
    @Query("SELECT * FROM sync_session WHERE id=1") abstract fun observeSync(): Flow<SyncSession?>
    @Query("SELECT * FROM profile WHERE id=1") abstract suspend fun profile(): Profile?
    @Query("SELECT * FROM profile WHERE id=1") abstract fun observeProfile(): Flow<Profile?>
    @Upsert abstract suspend fun saveProfile(profile: Profile)
    @Query("SELECT * FROM access_keys WHERE id=1") abstract suspend fun access(): AccessKeys?
    @Query("SELECT * FROM access_keys WHERE id=1") abstract fun observeAccess(): Flow<AccessKeys?>
    @Upsert abstract suspend fun saveAccess(keys: AccessKeys)
    @Query("DELETE FROM access_keys") abstract suspend fun clearAccess()
    @Upsert abstract suspend fun putSync(session: SyncSession)
    @Query("DELETE FROM sync_session") abstract suspend fun unlinkSync()
    @Upsert abstract suspend fun setSettings(settings: AppSettings)
    @Query("SELECT * FROM products WHERE barcode=:code LIMIT 1") abstract suspend fun productByBarcode(code: String): Product?
    @Query("SELECT * FROM batches WHERE id=:id") abstract suspend fun batch(id: String): Batch?
    @Query("SELECT * FROM products WHERE id=:id") abstract suspend fun product(id: String): Product?
    @Query("SELECT * FROM locations WHERE id=:id") abstract suspend fun location(id: String): Location?
    @Query("SELECT * FROM areas WHERE id=:id") abstract suspend fun area(id: String): Area?
    @Query("SELECT * FROM batches WHERE productId=:productId AND quantity>0 ORDER BY dateEpochDay IS NULL,dateEpochDay,createdAt")
    abstract suspend fun stock(productId: String): List<Batch>

    @Insert abstract suspend fun insertArea(area: Area)
    @Update abstract suspend fun updateArea(area: Area)
    @Insert abstract suspend fun insertLocation(location: Location)
    @Update abstract suspend fun updateLocation(location: Location)
    @Insert abstract suspend fun insertProduct(product: Product)
    @Update abstract suspend fun updateProduct(product: Product)
    @Insert protected abstract suspend fun insertBatchRow(batch: Batch)
    @Insert(onConflict = OnConflictStrategy.IGNORE) abstract suspend fun markSeen(row: SeenBatch)
    @Query("SELECT id FROM seen_batches ORDER BY id") abstract suspend fun seenIds(): List<String>
    @Query("SELECT EXISTS(SELECT 1 FROM seen_batches WHERE id=:id)") abstract suspend fun hasSeen(id: String): Boolean
    @Query("DELETE FROM seen_batches") abstract suspend fun clearSeen()
    @Transaction open suspend fun insertBatch(batch: Batch) { insertBatchRow(batch); markSeen(SeenBatch(batch.id)) }
    @Update abstract suspend fun updateBatch(batch: Batch)
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun setUndo(undo: UndoWithdrawal)
    @Query("DELETE FROM undo_withdrawal") abstract suspend fun clearUndo()
    @Query("DELETE FROM batches WHERE id=:id") abstract suspend fun deleteBatch(id: String)
    @Query("DELETE FROM locations WHERE id=:id") abstract suspend fun deleteLocation(id: String)
    @Query("DELETE FROM areas WHERE id=:id") abstract suspend fun deleteArea(id: String)
    @Query("DELETE FROM products WHERE id=:id") abstract suspend fun deleteProduct(id: String)
    @Query("DELETE FROM batches") abstract suspend fun clearBatches()
    @Query("DELETE FROM products") abstract suspend fun clearProducts()
    @Query("DELETE FROM locations") abstract suspend fun clearLocations()
    @Query("DELETE FROM areas") abstract suspend fun clearAreas()

    @Transaction
    open suspend fun snapshot(): Inventory = Inventory(areas(), locations(), products(), batches(), undo(), settings() ?: AppSettings(), seenIds())
}

@Database(entities = [Area::class, Location::class, Product::class, Batch::class, UndoWithdrawal::class, AppSettings::class, SeenBatch::class, SyncSession::class, Profile::class, AccessKeys::class], version = 5, exportSchema = true)
abstract class MatlagerDatabase : RoomDatabase() {
    abstract fun dao(): InventoryDao
    fun observe(): Flow<Inventory> = invalidationTracker.createFlow("areas", "locations", "products", "batches", "undo_withdrawal", "settings", "seen_batches")
        .map { dao().snapshot() }
}
