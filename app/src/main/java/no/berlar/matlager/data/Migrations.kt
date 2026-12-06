package no.berlar.matlager.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Preserve every ID and row while allowing missing barcodes and dates. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""CREATE TABLE products_new (
            id TEXT NOT NULL PRIMARY KEY, barcode TEXT, name TEXT NOT NULL, imageFile TEXT,
            defaultDateKind TEXT NOT NULL, preferredLocationId TEXT,
            FOREIGN KEY(preferredLocationId) REFERENCES locations(id) ON UPDATE NO ACTION ON DELETE SET NULL)""")
        db.execSQL("INSERT INTO products_new SELECT * FROM products")
        // Stage child rows without foreign keys. Android SQLite versions differ in
        // whether RENAME updates references to a parent table during migration.
        db.execSQL("CREATE TABLE batches_backup AS SELECT * FROM batches")
        db.execSQL("DROP TABLE batches")
        db.execSQL("DROP TABLE products")
        db.execSQL("ALTER TABLE products_new RENAME TO products")
        db.execSQL("""CREATE TABLE batches (
            id TEXT NOT NULL PRIMARY KEY, productId TEXT NOT NULL, quantity INTEGER NOT NULL,
            dateKind TEXT NOT NULL, dateEpochDay INTEGER, locationId TEXT NOT NULL,
            notes TEXT NOT NULL, createdAt INTEGER NOT NULL,
            FOREIGN KEY(productId) REFERENCES products(id) ON UPDATE NO ACTION ON DELETE RESTRICT,
            FOREIGN KEY(locationId) REFERENCES locations(id) ON UPDATE NO ACTION ON DELETE RESTRICT)""")
        db.execSQL("INSERT INTO batches SELECT * FROM batches_backup")
        db.execSQL("DROP TABLE batches_backup")
        db.execSQL("CREATE UNIQUE INDEX index_products_barcode ON products(barcode)")
        db.execSQL("CREATE INDEX index_products_preferredLocationId ON products(preferredLocationId)")
        db.execSQL("CREATE INDEX index_batches_productId ON batches(productId)")
        db.execSQL("CREATE INDEX index_batches_locationId ON batches(locationId)")
        db.execSQL("CREATE INDEX index_batches_dateEpochDay ON batches(dateEpochDay)")
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE settings ADD COLUMN lastLocationId TEXT")
        for (column in listOf("intervalDays", "notifyBestBefore", "notifyUseBy", "notifyExpired")) {
            db.execSQL("ALTER TABLE settings ADD COLUMN ${column} INTEGER NOT NULL DEFAULT 1")
        }
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""CREATE TABLE sync_session (id INTEGER NOT NULL PRIMARY KEY, code TEXT NOT NULL,
            host INTEGER NOT NULL, device TEXT NOT NULL, partner TEXT, sequence INTEGER NOT NULL,
            acknowledged INTEGER NOT NULL, base TEXT, flight TEXT, confirmed INTEGER NOT NULL)""")
    }
}

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE batches ADD COLUMN addedBy TEXT")
        db.execSQL("CREATE TABLE profile (id INTEGER NOT NULL PRIMARY KEY, name TEXT NOT NULL)")
        db.execSQL("CREATE TABLE access_keys (id INTEGER NOT NULL PRIMARY KEY, payload TEXT NOT NULL)")
        // Legacy shared codes cannot identify or revoke individual devices.
        db.execSQL("DELETE FROM sync_session")
    }
}
