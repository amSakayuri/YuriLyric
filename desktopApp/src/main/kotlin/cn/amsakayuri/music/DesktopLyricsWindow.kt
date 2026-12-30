package cn.amsakayuri.music

import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ApplicationScope
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import cn.amsakayuri.music.ui.nowplaying.NowPlayingPreferences
import cn.amsakayuri.music.account.NeteaseAccount
import cn.amsakayuri.music.ui.DesktopLyrics
import cn.amsakayuri.music.ui.DesktopLyricsOptions
import cn.amsakayuri.music.ui.DesktopLyricsUnlockButton
import cn.amsakayuri.music.ui.PlaybackController
import cn.amsakayuri.music.ui.PlayerTheme
import com.sun.jna.Native
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.platform.win32.WinUser.GWL_EXSTYLE
import com.sun.jna.platform.win32.WinUser.SWP_FRAMECHANGED
import com.sun.jna.platform.win32.WinUser.SWP_NOACTIVATE
import com.sun.jna.platform.win32.WinUser.SWP_NOMOVE
import com.sun.jna.platform.win32.WinUser.SWP_NOSIZE
import com.sun.jna.platform.win32.WinUser.SWP_NOZORDER
import com.sun.jna.platform.win32.WinUser.WS_EX_LAYERED
import com.sun.jna.platform.win32.WinUser.WS_EX_TRANSPARENT
import java.awt.GraphicsConfiguration
import java.awt.GraphicsEnvironment
import java.awt.MouseInfo
import java.awt.Point
import java.awt.Rectangle
import java.awt.Toolkit
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

private val UnlockButtonSize = 34.dp

private fun desktopWorkArea(display: GraphicsConfiguration): Rectangle {
    val screen = display.bounds
    val insets = Toolkit.getDefaultToolkit().getScreenInsets(display)
    return Rectangle(
        screen.x + insets.left, screen.y + insets.top,
        screen.width - insets.left - insets.right, screen.height - insets.top - insets.bottom,
    )
}

internal fun desktopLyricsWindowState(
    display: GraphicsConfiguration,
    options: DesktopLyricsOptions,
    saved: Point?,
): WindowState {
    val screen = saved?.let { point ->
        GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices
            .map { it.defaultConfiguration }
            .firstOrNull { it.bounds.contains(point) }
    }
    val work = desktopWorkArea(screen ?: display)
    val width = minOf(720, (work.width - 48).coerceAtLeast(1))
    val height = minOf(options.windowHeight, work.height)
    val position = if (screen != null) {
        WindowPosition(
            saved.x.coerceIn(work.x, work.x + work.width - width).dp,
            saved.y.coerceIn(work.y, work.y + work.height - height).dp,
        )
    } else {
        WindowPosition(
            (work.x + (work.width - width) / 2).dp,
            (work.y + (work.height - height - 36).coerceAtLeast(0)).dp,
        )
    }
    return WindowState(
        position = position,
        size = DpSize(width.dp, height.dp),
    )
}

@Composable
internal fun ApplicationScope.DesktopLyricsWindow(
    state: WindowState,
    playback: PlaybackController,
    account: NeteaseAccount,
    theme: PlayerTheme,
    preferences: NowPlayingPreferences,
    options: DesktopLyricsOptions,
    onOptions: (DesktopLyricsOptions) -> Unit,
    onClose: () -> Unit,
) {
    var hovered by remember { mutableStateOf(false) }
    val unlock = { onOptions(options.copy(locked = false)) }
    Window(
        onCloseRequest = onClose,
        state = state,
        title = "YuriLyric 桌面歌词",
        undecorated = true,
        transparent = true,
        resizable = false,
        focusable = false,
        alwaysOnTop = true,
    ) {
        LaunchedEffect(window, options.locked) {
            while (!window.isShowing) delay(16)
            window.setLyricsMousePassthrough(options.locked)
            // Windows may pass mouse events through fully transparent pixels.
            while (isActive) {
                val cursor = MouseInfo.getPointerInfo()?.location
                hovered = cursor != null && window.bounds.contains(cursor)
                delay(45)
            }
        }
        LaunchedEffect(window, options.windowHeight) {
            val work = desktopWorkArea(window.graphicsConfiguration)
            val height = minOf(options.windowHeight, work.height)
            if (state.size.height == height.dp) return@LaunchedEffect
            val top = window.y.coerceIn(work.y, work.y + work.height - height)
            if (top != window.y) state.position = WindowPosition(window.x.dp, top.dp)
            state.size = DpSize(state.size.width, height.dp)
        }
        DesktopLyrics(playback, account, theme, preferences, hovered, options, onOptions, onClose) { modifier ->
            WindowDraggableArea(modifier) {}
        }
    }
    if (options.locked) {
        val buttonState = remember(state.position, state.size) {
            val position = WindowPosition(
                state.position.x + state.size.width - UnlockButtonSize - 8.dp,
                state.position.y + 4.dp,
            )
            WindowState(position = position, size = DpSize(UnlockButtonSize, UnlockButtonSize))
        }
        Window(
            visible = hovered,
            onCloseRequest = unlock,
            state = buttonState,
            title = "YuriLyric 解锁桌面歌词",
            undecorated = true,
            transparent = true,
            resizable = false,
            focusable = false,
            alwaysOnTop = true,
        ) {
            DesktopLyricsUnlockButton(theme, unlock)
        }
    }
}

private fun java.awt.Window.setLyricsMousePassthrough(enabled: Boolean) {
    val handle = HWND(Native.getWindowPointer(this))
    val windows = User32.INSTANCE
    val current = windows.GetWindowLong(handle, GWL_EXSTYLE)
    val style = if (enabled) current or WS_EX_LAYERED or WS_EX_TRANSPARENT
    else current and WS_EX_TRANSPARENT.inv()
    if (style == current) return
    windows.SetWindowLong(handle, GWL_EXSTYLE, style)
    windows.SetWindowPos(
        handle, null, 0, 0, 0, 0,
        SWP_NOMOVE or SWP_NOSIZE or SWP_NOZORDER or SWP_NOACTIVATE or SWP_FRAMECHANGED,
    )
}
