package cn.amsakayuri.music

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import cn.amsakayuri.music.account.NeteaseAccount
import cn.amsakayuri.music.account.NeteasePlaylist
import cn.amsakayuri.music.account.NeteasePlaylistState
import cn.amsakayuri.music.account.NeteasePlaylistTrack
import cn.amsakayuri.music.account.NeteaseSearch
import cn.amsakayuri.music.account.NeteaseSearchHit
import cn.amsakayuri.music.ui.DashboardScreen
import cn.amsakayuri.music.ui.DashboardDiscovery
import cn.amsakayuri.music.ui.AppSettingsScreen
import cn.amsakayuri.music.ui.AppThemeMode
import cn.amsakayuri.music.ui.DashboardState
import cn.amsakayuri.music.ui.DashboardTrack
import cn.amsakayuri.music.ui.DiscoveryPlaylist
import cn.amsakayuri.music.ui.DiscoveryPlaylistScreen
import cn.amsakayuri.music.ui.DiscoveryTracks
import cn.amsakayuri.music.ui.IdlePlaybackController
import cn.amsakayuri.music.ui.ImmersiveColorRole
import cn.amsakayuri.music.ui.ListeningHistoryScreen
import cn.amsakayuri.music.ui.ListeningHistoryState
import cn.amsakayuri.music.ui.LocalMusicLibrary
import cn.amsakayuri.music.ui.LocalMusicScreen
import cn.amsakayuri.music.ui.NavigationSidebar
import cn.amsakayuri.music.ui.NeteaseAccountEntry
import cn.amsakayuri.music.ui.NeteaseArtistDetailsScreen
import cn.amsakayuri.music.ui.NeteasePlaylistDetailsScreen
import cn.amsakayuri.music.ui.NeteasePlaylistsScreen
import cn.amsakayuri.music.ui.NeteaseSearchScreen
import cn.amsakayuri.music.ui.NeteaseSignInDialog
import cn.amsakayuri.music.ui.PlaybackBar
import cn.amsakayuri.music.ui.PlaybackAction
import cn.amsakayuri.music.ui.PlaybackController
import cn.amsakayuri.music.ui.PlayerTheme
import cn.amsakayuri.music.ui.PlayerThemeLibrary
import cn.amsakayuri.music.ui.ThemeScreen
import cn.amsakayuri.music.ui.TitleBar
import cn.amsakayuri.music.ui.YuriLyricTheme
import cn.amsakayuri.music.ui.nowplaying.NowPlayingPreferences
import cn.amsakayuri.music.ui.nowplaying.NowPlayingScreen
import cn.amsakayuri.music.ui.rememberActiveRoaming
import cn.amsakayuri.music.ui.rememberDiscoveryTracks
import cn.amsakayuri.music.ui.toNeteaseTrack
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

internal enum class AppPage {
    Dashboard,
    Search,
    Playlists,
    LocalPlaylists,
    RecentlyPlayed,
    Theme,
    Settings,
}

private data class Destination(
    val page: AppPage,
    val playlistId: Long? = null,
    val searchDetail: NeteaseSearchHit.Detail? = null,
    val discovery: DiscoveryPlaylist? = null,
)

private val NowPlayingEntrance = slideInVertically(
    animationSpec = tween(380, easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)),
    initialOffsetY = { height -> height / 7 },
) + fadeIn(tween(260))

