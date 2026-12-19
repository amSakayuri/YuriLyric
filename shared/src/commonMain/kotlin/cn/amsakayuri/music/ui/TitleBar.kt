package cn.amsakayuri.music.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import cn.amsakayuri.music.AppPage
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.imageResource
import org.jetbrains.compose.resources.painterResource
import yurilyric.shared.generated.resources.Res
import yurilyric.shared.generated.resources.lucide_arrow_left
import yurilyric.shared.generated.resources.lucide_bell
import yurilyric.shared.generated.resources.lucide_copy
import yurilyric.shared.generated.resources.lucide_minus
import yurilyric.shared.generated.resources.lucide_settings
import yurilyric.shared.generated.resources.lucide_shirt
import yurilyric.shared.generated.resources.lucide_square
import yurilyric.shared.generated.resources.lucide_x
import yurilyric.shared.generated.resources.yurilyric_logo_dark
import yurilyric.shared.generated.resources.yurilyric_logo_light

private val TitleBarButtonWidth = 34.dp
private val WindowButtonWidth = 38.dp
private val NotificationMenuWidth = 256.dp

@Composable
internal fun TitleBar(
    currentPage: AppPage,
    canGoBack: Boolean,
    isMaximized: Boolean,
    onBack: () -> Unit,
    onOpenPage: (AppPage) -> Unit,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
    windowDragArea: @Composable (Modifier) -> Unit,
    accountEntry: @Composable () -> Unit,
) {
    var notificationsOpen by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme

    Column(Modifier.fillMaxWidth().background(colors.surface)) {
        Row(
            modifier = Modifier.fillMaxWidth().height(42.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.width(6.dp))
            if (canGoBack) {
                TitleBarButton(Res.drawable.lucide_arrow_left, "返回上一页", onBack)
            }
            MusicMark(Modifier.padding(start = if (canGoBack) 0.dp else 8.dp).size(36.dp))
            Text(
                "YuriLyric",
                modifier = Modifier.padding(start = 6.dp),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )

            windowDragArea(Modifier.weight(1f).fillMaxHeight())
            accountEntry()
            TitleBarButton(
                icon = Res.drawable.lucide_shirt,
                label = "主题",
                onClick = { onOpenPage(AppPage.Theme) },
                active = currentPage == AppPage.Theme,
            )
            TitleBarButton(
                icon = Res.drawable.lucide_settings,
                label = "设置",
                onClick = { onOpenPage(AppPage.Settings) },
                active = currentPage == AppPage.Settings,
            )
            Box {
                TitleBarButton(
                    icon = Res.drawable.lucide_bell,
                    label = "通知",
                    onClick = { notificationsOpen = true },
                    active = notificationsOpen,
                )
                DropdownMenu(
                    expanded = notificationsOpen,
                    onDismissRequest = { notificationsOpen = false },
                    offset = DpOffset(x = (TitleBarButtonWidth - NotificationMenuWidth) / 2, y = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    containerColor = colors.surfaceContainerHigh,
                    shadowElevation = 6.dp,
                ) {
                    Box(Modifier.size(width = NotificationMenuWidth, height = 96.dp))
                }
            }

            Row(Modifier.padding(start = 4.dp, end = 6.dp)) {
                TitleBarButton(Res.drawable.lucide_minus, "最小化", onMinimize, width = WindowButtonWidth)
                TitleBarButton(
                    icon = if (isMaximized) Res.drawable.lucide_copy else Res.drawable.lucide_square,
                    label = if (isMaximized) "还原窗口" else "最大化",
                    onClick = onToggleMaximize,
                    width = WindowButtonWidth,
                )
                TitleBarButton(
                    icon = Res.drawable.lucide_x,
                    label = "关闭窗口",
                    onClick = onClose,
                    width = WindowButtonWidth,
                    closeButton = true,
                )
            }
        }
    }
}

@Composable
private fun TitleBarButton(
    icon: DrawableResource,
    label: String,
    onClick: () -> Unit,
    active: Boolean = false,
    width: Dp = TitleBarButtonWidth,
    closeButton: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val interactions = remember { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    val focused by interactions.collectIsFocusedAsState()
    val pressed by interactions.collectIsPressedAsState()
    val targetBackground = when {
        closeButton && pressed -> colors.error.copy(alpha = .3f).compositeOver(colors.surface)
        closeButton && (hovered || focused) -> colors.error.copy(alpha = .18f).compositeOver(colors.surface)
        pressed && active -> colors.secondaryContainer
        pressed -> colors.surfaceContainerHighest
        active -> colors.primaryContainer
        hovered || focused -> colors.outlineVariant.copy(alpha = .5f).compositeOver(colors.surface)
        else -> colors.surface
    }
    val background by animateColorAsState(targetBackground, tween(120), label = "Title bar button background")
    val foreground = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant

    Box(
        modifier = Modifier.size(width, 32.dp).drawBehind {
            if (background != colors.surface) {
                val side = 24.dp.toPx()
                drawRoundRect(
                    color = background,
                    topLeft = Offset(center.x - side / 2f, center.y - side / 2f),
                    size = Size(side, side),
                    cornerRadius = CornerRadius(6.dp.toPx()),
                )
            }
        }.clickable(
            interactionSource = interactions,
            indication = null,
            role = Role.Button,
            onClick = onClick,
        ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = label,
            modifier = Modifier.size(15.dp),
            tint = foreground,
        )
    }
}

@Composable
private fun MusicMark(modifier: Modifier) {
    val logo = if (LocalDarkTheme.current) Res.drawable.yurilyric_logo_dark else Res.drawable.yurilyric_logo_light
    Image(
        bitmap = imageResource(logo),
        contentDescription = null,
        modifier = modifier,
        filterQuality = FilterQuality.Medium,
    )
}
