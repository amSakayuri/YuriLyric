package cn.amsakayuri.music.ui

import androidx.compose.ui.graphics.ImageBitmap
import cn.amsakayuri.music.account.NeteasePlaylistTrack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class PlaybackOrder(val label: String) {
    Sequential("列表顺序播放"),
    Shuffle("列表乱序播放"),
    RepeatAll("列表循环"),
    RepeatOne("单曲循环");

    internal fun next(): PlaybackOrder = when (this) {
        Sequential -> Shuffle
        Shuffle -> RepeatAll
        RepeatAll -> RepeatOne
        RepeatOne -> Sequential
    }
}

enum class PlaybackQuality(val label: String) {
    Standard("标准"),
    Higher("较高"),
    High("极高"),
    Lossless("无损"),
    HiRes("Hi-Res"),
    Enhanced("高清臻音"),
    DolbyAtmos("杜比全景声"),
    Vivid("臻音全景声"),
    Master("超清母带"),
    Surround("沉浸环绕声"),
}

enum class PlaybackSpeed(val label: String, val rate: Double) {
    Slow("0.75×", 0.75),
    Normal("1.0×", 1.0),
    Faster("1.25×", 1.25),
    Fast("1.5×", 1.5),
    Double("2.0×", 2.0),
}

data class PlaybackPreferences(
    val volume: Float = 0.75f,
    val muted: Boolean = false,
    val order: PlaybackOrder = PlaybackOrder.Sequential,
    val quality: PlaybackQuality = PlaybackQuality.Standard,
    val speed: PlaybackSpeed = PlaybackSpeed.Normal,
    val effects: AudioEffects = AudioEffects(),
)

enum class RoamingRequest { Idle, Loading, Empty, Failed }

data class PlaybackState(
    val queue: List<DashboardTrack> = emptyList(),
    val currentIndex: Int = -1,
    val positionMs: Long = 0,
    val playing: Boolean = false,
    val liked: Boolean = false,
    val order: PlaybackOrder = PlaybackOrder.Sequential,
    val volume: Float = 0.75f,
    val muted: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null,
    val currentNeteaseTrackId: Long? = null,
    val nextTrackId: Long? = null,
    val quality: PlaybackQuality = PlaybackQuality.Standard,
    val speed: PlaybackSpeed = PlaybackSpeed.Normal,
    val loadedQuality: PlaybackQuality? = null,
    val effects: AudioEffects = AudioEffects(),
    val albumArtwork: ImageBitmap? = null,
    val roaming: Boolean = false,
    val roamingRequest: RoamingRequest = RoamingRequest.Idle,
) {
    val currentTrack: DashboardTrack? get() = queue.getOrNull(currentIndex)
    val preferences: PlaybackPreferences get() = PlaybackPreferences(volume, muted, order, quality, speed, effects)
    internal val audibleVolume: Float get() = if (muted) 0f else volume.coerceIn(0f, 1f)

    internal fun adjustedVolume(delta: Float): Float? =
        (audibleVolume + delta).coerceIn(0f, 1f).takeUnless { it == audibleVolume }
}

sealed interface PlaybackAction {
    data object TogglePlaying : PlaybackAction
    data object Previous : PlaybackAction
    data object Next : PlaybackAction
    data object RefillRoaming : PlaybackAction
    data object ToggleLike : PlaybackAction
    data object CycleOrder : PlaybackAction
    data class SetOrder(val order: PlaybackOrder) : PlaybackAction
    data class SetQuality(val quality: PlaybackQuality) : PlaybackAction
    data class SetSpeed(val speed: PlaybackSpeed) : PlaybackAction
    data class SetEffectPreset(val preset: AudioEffectPreset) : PlaybackAction
    data class SetEqualizerBand(val index: Int, val gainDb: Int) : PlaybackAction
    data object ResetEqualizer : PlaybackAction
    data object ToggleMute : PlaybackAction
    data class SetMuted(val muted: Boolean) : PlaybackAction
    data class Seek(val positionMs: Long) : PlaybackAction
    data class SetVolume(val volume: Float) : PlaybackAction
    data class AdjustVolume(val delta: Float) : PlaybackAction
    data class PlayQueueItem(val index: Int) : PlaybackAction
    data class MoveQueueTrack(val trackId: Long, val targetId: Long) : PlaybackAction
    data class PlayNext(val trackId: Long) : PlaybackAction
    data object ClearQueue : PlaybackAction
    data class RemoveQueueTrack(val trackId: Long) : PlaybackAction
    data class PlayNeteaseTrack(val track: NeteasePlaylistTrack, val cover: ImageBitmap? = null) : PlaybackAction
    data class PlayLocalPlaylist(val tracks: List<LocalMusicTrack>, val startIndex: Int = 0) : PlaybackAction
    data class PlayRoaming(
        val tracks: List<NeteasePlaylistTrack>,
        val startTrackId: Long? = null,
        val startCover: ImageBitmap? = null,
    ) : PlaybackAction
    data class PlayNeteasePlaylist(
        val tracks: List<NeteasePlaylistTrack>,
        val shuffle: Boolean,
        val startTrackId: Long? = null,
        val startCover: ImageBitmap? = null,
        val sourcePlaylistId: Long? = null,
    ) : PlaybackAction
}

interface PlaybackController {
    val state: StateFlow<PlaybackState>
    val audioEnergy: StateFlow<Float> get() = SilentAudioEnergy
    fun observeAudioEnergy(framesPerSecond: Int?) {}
    fun perform(action: PlaybackAction)
}

private val SilentAudioEnergy = MutableStateFlow(0f).asStateFlow()

/** Keeps transport preferences while no audio source is connected. */
internal class IdlePlaybackController : PlaybackController {
    private val playback = MutableStateFlow(PlaybackState())
    override val state = playback.asStateFlow()

    override fun perform(action: PlaybackAction) {
        playback.update { current ->
            when (action) {
                PlaybackAction.CycleOrder -> current.copy(order = current.order.next())
                is PlaybackAction.SetOrder -> current.copy(order = action.order)
                is PlaybackAction.SetQuality -> current.copy(quality = action.quality)
                is PlaybackAction.SetSpeed -> current.copy(speed = action.speed)
                is PlaybackAction.SetEffectPreset -> current.copy(effects = current.effects.copy(preset = action.preset))
                is PlaybackAction.SetEqualizerBand -> current.copy(effects = current.effects.adjustBand(action.index, action.gainDb))
                PlaybackAction.ResetEqualizer -> current.copy(effects = AudioEffects(AudioEffectPreset.Custom))
                PlaybackAction.ToggleMute -> when {
                    current.volume == 0f -> current.copy(volume = 0.75f, muted = false)
                    else -> current.copy(muted = !current.muted)
                }
                is PlaybackAction.SetVolume -> current.copy(volume = action.volume.coerceIn(0f, 1f), muted = false)
                is PlaybackAction.AdjustVolume -> current.adjustedVolume(action.delta)
                    ?.let { current.copy(volume = it, muted = false) } ?: current
                is PlaybackAction.SetMuted -> current.copy(muted = action.muted)
                else -> current
            }
        }
    }
}
