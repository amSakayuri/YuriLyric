package cn.amsakayuri.music

import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import cn.amsakayuri.music.account.DesktopNeteaseAccount
import cn.amsakayuri.music.playback.DesktopPlaybackController
import cn.amsakayuri.music.playback.DesktopAppPreferences
import cn.amsakayuri.music.playback.DesktopListeningHistory
import cn.amsakayuri.music.playback.DesktopLocalMusicLibrary
import cn.amsakayuri.music.playback.DesktopNowPlayingPreferences
import cn.amsakayuri.music.playback.DesktopPlaybackResumeStore
import cn.amsakayuri.music.ui.DesktopThemeStore
import cn.amsakayuri.music.ui.DesktopLyricsOptions
import cn.amsakayuri.music.ui.PlayerTheme
import cn.amsakayuri.music.ui.VersionUpdateSettings
import cn.amsakayuri.music.ui.isDark
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.awt.Desktop
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.Toolkit
import java.io.File
import java.net.URI
import javax.imageio.ImageIO
import javax.swing.JFileChooser

fun main() = application {
    val initialBounds = remember { initialWindowBounds() }
    val appScope = rememberCoroutineScope()
    val localMusic = remember { DesktopLocalMusicLibrary(appScope) }
    val neteaseAccount = remember { DesktopNeteaseAccount(appScope) }
    val listeningHistory = remember { DesktopListeningHistory(resolveGenre = neteaseAccount::loadTrackGenre) }
    val settings = remember { DesktopAppPreferences() }
    var themeMode by remember { mutableStateOf(settings.loadTheme()) }
    val resumeStore = remember { DesktopPlaybackResumeStore() }
    val initialResume = remember(resumeStore) { resumeStore.load() }
    val playback = remember {
        DesktopPlaybackController(appScope, neteaseAccount, listeningHistory, settings.loadPlayback(), initialResume)
    }
    val preferences = remember { DesktopNowPlayingPreferences() }
    val initialPreferences = remember { preferences.load() }
    val themeStore = remember { DesktopThemeStore(applicationDirectory()) }
    val themeLibrary = remember { runCatching { themeStore.load(initialPreferences) } }
    var lyricsOptions by remember { mutableStateOf(DesktopLyricsOptions()) }
    var lyricsWindowState by remember { mutableStateOf<WindowState?>(null) }
    var lyricPreferences by remember { mutableStateOf(initialPreferences) }
    var lyricsTheme by remember {
        mutableStateOf(themeLibrary.getOrNull()?.let { it.themes[it.activeIndex] } ?: PlayerTheme())
    }
    val appVersion = remember { runCatching { WindowsUpdater.readVersion() }.getOrNull() }
    val updater = remember(appVersion) {
        runCatching { appVersion?.let { WindowsUpdater.forPackagedApplication(it) } }.getOrNull()
    }
    val updateCheck = remember(updater, appScope) { updater?.let { WindowsUpdateCheck(it, appScope) } }
    LaunchedEffect(updateCheck) { updateCheck?.start(manual = false) }
    LaunchedEffect(playback, settings) {
        playback.state.map { it.preferences }.distinctUntilChanged().collectLatest {
            delay(250)
            settings.savePlayback(it)
        }
    }
    DisposableEffect(playback, listeningHistory) {
        onDispose {
            val resume = playback.resumeSnapshot()
            if (resume != initialResume) resumeStore.save(resume)
            try {
                settings.savePlayback(playback.state.value.preferences, flush = true)
            } finally {
                playback.close()
                listeningHistory.close()
            }
        }
    }
    val windowState = rememberWindowState(
        position = WindowPosition(initialBounds.x.dp, initialBounds.y.dp),
        size = DpSize(initialBounds.width.dp, initialBounds.height.dp),
    )
    Window(
        onCloseRequest = ::exitApplication,
        state = windowState,
        title = "YuriLyric",
        undecorated = true,
        transparent = true,
    ) {
        val dark = themeMode.isDark()
        LaunchedEffect(window, dark) {
            // Let Windows pick a native size without Compose first rasterizing a painter at 192 px.
            val variant = if (dark) "dark" else "light"
            window.iconImages = listOf(16, 20, 24, 32, 40, 48, 64).map { size ->
                val path = "icons/${variant}_$size.png"
                ImageIO.read(checkNotNull(ClassLoader.getSystemResource(path)) { path })
            }
        }
        val toggleNowPlayingFullscreen = rememberNowPlayingFullscreenToggle(windowState, window)
        WindowCornerMask(rounded = windowState.placement == WindowPlacement.Floating) {
            App(
                isMaximized = windowState.placement == WindowPlacement.Maximized,
                onMinimize = { windowState.isMinimized = true },
                onToggleMaximize = {
                    windowState.placement = if (windowState.placement == WindowPlacement.Maximized) {
                        WindowPlacement.Floating
                    } else {
                        WindowPlacement.Maximized
                    }
                },
                onClose = ::exitApplication,
                windowDragArea = { modifier -> WindowDraggableArea(modifier) {} },
                neteaseAccount = neteaseAccount,
                playbackController = playback,
                localMusicLibrary = localMusic,
                chooseLocalMusicDirectory = { previous ->
                    val chooser = JFileChooser(previous?.let(::File)).apply {
                        dialogTitle = "选择本地音乐目录"
                        fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
                        isAcceptAllFileFilterUsed = false
                    }
                    if (chooser.showOpenDialog(window) == JFileChooser.APPROVE_OPTION) {
                        chooser.selectedFile.toPath().toAbsolutePath().normalize().toString()
                    } else null
                },
                listeningHistory = listeningHistory.state,
                theme = themeMode,
                onThemeChange = {
                    themeMode = it
                    settings.saveTheme(it)
                },
                initialThemeLibrary = themeLibrary.getOrNull(),
                saveThemeLibrary = { library ->
                    val saved = themeLibrary.isSuccess && runCatching { themeStore.save(library) }.isSuccess
                    if (saved) lyricsTheme = library.themes[library.activeIndex]
                    saved
                },
                importTheme = { chooseThemeFile(window, themeStore.directory)?.let(themeStore::importTheme) },
                exportTheme = { theme ->
                    chooseThemeFile(window, themeStore.directory, exportName = theme.name)?.let {
                        themeStore.exportTheme(it, theme)
                        true
                    } ?: false
                },
                themeStorageWarning = if (themeLibrary.isFailure) "无法加载或创建主题库，请检查 theme 文件夹的访问权限。" else null,
                onOpenAudioOutput = ::openWindowsVolumeMixer,
                initialNowPlayingPreferences = initialPreferences,
                onNowPlayingPreferences = { updated ->
                    lyricPreferences = updated
                    preferences.save(updated)
                },
                nowPlayingFullscreen = windowState.placement == WindowPlacement.Fullscreen,
                onToggleNowPlayingFullscreen = toggleNowPlayingFullscreen,
                updateDialog = {
                    if (updater != null && updateCheck != null) WindowsUpdatePrompt(updater, updateCheck, ::exitApplication)
                },
                updateSettings = {
                    VersionUpdateSettings(
                        version = appVersion?.toString(),
                        checking = updateCheck?.checking == true,
                        message = updateCheck?.message,
                        onCheck = updateCheck?.let { check -> { check.start(manual = true) } },
                    )
                },
                desktopLyricsVisible = lyricsWindowState != null,
                onToggleDesktopLyrics = {
                    lyricsWindowState = if (lyricsWindowState == null) {
                        desktopLyricsWindowState(window.graphicsConfiguration, lyricsOptions, settings.loadLyricsPosition())
                    } else null
                },
            )
        }
    }
    lyricsWindowState?.let { state ->
        DisposableEffect(state) {
            onDispose {
                val position = state.position as? WindowPosition.Absolute
                if (position != null) settings.saveLyricsPosition(position.x.value.toInt(), position.y.value.toInt())
            }
        }
        DesktopLyricsWindow(
            state, playback, neteaseAccount, lyricsTheme, lyricPreferences,
            options = lyricsOptions,
            onOptions = { lyricsOptions = it },
            onClose = { lyricsWindowState = null },
        )
    }
}

