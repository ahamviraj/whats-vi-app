package com.ahamviraj.whatsapp.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Paper = Color(0xFFF6F4EE)
val PaperDeep = Color(0xFFEFEBE2)
val Ink = Color(0xFF14201C)
val Muted = Color(0xFF6F7A75)
val Green = Color(0xFF0E5C46)
val GreenSoft = Color(0xFF1F7A5F)
val Mint = Color(0xFFD9F2E6)
val MintDeep = Color(0xFFBCE8D3)
val Coral = Color(0xFFFF6B5E)
val Amber = Color(0xFFF5B942)
val Lavender = Color(0xFFC8B6FF)
val Sky = Color(0xFF4C8DFF)
val Line = Color(0x1414201C)
val Card = Color(0xFFFFFFFF)
val Night = Color(0xFF0D1412)
val NightSoft = Color(0xFF151F1B)
val NightLine = Color(0x14FFFFFF)

private val LightColors = lightColorScheme(
    primary = Green,
    onPrimary = Color.White,
    primaryContainer = Mint,
    onPrimaryContainer = Green,
    secondary = Coral,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE3DF),
    onSecondaryContainer = Color(0xFF7A201A),
    tertiary = Amber,
    onTertiary = Ink,
    background = Paper,
    onBackground = Ink,
    surface = Card,
    onSurface = Ink,
    surfaceVariant = PaperDeep,
    onSurfaceVariant = Muted,
    outline = Color(0x3314201C),
    error = Coral,
    onError = Color.White,
    errorContainer = Color(0xFFFFE3DF),
    onErrorContainer = Color(0xFF7A201A)
)

private val BrandTypography = Typography(
    displaySmall = TextStyle(
        fontSize = 34.sp,
        lineHeight = 38.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-1.2).sp
    ),
    headlineMedium = TextStyle(
        fontSize = 27.sp,
        lineHeight = 31.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.9).sp
    ),
    titleLarge = TextStyle(
        fontSize = 21.sp,
        lineHeight = 25.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp
    ),
    titleSmall = TextStyle(
        fontSize = 13.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Bold
    ),
    labelMedium = TextStyle(
        fontSize = 10.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.4.sp
    ),
    labelSmall = TextStyle(
        fontSize = 9.sp,
        lineHeight = 12.sp,
        fontWeight = FontWeight.Medium
    )
)

@Composable
fun WhatsViTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = BrandTypography,
        content = content
    )
}
