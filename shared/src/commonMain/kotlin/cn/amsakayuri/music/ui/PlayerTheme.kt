package cn.amsakayuri.music.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

internal const val ThemeNameLimit = 64

enum class ThemeColorGroup(val label: String) {
    Accent("强调色"), Surfaces("背景与文字"), Details("状态与细节"), Fixed("固定配色"),
}

enum class ThemeColorRole(
    val jsonKey: String,
    val label: String,
    val group: ThemeColorGroup,
    internal val defaultColor: (ColorScheme) -> Color,
) {
    Primary("primary", "强调色", ThemeColorGroup.Accent, ColorScheme::primary),
    OnPrimary("onPrimary", "强调色上的文字", ThemeColorGroup.Accent, ColorScheme::onPrimary),
    PrimaryContainer("primaryContainer", "选中与主操作背景", ThemeColorGroup.Accent, ColorScheme::primaryContainer),
    OnPrimaryContainer("onPrimaryContainer", "选中与主操作文字", ThemeColorGroup.Accent, ColorScheme::onPrimaryContainer),
    InversePrimary("inversePrimary", "反色强调色", ThemeColorGroup.Accent, ColorScheme::inversePrimary),
    Secondary("secondary", "辅助色", ThemeColorGroup.Accent, ColorScheme::secondary),
    OnSecondary("onSecondary", "辅助色上的文字", ThemeColorGroup.Accent, ColorScheme::onSecondary),
    SecondaryContainer("secondaryContainer", "辅助容器", ThemeColorGroup.Accent, ColorScheme::secondaryContainer),
    OnSecondaryContainer("onSecondaryContainer", "辅助容器上的文字", ThemeColorGroup.Accent, ColorScheme::onSecondaryContainer),
    Tertiary("tertiary", "第三强调色", ThemeColorGroup.Accent, ColorScheme::tertiary),
    OnTertiary("onTertiary", "第三强调色上的文字", ThemeColorGroup.Accent, ColorScheme::onTertiary),
    TertiaryContainer("tertiaryContainer", "第三强调色容器", ThemeColorGroup.Accent, ColorScheme::tertiaryContainer),
    OnTertiaryContainer("onTertiaryContainer", "第三强调色容器文字", ThemeColorGroup.Accent, ColorScheme::onTertiaryContainer),
    Background("background", "页面背景", ThemeColorGroup.Surfaces, ColorScheme::background),
    OnBackground("onBackground", "页面文字", ThemeColorGroup.Surfaces, ColorScheme::onBackground),
    Surface("surface", "卡片表面", ThemeColorGroup.Surfaces, ColorScheme::surface),
    OnSurface("onSurface", "主要文字", ThemeColorGroup.Surfaces, ColorScheme::onSurface),
    SurfaceVariant("surfaceVariant", "辅助表面", ThemeColorGroup.Surfaces, ColorScheme::surfaceVariant),
    OnSurfaceVariant("onSurfaceVariant", "次要文字", ThemeColorGroup.Surfaces, ColorScheme::onSurfaceVariant),
    SurfaceTint("surfaceTint", "表面着色", ThemeColorGroup.Surfaces, ColorScheme::surfaceTint),
    InverseSurface("inverseSurface", "反色表面", ThemeColorGroup.Surfaces, ColorScheme::inverseSurface),
    InverseOnSurface("inverseOnSurface", "反色表面文字", ThemeColorGroup.Surfaces, ColorScheme::inverseOnSurface),
    SurfaceBright("surfaceBright", "明亮表面", ThemeColorGroup.Surfaces, ColorScheme::surfaceBright),
    SurfaceDim("surfaceDim", "暗淡表面", ThemeColorGroup.Surfaces, ColorScheme::surfaceDim),
    SurfaceContainerLowest("surfaceContainerLowest", "最浅容器", ThemeColorGroup.Surfaces, ColorScheme::surfaceContainerLowest),
    SurfaceContainerLow("surfaceContainerLow", "浅层容器", ThemeColorGroup.Surfaces, ColorScheme::surfaceContainerLow),
    SurfaceContainer("surfaceContainer", "常规容器", ThemeColorGroup.Surfaces, ColorScheme::surfaceContainer),
    SurfaceContainerHigh("surfaceContainerHigh", "高层容器", ThemeColorGroup.Surfaces, ColorScheme::surfaceContainerHigh),
    SurfaceContainerHighest("surfaceContainerHighest", "最高层容器", ThemeColorGroup.Surfaces, ColorScheme::surfaceContainerHighest),
    Error("error", "错误色", ThemeColorGroup.Details, ColorScheme::error),
    OnError("onError", "错误色上的文字", ThemeColorGroup.Details, ColorScheme::onError),
    ErrorContainer("errorContainer", "错误提示背景", ThemeColorGroup.Details, ColorScheme::errorContainer),
    OnErrorContainer("onErrorContainer", "错误提示文字", ThemeColorGroup.Details, ColorScheme::onErrorContainer),
    Outline("outline", "轮廓", ThemeColorGroup.Details, ColorScheme::outline),
    OutlineVariant("outlineVariant", "分隔与细边线", ThemeColorGroup.Details, ColorScheme::outlineVariant),
    Scrim("scrim", "弹窗遮罩", ThemeColorGroup.Details, ColorScheme::scrim),
    PrimaryFixed("primaryFixed", "主固定色", ThemeColorGroup.Fixed, ColorScheme::primaryFixed),
    PrimaryFixedDim("primaryFixedDim", "主固定暗色", ThemeColorGroup.Fixed, ColorScheme::primaryFixedDim),
    OnPrimaryFixed("onPrimaryFixed", "主固定色文字", ThemeColorGroup.Fixed, ColorScheme::onPrimaryFixed),
    OnPrimaryFixedVariant("onPrimaryFixedVariant", "主固定色次要文字", ThemeColorGroup.Fixed, ColorScheme::onPrimaryFixedVariant),
    SecondaryFixed("secondaryFixed", "辅助固定色", ThemeColorGroup.Fixed, ColorScheme::secondaryFixed),
    SecondaryFixedDim("secondaryFixedDim", "辅助固定暗色", ThemeColorGroup.Fixed, ColorScheme::secondaryFixedDim),
    OnSecondaryFixed("onSecondaryFixed", "辅助固定色文字", ThemeColorGroup.Fixed, ColorScheme::onSecondaryFixed),
    OnSecondaryFixedVariant("onSecondaryFixedVariant", "辅助固定色次要文字", ThemeColorGroup.Fixed, ColorScheme::onSecondaryFixedVariant),
    TertiaryFixed("tertiaryFixed", "第三固定色", ThemeColorGroup.Fixed, ColorScheme::tertiaryFixed),
    TertiaryFixedDim("tertiaryFixedDim", "第三固定暗色", ThemeColorGroup.Fixed, ColorScheme::tertiaryFixedDim),
    OnTertiaryFixed("onTertiaryFixed", "第三固定色文字", ThemeColorGroup.Fixed, ColorScheme::onTertiaryFixed),
    OnTertiaryFixedVariant("onTertiaryFixedVariant", "第三固定色次要文字", ThemeColorGroup.Fixed, ColorScheme::onTertiaryFixedVariant),
    CometTint("cometTint", "播放进度拖尾高光", ThemeColorGroup.Details, { Color.White }),
    GenreBlue("genreBlue", "曲风图表蓝色", ThemeColorGroup.Details, { Color(0xFF5D8ED5) }),
    GenreViolet("genreViolet", "曲风图表紫色", ThemeColorGroup.Details, { Color(0xFF9872CC) }),
    GenreAmber("genreAmber", "曲风图表金色", ThemeColorGroup.Details, { Color(0xFFD29847) }),
}

