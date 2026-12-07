package no.berlar.matlager.sync

import no.berlar.matlager.language.*

import no.berlar.matlager.data.*
import org.json.JSONArray
import org.json.JSONObject

/**
 * Every phone can pass changes on. Each field carries a logical clock and device ID.
 * Quantity adjustments are cumulative per device so retries and forwarding are idempotent.
 */
internal class GroupStock {
    private data class Cell(val time: Long, val device: String, val value: Any)
    private val cells = sortedMapOf<String,Cell>()
    private var clock = 0L
    private val duplicates = mutableMapOf<String,MutableList<String>>()

    companion object {
        private val tables = listOf("areas","locations","products","batches")
        private val idPattern = Regex("[a-zA-Z0-9_-]{1,100}")

        fun shared(i: Inventory) = Inventory(
            i.areas.sortedBy { it.id }, i.locations.sortedBy { it.id }, i.products.sortedBy { it.id },
            i.batches.sortedBy { it.id }, seenBatchIds = i.seenBatchIds.distinct().sorted()
        )

        fun decode(rows: JSONArray): GroupStock = GroupStock().apply {
            for (i in 0 until rows.length()) {
                val row = rows.getJSONArray(i)
                val key = row.getString(0)
                val parts = key.split('/')
                require(parts.size == 3 && parts[0] in tables && idPattern.matches(parts[1]) && idPattern.matches(parts[2]))
                val time = row.getLong(1)
                val device = row.getString(2)
                val value = row.get(3)
                require(time in 1 until Long.MAX_VALUE && idPattern.matches(device))
                require(value == JSONObject.NULL || value is String || value is Boolean || value is Int || value is Long)
                require(!cells.containsKey(key))
                cells[key] = Cell(time,device,value)
                clock = maxOf(clock,time)
            }
        }
    }

    fun encode() = JSONArray().also { result ->
        for ((key,c) in cells) result.put(JSONArray().put(key).put(c.time).put(c.device).put(c.value))
    }

    fun merge(other: GroupStock) {
        for ((key,incoming) in other.cells) {
            val here = cells[key]
            if (here != null && key.endsWith("/initial") && here.value.toString() != incoming.value.toString()) {
                // Rejoining with a current copy must not subtract the group's withdrawals twice.
                // A consumed ID imported from an older backup stays consumed.
                val a = (here.value as Number).toLong()
                val b = (incoming.value as Number).toLong()
                if (b == 0L || (a != 0L && b > a)) cells[key] = incoming
            } else if (here == null || incoming.time > here.time || (incoming.time == here.time && incoming.device > here.device))
                cells[key] = incoming
        }
        clock = maxOf(clock,other.clock)
    }

    private fun rows(i: Inventory): Map<String,JSONObject> {
        val json = JSONObject(InventoryJson.encode(i))
        return buildMap {
            for (table in tables) {
                val list = json.getJSONArray(table)
                for (index in 0 until list.length()) {
                    val row = list.getJSONObject(index)
                    put(table + "/" + row.getString("id"),row)
                }
            }
        }
    }

    fun record(before: Inventory, after: Inventory, device: String) {
        if (before == after) return
        val previous = rows(before)
        val next = rows(after)
        val time = ++clock
        fun write(key: String, value: Any) {
            val cell = Cell(time,device,value)
            cells[key] = cell
            // A visible row can represent shelves or products created independently.
            for (alias in duplicates[key.substringBeforeLast('/')].orEmpty())
                cells[alias + "/" + key.substringAfterLast('/')] = cell
        }
        for (id in previous.keys + next.keys) {
            val old = previous[id]
            val row = next[id]
            val batch = id.startsWith("batches/")
            if (!batch && (old == null || row == null)) write(id + "/active",row != null)
            if (row != null) for (field in row.keys()) {
                if (field == "id" || field == "quantity") continue
                if (old == null || old.opt(field) != row.get(field)) write(id + "/" + field,row.get(field))
            }
            if (batch) {
                val target = row?.getLong("quantity") ?: 0L
                val seed = id + "/initial"
                if (!cells.containsKey(seed)) write(seed,target)
                else if (target != old?.optLong("quantity")) {
                    val deltaKey = id + "/delta_" + device
                    val prior = (cells[deltaKey]?.value as? Number)?.toLong() ?: 0L
                    val delta = target - if (old == null) quantity(id) else old.getLong("quantity")
                    write(deltaKey,prior + delta)
                }
            }
        }
        // Preserve consumed IDs when a phone starts from a backup with no remaining stock.
        for (id in after.seenBatchIds) {
            val key = "batches/" + id + "/initial"
            if (!cells.containsKey(key)) write(key,0L)
        }
    }

