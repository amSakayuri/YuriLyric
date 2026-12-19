package cn.amsakayuri.music.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily

enum class AppThemeMode(val label: String) {
    System("跟随系统"),
    Light("浅色"),
    Dark("深色"),
}

internal const val MoonWhiteRgb = 0xF7F6FF
internal const val MidnightRgb = 0x0D1120
private val MoonWhite = themeColor(MoonWhiteRgb)
private val Midnight = themeColor(MidnightRgb)
private val SoraBlue = Color(0xFFBDE6FF)
private val SakuraPink = Color(0xFFFFC5E4)
private val Rose = Color(0xFFFFA7C8)
private val Lavender = Color(0xFFD8C9FF)
private val Ink = Color(0xFF1B1F35)
private val Berry = Color(0xFFA12D65)

private val LightColors = lightColorScheme(
    primary = Berry,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE0F0),
    onPrimaryContainer = Color(0xFF852454),
    secondary = Color(0xFF345C89),
    onSecondary = Color.White,
    secondaryContainer = SoraBlue,
    onSecondaryContainer = Color(0xFF183A64),
    tertiary = Color(0xFF6953A6),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEAE4FF),
    onTertiaryContainer = Color(0xFF422F74),
    background = MoonWhite,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFE7E9FA),
    onSurfaceVariant = Color(0xFF50577C),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF0F1FC),
    surfaceContainer = Color(0xFFEAEDFB),
    surfaceContainerHigh = Color(0xFFE4E7F9),
    surfaceContainerHighest = Color(0xFFD9DDF2),
    surfaceBright = Color.White,
    surfaceDim = Color(0xFFD9DDF2),
    outline = Color(0xFF6B7399),
    outlineVariant = Color(0xFFD9DDF2),
    inverseSurface = Ink,
    inverseOnSurface = MoonWhite,
    inversePrimary = Rose,
    error = Color(0xFFAC244A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDFE7),
    onErrorContainer = Color(0xFF70072F),
    primaryFixed = SakuraPink,
    primaryFixedDim = Rose,
    onPrimaryFixed = Ink,
    onPrimaryFixedVariant = Color(0xFF78204A),
    secondaryFixed = SoraBlue,
    secondaryFixedDim = Color(0xFF8CE8F7),
    onSecondaryFixed = Ink,
    onSecondaryFixedVariant = Color(0xFF214E78),
    tertiaryFixed = Lavender,
    tertiaryFixedDim = Color(0xFFB6A0ED),
    onTertiaryFixed = Ink,
    onTertiaryFixedVariant = Color(0xFF433572),
)

private val DarkColors = darkColorScheme(
    primary = Rose,
    onPrimary = Midnight,
    primaryContainer = Color(0xFF502D50),
    onPrimaryContainer = SakuraPink,
    secondary = SoraBlue,
    onSecondary = Midnight,
    secondaryContainer = Color(0xFF263E62),
    onSecondaryContainer = SoraBlue,
    tertiary = Lavender,
    onTertiary = Midnight,
    tertiaryContainer = Color(0xFF3D365F),
    onTertiaryContainer = Color(0xFFE9E1FF),
    background = Midnight,
    onBackground = MoonWhite,
    surface = Color(0xFF1A1F3B),
    onSurface = MoonWhite,
    surfaceVariant = Color(0xFF303758),
    onSurfaceVariant = Color(0xFFC0C6E5),
    surfaceContainerLowest = Color(0xFF090D1B),
    surfaceContainerLow = Color(0xFF13182D),
    surfaceContainer = Color(0xFF202645),
    surfaceContainerHigh = Color(0xFF282F51),
    surfaceContainerHighest = Color(0xFF353D62),
    surfaceBright = Color(0xFF373E62),
    surfaceDim = Midnight,
    outline = Color(0xFF939BC2),
    outlineVariant = Color(0xFF383F62),
    inverseSurface = MoonWhite,
    inverseOnSurface = Ink,
    inversePrimary = Berry,
    error = Color(0xFFFF8FA3),
    onError = Midnight,
    errorContainer = Color(0xFF651634),
    onErrorContainer = Color(0xFFFFDEE6),
    primaryFixed = SakuraPink,
    primaryFixedDim = Rose,
    onPrimaryFixed = Ink,
    onPrimaryFixedVariant = LightColors.onPrimaryFixedVariant,
    secondaryFixed = SoraBlue,
    secondaryFixedDim = Color(0xFF9FE9FF),
    onSecondaryFixed = Ink,
    onSecondaryFixedVariant = LightColors.onSecondaryFixedVariant,
    tertiaryFixed = Lavender,
    tertiaryFixedDim = LightColors.tertiaryFixedDim,
    onTertiaryFixed = Ink,
    onTertiaryFixedVariant = LightColors.onTertiaryFixedVariant,
)

internal expect fun loadMiSansFontFamily(): FontFamily?

internal fun defaultColorScheme(dark: Boolean) = if (dark) DarkColors else LightColors

internal val LocalDarkTheme = staticCompositionLocalOf { false }

@Composable
fun AppThemeMode.isDark(): Boolean = when (this) {
    AppThemeMode.System -> isSystemInDarkTheme()
    AppThemeMode.Light -> false
    AppThemeMode.Dark -> true
}

@Composable
internal fun YuriLyricTheme(
    mode: AppThemeMode = AppThemeMode.Light,
    theme: PlayerTheme = PlayerTheme(),
    content: @Composable (usesMiSans: Boolean) -> Unit,
) {
    val dark = mode.isDark()
    val colors = remember(theme, dark) { theme.colorScheme(dark) }
    val fontFamily = remember { loadMiSansFontFamily() }
    val typography = remember(fontFamily) { fontFamily?.let(::interfaceTypography) ?: DefaultPlayerTypography }
    MaterialTheme(colorScheme = colors, typography = typography) {
        CompositionLocalProvider(
            LocalDarkTheme provides dark,
            LocalContentColor provides colors.onSurface,
            LocalCometTint provides themeColor(theme.rgb(ThemeColorRole.CometTint, dark)),
            LocalGenreAccents provides genreAccentRoles.map { themeColor(theme.rgb(it, dark)) },
        ) { content(fontFamily != null) }
    }
}
