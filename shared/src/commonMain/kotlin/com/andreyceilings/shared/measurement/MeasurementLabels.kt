package com.andreyceilings.shared.measurement

/** Display names derived from contour order, never persistent wall/feature identities. */
fun measurementVertexLabel(index: Int): String {
    require(index >= 0)
    var value = index.toLong() + 1
    return buildString {
        while (value > 0) {
            value--
            append(('A'.code + (value % 26).toInt()).toChar())
            value /= 26
        }
    }.reversed()
}

fun measurementSideLabels(vertexCount: Int): List<String> {
    require(vertexCount >= 3)
    return List(vertexCount) { i ->
        val a = measurementVertexLabel(i)
        val b = measurementVertexLabel((i + 1) % vertexCount)
        if (a.length == 1 && b.length == 1) a + b else "$a–$b"
    }
}

/** Language-neutral wall references; the UI adds localized labels and units. */
internal fun measurementTemplateWallLabel(shape: String, key: String): String = when (shape to key) {
    "rectangle" to "length", "l_shaped" to "A" -> "AB"
    "rectangle" to "width", "l_shaped" to "D" -> "BC"
    "l_shaped" to "B" -> "BC+DE"
    "l_shaped" to "C" -> "EF"
    else -> key
}
