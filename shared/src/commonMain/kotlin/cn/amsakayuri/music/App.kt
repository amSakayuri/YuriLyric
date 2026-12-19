package cn.amsakayuri.music

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import cn.amsakayuri.music.account.NeteaseAccount
import cn.amsakayuri.music.account.NeteasePlaylist
import cn.amsakayuri.music.account.NeteasePlaylistState
import cn.amsakayuri.music.account.NeteasePlaylistTrack
import cn.amsakayuri.music.account.NeteaseSearch
import cn.amsakayuri.music.account.NeteaseSearchHit
import cn.amsakayuri.music.ui.DashboardScreen
import cn.amsakayuri.music.ui.dashboardPlayback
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

private val MotionEase = CubicBezierEasing(.2f, .85f, .25f, 1f)
private val CoverBounds = BoundsTransform { _, _ -> tween(420, easing = MotionEase) }
private object CoverKey

private val Destination.isDetail: Boolean
    get() = playlistId != null || searchDetail != null || discovery != null

@Composable
private fun PageTransition(
    destination: Destination,
    returning: Boolean,
    animated: Boolean,
    modifier: Modifier,
    content: @Composable (Destination) -> Unit,
) {
    AnimatedContent(
        targetState = destination,
        modifier = modifier.clipToBounds(),
        transitionSpec = {
            val detail = if (returning) initialState.isDetail else targetState.isDetail
            when {
                !animated -> EnterTransition.None togetherWith ExitTransition.None
                detail -> {
                    val direction = if (returning) -1 else 1
                    val duration = if (returning) 240 else 280
                    val enter = slideInHorizontally(tween(duration, easing = MotionEase)) { direction * it / 16 }
                    val exit = slideOutHorizontally(tween(160, easing = MotionEase)) { -direction * it / 24 }
                    (enter + fadeIn(tween(175, delayMillis = 65))) togetherWith (exit + fadeOut(tween(90)))
                }
                else -> (fadeIn(tween(155, delayMillis = 65)) + slideInVertically(tween(220, easing = MotionEase)) { it / 48 }) togetherWith
                    fadeOut(tween(85))
            }.using(null)
        },
        label = "Page navigation",
    ) { route -> content(route) }
}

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
    theme: AppThemeMode = AppThemeMode.Light,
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
    var returning by remember { mutableStateOf(false) }
    fun open(destination: Destination) {
        if (destination != pages.last()) {
            returning = false
            pages.add(destination)
        }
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
            val narrow = maxWidth < 820.dp
            var collapsed by remember(narrow) { mutableStateOf(narrow) }
            val animated = nowPlayingPreferences.animated
            val expandedWidth = (maxWidth * .18f).coerceIn(164.dp, 216.dp)
            val sidebarWidth by animateDpAsState(
                if (collapsed) 64.dp else expandedWidth,
                tween(if (animated) 260 else 0, easing = MotionEase),
                label = "Navigation width",
            )
            val canvas = remember(colors) {
                Brush.linearGradient(listOf(colors.background, lerp(colors.background, colors.surface, .58f)))
            }
            SharedTransitionLayout(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize().background(canvas)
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
                        onBack = {
                            if (pages.size > 1) {
                                returning = true
                                pages.removeAt(pages.lastIndex)
                            }
                        },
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
                            collapsed = collapsed || sidebarWidth < 160.dp,
                            onToggle = { collapsed = !collapsed },
                            currentPage = currentPage,
                            onOpenPage = openPage,
                            playlists = if (profile == null) emptyList() else playlists.items,
                            selectedPlaylistId = if (profile == null) null else destination.playlistId,
                            onOpenPlaylist = openPlaylist,
                            modifier = Modifier.width(sidebarWidth).fillMaxHeight(),
                        )
                        PageTransition(destination, returning, animated, Modifier.weight(1f).fillMaxHeight()) { route ->
                            val discovery = route.discovery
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
                            } else if (route.page == AppPage.Dashboard) {
                                val history = listeningHistory?.collectAsState()?.value
                                val now by remember(playback) {
                                    playback.state.map { it.dashboardPlayback() }.distinctUntilChanged()
                                }.collectAsState(initial = playback.state.value.dashboardPlayback())
                                DashboardScreen(
                                    playbackLabel = now.label,
                                    state = dashboard.copy(
                                        currentTrack = if (playbackController == null) dashboard.currentTrack else now.track,
                                        recentTracks = history?.entries?.take(6)?.map { it.track } ?: dashboard.recentTracks,
                                    ),
                                    onOpenHistory = { openPage(AppPage.RecentlyPlayed) },
                                    onOpenNowPlaying = openNowPlaying,
                                    songs = neteaseAccount,
                                    onPlayTrack = playRecentTrack,
                                    durationStatistics = history?.durationStatistics,
                                    genreDurations = history?.genreDurations.orEmpty(),
                                    discovery = if (neteaseAccount != null && playbackController != null) {
                                        {
                                            DashboardDiscovery(neteaseAccount, signedIn, dailyTracks, roamingTracks) { playlist ->
                                                if (signedIn) {
                                                    if (playlist == DiscoveryPlaylist.Daily && !dailyTracks.loading) refreshDiscovery(playlist)
                                                    open(Destination(AppPage.Dashboard, discovery = playlist))
                                                } else {
                                                    loginOpen = true
                                                }
                                            }
                                        }
                                    } else null,
                                )
                            } else if (route.page == AppPage.Search) {
                                val search = neteaseAccount as? NeteaseSearch
                                val playTrack: (NeteasePlaylistTrack) -> Unit = { track ->
                                    if (profile == null) loginOpen = true
                                    else playback.perform(PlaybackAction.PlayNeteaseTrack(track))
                                }
                                when (val hit = route.searchDetail) {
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
                            } else if (route.page == AppPage.LocalPlaylists && localMusicLibrary != null) {
                                LocalMusicScreen(localMusicLibrary, chooseLocalMusicDirectory, playback::perform)
                            } else if (route.page == AppPage.RecentlyPlayed) {
                                val history = listeningHistory?.collectAsState()?.value ?: ListeningHistoryState()
                                ListeningHistoryScreen(history, neteaseAccount, playRecentTrack)
                            } else if (route.page == AppPage.Theme) {
                                ThemeScreen(library, ::updateLibrary, importTheme, exportTheme, themeStorageWarning)
                            } else if (route.page == AppPage.Settings) {
                                AppSettingsScreen(
                                    updateSettings = updateSettings,
                                    theme = theme,
                                    usesMiSans = usesMiSans,
                                    onTheme = onThemeChange,
                                    playback = playback,
                                    nowPlaying = nowPlayingPreferences,
                                    onNowPlaying = updateNowPlaying,
                                    account = neteaseAccount,
                                    profile = profile,
                                    playlists = playlists,
                                    onSignIn = { loginOpen = true },
                                    onOpenAudioOutput = onOpenAudioOutput,
                                )
                            } else if (route.page == AppPage.Playlists) {
                                val selected = playlists.items.firstOrNull { it.id == route.playlistId }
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
                            coverModifier = if (animated && playbackState.currentTrack != null) {
                                Modifier.sharedElementWithCallerManagedVisibility(
                                    rememberSharedContentState(CoverKey), visible = !nowPlayingOpen,
                                    boundsTransform = CoverBounds,
                                )
                            } else Modifier,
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
                // Keep the small and large transport controls from showing through each other.
                val backdrop by animateFloatAsState(
                    if (nowPlayingOpen) 1f else 0f,
                    when {
                        !animated -> tween(0)
                        nowPlayingOpen -> tween(115)
                        else -> tween(180, delayMillis = 140)
                    },
                    label = "Player backdrop",
                )
                Box(Modifier.fillMaxSize().drawBehind {
                    if (backdrop > 0f) drawRect(colors.background, alpha = backdrop)
                })
                AnimatedVisibility(
                    visible = nowPlayingOpen,
                    enter = if (animated) fadeIn(tween(260, delayMillis = 105, easing = MotionEase)) else EnterTransition.None,
                    exit = if (animated) fadeOut(tween(150)) else ExitTransition.None,
                ) {
                    NowPlayingScreen(
                        coverModifier = if (animated) {
                            Modifier.sharedElement(rememberSharedContentState(CoverKey), this, boundsTransform = CoverBounds)
                        } else Modifier,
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
        }
        if (loginOpen && neteaseAccount != null) {
            NeteaseSignInDialog(neteaseAccount) { loginOpen = false }
        }
        updateDialog()
    }
}
