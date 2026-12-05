package com.andreyceilings.shared.measurement

import com.andreyceilings.shared.input.DecimalTextPolicy

/** Strict positive decimal -> integer thousandths. Never rounds or passes through Double. */
fun parseElementMilli(text: String, unit: String?): Long? {
    val value = DecimalTextPolicy(3).committed(text.trim()) ?: return null
    val parts = value.replace(',', '.').split('.')
    val whole = parts[0].toLongOrNull() ?: return null
    if (whole > ElementQuantityRules.MAX_MILLI / 1000) return null
    val fraction = parts.getOrNull(1)?.padEnd(3, '0')?.toLongOrNull() ?: 0L
    val milli = whole * 1000 + fraction
    return milli.takeIf { it in 1..ElementQuantityRules.MAX_MILLI &&
        !unit.isNullOrBlank() && (unit.trim() != "шт." || it % 1000L == 0L) }
}

fun formatElementMilli(milli: Long): String {
    val fraction = (milli % 1000).toString().padStart(3, '0').trimEnd('0')
    return (milli / 1000).toString() + if (fraction.isEmpty()) "" else ",$fraction"
}

