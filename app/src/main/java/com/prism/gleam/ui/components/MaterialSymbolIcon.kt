package com.prism.gleam.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prism.gleam.R

@OptIn(ExperimentalTextApi::class)
val MaterialSymbolsRoundedFamily = FontFamily(
    Font(
        resId = R.font.material_symbols_rounded,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.Setting("FILL", 0f),
            FontVariation.weight(400),
            FontVariation.Setting("GRAD", 0f),
            FontVariation.Setting("opsz", 24f)
        )
    )
)

/**
 * Renders a Google Fonts Material Symbols Rounded icon using ligature name
 * with FILL=0, wght=400, GRAD=0, opsz=24.
 */
@Composable
fun MaterialSymbolIcon(
    name: String,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp
) {
    Text(
        text = name,
        fontFamily = MaterialSymbolsRoundedFamily,
        fontSize = size.value.sp,
        lineHeight = size.value.sp,
        color = tint,
        maxLines = 1,
        softWrap = false,
        modifier = modifier
    )
}
