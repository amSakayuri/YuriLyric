package cn.amsakayuri.music.ui

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.text.platform.SystemFont
import java.io.File
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontStyle

@OptIn(ExperimentalTextApi::class)
internal actual fun loadMiSansFontFamily(): FontFamily? {
    val fonts = FontMgr.default
    val appData = System.getenv("LOCALAPPDATA")?.takeIf(String::isNotBlank)
        ?: File(System.getProperty("user.home"), "AppData/Local").path
    val localFont = File(appData, "YuriLyric/fonts/MiSans-Regular.ttf")
    if (localFont.isFile && localFont.canRead()) {
        val isMiSans = runCatching {
            fonts.makeFromFile(localFont.absolutePath)?.use { it.familyName.equals("MiSans", ignoreCase = true) } == true
        }.getOrDefault(false)
        if (isMiSans) return FontFamily(Font(localFont))
    }

    val installed = fonts.matchFamilyStyle("MiSans", FontStyle.NORMAL)
        ?.use { it.familyName.equals("MiSans", ignoreCase = true) } == true
    return if (installed) FontFamily(SystemFont("MiSans")) else null
}
