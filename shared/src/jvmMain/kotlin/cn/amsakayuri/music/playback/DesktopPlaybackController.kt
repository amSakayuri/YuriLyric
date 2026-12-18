package cn.amsakayuri.music.playback

import androidx.compose.ui.graphics.ImageBitmap
import cn.amsakayuri.music.account.DesktopNeteaseAccount
import cn.amsakayuri.music.account.NeteasePlaylistTrack
import cn.amsakayuri.music.ui.DashboardTrack
import cn.amsakayuri.music.ui.AudioEffectPreset
import cn.amsakayuri.music.ui.AudioEffects
import cn.amsakayuri.music.ui.EqualizerFrequencies
import cn.amsakayuri.music.ui.LocalMusicTrack
import cn.amsakayuri.music.ui.PlaybackAction
import cn.amsakayuri.music.ui.PlaybackController
import cn.amsakayuri.music.ui.PlaybackOrder
import cn.amsakayuri.music.ui.PlaybackPreferences
import cn.amsakayuri.music.ui.PlaybackQuality
import cn.amsakayuri.music.ui.PlaybackSpeed
import cn.amsakayuri.music.ui.PlaybackState
import cn.amsakayuri.music.ui.RoamingRequest
import javafx.application.Platform
import javafx.scene.media.Media
import javafx.scene.media.MediaPlayer
import javafx.scene.media.AudioSpectrumListener
import javafx.util.Duration
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DesktopPlaybackController(
    private val scope: CoroutineScope,
    private val account: DesktopNeteaseAccount,
    private val listeningHistory: DesktopListeningHistory? = null,
    preferences: PlaybackPreferences = PlaybackPreferences(),
    resume: PlaybackResume? = null,
) : PlaybackController {
    private data class QueueTrack(val display: DashboardTrack, val local: LocalMusicTrack? = null) {
        val id: Long get() = checkNotNull(display.queueId)
    }

    private val tracks = resume?.queue.orEmpty().mapIndexed { index, entry ->
        val local = entry.localTrack
        if (local != null) {
            QueueTrack(DashboardTrack(local.title, "", durationMs = entry.localDurationMs, queueId = -index.toLong() - 1), local)
        } else QueueTrack(checkNotNull(entry.track).presentation())
    }.toMutableList()
    private var sourcePlaylistId = resume?.sourcePlaylistId
    private val restoredIndex = resume?.currentIndex ?: -1
    private val restoredTrack = tracks.getOrNull(restoredIndex)
    private val playback = MutableStateFlow(PlaybackState(
        order = preferences.order, volume = preferences.volume, muted = preferences.muted,
        quality = preferences.quality, speed = preferences.speed,
        effects = preferences.effects,
        queue = tracks.map { it.display },
        currentIndex = restoredIndex,
        currentNeteaseTrackId = restoredTrack?.display?.neteaseId,
        positionMs = resume?.positionMs ?: 0,
        nextTrackId = resume?.nextIndex?.let { tracks.getOrNull(it)?.id },
        roaming = resume?.roaming == true && restoredTrack != null,
    ))
    override val state = playback.asStateFlow()
    private val energy = MutableStateFlow(0f)
    override val audioEnergy = energy.asStateFlow()
    private var resumePending = restoredTrack != null
    private var playOnLoad = true
    private val playedTrackIds = ArrayDeque<Long>()
    private var historyIndex = -1
    private var loadJob: Job? = null
    private var coverJob: Job? = null
    private var roamingJob: Job? = null
    private var roamingAdvanceFrom: Long? = null
    private val albumCovers = mutableMapOf<String, ImageBitmap>()
    private val albumCoverJobs = mutableMapOf<String, Job>()
    private var shuffleNextId: Long? = null
    private var generation = 0
    private var fxStarted = false
    private var spectrumFps: Int? = null
    private var player: MediaPlayer? = null // JavaFX thread only.
    private var listeningProgress: ListeningProgress? = null // JavaFX thread only.
    private var playerFile: File? = null // JavaFX thread only.

    init {
        restoredTrack?.let { loadCover(it.display.coverUrl, generation) }
        scope.launch {
            state.distinctUntilChanged { old, new ->
                old.queue === new.queue && old.currentIndex == new.currentIndex && old.order == new.order &&
                    old.nextTrackId == new.nextTrackId && old.playing == new.playing
            }.collect(::preloadAlbumCovers)
        }
        scope.launch {
            account.likedTrackIds.collect { ids ->
                playback.update { it.copy(liked = it.currentNeteaseTrackId in ids) }
            }
        }
        scope.launch {
            var signedIn = account.profile.value != null
            account.profile.collect {
                if (signedIn && it == null) {
                    if (tracks.any { track -> track.display.neteaseId != null }) clearQueue() else stopRoaming()
                }
                signedIn = it != null
            }
        }
    }

    override fun perform(action: PlaybackAction) {
        val current = playback.value
        when (action) {
            is PlaybackAction.PlayNeteaseTrack -> {
                stopRoaming()
                var index = tracks.indexOfFirst { it.id == action.track.id }
                if (index < 0) {
                    index = tracks.size
                    val display = action.track.presentation(action.cover)
                    tracks.add(QueueTrack(display))
                    playback.update { it.copy(queue = it.queue + display) }
                }
                startTrack(index)
            }
            is PlaybackAction.PlayNeteasePlaylist -> {
                val playlist = action.tracks.distinctBy { it.id }
                if (playlist.isEmpty()) return
                val index = when {
                    action.startTrackId != null -> playlist.indexOfFirst { it.id == action.startTrackId }
                    action.shuffle -> playlist.indices.random()
                    else -> 0
                }
                if (index < 0) return
                replaceQueue(
                    playlist.map { track ->
                        QueueTrack(track.presentation(action.startCover.takeIf { track.id == action.startTrackId }))
                    },
                    index,
                    action.shuffle,
                    sourcePlaylistId = action.sourcePlaylistId,
                )
            }
            is PlaybackAction.PlayLocalPlaylist -> {
                if (action.startIndex !in action.tracks.indices) return
                val queue = action.tracks.mapIndexed { index, track ->
                    QueueTrack(DashboardTrack(track.title, "", queueId = -index.toLong() - 1), track)
                }
                replaceQueue(queue, action.startIndex, shuffle = false)
            }
            is PlaybackAction.PlayQueueItem -> startTrack(action.index)
            is PlaybackAction.MoveQueueTrack -> moveTrack(action.trackId, action.targetId)
            is PlaybackAction.PlayNext -> {
                val index = tracks.indexOfFirst { it.id == action.trackId }
                if (index >= 0 && index != current.currentIndex) {
                    val target = current.currentIndex + if (index < current.currentIndex) 0 else 1
                    tracks.getOrNull(target)?.let { moveTrack(action.trackId, it.id) }
                    playback.update { it.copy(nextTrackId = action.trackId) }
                }
            }
            PlaybackAction.ClearQueue -> clearQueue()
            is PlaybackAction.RemoveQueueTrack -> removeTrack(action.trackId)
            is PlaybackAction.PlayRoaming -> playRoaming(action)
            PlaybackAction.RefillRoaming -> if (current.roaming) requestRoaming()
            PlaybackAction.Next -> {
                if (!playNextFromHistory(current)) {
                    val next = nextIndex(current)
                    if (next != null) startTrack(next)
                    else if (current.roaming) requestRoaming(advanceFrom = current.currentTrack?.queueId)
                }
            }
            PlaybackAction.Previous -> {
                val previous = previousHistoryEntry(current)
                if (previous != null) historyIndex = previous.first
                val index = previous?.second ?: previousIndex(current)
                if (index == null) seek(0) else startTrack(index)
            }
            PlaybackAction.TogglePlaying -> togglePlayback(current)
            PlaybackAction.ToggleLike -> current.currentNeteaseTrackId?.let { trackId ->
                scope.launch {
                    try {
                        account.toggleTrackLike(trackId)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        if (playback.value.currentNeteaseTrackId == trackId) {
                            playback.update { it.copy(error = "未能更新喜欢状态") }
                        }
                    }
                }
            }
            PlaybackAction.CycleOrder -> playback.update { it.copy(order = it.order.next()) }
            is PlaybackAction.SetOrder -> playback.update { it.copy(order = action.order) }
            is PlaybackAction.SetQuality -> changeQuality(action.quality, current)
            is PlaybackAction.SetSpeed -> changeSpeed(action.speed)
            is PlaybackAction.SetEffectPreset -> changeEffects(current.effects.copy(preset = action.preset))
            is PlaybackAction.SetEqualizerBand -> changeEffects(current.effects.adjustBand(action.index, action.gainDb))
            PlaybackAction.ResetEqualizer -> changeEffects(AudioEffects(AudioEffectPreset.Custom))
            PlaybackAction.ToggleMute -> {
                val volume = if (current.volume == 0f) 0.75f else current.volume
                changeVolume(volume, current.volume != 0f && !current.muted)
            }
            is PlaybackAction.SetVolume -> changeVolume(action.volume.coerceIn(0f, 1f), muted = false)
            is PlaybackAction.AdjustVolume -> current.adjustedVolume(action.delta)?.let { changeVolume(it, muted = false) }
            is PlaybackAction.SetMuted -> changeVolume(current.volume, muted = action.muted)
            is PlaybackAction.Seek -> seek(action.positionMs)
        }
    }

    private fun replaceQueue(
        queue: List<QueueTrack>,
        index: Int,
        shuffle: Boolean,
        sourcePlaylistId: Long? = null,
        roaming: Boolean = false,
    ) {
        if (!roaming) stopRoaming()
        this.sourcePlaylistId = sourcePlaylistId
        tracks.clear()
        tracks.addAll(queue)
        clearPlaybackHistory()
        val order = when {
            shuffle -> PlaybackOrder.Shuffle
            playback.value.order == PlaybackOrder.RepeatAll -> PlaybackOrder.RepeatAll
            else -> PlaybackOrder.Sequential
        }
        startTrack(index, replacementQueue = queue.map { it.display },
            order = if (roaming) playback.value.order else order, roaming = roaming)
    }

    private fun playRoaming(action: PlaybackAction.PlayRoaming) {
        if (playback.value.roaming) {
            val index = action.startTrackId?.let { id -> tracks.indexOfFirst { it.id == id } } ?: 0
            startTrack(index)
            return
        }
        val batch = action.tracks.distinctBy { it.id }
        val index = action.startTrackId?.let { id -> batch.indexOfFirst { it.id == id } } ?: 0
        if (index !in batch.indices) return
        val queue = batch.map { track ->
            QueueTrack(track.presentation(action.startCover.takeIf { track.id == batch[index].id }))
        }
        replaceQueue(queue, index, shuffle = false, roaming = true)
    }

    private fun requestRoaming(advanceFrom: Long? = null) {
        if (advanceFrom != null) roamingAdvanceFrom = advanceFrom
        if (roamingJob?.isActive == true) return
        playback.update { it.copy(roamingRequest = RoamingRequest.Loading) }
        roamingJob = scope.launch {
            try {
                val batch = account.loadRoamingTracks()
                ensureActive()
                val existingIds = tracks.mapTo(HashSet()) { it.id }
                val additions = batch.filter { it.id !in existingIds }.map { QueueTrack(it.presentation()) }
                if (additions.isEmpty()) playback.update { it.copy(roamingRequest = RoamingRequest.Empty) }
                else appendRoamingTracks(additions)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                playback.update { it.copy(roamingRequest = RoamingRequest.Failed) }
            } finally {
                if (currentCoroutineContext().isActive) {
                    roamingJob = null
                    roamingAdvanceFrom = null
                    playback.update { state ->
                        if (state.roamingRequest == RoamingRequest.Loading) state.copy(roamingRequest = RoamingRequest.Idle) else state
                    }
                }
            }
        }
    }

    private fun appendRoamingTracks(additions: List<QueueTrack>) {
        val current = playback.value
        val advance = roamingAdvanceFrom != null && roamingAdvanceFrom == current.currentTrack?.queueId
        val trim = (current.currentIndex - 12).coerceAtLeast(0)
        tracks.subList(0, trim).clear()
        tracks.addAll(additions)
        playback.update {
            it.copy(queue = it.queue.drop(trim) + additions.map { track -> track.display }, currentIndex = it.currentIndex - trim)
        }
        if (advance) nextIndex(playback.value)?.let(::startTrack)
    }

    private fun stopRoaming() {
        roamingJob?.cancel()
        roamingJob = null
        roamingAdvanceFrom = null
        playback.update { it.copy(roaming = false, roamingRequest = RoamingRequest.Idle) }
    }

    private fun moveTrack(trackId: Long, targetId: Long) {
        val from = tracks.indexOfFirst { it.id == trackId }
        val to = tracks.indexOfFirst { it.id == targetId }
        if (from < 0 || to < 0 || from == to) return
        tracks.add(to, tracks.removeAt(from))
        playback.update { current ->
            val queue = current.queue.toMutableList()
            queue.add(to, queue.removeAt(from))
            current.copy(queue = queue, currentIndex = tracks.indexOfFirst { it.id == current.currentTrack?.queueId })
        }
    }

    private fun removeTrack(trackId: Long) {
        val index = tracks.indexOfFirst { it.id == trackId }
        if (index < 0) return
        if (tracks.size == 1) {
            clearQueue()
            return
        }
        val wasCurrent = playback.value.currentTrack?.queueId == trackId
        val replacementId = if (wasCurrent) playback.value.nextTrackId else null
        tracks.removeAt(index)
        historyIndex -= (0..historyIndex).count { playedTrackIds[it] == trackId }
        playedTrackIds.removeAll { it == trackId }
        playback.update { current ->
            current.copy(
                queue = current.queue.toMutableList().apply { removeAt(index) },
                currentIndex = tracks.indexOfFirst { it.id == current.currentTrack?.queueId },
                currentNeteaseTrackId = current.currentNeteaseTrackId.takeUnless { wasCurrent },
                albumArtwork = current.albumArtwork.takeUnless { wasCurrent },
                nextTrackId = current.nextTrackId.takeUnless { it == trackId },
            )
        }
        if (wasCurrent) {
            val replacement = tracks.indexOfFirst { it.id == replacementId }
            startTrack(if (replacement >= 0) replacement else index.coerceAtMost(tracks.lastIndex))
        }
    }

    override fun observeAudioEnergy(framesPerSecond: Int?) {
        val fps = framesPerSecond?.coerceIn(12, 60)
        if (spectrumFps == fps) return
        spectrumFps = fps
        if (fps == null) energy.value = 0f
        if (fxStarted) onFx { player?.let { configureSpectrum(it, fps) } }
    }

    private fun configureSpectrum(target: MediaPlayer, fps: Int?) {
        if (fps == null) {
            target.audioSpectrumListener = null
            energy.value = 0f
            return
        }
        target.audioSpectrumNumBands = 32
        target.audioSpectrumInterval = 1.0 / fps
        target.audioSpectrumListener = AudioSpectrumListener { _, _, magnitudes, _ ->
            val bandCount = minOf(5, magnitudes.size)
            if (bandCount == 0) return@AudioSpectrumListener
            var sum = 0f
            for (band in 0 until bandCount) sum += magnitudes[band]
            val bass = sum / bandCount
            val level = ((bass + 60f) / 60f).coerceIn(0f, 1f)
            energy.value += (level - energy.value) * 0.42f
        }
    }

    private fun startTrack(
        index: Int,
        replacementQueue: List<DashboardTrack>? = null,
        order: PlaybackOrder? = null,
        initialPositionMs: Long = 0,
        playWhenReady: Boolean = true,
        qualityCeiling: PlaybackQuality = playback.value.quality,
        roaming: Boolean = playback.value.roaming,
    ) {
        val track = tracks.getOrNull(index) ?: return
        if (!roaming && roamingJob != null) stopRoaming()
        roamingAdvanceFrom = null
        if (replacementQueue != null || track.id != playback.value.currentTrack?.queueId) shuffleNextId = null
        resumePending = false
        playOnLoad = playWhenReady
        val request = ++generation
        loadJob?.cancel()
        coverJob?.cancel()
        energy.value = 0f
        if (fxStarted) onFx(::disposePlayer)
        playback.update {
            it.copy(
                queue = replacementQueue ?: it.queue,
                order = order ?: it.order,
                currentIndex = index, currentNeteaseTrackId = track.display.neteaseId, positionMs = initialPositionMs,
                playing = false, loading = true, error = null, liked = track.display.neteaseId in account.likedTrackIds.value,
                loadedQuality = null,
                nextTrackId = it.nextTrackId.takeUnless { replacementQueue != null || it == track.id },
                albumArtwork = albumCovers[track.display.coverUrl],
                roaming = roaming,
            )
        }
        loadCover(track.display.coverUrl, request)
        loadJob = scope.launch {
            try {
                val localUri = track.local?.let { File(it.path).toURI().toString() }
                val qualities = if (localUri != null) listOf(null)
                    else PlaybackQuality.entries.subList(0, qualityCeiling.ordinal + 1).asReversed()
                for (quality in qualities) {
                    val uri = if (quality == null) checkNotNull(localUri)
                        else account.resolvePlaybackUrl(track.id, quality) ?: continue
                    var pendingFile: File? = null
                    try {
                        val playableUri = withContext(Dispatchers.IO) {
                            prepareAudio(uri) { pendingFile = it }
                        }
                        if (generation != request) return@launch
                        val settings = playback.value
                        val file = pendingFile
                        val fps = spectrumFps
                        onFx { attach(playableUri, file, request, settings, fps, initialPositionMs, playWhenReady, quality) }
                        pendingFile = null
                        return@launch
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        // A lower tier may use a different audio format or source.
                    } finally {
                        pendingFile?.delete()
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // A request failure ends this load attempt.
            }
            playbackFailed(request)
        }
    }

    private fun loadCover(url: String?, request: Int) {
        if (url == null || playback.value.currentTrack?.artwork != null) return
        coverJob = scope.launch {
            val cover = account.loadTrackCover(url) ?: return@launch
            if (generation == request) updateCurrentTrack { it.copy(artwork = cover) }
        }
    }

    private fun preloadAlbumCovers(current: PlaybackState) {
        val urls = if (current.currentTrack == null) emptySet() else {
            val previous = previousHistoryEntry(current)?.second ?: previousIndex(current)
            val next = nextHistoryEntry(current)?.second ?: nextIndex(current)
            listOfNotNull(current.currentTrack?.coverUrl, current.queue.getOrNull(previous ?: -1)?.coverUrl,
                current.queue.getOrNull(next ?: -1)?.coverUrl).filter(String::isNotBlank).toSet()
        }
        for (url in albumCoverJobs.keys - urls) albumCoverJobs.remove(url)?.cancel()
        albumCovers.keys.retainAll(urls)
        for (url in urls) {
            if (url in albumCoverJobs) continue
            albumCoverJobs[url] = scope.launch {
                val artwork = account.loadAlbumCover(url) ?: return@launch
                ensureActive()
                albumCovers[url] = artwork
                playback.update {
                    if (it.currentTrack?.coverUrl == url) it.copy(albumArtwork = artwork) else it
                }
            }
        }
    }

    private suspend fun prepareAudio(source: String, setFile: (File) -> Unit): String {
        val uri = URI.create(source)
        if (uri.scheme == "file") {
            val input = File(uri)
            if (!input.extension.equals("flac", ignoreCase = true)) return source
            val output = temporaryAudio(".wav", setFile)
            input.inputStream().buffered().use { decodeFlac(it, output) }
            return output.toURI().toString()
        }
        check(uri.scheme == "http" || uri.scheme == "https") { "Unsupported media URL" }
        val secureUri = if (uri.scheme == "http" && uri.host?.endsWith(".music.126.net") == true) {
            URI.create("https:${uri.rawSchemeSpecificPart}")
        } else {
            uri
        }
        val connection = secureUri.toURL().openConnection() as HttpURLConnection
        connection.connectTimeout = 8_000
        connection.readTimeout = 8_000
        try {
            val suffix = when (connection.contentType?.substringBefore(';')?.trim()?.lowercase()) {
                "audio/flac", "audio/x-flac" -> ".flac"
                "audio/mpeg", "audio/mp3" -> ".mp3"
                "audio/mp4", "audio/x-m4a" -> ".m4a"
                "audio/wav", "audio/x-wav" -> ".wav"
                else -> uri.path?.substringAfterLast('.', "")?.lowercase()
                    ?.takeIf { it in setOf("mp3", "m4a", "wav", "mp4", "flac") }?.let { ".$it" }
            }
            return connection.inputStream.buffered().use { input ->
                input.mark(4)
                val flac = input.readNBytes(4).contentEquals("fLaC".encodeToByteArray()) || suffix == ".flac"
                input.reset()
                val file = temporaryAudio(if (flac) ".wav" else suffix ?: throw IOException("Unsupported audio format"), setFile)
                if (flac) decodeFlac(input, file) else downloadAudio(input, file)
                file.toURI().toString()
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun temporaryAudio(suffix: String, setFile: (File) -> Unit): File =
        File.createTempFile("yurilyric-audio-", suffix).also {
            it.deleteOnExit()
            setFile(it)
        }

    private suspend fun downloadAudio(input: InputStream, file: File) {
        file.outputStream().use { output ->
            val buffer = ByteArray(32 * 1024)
            while (true) {
                currentCoroutineContext().ensureActive()
                val count = input.read(buffer)
                if (count < 0) break
                output.write(buffer, 0, count)
            }
        }
    }

    private fun attach(
        uri: String,
        file: File?,
        request: Int,
        settings: PlaybackState,
        fps: Int?,
        initialPositionMs: Long,
        playWhenReady: Boolean,
        quality: PlaybackQuality?,
    ) {
        playerFile = file
        fun fail() = mediaFailed(request, quality)
        try {
            val media = Media(uri)
            val next = MediaPlayer(media)
            player = next
            val historyTrack = settings.currentTrack
            val progress = if (listeningHistory != null && historyTrack?.neteaseId != null) ListeningProgress() else null
            listeningProgress = progress
            configureSpectrum(next, fps)
            val preferences = playback.value.preferences
            next.volume = preferences.volume.toDouble()
            next.isMute = preferences.muted
            next.rate = preferences.speed.rate
            applyEffects(next, preferences.effects)
            next.setOnReady {
                val duration = next.totalDuration.toMillis()
                val start = if (duration.isFinite() && duration > 0 && initialPositionMs >= duration) {
                    if (playWhenReady) 0 else duration.toLong()
                } else initialPositionMs
                if (initialPositionMs > 0) {
                    progress?.seek(start, System.nanoTime())
                    next.seek(Duration.millis(start.toDouble()))
                }
                notifyOnUi(request) {
                    if (duration.isFinite() && duration > 0) updateCurrentTrack { it.copy(durationMs = duration.toLong()) }
                    playback.update {
                        it.copy(
                            loading = playWhenReady,
                            positionMs = if (initialPositionMs > 0) start else it.positionMs,
                            loadedQuality = quality,
                        )
                    }
                }
                if (initialPositionMs > 0 && playWhenReady) next.play()
            }
            next.currentTimeProperty().addListener { _, _, time ->
                val millis = time.toMillis().toLong().coerceAtLeast(0)
                if (progress != null && historyTrack != null) {
                    progress.advance(millis, System.nanoTime(), next.status == MediaPlayer.Status.PLAYING, next.currentRate)?.let {
                        listeningHistory?.record(historyTrack, it)
                    }
                }
                notifyOnUi(request) { playback.update { it.copy(positionMs = millis) } }
            }
            next.setOnPlaying {
                notifyOnUi(request) {
                    val current = playback.value
                    if (!current.roaming) settings.currentTrack?.queueId?.let(::recordPlayedTrack)
                    playback.update { it.copy(playing = true, loading = false) }
                    if (current.roaming && current.roamingRequest == RoamingRequest.Idle && current.currentIndex >= tracks.lastIndex - 1) {
                        requestRoaming()
                    }
                }
            }
            next.setOnPaused {
                progress?.interrupt()
                notifyOnUi(request) { playback.update { it.copy(playing = false) } }
            }
            next.setOnStalled { progress?.interrupt() }
            next.setOnEndOfMedia { notifyOnUi(request) { endTrack() } }
            next.setOnError(::fail)
            media.setOnError(::fail)
            if (initialPositionMs == 0L && playWhenReady) next.play()
        } catch (_: Exception) {
            fail()
        }
    }

    private fun mediaFailed(request: Int, quality: PlaybackQuality?) {
        notifyOnUi(request) {
            val lowerQuality = quality?.let { PlaybackQuality.entries.getOrNull(it.ordinal - 1) }
            if (lowerQuality == null) {
                onFx(::disposePlayer)
                playbackFailed(request)
            } else {
                val current = playback.value
                startTrack(
                    current.currentIndex,
                    initialPositionMs = current.positionMs,
                    playWhenReady = current.playing || (current.loading && playOnLoad),
                    qualityCeiling = lowerQuality,
                )
            }
        }
    }

    private fun notifyOnUi(request: Int, action: () -> Unit) {
        scope.launch { if (request == generation) action() }
    }

    private fun changeEffects(effects: AudioEffects) {
        if (effects == playback.value.effects) return
        playback.update { it.copy(effects = effects) }
        if (fxStarted) onFx { player?.let { applyEffects(it, playback.value.effects) } }
    }

    private fun applyEffects(target: MediaPlayer, effects: AudioEffects) {
        val equalizer = target.audioEqualizer
        if (effects.preset == AudioEffectPreset.Original) {
            equalizer.isEnabled = false
            return
        }
        val gains = effects.appliedGains()
        for (band in equalizer.bands) {
            val index = EqualizerFrequencies.indexOf(band.centerFrequency.toInt())
            if (index >= 0) band.gain = gains[index].toDouble()
        }
        equalizer.isEnabled = true
    }

    private fun changeQuality(quality: PlaybackQuality, current: PlaybackState) {
        if (quality == current.quality) return
        playback.update { it.copy(quality = quality) }
        if (resumePending || current.currentNeteaseTrackId == null) return
        startTrack(
            current.currentIndex,
            initialPositionMs = current.positionMs,
            playWhenReady = current.playing || (current.loading && playOnLoad),
        )
    }

    private fun togglePlayback(current: PlaybackState) {
        val track = current.currentTrack ?: return
        if (current.loading) return
        if (resumePending || current.error == "无法播放这首歌曲") {
            startTrack(current.currentIndex, initialPositionMs = current.positionMs)
            return
        }
        onFx {
            player?.let {
                if (it.status == MediaPlayer.Status.PLAYING) it.pause()
                else {
                    val duration = track.durationMs
                    if (duration > 0 && current.positionMs >= duration) restart(it)
                    it.play()
                }
            }
        }
    }

    private fun endTrack() {
        val current = playback.value
        if (playNextFromHistory(current)) return
        val next = if (!current.roaming && current.order == PlaybackOrder.RepeatOne && current.nextTrackId == null) {
            current.currentIndex
        } else nextIndex(current)
        when {
            next == null -> {
                playback.update { it.copy(playing = false, positionMs = it.currentTrack?.durationMs ?: it.positionMs) }
                if (current.roaming) requestRoaming(advanceFrom = current.currentTrack?.queueId)
            }
            next == current.currentIndex -> onFx { player?.let { restart(it); it.play() } }
            else -> startTrack(next)
        }
    }

    private fun nextIndex(current: PlaybackState): Int? {
        val next = current.nextTrackId?.let { id -> tracks.indexOfFirst { it.id == id } } ?: -1
        if (next >= 0) return next
        val following = current.currentIndex + 1
        if (current.roaming) return following.takeIf { it in tracks.indices }
        return when {
            current.order == PlaybackOrder.Shuffle -> {
                // Keep the random choice so preloading and playback target the same track.
                val planned = tracks.indexOfFirst { it.id == shuffleNextId }
                if (planned >= 0 && planned != current.currentIndex) planned
                else tracks.indices.filter { it != current.currentIndex }.randomOrNull()?.also { shuffleNextId = tracks[it].id }
            }
            following in tracks.indices -> following
            current.order == PlaybackOrder.RepeatAll && tracks.isNotEmpty() -> 0
            else -> null
        }
    }

    private fun previousIndex(current: PlaybackState): Int? = when {
        current.roaming -> (current.currentIndex - 1).takeIf { it in tracks.indices }
        current.order == PlaybackOrder.Shuffle -> null
        current.currentIndex > 0 -> current.currentIndex - 1
        current.currentIndex == 0 && current.order == PlaybackOrder.RepeatAll && tracks.size > 1 -> tracks.lastIndex
        else -> null
    }

    private fun previousHistoryEntry(current: PlaybackState): Pair<Int, Int>? =
        if (!current.roaming && current.order == PlaybackOrder.Shuffle) historyEntry(historyIndex downTo 0, current.currentTrack?.queueId)
        else null

    private fun playNextFromHistory(current: PlaybackState): Boolean {
        val (entryIndex, trackIndex) = nextHistoryEntry(current) ?: return false
        historyIndex = entryIndex
        startTrack(trackIndex)
        return true
    }

    private fun nextHistoryEntry(current: PlaybackState): Pair<Int, Int>? {
        val trackId = current.currentTrack?.queueId ?: return null
        if (current.roaming || current.order != PlaybackOrder.Shuffle || current.nextTrackId != null ||
            playedTrackIds.getOrNull(historyIndex) != trackId
        ) return null
        return historyEntry(historyIndex + 1..playedTrackIds.lastIndex, trackId)
    }

    private fun historyEntry(indices: IntProgression, currentTrackId: Long?): Pair<Int, Int>? {
        for (index in indices) {
            val trackId = playedTrackIds[index]
            if (trackId == currentTrackId) continue
            val trackIndex = tracks.indexOfFirst { it.id == trackId }
            if (trackIndex < 0) continue
            return index to trackIndex
        }
        return null
    }

    private fun recordPlayedTrack(trackId: Long) {
        if (playedTrackIds.getOrNull(historyIndex) == trackId) return
        while (playedTrackIds.lastIndex > historyIndex) playedTrackIds.removeLast()
        playedTrackIds.addLast(trackId)
        historyIndex = playedTrackIds.lastIndex
    }

    private fun clearPlaybackHistory() {
        playedTrackIds.clear()
        historyIndex = -1
    }

    private fun seek(positionMs: Long) {
        if (resumePending) {
            playback.update { it.copy(positionMs = positionMs.coerceAtLeast(0)) }
            return
        }
        if (fxStarted) onFx {
            listeningProgress?.seek(positionMs, System.nanoTime())
            player?.seek(Duration.millis(positionMs.toDouble()))
        }
    }

    private fun restart(player: MediaPlayer) {
        listeningProgress?.beginPlay()
        listeningProgress?.seek(0, System.nanoTime())
        player.seek(Duration.ZERO)
    }

    private fun changeVolume(volume: Float, muted: Boolean) {
        playback.update { it.copy(volume = volume, muted = muted) }
        if (fxStarted) onFx {
            player?.volume = volume.toDouble()
            player?.isMute = muted
        }
    }

    private fun changeSpeed(speed: PlaybackSpeed) {
        if (playback.value.speed == speed) return
        playback.update { it.copy(speed = speed) }
        if (fxStarted) onFx {
            listeningProgress?.interrupt()
            player?.rate = speed.rate
        }
    }

    private fun updateCurrentTrack(transform: (DashboardTrack) -> DashboardTrack) {
        playback.update { state ->
            val index = state.currentIndex
            state.copy(queue = state.queue.toMutableList().apply { this[index] = transform(this[index]) })
        }
    }

    private fun playbackFailed(request: Int) {
        if (request != generation) return
        val current = playback.value
        if (current.roaming && playOnLoad) {
            val next = nextIndex(current)
            if (next != null) {
                startTrack(next)
                return
            }
        }
        playback.update { it.copy(playing = false, loading = false, error = "无法播放这首歌曲", loadedQuality = null) }
    }

    private fun clearQueue() {
        stopRoaming()
        sourcePlaylistId = null
        resumePending = false
        generation++
        loadJob?.cancel()
        coverJob?.cancel()
        albumCoverJobs.values.forEach { it.cancel() }
        albumCoverJobs.clear()
        albumCovers.clear()
        shuffleNextId = null
        tracks.clear()
        clearPlaybackHistory()
        energy.value = 0f
        playback.update {
            it.copy(
                queue = emptyList(), currentIndex = -1, positionMs = 0, playing = false,
                currentNeteaseTrackId = null, liked = false, loading = false, error = null,
                nextTrackId = null, loadedQuality = null, albumArtwork = null,
            )
        }
        if (fxStarted) onFx(::disposePlayer)
    }

    fun resumeSnapshot(): PlaybackResume? {
        val current = playback.value
        if (current.currentTrack == null) return null
        val queue = current.queue.mapIndexed { index, display ->
            val local = tracks[index].local
            if (local != null) PlaybackResumeTrack(localTrack = local, localDurationMs = display.durationMs)
            else PlaybackResumeTrack(track = NeteasePlaylistTrack(
                checkNotNull(display.neteaseId), display.title, display.artist, display.album, display.coverUrl, display.durationMs,
            ))
        }
        return PlaybackResume(queue, current.currentIndex, current.positionMs, sourcePlaylistId,
            current.nextTrackId?.let { id -> tracks.indexOfFirst { it.id == id }.takeIf { it >= 0 } }, roaming = current.roaming)
    }

    fun close() {
        clearQueue()
        if (fxStarted) Platform.runLater { Platform.exit() }
    }

    private fun onFx(action: () -> Unit) {
        if (fxStarted) {
            Platform.runLater { action() }
        } else {
            Platform.startup {
                Platform.setImplicitExit(false)
                action()
            }
            fxStarted = true
        }
    }

    private fun disposePlayer() {
        player?.dispose()
        player = null
        listeningProgress = null
        playerFile?.delete()
        playerFile = null
    }

    private fun NeteasePlaylistTrack.presentation(cover: ImageBitmap? = null) =
        DashboardTrack(title, artist, cover, durationMs, id, coverUrl, album)
}
