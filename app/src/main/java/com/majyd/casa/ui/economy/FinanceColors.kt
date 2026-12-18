package com.majyd.casa.ui.economy

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

internal class FinanceColors(dark: Boolean) {
    val income = if (dark) Color(0xFF91E5A4) else Color(0xFF205832)
    val expense = if (dark) Color(0xFFFFA9AB) else Color(0xFF982331)
    val investment = if (dark) Color(0xFFDCB6FF) else Color(0xFF663493)
    val savings = if (dark) Color(0xFF9DCEFF) else Color(0xFF184D91)
    val minimum = if (dark) Color(0xFFFFD477) else Color(0xFF684700)
    val warning = if (dark) Color(0xFFFFB579) else Color(0xFF863400)
    val goal = if (dark) Color(0xFFBAF5CB) else Color(0xFF163B25)
    val track = if (dark) Color(0xFF414842) else Color(0xFFE3E8E2)
}

private val lightFinance = FinanceColors(false)
private val darkFinance = FinanceColors(true)

internal val finance: FinanceColors
    @Composable get() = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) darkFinance else lightFinance
