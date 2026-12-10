package com.andreyceilings.shared.dashboard

enum class DashboardBlock(val mandatory: Boolean, val defaultVisible: Boolean, internal val columns: Int) {
    WORK(true, true, 0),
    FINANCE(false, true, 1),
    AREA(false, true, 1),
    CEILINGS(true, true, 2),
    QUOTES(true, true, 2),
    OBJECTS(false, true, 2),
    CLIENTS(false, true, 2),
    RATES(true, true, 0)
}

data class DashboardPreferences private constructor(val order: List<DashboardBlock>, val hidden: Set<DashboardBlock>) {
    fun isVisible(block: DashboardBlock) = block !in hidden

    fun toggle(block: DashboardBlock): DashboardPreferences =
        if (block.mandatory) this else copy(hidden = if (block in hidden) hidden - block else hidden + block)

    fun move(block: DashboardBlock, distance: Int): DashboardPreferences {
        val index = order.indexOf(block)
        val target = (index + distance).coerceIn(order.indices)
        if (index == target) return this
        return copy(order = order.toMutableList().apply { add(target, removeAt(index)) })
    }

    internal fun rows(
        contentWidthDp: Int = 400,
        fontScale: Float = 1f,
        ratesAvailable: Boolean = true,
    ): List<List<DashboardBlock>> {
        // Pair only where both cards have useful widths. Default order gets a
        // wide-only leading pair; an explicitly reordered dashboard stays ordered.
        val pairWorkAndRates = ratesAvailable && contentWidthDp >= 900 && fontScale <= 1.15f
        // Statistics have a smaller useful minimum width than financial tiles.
        val registryColumns = when {
            contentWidthDp < 320 || fontScale >= 1.5f -> 1
            contentWidthDp >= 900 && fontScale <= 1.15f -> 4
            contentWidthDp >= 660 && fontScale <= 1.3f -> 3
            else -> 2
        }
        val financeColumns = if (contentWidthDp < 320 || fontScale >= 1.5f) 1 else 2
        val visible = order.filter { isVisible(it) && (it != DashboardBlock.RATES || ratesAvailable) }
        val displayOrder = if (pairWorkAndRates && order == default.order) {
            listOf(DashboardBlock.WORK, DashboardBlock.RATES) +
                visible.filterNot { it == DashboardBlock.WORK || it == DashboardBlock.RATES }
        } else visible
        return buildList {
            var index = 0
            while (index < displayOrder.size) {
                val block = displayOrder[index++]
                val limit = when (block.columns) {
                    0 -> if (pairWorkAndRates) 2 else 1
                    1 -> financeColumns
                    2 -> registryColumns
                    else -> 1
                }
                val row = mutableListOf(block)
                while (row.size < limit && displayOrder.getOrNull(index)?.columns == block.columns) {
                    row.add(displayOrder[index++])
                }
                add(row.toList())
            }
        }
    }

    fun encode(): String = order.joinToString(",") { block -> block.name + if (isVisible(block)) ":1" else ":0" }

    companion object {
        val default = DashboardPreferences(DashboardBlock.entries, DashboardBlock.entries.filterNot { it.defaultVisible }.toSet())

        fun decode(value: String?): DashboardPreferences {
            val stored = linkedMapOf<DashboardBlock, Boolean>()
            value.orEmpty().split(',').forEach { item ->
                val parts = item.split(':')
                if (parts.size == 2) {
                    val block = DashboardBlock.entries.firstOrNull { it.name == parts[0] }
                    val visible = when (parts[1]) { "1" -> true; "0" -> false; else -> null }
                    if (block != null && visible != null && block !in stored) stored[block] = visible
                }
            }
            DashboardBlock.entries.forEach { block -> if (block !in stored) stored[block] = block.defaultVisible }
            return DashboardPreferences(stored.keys.toList(), stored.filter { (block, visible) -> !block.mandatory && !visible }.keys)
        }
    }
}
