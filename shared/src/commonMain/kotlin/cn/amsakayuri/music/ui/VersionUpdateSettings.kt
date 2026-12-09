package cn.amsakayuri.music.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun VersionUpdateSettings(version: String?, checking: Boolean, message: String?, onCheck: (() -> Unit)?) {
    val colors = MaterialTheme.colorScheme
    SettingsSection("版本与更新", colors.surface) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(version?.let { "当前版本 $it" } ?: "无法读取当前版本", Modifier.weight(1f))
            FilledTonalButton(onClick = { onCheck?.invoke() }, enabled = onCheck != null && !checking) {
                Text(if (checking) "正在检查…" else "检查更新")
            }
        }
        if (message != null) {
            Text(message, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}
