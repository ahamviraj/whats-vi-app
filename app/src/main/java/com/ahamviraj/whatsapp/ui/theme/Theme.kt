package com.ahamviraj.whatsapp.ui.theme

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ahamviraj.whatsapp.core.WaviConstants

/**
 * All themed color roles used across the UI. Every role is exposed at package level
 * (for example [Paper] or [Ink]) as a getter backed by observable Compose state, so
 * existing screens recompose automatically when the user picks another theme.
 */
data class ThemePalette(
    val dark: Boolean,
    val paper: Color,
    val paperDeep: Color,
    val ink: Color,
    val muted: Color,
    val green: Color,
    val greenSoft: Color,
    val mint: Color,
    val mintDeep: Color,
    val coral: Color,
    val amber: Color,
    val lavender: Color,
    val sky: Color,
    val line: Color,
    val card: Color,
    val night: Color,
    val nightSoft: Color,
    val nightLine: Color
)

enum class WaviTheme(
    val key: String,
    val label: String,
    val description: String,
    val palette: ThemePalette
) {
    PAPER(
        key = "paper",
        label = "Paper",
        description = "Light sage and warm paper",
        palette = ThemePalette(
            dark = false,
            paper = Color(0xFFF6F4EE),
            paperDeep = Color(0xFFEFEBE2),
            ink = Color(0xFF14201C),
            muted = Color(0xFF6F7A75),
            green = Color(0xFF0E5C46),
            greenSoft = Color(0xFF1F7A5F),
            mint = Color(0xFFD9F2E6),
            mintDeep = Color(0xFFBCE8D3),
            coral = Color(0xFFFF6B5E),
            amber = Color(0xFFF5B942),
            lavender = Color(0xFFC8B6FF),
            sky = Color(0xFF4C8DFF),
            line = Color(0x1414201C),
            card = Color(0xFFFFFFFF),
            night = Color(0xFF0D1412),
            nightSoft = Color(0xFF151F1B),
            nightLine = Color(0x14FFFFFF)
        )
    ),
    SAND(
        key = "sand",
        label = "Sand",
        description = "Warm daylight with terracotta accents",
        palette = ThemePalette(
            dark = false,
            paper = Color(0xFFFAF5EC),
            paperDeep = Color(0xFFF1E7D8),
            ink = Color(0xFF2A2016),
            muted = Color(0xFF7D6E5D),
            green = Color(0xFF2D6A4F),
            greenSoft = Color(0xFF40856A),
            mint = Color(0xFFE2F1E8),
            mintDeep = Color(0xFFC8E4D3),
            coral = Color(0xFFE76F51),
            amber = Color(0xFFE9A23B),
            lavender = Color(0xFFC7B8EA),
            sky = Color(0xFF4A7FD1),
            line = Color(0x1A2A2016),
            card = Color(0xFFFFFDF8),
            night = Color(0xFF1A1410),
            nightSoft = Color(0xFF251D17),
            nightLine = Color(0x1AFFFFFF)
        )
    ),
    MIDNIGHT(
        key = "midnight",
        label = "Midnight",
        description = "Dark slate with classic WhatsApp green",
        palette = ThemePalette(
            dark = true,
            paper = Color(0xFF0E1418),
            paperDeep = Color(0xFF131C21),
            ink = Color(0xFFE9EDEF),
            muted = Color(0xFF8696A0),
            green = Color(0xFF00A884),
            greenSoft = Color(0xFF06CF9C),
            mint = Color(0xFF103A31),
            mintDeep = Color(0xFF164E42),
            coral = Color(0xFFF15C6D),
            amber = Color(0xFFF7B940),
            lavender = Color(0xFFB39DFF),
            sky = Color(0xFF53BDEB),
            line = Color(0x1AFFFFFF),
            card = Color(0xFF111B21),
            night = Color(0xFF0B141A),
            nightSoft = Color(0xFF202C33),
            nightLine = Color(0x1FFFFFFF)
        )
    ),
    FOREST(
        key = "forest",
        label = "Forest",
        description = "Deep green night palette",
        palette = ThemePalette(
            dark = true,
            paper = Color(0xFF0C1713),
            paperDeep = Color(0xFF12221B),
            ink = Color(0xFFEAF3EE),
            muted = Color(0xFF8FA89B),
            green = Color(0xFF35C58A),
            greenSoft = Color(0xFF57D9A3),
            mint = Color(0xFF17382C),
            mintDeep = Color(0xFF1F4A3B),
            coral = Color(0xFFF0786D),
            amber = Color(0xFFE8B84B),
            lavender = Color(0xFFBDAEF5),
            sky = Color(0xFF6CA8F5),
            line = Color(0x1FFFFFFF),
            card = Color(0xFF13241C),
            night = Color(0xFF0A1410),
            nightSoft = Color(0xFF16281F),
            nightLine = Color(0x1FFFFFFF)
        )
    );

    companion object {
        fun fromKey(key: String?): WaviTheme =
            entries.firstOrNull { it.key == key } ?: PAPER
    }
}

