package cn.amsakayuri.music.ui

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Older libraries serialized the entire default palette. Only upgrade an unedited default.
internal fun PlayerTheme.upgradeMintDefault(): PlayerTheme {
    if (name != "默认主题" || light[ThemeColorRole.Primary] != 0x006661 ||
        dark[ThemeColorRole.Primary] != 0x39C5BB) return this
    if (light.any { (role, rgb) -> role.defaultColor(LightColors).rgb() != rgb } ||
        dark.any { (role, rgb) -> role.defaultColor(DarkColors).rgb() != rgb }) return this
    val oldImmersive = mapOf(
        ImmersiveColorRole.Backdrop to 0x18AFA8,
        ImmersiveColorRole.Solid to GraphiteRgb,
        ImmersiveColorRole.Lyrics to CloudWhiteRgb,
    )
    return PlayerTheme(immersive = immersive.filter { (role, color) -> oldImmersive[role] != color })
}

private val FutureTeal = Color(0xFF39C5BB)
private const val CloudWhiteRgb = 0xF5FBFB
private const val GraphiteRgb = 0x24323A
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
