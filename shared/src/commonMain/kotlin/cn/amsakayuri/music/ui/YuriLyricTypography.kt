package cn.amsakayuri.music.ui

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily

internal val DefaultPlayerTypography = Typography()

// Keep Material's size and weight hierarchy while changing the interface typeface.
internal fun interfaceTypography(interfaceFamily: FontFamily): Typography = with(DefaultPlayerTypography) {
    fun TextStyle.withInterfaceFont() = copy(fontFamily = interfaceFamily)

    copy(
        displayLarge = displayLarge.withInterfaceFont(),
        displayMedium = displayMedium.withInterfaceFont(),
        displaySmall = displaySmall.withInterfaceFont(),
        headlineLarge = headlineLarge.withInterfaceFont(),
        headlineMedium = headlineMedium.withInterfaceFont(),
        headlineSmall = headlineSmall.withInterfaceFont(),
        titleLarge = titleLarge.withInterfaceFont(),
        titleMedium = titleMedium.withInterfaceFont(),
        titleSmall = titleSmall.withInterfaceFont(),
        bodyLarge = bodyLarge.withInterfaceFont(),
        bodyMedium = bodyMedium.withInterfaceFont(),
        bodySmall = bodySmall.withInterfaceFont(),
        labelLarge = labelLarge.withInterfaceFont(),
        labelMedium = labelMedium.withInterfaceFont(),
        labelSmall = labelSmall.withInterfaceFont(),
        displayLargeEmphasized = displayLargeEmphasized.withInterfaceFont(),
        displayMediumEmphasized = displayMediumEmphasized.withInterfaceFont(),
        displaySmallEmphasized = displaySmallEmphasized.withInterfaceFont(),
        headlineLargeEmphasized = headlineLargeEmphasized.withInterfaceFont(),
        headlineMediumEmphasized = headlineMediumEmphasized.withInterfaceFont(),
        headlineSmallEmphasized = headlineSmallEmphasized.withInterfaceFont(),
        titleLargeEmphasized = titleLargeEmphasized.withInterfaceFont(),
        titleMediumEmphasized = titleMediumEmphasized.withInterfaceFont(),
        titleSmallEmphasized = titleSmallEmphasized.withInterfaceFont(),
        bodyLargeEmphasized = bodyLargeEmphasized.withInterfaceFont(),
        bodyMediumEmphasized = bodyMediumEmphasized.withInterfaceFont(),
        bodySmallEmphasized = bodySmallEmphasized.withInterfaceFont(),
        labelLargeEmphasized = labelLargeEmphasized.withInterfaceFont(),
        labelMediumEmphasized = labelMediumEmphasized.withInterfaceFont(),
        labelSmallEmphasized = labelSmallEmphasized.withInterfaceFont(),
    )
}
