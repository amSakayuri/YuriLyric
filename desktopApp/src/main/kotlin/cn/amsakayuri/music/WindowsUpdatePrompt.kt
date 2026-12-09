package cn.amsakayuri.music

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import cn.amsakayuri.music.ui.AppUpdateDialog
import cn.amsakayuri.music.update.GitHubUpdate
import cn.amsakayuri.music.update.UpdateCheckResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

internal class WindowsUpdateCheck(private val updater: WindowsUpdater, private val scope: CoroutineScope) {
    var available by mutableStateOf<GitHubUpdate?>(null)
        private set
    var checking by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set

    fun start(manual: Boolean) {
        if (checking || available != null) return
        checking = true
        if (manual) message = null
        scope.launch {
            try {
                val result = updater.check(manual)
                if (result is UpdateCheckResult.Available) available = result.update
                if (manual) message = when (result) {
                    is UpdateCheckResult.Available -> null
                    UpdateCheckResult.UpToDate -> "已是最新版本"
                    UpdateCheckResult.NoCompatiblePackage -> "发现新版，但没有适用的更新包"
                    UpdateCheckResult.Skipped -> null
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (manual) message = "检查失败，请检查网络后重试"
            } finally {
                checking = false
            }
        }
    }

    fun dismiss() { available = null }
}

@Composable
internal fun WindowsUpdatePrompt(updater: WindowsUpdater, check: WindowsUpdateCheck, exitApplication: () -> Unit) {
    val update = check.available ?: return
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    var download by remember { mutableStateOf<Job?>(null) }
    var skipping by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf<MutableStateFlow<Float>?>(null) }

    val downloadProgress = progress?.collectAsState()?.value
    AppUpdateDialog(
        currentVersion = updater.currentVersion.toString(),
        newVersion = update.version.toString(),
        notes = update.notes,
        progress = downloadProgress,
        error = error,
        onUpdate = {
            if (!skipping && download == null) {
                val progressState = MutableStateFlow(0f)
                progress = progressState
                error = null
                download = scope.launch {
                    var prepared: PreparedWindowsUpdate? = null
                    try {
                        prepared = updater.prepare(update) { progressState.value = it }
                        ensureActive()
                        prepared.startInstaller()
                        prepared = null
                        exitApplication()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        error = "无法下载、验证或启动更新。请检查网络和安装目录权限后重试。"
                    } finally {
                        prepared?.discard()
                        download = null
                        progress = null
                    }
                }
            }
        },
        onSkip = {
            if (!skipping) {
                skipping = true
                download?.cancel()
                scope.launch {
                    try {
                        updater.skip(update.version)
                        check.dismiss()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        error = "无法保存跳过设置，请重试。"
                    } finally {
                        skipping = false
                    }
                }
            }
        },
    )
}