@Composable
fun App(
    isMaximized: Boolean,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
    windowDragArea: @Composable (Modifier) -> Unit,
    dashboard: DashboardState = DashboardState(),
    neteaseAccount: NeteaseAccount? = null,
    playbackController: PlaybackController? = null,
    nowPlayingFullscreen: Boolean = false,
    onToggleNowPlayingFullscreen: (() -> Unit)? = null,
    initialNowPlayingPreferences: NowPlayingPreferences = NowPlayingPreferences(),
    onNowPlayingPreferences: (NowPlayingPreferences) -> Unit = {},
    listeningHistory: StateFlow<ListeningHistoryState>? = null,
    initialTheme: AppThemeMode = AppThemeMode.System,
    onThemeChange: (AppThemeMode) -> Unit = {},
    onOpenAudioOutput: (() -> Boolean)? = null,
    initialThemeLibrary: PlayerThemeLibrary? = null,
    saveThemeLibrary: (PlayerThemeLibrary) -> Boolean = { true },
    importTheme: (() -> PlayerTheme?)? = null,
    exportTheme: ((PlayerTheme) -> Boolean)? = null,
    themeStorageWarning: String? = null,
    localMusicLibrary: LocalMusicLibrary? = null,
    chooseLocalMusicDirectory: (String?) -> String? = { null },
    updateDialog: @Composable () -> Unit = {},
    updateSettings: @Composable () -> Unit = {},
    desktopLyricsVisible: Boolean = false,
    onToggleDesktopLyrics: (() -> Unit)? = null,
) {
    val pages = remember { mutableStateListOf(Destination(AppPage.Dashboard)) }
    val searchState = rememberSaveableStateHolder()
    val destination = pages.last()
    val currentPage = destination.page
    fun open(destination: Destination) {
        if (destination != pages.last()) pages.add(destination)
    }
    val openPage: (AppPage) -> Unit = { page ->
        open(Destination(page))
    }
    val openPlaylist: (Long) -> Unit = { id -> open(Destination(AppPage.Playlists, id)) }
    var loginOpen by remember { mutableStateOf(false) }
    val profile = neteaseAccount?.profile?.collectAsState()?.value
    val playlists = neteaseAccount?.playlistState?.collectAsState()?.value ?: NeteasePlaylistState()
    val accountScope = rememberCoroutineScope()
    val playback = playbackController ?: remember { IdlePlaybackController() }
    val signedIn = profile != null
    val discoveryAccount = neteaseAccount?.takeIf { signedIn && playbackController != null }
    var dailyAttempt by remember(neteaseAccount, signedIn) { mutableIntStateOf(0) }
    var roamingAttempt by remember(neteaseAccount, signedIn) { mutableIntStateOf(0) }
    val activeRoaming = if (discoveryAccount != null) rememberActiveRoaming(playback) else null
    val dailyTracks = if (discoveryAccount != null) {
        rememberDiscoveryTracks(discoveryAccount, DiscoveryPlaylist.Daily, dailyAttempt)
    } else DiscoveryTracks()
    val roamingTracks = activeRoaming ?: if (discoveryAccount != null) {
        rememberDiscoveryTracks(discoveryAccount, DiscoveryPlaylist.Roaming, roamingAttempt)
    } else DiscoveryTracks()
    fun refreshDiscovery(playlist: DiscoveryPlaylist) {
        when (playlist) {
            DiscoveryPlaylist.Daily -> dailyAttempt++
            DiscoveryPlaylist.Roaming -> {
                if (activeRoaming != null) playback.perform(PlaybackAction.RefillRoaming) else roamingAttempt++
            }
        }
    }
    val playRecentTrack: ((DashboardTrack) -> Unit)? = if (playbackController != null && neteaseAccount != null) {
        play@{ track ->
            val song = track.toNeteaseTrack() ?: return@play
            if (profile == null) {
                loginOpen = true
            } else {
                playback.perform(PlaybackAction.PlayNeteaseTrack(song, cover = track.artwork))
            }
        }
    } else null
    var nowPlayingOpen by remember { mutableStateOf(false) }
    var displayOptions by remember { mutableStateOf(initialNowPlayingPreferences) }
    var theme by remember { mutableStateOf(initialTheme) }
    var library by remember {
        val default = PlayerTheme().withDisplayColors(initialNowPlayingPreferences.solidRgb, initialNowPlayingPreferences.lyricRgb)
        mutableStateOf(initialThemeLibrary ?: PlayerThemeLibrary(listOf(default)))
    }
    fun updateLibrary(next: PlayerThemeLibrary): Boolean {
        if (next == library) return true
        if (!saveThemeLibrary(next)) return false
        library = next
        return true
    }
    val activeTheme = library.active
    val nowPlayingPreferences = displayOptions.copy(
        solidRgb = activeTheme.rgb(ImmersiveColorRole.Solid),
        lyricRgb = activeTheme.rgb(ImmersiveColorRole.Lyrics),
    )
    val updateNowPlaying: (NowPlayingPreferences) -> Unit = {
        if (it.solidRgb != nowPlayingPreferences.solidRgb || it.lyricRgb != nowPlayingPreferences.lyricRgb) {
            val updated = activeTheme.withDisplayColors(it.solidRgb, it.lyricRgb)
            updateLibrary(library.update(library.activeIndex, updated))
        }
        val options = it.copy(solidRgb = displayOptions.solidRgb, lyricRgb = displayOptions.lyricRgb)
        if (displayOptions != options) {
            displayOptions = options
            onNowPlayingPreferences(options)
        }
    }
    val openNowPlaying: () -> Unit = { nowPlayingOpen = true }

    YuriLyricTheme(theme, activeTheme) { usesMiSans ->
        val colors = MaterialTheme.colorScheme
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val sidebarWidth = (maxWidth * 0.18f).coerceIn(150.dp, 240.dp)
            Column(Modifier.fillMaxSize().background(colors.background)
                .drawBehind {
                    val edge = sidebarWidth.roundToPx().toFloat()
                    drawRect(colors.surfaceContainerLow, size = Size(edge, size.height))
                    drawLine(colors.outlineVariant.copy(alpha = .55f), Offset(edge, 0f), Offset(edge, size.height))
                }
                .then(if (nowPlayingOpen) Modifier.focusProperties { canFocus = false }.clearAndSetSemantics {} else Modifier)) {
                TitleBar(
                    currentPage = currentPage,
                    canGoBack = pages.size > 1,
                    isMaximized = isMaximized,
                    onBack = { pages.removeAt(pages.lastIndex) },
                    onOpenPage = openPage,
                    onMinimize = onMinimize,
                    onToggleMaximize = onToggleMaximize,
                    onClose = onClose,
                    windowDragArea = windowDragArea,
                    accountEntry = {
                        if (neteaseAccount != null) {
                            NeteaseAccountEntry(
                                profile = profile,
                                onSignIn = { loginOpen = true },
                                onSignOut = neteaseAccount::signOut,
                            )
                        }
                    },
                )

                Row(Modifier.weight(1f)) {
                    NavigationSidebar(
                        currentPage = currentPage,
                        onOpenPage = openPage,
                        playlists = if (profile == null) emptyList() else playlists.items,
                        selectedPlaylistId = if (profile == null) null else destination.playlistId,
                        onOpenPlaylist = openPlaylist,
                        modifier = Modifier.width(sidebarWidth).fillMaxHeight(),
                    )
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        val discovery = destination.discovery
                        if (discovery != null && neteaseAccount != null) {
                            key(discovery, signedIn) {
                                val content = when {
                                    !signedIn -> DiscoveryTracks(status = "登录后查看${discovery.title}")
                                    discovery == DiscoveryPlaylist.Daily -> dailyTracks
                                    else -> roamingTracks
                                }
                                DiscoveryPlaylistScreen(
                                    discovery, content, neteaseAccount, playback,
                                    onRefresh = if (signedIn) ({ refreshDiscovery(discovery) }) else null,
                                    onSignIn = if (signedIn) null else ({ loginOpen = true }),
                                )
                            }
                        } else if (currentPage == AppPage.Dashboard) {
                            val history = listeningHistory?.collectAsState()?.value
                            val currentTrack by remember(playback) {
                                playback.state.map { it.currentTrack }.distinctUntilChanged()
                            }.collectAsState(initial = playback.state.value.currentTrack)
                            DashboardScreen(
                                state = dashboard.copy(
                                    currentTrack = if (playbackController == null) dashboard.currentTrack else currentTrack,
                                    recentTracks = history?.entries?.take(6)?.map { it.track } ?: dashboard.recentTracks,
                                ),
                                onOpenHistory = { openPage(AppPage.RecentlyPlayed) },
                                onOpenNowPlaying = openNowPlaying,
                                songs = neteaseAccount,
                                onPlayTrack = playRecentTrack,
                                durationStatistics = history?.durationStatistics,
                                genreDurations = history?.genreDurations.orEmpty(),
                                discovery = {
                                    if (neteaseAccount != null && playbackController != null) {
                                        DashboardDiscovery(neteaseAccount, signedIn, dailyTracks, roamingTracks) { playlist ->
                                            if (signedIn) {
                                                if (playlist == DiscoveryPlaylist.Daily && !dailyTracks.loading) refreshDiscovery(playlist)
                                                open(Destination(AppPage.Dashboard, discovery = playlist))
                                            } else {
                                                loginOpen = true
                                            }
                                        }
                                    }
                                },
                            )
                        } else if (currentPage == AppPage.Search) {
                            val search = neteaseAccount as? NeteaseSearch
                            val playTrack: (NeteasePlaylistTrack) -> Unit = { track ->
                                if (profile == null) loginOpen = true
                                else playback.perform(PlaybackAction.PlayNeteaseTrack(track))
                            }
                            when (val hit = destination.searchDetail) {
                                is NeteaseSearchHit.Playlist -> if (neteaseAccount != null) {
                                    key(hit.id, profile) {
                                        NeteasePlaylistDetailsScreen(
                                            NeteasePlaylist(hit.id, hit.name, hit.coverUrl, hit.trackCount ?: 0),
                                            neteaseAccount,
                                            playback,
                                            onSignIn = if (profile == null) ({ loginOpen = true }) else null,
                                        )
                                    }
                                }
                                is NeteaseSearchHit.Artist -> if (search != null) {
                                    key(hit.id) { NeteaseArtistDetailsScreen(hit, search, neteaseAccount, playTrack) }
                                }
                                null -> searchState.SaveableStateProvider(AppPage.Search.name) {
                                    NeteaseSearchScreen(search, neteaseAccount, playTrack) {
                                        open(Destination(AppPage.Search, searchDetail = it))
                                    }
                                }
                            }
                        } else if (currentPage == AppPage.LocalPlaylists && localMusicLibrary != null) {
                            LocalMusicScreen(localMusicLibrary, chooseLocalMusicDirectory, playback::perform)
                        } else if (currentPage == AppPage.RecentlyPlayed) {
                            val history = listeningHistory?.collectAsState()?.value ?: ListeningHistoryState()
                            ListeningHistoryScreen(history, neteaseAccount, playRecentTrack)
                        } else if (currentPage == AppPage.Theme) {
                            ThemeScreen(library, ::updateLibrary, importTheme, exportTheme, themeStorageWarning)
                        } else if (currentPage == AppPage.Settings) {
                            AppSettingsScreen(
                                updateSettings = updateSettings,
                                theme = theme,
                                usesMiSans = usesMiSans,
                                onTheme = {
                                    theme = it
                                    onThemeChange(it)
                                },
                                playback = playback,
                                nowPlaying = nowPlayingPreferences,
                                onNowPlaying = updateNowPlaying,
                                account = neteaseAccount,
                                profile = profile,
                                playlists = playlists,
                                onSignIn = { loginOpen = true },
                                onOpenAudioOutput = onOpenAudioOutput,
                            )
                        } else if (currentPage == AppPage.Playlists) {
                            val selected = playlists.items.firstOrNull { it.id == destination.playlistId }
                            if (profile != null && selected != null) {
                                key(selected.id) { NeteasePlaylistDetailsScreen(selected, neteaseAccount, playback) }
                            } else {
                                NeteasePlaylistsScreen(
                                    signedIn = profile != null,
                                    state = playlists,
                                    account = neteaseAccount,
                                    onSignIn = if (neteaseAccount == null) null else { { loginOpen = true } },
                                    onRefresh = { accountScope.launch { neteaseAccount?.refreshPlaylists() } },
                                    onOpenPlaylist = openPlaylist,
                                )
                            }
                        }
                    }
                }
                if (currentPage != AppPage.Settings) {
                    val playbackState by playback.state.collectAsState()
                    PlaybackBar(
                        state = playbackState,
                        onAction = playback::perform,
                        songs = neteaseAccount,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        onOpenNowPlaying = openNowPlaying,
                        desktopLyricsVisible = desktopLyricsVisible,
                        onToggleDesktopLyrics = onToggleDesktopLyrics,
                    )
                }
            }
            AnimatedVisibility(
                visible = nowPlayingOpen,
                enter = if (nowPlayingPreferences.animated) NowPlayingEntrance else EnterTransition.None,
                exit = if (nowPlayingPreferences.animated) fadeOut(tween(190)) else ExitTransition.None,
            ) {
                NowPlayingScreen(
                    playback = playback,
                    theme = activeTheme,
                    songs = neteaseAccount,
                    settings = nowPlayingPreferences,
                    updateSettings = updateNowPlaying,
                    fullscreen = nowPlayingFullscreen,
                    toggleFullscreen = onToggleNowPlayingFullscreen,
                    close = {
                        if (nowPlayingFullscreen) onToggleNowPlayingFullscreen?.invoke()
                        nowPlayingOpen = false
                    },
                    minimizeWindow = onMinimize,
                    toggleMaximizeWindow = onToggleMaximize,
                    closeWindow = onClose,
                    windowDragArea = windowDragArea,
                )
            }
        }
        if (loginOpen && neteaseAccount != null) {
            NeteaseSignInDialog(neteaseAccount) { loginOpen = false }
        }
        updateDialog()
    }
}
