package no.berlar.matlager.sync

import no.berlar.matlager.data.*

/** Resolve two copies against their last acknowledged common stock. Host wins same-field metadata conflicts. */
object StockMerge {
    fun shared(i: Inventory) = Inventory(
        i.areas.sortedBy { it.id }, i.locations.sortedBy { it.id }, i.products.sortedBy { it.id },
        i.batches.sortedBy { it.id }, seenBatchIds = i.seenBatchIds.distinct().sorted()
    )

    private fun <T> field(base: T?, host: T, guest: T): T = if (host == base) guest else host

    private fun <T> rows(base: Map<String,T>, host: Map<String,T>, guest: Map<String,T>,
                         combine: (T?, T, T) -> T): Map<String,T> =
        (base.keys + host.keys + guest.keys).mapNotNull { id ->
            val b = base[id]; val h = host[id]; val g = guest[id]
            val value = when {
                h != null && g != null -> combine(b, h, g)
                h != null && h != b -> h
                g != null && g != b -> g
                else -> null
            }
            value?.let { id to it }
        }.toMap()

    fun merge(base: Inventory, host: Inventory, guest: Inventory): Inventory {
        if (guest == base) return host
        if (host == base) return guest
        val sources = listOf(host, guest, base)
        val areas = rows(base.areas.associateBy { it.id }, host.areas.associateBy { it.id }, guest.areas.associateBy { it.id }) { b,h,g ->
            h.copy(name = field(b?.name, h.name, g.name))
        }.toMutableMap()
        val shelves = rows(base.locations.associateBy { it.id }, host.locations.associateBy { it.id }, guest.locations.associateBy { it.id }) { b,h,g ->
            h.copy(name = field(b?.name, h.name, g.name), areaId = field(b?.areaId, h.areaId, g.areaId))
        }.toMutableMap()
        val products = rows(base.products.associateBy { it.id }, host.products.associateBy { it.id }, guest.products.associateBy { it.id }) { b,h,g ->
            h.copy(name = field(b?.name,h.name,g.name), imageFile = field(b?.imageFile,h.imageFile,g.imageFile),
                preferredLocationId = field(b?.preferredLocationId,h.preferredLocationId,g.preferredLocationId),
                defaultDateKind = field(b?.defaultDateKind,h.defaultDateKind,g.defaultDateKind))
        }.toMutableMap()
        val bs = base.batches.associateBy { it.id }; val hs = host.batches.associateBy { it.id }; val gs = guest.batches.associateBy { it.id }
        val seenHost = host.seenBatchIds.toSet(); val seenGuest = guest.seenBatchIds.toSet()
        val batches = (bs.keys + hs.keys + gs.keys).mapNotNull { id ->
            val b = bs[id]; val h = hs[id]; val g = gs[id]
            val template = h ?: g ?: return@mapNotNull null
            val qty = if (b == null) {
                if ((h == null && id in seenHost) || (g == null && id in seenGuest)) 0 else template.quantity
            } else (h?.quantity ?: 0) + (g?.quantity ?: 0) - b.quantity
            require(qty <= StockRules.MAX_QUANTITY) { "Antallet etter synk overstiger grensen. Juster varegruppen og prøv igjen." }
            if (qty <= 0) null else if (h == null || g == null) template.copy(quantity = qty)
            else h.copy(quantity = qty, dateKind = field(b?.dateKind,h.dateKind,g.dateKind),
                dateEpochDay = field(b?.dateEpochDay,h.dateEpochDay,g.dateEpochDay),
                locationId = field(b?.locationId,h.locationId,g.locationId), notes = field(b?.notes,h.notes,g.notes))
        }
        // A concurrent deletion must never orphan a newly registered batch.
        for (batch in batches) {
            products.getOrPut(batch.productId) { sources.firstNotNullOf { i -> i.products.find { it.id == batch.productId } } }
            shelves.getOrPut(batch.locationId) { sources.firstNotNullOf { i -> i.locations.find { it.id == batch.locationId } } }
        }
        for (shelf in shelves.values) areas.getOrPut(shelf.areaId) { sources.firstNotNullOf { i -> i.areas.find { it.id == shelf.areaId } } }
        // Two phones can independently create the same shelf or scan the same new barcode.
        val areaAliases = aliases(areas.values, { it.id }, { it.name.lowercase() })
        val normalizedShelves = shelves.values.map { it.copy(areaId = areaAliases.getValue(it.areaId)) }
        val shelfAliases = aliases(normalizedShelves, { it.id }, { it.areaId to it.name.lowercase() })
        val productAliases = aliases(products.values, { it.id }, { if (it.barcode == null) "id:" + it.id else "code:" + it.barcode })
        val merged = Inventory(
            areas.values.filter { it.id == areaAliases[it.id] },
            normalizedShelves.filter { it.id == shelfAliases[it.id] },
            products.values.filter { it.id == productAliases[it.id] }.map { it.copy(preferredLocationId = shelfAliases[it.preferredLocationId]) },
            batches.map { it.copy(productId = productAliases.getValue(it.productId), locationId = shelfAliases.getValue(it.locationId)) },
            seenBatchIds = (seenHost + seenGuest + batches.map { it.id }).toList()
        )
        InventoryJson.validate(merged)
        return shared(merged)
    }

    private fun <T,K> aliases(items: Collection<T>, id: (T) -> String, key: (T) -> K): Map<String,String> {
        val aliases = mutableMapOf<String,String>()
        for (group in items.groupBy(key).values) {
            val canonical = group.minOf(id)
            group.forEach { aliases[id(it)] = canonical }
        }
        return aliases
    }
}
