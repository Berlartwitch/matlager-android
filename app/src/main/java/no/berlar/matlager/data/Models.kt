package no.berlar.matlager.data

import no.berlar.matlager.language.*

import androidx.room.*
import java.time.LocalDate
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString()

enum class DateKind(val label: String) {
    BEST_BEFORE("Best før"), USE_BY("Siste forbruksdag");
    // label remains stable for legacy CSV import and export.
    val displayLabel: String get() = if (this == BEST_BEFORE) Words.BEST_BEFORE() else Words.USE_BY()
    companion object {
        fun parse(value: String): DateKind = entries.firstOrNull { it.name == value || it.label.equals(value, true) }
            ?: throw IllegalArgumentException(Words.UNKNOWN_DATE_TYPE(value))
    }
}

@Entity(tableName = "areas", indices = [Index(value = ["name"], unique = true)])
data class Area(@PrimaryKey val id: String = newId(), val name: String)

@Entity(tableName = "locations", foreignKeys = [ForeignKey(
    entity = Area::class, parentColumns = ["id"], childColumns = ["areaId"], onDelete = ForeignKey.RESTRICT
)], indices = [Index("areaId"), Index(value = ["areaId", "name"], unique = true)])
data class Location(@PrimaryKey val id: String = newId(), val areaId: String, val name: String)

@Entity(tableName = "products", foreignKeys = [ForeignKey(
    entity = Location::class, parentColumns = ["id"], childColumns = ["preferredLocationId"], onDelete = ForeignKey.SET_NULL
)], indices = [Index(value = ["barcode"], unique = true), Index("preferredLocationId")])
data class Product(
    @PrimaryKey val id: String = newId(),
    val barcode: String?,
    val name: String,
    val imageFile: String? = null,
    val defaultDateKind: String = DateKind.BEST_BEFORE.name,
    val preferredLocationId: String? = null
)

@Entity(tableName = "batches", foreignKeys = [
    ForeignKey(entity = Product::class, parentColumns = ["id"], childColumns = ["productId"], onDelete = ForeignKey.RESTRICT),
    ForeignKey(entity = Location::class, parentColumns = ["id"], childColumns = ["locationId"], onDelete = ForeignKey.RESTRICT)
], indices = [Index("productId"), Index("locationId"), Index("dateEpochDay")])
data class Batch(
    @PrimaryKey val id: String = newId(),
    val productId: String,
    val quantity: Int,
    val dateKind: String,
    val dateEpochDay: Long?,
    val locationId: String,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val addedBy: String? = null
)

@Entity(tableName = "undo_withdrawal")
data class UndoWithdrawal(@PrimaryKey val id: Int = 1, val payload: String)

@Entity(tableName = "settings")
data class AppSettings(@PrimaryKey val id: Int = 1, val theme: String = "SYSTEM", val reminders: Boolean = false, val warningDays: Int = 7,
    val lastLocationId: String? = null,
    @ColumnInfo(defaultValue = "1") val intervalDays: Int = 1,
    @ColumnInfo(defaultValue = "1") val notifyBestBefore: Boolean = true,
    @ColumnInfo(defaultValue = "1") val notifyUseBy: Boolean = true,
    @ColumnInfo(defaultValue = "1") val notifyExpired: Boolean = true
) {
    fun shouldNotify(batch: Batch, today: Long): Boolean {
        val day = batch.dateEpochDay ?: return false
        val includeKind = when (DateKind.parse(batch.dateKind)) {
            DateKind.BEST_BEFORE -> notifyBestBefore
            DateKind.USE_BY -> notifyUseBy
        }
        return includeKind && day <= today + warningDays && (day >= today || notifyExpired)
    }
}

/** Retained after consumption/deletion so reimporting an old CSV cannot resurrect stock. */
@Entity(tableName = "seen_batches")
data class SeenBatch(@PrimaryKey val id: String)

data class Inventory(
    val areas: List<Area> = emptyList(),
    val locations: List<Location> = emptyList(),
    val products: List<Product> = emptyList(),
    val batches: List<Batch> = emptyList(),
    val undo: UndoWithdrawal? = null,
    val settings: AppSettings = AppSettings(),
    val seenBatchIds: List<String> = emptyList()
) {
    fun registrationLocation(product: Product?): String? {
        val last = settings.lastLocationId ?: batches.maxByOrNull { it.createdAt }?.locationId
        return last?.takeIf { id -> locations.any { it.id == id } } ?: product?.preferredLocationId
    }

    fun locationName(id: String?): String {
        val location = locations.firstOrNull { it.id == id } ?: return Words.CHOOSE_LOCATION()
        return listOfNotNull(areas.firstOrNull { it.id == location.areaId }?.name, location.name).joinToString(" / ")
    }
    fun stock(productId: String) = batches.filter { it.productId == productId }
    fun total(productId: String): Long = stock(productId).sumOf { it.quantity.toLong() }
}

/** Shared by validation, the repository and tests. No date is inherited from a product. */
object StockRules {
    const val MAX_QUANTITY = 1_000_000
    fun barcode(value: String): String {
        val normalized = value.trim().replace(" ", "")
        require(normalized.length in 1..128 && normalized.none { it.isISOControl() }) { Words.ENTER_A_VALID_BARCODE() }
        // UPC-A and its EAN-13 representation are the same product.
        return if (normalized.length == 12 && normalized.all { it.isDigit() }) "0$normalized" else normalized
    }
    fun name(value: String): String = value.trim().also {
        require(it.isNotEmpty() && it.length <= 200) { Words.USE_1_200_CHARACTERS_FOR_THE() }
    }
    fun quantity(value: Int) {
        require(value in 1..MAX_QUANTITY) { Words.QUANTITY_MUST_BE_BETWEEN_1_AND(MAX_QUANTITY) }
    }
    fun date(value: Long?) {
        if (value == null) return
        require(value in LocalDate.of(1900, 1, 1).toEpochDay()..LocalDate.of(2200, 12, 31).toEpochDay()) { Words.CHOOSE_A_VALID_DATE() }
    }
    fun checkedAdd(current: Int, added: Int): Int = Math.addExact(current, added).also(::quantity)

    /** Exact withdrawal allocation, earliest date first. Never partially fulfils an invalid request. */
    fun withdrawal(batches: List<Batch>, count: Int): List<Batch> {
        quantity(count)
        require(batches.sumOf { it.quantity.toLong() } >= count) { Words.NOT_ENOUGH_IN_STOCK() }
        var remaining = count
        return batches.sortedWith(compareBy<Batch> { it.dateEpochDay ?: Long.MAX_VALUE }.thenBy { it.createdAt }.thenBy { it.id })
            .mapNotNull { batch ->
                val taken = minOf(remaining, batch.quantity)
                remaining -= taken
                if (taken > 0) batch.copy(quantity = taken) else null
            }
    }
}

@Entity(tableName = "sync_session")
data class SyncSession(
    @PrimaryKey val id: Int = 1,
    val code: String, val host: Boolean, val device: String = newId(), val partner: String? = null,
    val sequence: Long = 0, val acknowledged: Long = 0, val base: String? = null, val flight: String? = null,
    val confirmed: Boolean = false
)


// Device preferences and group secrets are never exported with stock.
@Entity(tableName = "profile")
data class Profile(@PrimaryKey val id: Int = 1, val name: String)

@Entity(tableName = "access_keys")
data class AccessKeys(@PrimaryKey val id: Int = 1, val payload: String)
