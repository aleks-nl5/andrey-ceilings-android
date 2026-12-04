package com.andreyceilings.shared.localization

import androidx.compose.runtime.Composable
import com.andreyceilings.shared.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal const val METRE = "м"

/** Match only exact standard units. User-authored and historical custom labels remain verbatim. */
internal fun standardUnitLabel(unit: String): StringResource? = when (unit) {
    "м²" -> Res.string.unit_square_meter
    "м.п." -> Res.string.unit_linear_meter
    "шт." -> Res.string.unit_pieces
    "компл." -> Res.string.unit_set
    "послуга" -> Res.string.unit_service
    else -> null
}

@Composable
internal fun displayUnitLabel(unit: String): String = standardUnitLabel(unit)?.let { stringResource(it) } ?: unit
