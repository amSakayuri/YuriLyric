package cn.amsakayuri.music.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun AppUpdateDialog(
    currentVersion: String,
    newVersion: String,
    notes: String,
    progress: Float?,
    error: String?,
    onUpdate: () -> Unit,
    onSkip: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onSkip,
        title = { Text("发现新版本 $newVersion") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("当前版本 $currentVersion")
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("更新公告", style = MaterialTheme.typography.titleSmall)
                    Text(
                        notes.ifBlank { "这个版本没有填写更新公告。" },
                        Modifier.heightIn(max = 200.dp).verticalScroll(rememberScrollState()),
                    )
                }
                if (progress != null) {
                    Text(if (progress < 1f) "正在下载更新…" else "正在验证并准备安装…")
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                }
                if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(onClick = onUpdate, enabled = progress == null) {
                Text(if (error == null) "立即更新" else "重试")
            }
        },
        dismissButton = { TextButton(onClick = onSkip) { Text("跳过此版本") } },
    )
}
