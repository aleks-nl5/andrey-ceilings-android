package com.andreyceilings.app.data.backup

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/** External names only; encrypted envelope and SAF permissions do not depend on them. */
internal object BackupFileNames {
    const val MIME = "application/octet-stream"
    private val automatic = Regex("Libellaro_auto_(\\d{8}_\\d{6})\\.lbrb")
    // Reserved by the old worker. Manual saves previously used a different default name.
    private val legacyAutomatic = Regex("\u0421\u0442\u0435\u043b\u044f\u041f\u0440\u043e_(\\d{8}_\\d{6})\\.stpb")

    private fun stamp(date: Date): String = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(date)

    fun manual(date: Date = Date()): String = "Libellaro_${stamp(date)}.lbrb"
    fun automatic(date: Date = Date()): String = "Libellaro_auto_${stamp(date)}.lbrb"
    fun partial(): String = ".lbrb_${UUID.randomUUID()}.partial"

    fun automaticStamp(name: String?): String? = name?.let {
        (automatic.matchEntire(it) ?: legacyAutomatic.matchEntire(it))?.groupValues?.get(1)
    }
}
