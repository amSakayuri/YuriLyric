package cn.amsakayuri.music.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.painterResource
import yurilyric.shared.generated.resources.Res
import yurilyric.shared.generated.resources.lucide_arrows_right
import yurilyric.shared.generated.resources.lucide_heart
import yurilyric.shared.generated.resources.lucide_heart_filled
import yurilyric.shared.generated.resources.lucide_repeat
import yurilyric.shared.generated.resources.lucide_repeat_1
import yurilyric.shared.generated.resources.lucide_shuffle

@Composable
internal fun PlaybackHeartIcon(liked: Boolean, animated: Boolean) {
    val duration = if (animated) 200 else 0
    val filled by animateFloatAsState(
        if (liked) 1f else 0f, tween(duration), label = "Playback heart fill",
    )
    val tint by animateColorAsState(
        if (liked) MaterialTheme.colorScheme.primary else LocalContentColor.current,
        tween(duration),
        label = "Playback heart tint",
    )
    Box(Modifier.size(16.dp)) {
        Icon(
            painterResource(Res.drawable.lucide_heart),
            contentDescription = null,
            modifier = Modifier.matchParentSize(),
            tint = tint,
        )
        Icon(
            painterResource(Res.drawable.lucide_heart_filled),
            contentDescription = null,
            modifier = Modifier.matchParentSize().drawWithContent {
                if (filled > 0f) {
                    clipRect(top = size.height * (1f - filled)) { this@drawWithContent.drawContent() }
                }
            },
            tint = tint,
        )
    }
}

@Composable
internal fun PlaybackOrderIcon(order: PlaybackOrder, animated: Boolean) {
    val glyph: @Composable (PlaybackOrder) -> Unit = { mode ->
        val resource = when (mode) {
            PlaybackOrder.Sequential -> Res.drawable.lucide_arrows_right
            PlaybackOrder.Shuffle -> Res.drawable.lucide_shuffle
            PlaybackOrder.RepeatAll -> Res.drawable.lucide_repeat
            PlaybackOrder.RepeatOne -> Res.drawable.lucide_repeat_1
        }
        Icon(painterResource(resource), contentDescription = null, modifier = Modifier.size(16.dp))
    }
    if (animated) {
        AnimatedContent(
            targetState = order,
            modifier = Modifier.size(16.dp).clipToBounds(),
            transitionSpec = {
                (slideInHorizontally(tween(170, delayMillis = 35)) { it } + fadeIn(tween(120, delayMillis = 35)))
                    .togetherWith(slideOutHorizontally(tween(135)) { -it } + fadeOut(tween(115)))
            },
            label = "Playback order arrows",
        ) { glyph(it) }
    } else {
        glyph(order)
    }
}