    private fun quantity(key: String): Long {
        val prefix = key + "/"
        return cells.subMap(prefix,prefix + "\uffff").entries.sumOf { (name,cell) ->
            if (name == prefix + "initial" || name.startsWith(prefix + "delta_")) (cell.value as Number).toLong() else 0L
        }
    }

    /** Resolve duplicate barcodes and shelf names by stable IDs, keeping all their batches. */
    fun inventory(): Inventory {
        duplicates.clear()
        val groups = tables.associateWith { sortedMapOf<String,JSONObject>() }
        for ((key,cell) in cells) {
            val (table,id,field) = key.split('/')
            val row = groups.getValue(table).getOrPut(id) { JSONObject().put("id",id) }
            if (!field.startsWith("delta_") && field != "initial") row.put(field,cell.value)
        }
        val allBatches = groups.getValue("batches")
        val batches = allBatches.mapNotNull { (id,row) ->
            val count = quantity("batches/" + id)
            require(count <= StockRules.MAX_QUANTITY) { Words.QUANTITY_TOO_HIGH_IN_A_SHARED() }
            if (count > 0) row.put("quantity",count) else null
        }
        fun active(table: String, required: Set<String>) = groups.getValue(table).filter { (id,row) ->
            id in required || row.optBoolean("active")
        }
        val products = active("products",batches.map { it.getString("productId") }.toSet())
        val shelves = active("locations",batches.map { it.getString("locationId") }.toSet())
        val areas = active("areas",shelves.values.map { it.getString("areaId") }.toSet())
        fun <K> aliases(rows: Map<String,JSONObject>, key: (JSONObject) -> K): Map<String,String> {
            val first = mutableMapOf<K,String>()
            return rows.mapValues { (id,row) -> first.getOrPut(key(row)) { id } }
        }
        val areaIds = aliases(areas) { it.getString("name").lowercase() }
        shelves.values.forEach { it.put("areaId",areaIds.getValue(it.getString("areaId"))) }
        val shelfIds = aliases(shelves) { it.getString("areaId") to it.getString("name").lowercase() }
        val productIds = aliases(products) { if (it.isNull("barcode")) "id:" + it.getString("id") else "code:" + it.getString("barcode") }
        for ((table,ids) in listOf("areas" to areaIds,"locations" to shelfIds,"products" to productIds)) {
            for ((id,canonical) in ids) if (id != canonical)
                duplicates.getOrPut(table + "/" + canonical) { mutableListOf() }.add(table + "/" + id)
        }
        products.values.forEach { it.put("preferredLocationId",shelfIds[it.optString("preferredLocationId")] ?: JSONObject.NULL) }
        for (row in batches) {
            row.put("productId",productIds.getValue(row.getString("productId")))
            row.put("locationId",shelfIds.getValue(row.getString("locationId")))
        }
        fun unique(rows: Map<String,JSONObject>, ids: Map<String,String>) = JSONArray(rows.filterKeys { ids[it] == it }.values)
        val json = JSONObject(InventoryJson.encode(Inventory()))
            .put("areas",unique(areas,areaIds)).put("locations",unique(shelves,shelfIds))
            .put("products",unique(products,productIds)).put("batches",JSONArray(batches))
            .put("seenBatchIds",JSONArray(allBatches.keys))
        return shared(InventoryJson.decode(json.toString()))
    }
}
