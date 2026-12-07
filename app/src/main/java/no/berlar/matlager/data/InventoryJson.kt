package no.berlar.matlager.data

import no.berlar.matlager.language.*

import org.json.JSONArray
import org.json.JSONObject

object InventoryJson {
    private fun <T> array(items: List<T>, make: (T) -> JSONObject) = JSONArray().apply { items.forEach { put(make(it)) } }
    private fun obj(vararg fields: Pair<String, Any?>) = JSONObject().apply { fields.forEach { put(it.first, it.second ?: JSONObject.NULL) } }
    private fun JSONObject.nullable(key: String) = if (isNull(key)) null else getString(key)
    private fun <T> JSONArray.mapObjects(make: (JSONObject) -> T): List<T> = (0 until length()).map { make(getJSONObject(it)) }

    fun encode(data: Inventory): String = obj(
        "format" to "matlager", "version" to 2,
        "areas" to array(data.areas) { obj("id" to it.id, "name" to it.name) },
        "locations" to array(data.locations) { obj("id" to it.id, "areaId" to it.areaId, "name" to it.name) },
        "products" to array(data.products) { obj("id" to it.id, "barcode" to it.barcode, "name" to it.name,
            "imageFile" to it.imageFile, "defaultDateKind" to it.defaultDateKind, "preferredLocationId" to it.preferredLocationId) },
        "batches" to array(data.batches) { obj("id" to it.id, "productId" to it.productId, "quantity" to it.quantity,
            "dateKind" to it.dateKind, "dateEpochDay" to it.dateEpochDay, "locationId" to it.locationId,
            "notes" to it.notes, "createdAt" to it.createdAt, "addedBy" to it.addedBy) },
        "undo" to data.undo?.payload,
        "seenBatchIds" to JSONArray(data.seenBatchIds),
        "settings" to obj("theme" to data.settings.theme, "reminders" to data.settings.reminders, "warningDays" to data.settings.warningDays,
            "lastLocationId" to data.settings.lastLocationId, "intervalDays" to data.settings.intervalDays,
            "notifyBestBefore" to data.settings.notifyBestBefore, "notifyUseBy" to data.settings.notifyUseBy,
            "notifyExpired" to data.settings.notifyExpired)
    ).toString()

    fun decode(text: String): Inventory {
        val json = JSONObject(text)
        require(json.getString("format") == "matlager" && json.getInt("version") in 1..2) { Words.UNKNOWN_BACKUP_VERSION() }
        val settings = json.getJSONObject("settings")
        val data = Inventory(
            json.getJSONArray("areas").mapObjects { Area(it.getString("id"), it.getString("name")) },
            json.getJSONArray("locations").mapObjects { Location(it.getString("id"), it.getString("areaId"), it.getString("name")) },
            json.getJSONArray("products").mapObjects { Product(it.getString("id"), it.nullable("barcode"), it.getString("name"),
                it.nullable("imageFile"), it.getString("defaultDateKind"), it.nullable("preferredLocationId")) },
            json.getJSONArray("batches").mapObjects { Batch(it.getString("id"), it.getString("productId"), it.getInt("quantity"),
                it.getString("dateKind"), if (it.isNull("dateEpochDay")) null else it.getLong("dateEpochDay"), it.getString("locationId"), it.getString("notes"), it.getLong("createdAt"), it.nullable("addedBy")) },
            json.nullable("undo")?.let { UndoWithdrawal(payload = it) },
            AppSettings(theme = settings.getString("theme"), reminders = settings.getBoolean("reminders"), warningDays = settings.getInt("warningDays"),
                lastLocationId = settings.nullable("lastLocationId"), intervalDays = settings.optInt("intervalDays", 1),
                notifyBestBefore = settings.optBoolean("notifyBestBefore", true), notifyUseBy = settings.optBoolean("notifyUseBy", true),
                notifyExpired = settings.optBoolean("notifyExpired", true)),
            json.optJSONArray("seenBatchIds")?.let { values -> (0 until values.length()).map { values.getString(it) } }.orEmpty()
        )
        validate(data)
        return data
    }

    fun validate(data: Inventory) {
        fun unique(ids: List<String>) { require(ids.distinct().size == ids.size && ids.all { it.matches(Regex("[A-Za-z0-9_-]{1,100}")) }) { Words.DUPLICATE_OR_INVALID_IDS() } }
        unique(data.areas.map { it.id }); unique(data.locations.map { it.id }); unique(data.products.map { it.id }); unique(data.batches.map { it.id })
        unique(data.seenBatchIds)
        data.products.mapNotNull { it.barcode }.let { codes -> require(codes.distinct().size == codes.size) { Words.DUPLICATE_BARCODES() } }
        require(data.areas.map { it.name.lowercase() }.distinct().size == data.areas.size) { Words.DUPLICATE_AREAS() }
        require(data.locations.map { it.areaId to it.name.lowercase() }.distinct().size == data.locations.size) { Words.DUPLICATE_SHELVES() }
        val areaIds = data.areas.map { it.id }.toSet()
        val locationIds = data.locations.map { it.id }.toSet()
        val productIds = data.products.map { it.id }.toSet()
        data.areas.forEach { StockRules.name(it.name) }
        data.locations.forEach { StockRules.name(it.name); require(it.areaId in areaIds) { Words.A_SHELF_HAS_NO_AREA() } }
        data.products.forEach {
            StockRules.name(it.name); it.barcode?.let { code -> require(StockRules.barcode(code) == code) { Words.INVALID_BARCODE() } }
            DateKind.parse(it.defaultDateKind)
            require(it.preferredLocationId == null || it.preferredLocationId in locationIds)
            require(it.imageFile == null || it.imageFile.matches(Regex("[a-zA-Z0-9_-]{1,100}\\.jpg"))) { Words.INVALID_PHOTO_FILE() }
        }
        data.batches.forEach {
            StockRules.quantity(it.quantity); StockRules.date(it.dateEpochDay); DateKind.parse(it.dateKind)
            require(it.productId in productIds && it.locationId in locationIds) { Words.AN_ITEM_HAS_NO_PRODUCT_OR() }
            require(it.addedBy == null || (it.addedBy.length in 1..40 && it.addedBy.none { c -> c.isISOControl() }))
            require(it.notes.length <= 4000 && it.createdAt >= 0)
        }
        require(data.settings.intervalDays in listOf(1, 3, 7))
        require(data.settings.theme in setOf("SYSTEM", "LIGHT", "DARK") && data.settings.warningDays in 1..365)
    }
}
