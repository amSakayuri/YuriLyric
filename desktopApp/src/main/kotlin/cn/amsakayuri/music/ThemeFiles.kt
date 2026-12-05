package cn.amsakayuri.music

import java.awt.FileDialog
import java.awt.Frame
import java.nio.file.Files
import java.nio.file.Path
import javax.swing.JOptionPane

internal fun applicationDirectory(): Path =
    System.getProperty("jpackage.app-path")?.let { Path.of(it).toAbsolutePath().parent }
        ?: Path.of(System.getProperty("user.dir")).toAbsolutePath()

internal fun chooseThemeFile(owner: Frame, directory: Path, exportName: String? = null): Path? {
    val mode = if (exportName == null) FileDialog.LOAD else FileDialog.SAVE
    val dialog = FileDialog(owner, if (exportName == null) "导入主题" else "导出主题", mode)
    val chosen = try {
        dialog.directory = directory.toString()
        dialog.setFilenameFilter { _, name -> name.endsWith(".json", ignoreCase = true) }
        dialog.file = if (exportName == null) "*.json" else {
            val name = exportName.map { if (it in "\\/:*?\"<>|" || it.isISOControl()) '_' else it }.joinToString("")
            "$name-theme.json"
        }
        dialog.isVisible = true
        dialog.file?.let { Path.of(dialog.directory, it) }
    } finally {
        dialog.dispose()
    } ?: return null
    if (exportName == null || chosen.fileName.toString().endsWith(".json", ignoreCase = true)) return chosen
    val jsonPath = chosen.resolveSibling("${chosen.fileName}.json")
    if (Files.exists(jsonPath) && JOptionPane.showConfirmDialog(
            owner, "替换已有文件 ${jsonPath.fileName}？", "导出主题", JOptionPane.YES_NO_OPTION,
        ) != JOptionPane.YES_OPTION) return null
    return jsonPath
}