private var activeTheme by mutableStateOf(WaviTheme.PAPER)

val currentTheme: WaviTheme
    get() = activeTheme

/** Applies a theme immediately and returns it. Persistence is handled by [saveTheme]. */
fun applyTheme(theme: WaviTheme): WaviTheme {
    activeTheme = theme
    return theme
}

fun loadTheme(context: Context): WaviTheme {
    val prefs = context.getSharedPreferences(WaviConstants.PREF_THEME, Context.MODE_PRIVATE)
    return applyTheme(WaviTheme.fromKey(prefs.getString(WaviConstants.PREF_THEME_KEY, null)))
}

fun selectTheme(context: Context, theme: WaviTheme) {
    applyTheme(theme)
    context.getSharedPreferences(WaviConstants.PREF_THEME, Context.MODE_PRIVATE)
        .edit()
        .putString(WaviConstants.PREF_THEME_KEY, theme.key)
        .apply()
}

val Paper: Color
    get() = activeTheme.palette.paper
val PaperDeep: Color
    get() = activeTheme.palette.paperDeep
val Ink: Color
    get() = activeTheme.palette.ink
val Muted: Color
    get() = activeTheme.palette.muted
val Green: Color
    get() = activeTheme.palette.green
val GreenSoft: Color
    get() = activeTheme.palette.greenSoft
val Mint: Color
    get() = activeTheme.palette.mint
val MintDeep: Color
    get() = activeTheme.palette.mintDeep
val Coral: Color
    get() = activeTheme.palette.coral
val Amber: Color
    get() = activeTheme.palette.amber
val Lavender: Color
    get() = activeTheme.palette.lavender
val Sky: Color
    get() = activeTheme.palette.sky
val Line: Color
    get() = activeTheme.palette.line
val Card: Color
    get() = activeTheme.palette.card
val Night: Color
    get() = activeTheme.palette.night
val NightSoft: Color
    get() = activeTheme.palette.nightSoft
val NightLine: Color
    get() = activeTheme.palette.nightLine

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
    darkTheme: Boolean = currentTheme.palette.dark,
    content: @Composable () -> Unit
) {
    val palette = currentTheme.palette
    val colors = if (darkTheme) {
        darkColorScheme(
            primary = palette.green,
            onPrimary = Color.White,
            primaryContainer = palette.mint,
            onPrimaryContainer = palette.ink,
            secondary = palette.coral,
            onSecondary = Color.White,
            secondaryContainer = palette.paperDeep,
            onSecondaryContainer = palette.ink,
            tertiary = palette.amber,
            onTertiary = palette.ink,
            background = palette.paper,
            onBackground = palette.ink,
            surface = palette.card,
            onSurface = palette.ink,
            surfaceVariant = palette.paperDeep,
            onSurfaceVariant = palette.muted,
            outline = palette.line,
            error = palette.coral,
            onError = Color.White,
            errorContainer = palette.paperDeep,
            onErrorContainer = palette.coral
        )
    } else {
        lightColorScheme(
            primary = palette.green,
            onPrimary = Color.White,
            primaryContainer = palette.mint,
            onPrimaryContainer = palette.green,
            secondary = palette.coral,
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFFFE3DF),
            onSecondaryContainer = Color(0xFF7A201A),
            tertiary = palette.amber,
            onTertiary = palette.ink,
            background = palette.paper,
            onBackground = palette.ink,
            surface = palette.card,
            onSurface = palette.ink,
            surfaceVariant = palette.paperDeep,
            onSurfaceVariant = palette.muted,
            outline = Color(0x3314201C),
            error = palette.coral,
            onError = Color.White,
            errorContainer = Color(0xFFFFE3DF),
            onErrorContainer = Color(0xFF7A201A)
        )
    }
    MaterialTheme(
        colorScheme = colors,
        typography = BrandTypography,
        content = content
    )
}
