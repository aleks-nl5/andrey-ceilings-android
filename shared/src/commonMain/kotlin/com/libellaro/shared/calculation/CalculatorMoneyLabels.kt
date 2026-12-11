package com.libellaro.shared.calculation

import androidx.compose.runtime.Composable
import com.libellaro.shared.money.displayCalculatorAmount
import com.libellaro.shared.money.displayCurrencyUnit
import com.libellaro.shared.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
fun calculatorCanvasPriceLabel() = stringResource(Res.string.p8b_calculator_canvas, displayCurrencyUnit())

@Composable
fun calculatorProfilePriceLabel() = stringResource(Res.string.p8b_calculator_profile, displayCurrencyUnit())

@Composable
fun calculatorCostSummary(canvas: Double, profile: Double, complexity: Double, options: Double, total: Double) = listOf(
    stringResource(Res.string.p8b_calculator_canvas_total, displayCalculatorAmount(canvas)),
    stringResource(Res.string.p8b_calculator_profile_total, displayCalculatorAmount(profile)),
    stringResource(Res.string.p8b_calculator_complexity_total, displayCalculatorAmount(complexity)),
    stringResource(Res.string.p8b_calculator_options_total, displayCalculatorAmount(options)),
    stringResource(Res.string.p8b_calculator_total, displayCalculatorAmount(total)),
)
