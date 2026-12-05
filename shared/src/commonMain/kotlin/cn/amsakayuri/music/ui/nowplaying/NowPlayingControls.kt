package cn.amsakayuri.music.ui.nowplaying

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cn.amsakayuri.music.ui.PlaybackAction
import cn.amsakayuri.music.ui.PlaybackIconButton
import cn.amsakayuri.music.ui.PlaybackOptions
import cn.amsakayuri.music.ui.PlaybackState
import cn.amsakayuri.music.ui.TransportControls
import yurilyric.shared.generated.resources.Res
import yurilyric.shared.generated.resources.lucide_list_music

@Composable
internal fun NowPlayingControls(
    playback: State<PlaybackState>,
    onAction: (PlaybackAction) -> Unit,
    queueOpen: Boolean,
    onQueue: () -> Unit,
    animated: Boolean,
    modifier: Modifier = Modifier,
) {
    val state = playback.value
    val inactiveTrack = MaterialTheme.colorScheme.onSurface.copy(alpha = .22f)
    BoxWithConstraints(
        modifier.background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        val options: @Composable () -> Unit = {
            PlaybackOptions(state, onAction, animateIcons = animated) {
                PlaybackIconButton(Res.drawable.lucide_list_music, "播放队列", onQueue, active = queueOpen)
            }
        }
        if (maxWidth >= 560.dp) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(26.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(142.dp))
                TransportControls(state, onAction, Modifier.weight(1f), inactiveTrack, animated, animateProgress = animated)
                options()
            }
        } else {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                TransportControls(state, onAction, Modifier.widthIn(max = 460.dp).fillMaxWidth(),
                    inactiveTrack, animated, animateProgress = animated)
                options()
            }
        }
    }
}
