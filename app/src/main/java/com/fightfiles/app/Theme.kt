package com.fightfiles.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Manrope = FontFamily(
    Font(R.font.manrope_regular, FontWeight.Normal),
    Font(R.font.manrope_semibold, FontWeight.SemiBold),
    Font(R.font.manrope_bold, FontWeight.Bold),
    Font(R.font.manrope_extrabold, FontWeight.ExtraBold)
)

val Ink = Color(0xFF0B0B0C)
val CardBg = Color(0xFF161618)
val SurfaceHi = Color(0xFF212124)
val Bone = Color(0xFFEDEDED)
val Dim = Color(0xFF8A8A90)
val Blood = Color(0xFFC8102E)

private val FightColors = darkColorScheme(
    primary = Blood,
    onPrimary = Bone,
    background = Ink,
    onBackground = Bone,
    surface = CardBg,
    onSurface = Bone,
    surfaceVariant = SurfaceHi,
    onSurfaceVariant = Dim
)

private val FightTypography = Typography(
    headlineLarge = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 32.sp),
    titleLarge = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 20.sp),
    titleMedium = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    bodyLarge = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Normal, fontSize = 16.sp),
    bodyMedium = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Normal, fontSize = 14.sp),
    labelSmall = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
)

@Composable
fun FightFilesTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FightColors,
        typography = FightTypography,
        content = content
    )
}
