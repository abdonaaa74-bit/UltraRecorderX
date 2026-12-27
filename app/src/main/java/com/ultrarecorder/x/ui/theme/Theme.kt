package com.ultrarecorder.x.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val UltraBlack = Color(0xFF050508)
val UltraSurface = Color(0xFF0D1117)
val UltraGlass = Color(0x1AFFFFFF)
val UltraGlassBorder = Color(0x3300E5FF)
val ElectricBlue = Color(0xFF00E5FF)
val ElectricBlueDeep = Color(0xFF007BFF)
val RecordRed = Color(0xFFFF2E54)
val TextPrimary = Color(0xFFFFFFFF)
val TextSecondary = Color(0xFFB0BEC5)

private val UltraColorScheme = darkColorScheme(
    primary = ElectricBlue,
    secondary = ElectricBlueDeep,
    background = UltraBlack,
    surface = UltraSurface,
    onPrimary = UltraBlack,
    onSecondary = TextPrimary,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    error = RecordRed
)

@Composable
fun UltraRecorderXTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = UltraColorScheme,
        content = content
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    highlightBorder: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    val borderBrush = if (highlightBorder) {
        Brush.linearGradient(listOf(ElectricBlue, ElectricBlueDeep))
    } else {
        Brush.linearGradient(listOf(Color(0x33FFFFFF), Color(0x1100E5FF)))
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0x22161B22), Color(0x440D1117))
                )
            )
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .padding(16.dp),
        content = content
    )
}