private fun openWindowsVolumeMixer(): Boolean = runCatching {
    Desktop.getDesktop().browse(URI.create("ms-settings:apps-volume"))
}.isSuccess

@Composable
internal fun rememberNowPlayingFullscreenToggle(windowState: WindowState, window: ComposeWindow): () -> Unit {
    val scope = rememberCoroutineScope()
    var previousPlacement by remember(windowState) { mutableStateOf(WindowPlacement.Floating) }
    return remember(windowState, window, scope) {
        {
            if (windowState.placement == WindowPlacement.Fullscreen) {
                windowState.placement = WindowPlacement.Floating
                if (previousPlacement == WindowPlacement.Maximized) {
                    scope.launch {
                        // Compose clears native fullscreen when the window goes through Floating.
                        withTimeoutOrNull(1000) {
                            while (window.placement != WindowPlacement.Floating) delay(16)
                        }
                        if (windowState.placement == WindowPlacement.Floating) {
                            windowState.placement = WindowPlacement.Maximized
                        }
                    }
                }
            } else {
                previousPlacement = windowState.placement
                windowState.placement = WindowPlacement.Fullscreen
            }
        }
    }
}

private fun initialWindowBounds(): Rectangle {
    val display = GraphicsEnvironment.getLocalGraphicsEnvironment()
        .defaultScreenDevice.defaultConfiguration
    val screen = display.bounds
    val insets = Toolkit.getDefaultToolkit().getScreenInsets(display)
    val workWidth = screen.width - insets.left - insets.right
    val workHeight = screen.height - insets.top - insets.bottom
    val aspectRatio = 16.0 / 10.0

    val width = minOf(workWidth * 0.65, workHeight * 0.70 * aspectRatio, 1680.0).toInt()
    val height = (width / aspectRatio).toInt()
    return Rectangle(
        screen.x + insets.left + (workWidth - width) / 2,
        screen.y + insets.top + (workHeight - height) / 2,
        width,
        height,
    )
}
