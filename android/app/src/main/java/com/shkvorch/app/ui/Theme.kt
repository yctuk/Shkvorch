package com.shkvorch.app.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Paper = Color(0xFFF8F4EC)
val PaperDeep = Color(0xFFF0E9DD)
val CardColor = Color(0xFFFFFDF8)
val Ink = Color(0xFF24211C)
val InkSoft = Color(0xFF4F473D)
val Muted = Color(0xFF857C6E)
val Line = Color(0x1824211C)
val LineStrong = Color(0x2B24211C)
val Tomato = Color(0xFFD9532D)
val TomatoDark = Color(0xFFB54121)
val TomatoSoft = Color(0xFFF7DDD0)
val Olive = Color(0xFF3E624A)
val OliveDeep = Color(0xFF294333)
val OliveSoft = Color(0xFFE5EDE1)
val Gold = Color(0xFFF1C768)
val TrackOff = Color(0xFFDCD3C5)

val AppSerif = FontFamily.Serif
val AppSans = FontFamily.SansSerif

private val ShkvorchColorScheme = lightColorScheme(
    primary = Tomato,
    onPrimary = Color.White,
    primaryContainer = TomatoSoft,
    onPrimaryContainer = TomatoDark,
    secondary = Olive,
    onSecondary = Color.White,
    secondaryContainer = OliveSoft,
    onSecondaryContainer = OliveDeep,
    tertiary = Gold,
    onTertiary = Ink,
    background = Paper,
    onBackground = Ink,
    surface = CardColor,
    onSurface = Ink,
    surfaceVariant = PaperDeep,
    onSurfaceVariant = InkSoft,
    outline = LineStrong,
    surfaceContainer = PaperDeep,
    surfaceContainerHigh = PaperDeep,
    surfaceContainerLow = CardColor
)

private val ShkvorchTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = AppSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 31.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.8).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = AppSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 29.sp,
        letterSpacing = (-0.6).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = AppSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 23.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.45).sp
    ),
    titleLarge = TextStyle(
        fontFamily = AppSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.45).sp
    ),
    titleMedium = TextStyle(
        fontFamily = AppSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.25).sp
    ),
    bodyLarge = TextStyle(
        fontFamily = AppSans,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = AppSans,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontFamily = AppSans,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = AppSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontFamily = AppSans,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.2.sp
    ),
    labelSmall = TextStyle(
        fontFamily = AppSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 9.sp,
        lineHeight = 12.sp,
        letterSpacing = 0.4.sp
    )
)

private val ShkvorchShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun ShkvorchTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ShkvorchColorScheme,
        typography = ShkvorchTypography,
        shapes = ShkvorchShapes,
        content = content
    )
}
