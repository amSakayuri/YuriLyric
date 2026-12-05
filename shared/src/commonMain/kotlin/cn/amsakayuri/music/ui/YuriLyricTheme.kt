package cn.amsakayuri.music.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily

enum class AppThemeMode(val label: String) {
    System("跟随系统"),
    Light("浅色"),
    Dark("深色"),
}

private val FutureTeal = Color(0xFF39C5BB)
internal const val CloudWhiteRgb = 0xF5FBFB
internal const val GraphiteRgb = 0x24323A
private val CloudWhite = Color(0xFF000000 or CloudWhiteRgb.toLong())
private val Graphite = Color(0xFF000000 or GraphiteRgb.toLong())
private val IceMint = Color(0xFFDDF7F3)
private val GlacierBlue = Color(0xFFBDECF0)
private val FluorescentPink = Color(0xFFF07BAE)
private val TealInk = Color(0xFF006661)

private val LightColors = lightColorScheme(
    primary = TealInk,
    onPrimary = CloudWhite,
    primaryContainer = IceMint,
    onPrimaryContainer = Color(0xFF004943),
    secondary = Color(0xFF2C5C65),
    onSecondary = CloudWhite,
    secondaryContainer = GlacierBlue,
    onSecondaryContainer = Color(0xFF20464D),
    tertiary = FluorescentPink,
    onTertiary = Graphite,
    tertiaryContainer = Color(0xFFFFDEEC),
    onTertiaryContainer = Color(0xFF58213D),
    background = Color(0xFFF7F8FA),
    onBackground = Graphite,
    surface = Color.White,
    onSurface = Graphite,
    surfaceVariant = Color(0xFFE6E9ED),
    onSurfaceVariant = Color(0xFF4F5B64),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F2F5),
    surfaceContainer = Color(0xFFEBEEF1),
    surfaceContainerHigh = Color(0xFFE5E8EC),
    surfaceContainerHighest = Color(0xFFDEE3E8),
    outline = Color(0xFF6D8589),
    outlineVariant = Color(0xFFD9DEE3),
    inverseSurface = Graphite,
    inverseOnSurface = CloudWhite,
    inversePrimary = FutureTeal,
)

private val DarkColors = darkColorScheme(
    primary = FutureTeal,
    onPrimary = Graphite,
    primaryContainer = Color(0xFF21534F),
    onPrimaryContainer = IceMint,
    secondary = GlacierBlue,
    onSecondary = Graphite,
    secondaryContainer = Color(0xFF304D56),
    onSecondaryContainer = GlacierBlue,
    tertiary = FluorescentPink,
    onTertiary = Graphite,
    tertiaryContainer = Color(0xFF542C45),
    onTertiaryContainer = Color(0xFFFFDEEC),
    background = Graphite,
    onBackground = CloudWhite,
    surface = Color(0xFF293840),
    onSurface = CloudWhite,
    surfaceVariant = Color(0xFF3B535B),
    onSurfaceVariant = Color(0xFFBDD4D8),
    surfaceContainerLowest = Color(0xFF19272E),
    surfaceContainerLow = Color(0xFF202C33),
    surfaceContainer = Color(0xFF304049),
    surfaceContainerHigh = Color(0xFF354650),
    surfaceContainerHighest = Color(0xFF41525D),
    outline = Color(0xFF8BA6AB),
    outlineVariant = Color(0xFF4C666D),
    inverseSurface = CloudWhite,
    inverseOnSurface = Graphite,
    inversePrimary = TealInk,
)

internal expect fun loadMiSansFontFamily(): FontFamily?

internal fun defaultColorScheme(dark: Boolean) = if (dark) DarkColors else LightColors

@Composable
internal fun YuriLyricTheme(
    mode: AppThemeMode = AppThemeMode.System,
    theme: PlayerTheme = PlayerTheme(),
    content: @Composable (usesMiSans: Boolean) -> Unit,
) {
    val dark = when (mode) {
        AppThemeMode.System -> isSystemInDarkTheme()
        AppThemeMode.Light -> false
        AppThemeMode.Dark -> true
    }
    val colors = remember(theme, dark) { theme.colorScheme(dark) }
    val fontFamily = remember { loadMiSansFontFamily() }
    val typography = remember(fontFamily) { fontFamily?.let(::interfaceTypography) ?: DefaultPlayerTypography }
    MaterialTheme(colorScheme = colors, typography = typography) {
        CompositionLocalProvider(
            LocalContentColor provides colors.onSurface,
            LocalCometTint provides themeColor(theme.rgb(ThemeColorRole.CometTint, dark)),
            LocalGenreAccents provides genreAccentRoles.map { themeColor(theme.rgb(it, dark)) },
        ) { content(fontFamily != null) }
    }
}