enum class ImmersiveColorRole(val jsonKey: String, val label: String, val defaultRgb: Int) {
    Backdrop("backdrop", "无封面时的背景主色", 0x18AFA8),
    Solid("solid", "纯色背景", GraphiteRgb),
    Lyrics("lyrics", "歌词文字", CloudWhiteRgb),
}

data class PlayerTheme(
    val name: String = "默认主题",
    val light: Map<ThemeColorRole, Int> = emptyMap(),
    val dark: Map<ThemeColorRole, Int> = emptyMap(),
    val immersive: Map<ImmersiveColorRole, Int> = emptyMap(),
) {
    internal fun rgb(role: ThemeColorRole, darkMode: Boolean): Int =
        (if (darkMode) dark else light)[role] ?: role.defaultColor(defaultColorScheme(darkMode)).rgb()

    internal fun rgb(role: ImmersiveColorRole): Int = immersive[role] ?: role.defaultRgb

    internal fun withDisplayColors(solid: Int, lyrics: Int): PlayerTheme = copy(
        immersive = immersive + (ImmersiveColorRole.Solid to solid) + (ImmersiveColorRole.Lyrics to lyrics),
    )

    internal fun colorScheme(darkMode: Boolean): ColorScheme {
        fun color(role: ThemeColorRole) = themeColor(rgb(role, darkMode))
        return defaultColorScheme(darkMode).copy(
            primary = color(ThemeColorRole.Primary),
            onPrimary = color(ThemeColorRole.OnPrimary),
            primaryContainer = color(ThemeColorRole.PrimaryContainer),
            onPrimaryContainer = color(ThemeColorRole.OnPrimaryContainer),
            inversePrimary = color(ThemeColorRole.InversePrimary),
            secondary = color(ThemeColorRole.Secondary),
            onSecondary = color(ThemeColorRole.OnSecondary),
            secondaryContainer = color(ThemeColorRole.SecondaryContainer),
            onSecondaryContainer = color(ThemeColorRole.OnSecondaryContainer),
            tertiary = color(ThemeColorRole.Tertiary),
            onTertiary = color(ThemeColorRole.OnTertiary),
            tertiaryContainer = color(ThemeColorRole.TertiaryContainer),
            onTertiaryContainer = color(ThemeColorRole.OnTertiaryContainer),
            background = color(ThemeColorRole.Background),
            onBackground = color(ThemeColorRole.OnBackground),
            surface = color(ThemeColorRole.Surface),
            onSurface = color(ThemeColorRole.OnSurface),
            surfaceVariant = color(ThemeColorRole.SurfaceVariant),
            onSurfaceVariant = color(ThemeColorRole.OnSurfaceVariant),
            surfaceTint = color(ThemeColorRole.SurfaceTint),
            inverseSurface = color(ThemeColorRole.InverseSurface),
            inverseOnSurface = color(ThemeColorRole.InverseOnSurface),
            surfaceBright = color(ThemeColorRole.SurfaceBright),
            surfaceDim = color(ThemeColorRole.SurfaceDim),
            surfaceContainerLowest = color(ThemeColorRole.SurfaceContainerLowest),
            surfaceContainerLow = color(ThemeColorRole.SurfaceContainerLow),
            surfaceContainer = color(ThemeColorRole.SurfaceContainer),
            surfaceContainerHigh = color(ThemeColorRole.SurfaceContainerHigh),
            surfaceContainerHighest = color(ThemeColorRole.SurfaceContainerHighest),
            error = color(ThemeColorRole.Error),
            onError = color(ThemeColorRole.OnError),
            errorContainer = color(ThemeColorRole.ErrorContainer),
            onErrorContainer = color(ThemeColorRole.OnErrorContainer),
            outline = color(ThemeColorRole.Outline),
            outlineVariant = color(ThemeColorRole.OutlineVariant),
            scrim = color(ThemeColorRole.Scrim),
            primaryFixed = color(ThemeColorRole.PrimaryFixed),
            primaryFixedDim = color(ThemeColorRole.PrimaryFixedDim),
            onPrimaryFixed = color(ThemeColorRole.OnPrimaryFixed),
            onPrimaryFixedVariant = color(ThemeColorRole.OnPrimaryFixedVariant),
            secondaryFixed = color(ThemeColorRole.SecondaryFixed),
            secondaryFixedDim = color(ThemeColorRole.SecondaryFixedDim),
            onSecondaryFixed = color(ThemeColorRole.OnSecondaryFixed),
            onSecondaryFixedVariant = color(ThemeColorRole.OnSecondaryFixedVariant),
            tertiaryFixed = color(ThemeColorRole.TertiaryFixed),
            tertiaryFixedDim = color(ThemeColorRole.TertiaryFixedDim),
            onTertiaryFixed = color(ThemeColorRole.OnTertiaryFixed),
            onTertiaryFixedVariant = color(ThemeColorRole.OnTertiaryFixedVariant),
        )
    }
}

data class PlayerThemeLibrary(
    val themes: List<PlayerTheme> = listOf(PlayerTheme()),
    val activeIndex: Int = 0,
) {
    init {
        require(activeIndex in themes.indices)
    }

    internal val active: PlayerTheme get() = themes[activeIndex]

    internal fun update(index: Int, theme: PlayerTheme): PlayerThemeLibrary =
        copy(themes = themes.toMutableList().apply { this[index] = theme })
}

internal val LocalCometTint = staticCompositionLocalOf { Color.White }
internal val genreAccentRoles = listOf(ThemeColorRole.GenreBlue, ThemeColorRole.GenreViolet, ThemeColorRole.GenreAmber)
internal val LocalGenreAccents = staticCompositionLocalOf {
    genreAccentRoles.map { it.defaultColor(defaultColorScheme(dark = false)) }
}

internal fun themeColor(rgb: Int): Color = Color(rgb or 0xFF000000.toInt())

internal fun Color.rgb(): Int = toArgb() and 0xFFFFFF

internal fun themeHex(rgb: Int): String = rgb.toString(16).uppercase().padStart(6, '0')
