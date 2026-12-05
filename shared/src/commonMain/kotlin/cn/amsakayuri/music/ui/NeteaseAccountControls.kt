package cn.amsakayuri.music.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import cn.amsakayuri.music.account.NeteaseAccount
import cn.amsakayuri.music.account.NeteaseProfile
import cn.amsakayuri.music.account.NeteaseQrStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun NeteaseAccountEntry(
    profile: NeteaseProfile?,
    onSignIn: () -> Unit,
    onSignOut: suspend () -> Unit,
) {
    var showMenu by remember(profile) { mutableStateOf(false) }
    var signOutFailed by remember(profile) { mutableStateOf(false) }
    var accountWidthPx by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val interactions = remember { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    val focused by interactions.collectIsFocusedAsState()
    val pressed by interactions.collectIsPressedAsState()
    val background by animateColorAsState(
        when {
            showMenu -> colors.primaryContainer
            pressed -> colors.surfaceContainerHighest
            hovered || focused -> colors.outlineVariant.copy(alpha = .5f).compositeOver(colors.surface)
            else -> colors.surface
        },
        tween(120),
        label = "Title bar account background",
    )
    val menuLabel = "退出登录"
    val menuLabelStyle = MaterialTheme.typography.bodyLarge
    val menuPadding = 10.dp
    val menuText = rememberTextMeasurer().measure(menuLabel, style = menuLabelStyle, maxLines = 1)
    val menuWidth = with(LocalDensity.current) {
        maxOf(accountWidthPx.toDp() - 20.dp, menuText.size.width.toDp() + menuPadding * 2)
    }
    Box(Modifier.padding(end = 6.dp)) {
        Surface(
            modifier = Modifier.height(34.dp).onSizeChanged { accountWidthPx = it.width }.clickable(
                interactionSource = interactions,
                indication = null,
                role = Role.Button,
                onClick = { if (profile == null) onSignIn() else showMenu = true },
            ),
            shape = RoundedCornerShape(7.dp),
            color = background,
            contentColor = if (showMenu) colors.onPrimaryContainer else colors.onSurface,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NeteaseAvatar(profile, Modifier.size(22.dp))
                Text(
                    text = profile?.nickname ?: "登录网易云音乐",
                    modifier = Modifier.widthIn(max = 112.dp),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        DropdownMenuPopup(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
            offset = DpOffset(0.dp, 8.dp),
        ) {
            Surface(
                modifier = Modifier.width(menuWidth),
                shape = MenuDefaults.shape,
                color = colors.surfaceContainerHigh,
                shadowElevation = MenuDefaults.ShadowElevation,
            ) {
                DropdownMenuItem(
                    modifier = Modifier.fillMaxWidth(),
                    text = { Text(menuLabel, style = menuLabelStyle, maxLines = 1) },
                    contentPadding = PaddingValues(horizontal = menuPadding),
                    onClick = {
                        showMenu = false
                        scope.launch {
                            try {
                                onSignOut()
                            } catch (error: CancellationException) {
                                throw error
                            } catch (_: Exception) {
                                signOutFailed = true
                            }
                        }
                    },
                )
            }
        }
    }
    if (signOutFailed) {
        AlertDialog(
            onDismissRequest = { signOutFailed = false },
            title = { Text("未能退出登录") },
            text = { Text("请重试退出登录") },
            confirmButton = { TextButton(onClick = { signOutFailed = false }) { Text("关闭") } },
        )
    }
}

@Composable
internal fun NeteaseAvatar(profile: NeteaseProfile?, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
    ) {
        val avatar = profile?.avatar
        if (avatar != null) {
            Image(avatar, contentDescription = null, contentScale = ContentScale.Crop)
        } else {
            Box(contentAlignment = Alignment.Center) {
                Text(profile?.nickname?.take(1) ?: "云", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
internal fun NeteaseSignInDialog(account: NeteaseAccount, onDismiss: () -> Unit) {
    var attempt by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf<NeteaseQrStatus?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(account, attempt) {
        status = null
        failed = false
        account.signIn().catch { failed = true }.collect { result ->
            status = result
            if (result == NeteaseQrStatus.SignedIn) onDismiss()
        }
    }

    val waiting = status as? NeteaseQrStatus.Waiting
    val expired = status == NeteaseQrStatus.Expired
    val message = when {
        failed -> "登录未完成，请重试"
        expired -> "二维码已过期"
        waiting?.scanned == true -> "已扫码，请在手机上确认登录"
        waiting != null -> "请使用网易云音乐 App 扫码"
        else -> "正在生成二维码…"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.widthIn(max = 384.dp),
        shape = RoundedCornerShape(18.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("网易云音乐扫码登录") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (!failed && !expired) {
                    Surface(
                        modifier = Modifier.size(212.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                    ) {
                        if (waiting == null) {
                            Box(contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                        } else {
                            Image(
                                painter = BitmapPainter(waiting.image, filterQuality = FilterQuality.None),
                                contentDescription = "网易云音乐登录二维码",
                                modifier = Modifier.padding(8.dp),
                            )
                        }
                    }
                }
                Text(message, textAlign = TextAlign.Center)
            }
        },
        confirmButton = {
            if (failed || expired) {
                TextButton(onClick = { attempt++ }) { Text(if (expired) "刷新二维码" else "重试") }
            } else {
                TextButton(onClick = onDismiss) { Text("关闭") }
            }
        },
        dismissButton = {
            if (failed || expired) TextButton(onClick = onDismiss) { Text("关闭") }
        },
    )
}
