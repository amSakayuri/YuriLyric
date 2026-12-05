package cn.amsakayuri.music.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import yurilyric.shared.generated.resources.Res
import yurilyric.shared.generated.resources.author_avatar
import yurilyric.shared.generated.resources.lucide_book_open
import yurilyric.shared.generated.resources.lucide_github
import yurilyric.shared.generated.resources.lucide_heart

private val openSourceProjects = listOf(
    "Lucide" to "https://lucide.dev/",
    "Cadence" to "https://github.com/FPSMasterTeam/Cadence",
)

@Composable
internal fun AboutSettings() {
    SettingsSection("关于", MaterialTheme.colorScheme.surface) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= 480.dp) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top) {
                    OpenSourceCredits(Modifier.weight(1.55f))
                    AuthorCard(Modifier.weight(1f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OpenSourceCredits(Modifier.fillMaxWidth())
                    AuthorCard(Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun OpenSourceCredits(modifier: Modifier) {
    val uriHandler = LocalUriHandler.current
    Column(modifier) {
        Text("鸣谢", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(bottom = 4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for ((name, url) in openSourceProjects) {
                TextButton(onClick = { uriHandler.openUri(url) }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text(name, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun AuthorCard(modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val uriHandler = LocalUriHandler.current
    Surface(modifier, shape = RoundedCornerShape(12.dp), color = colors.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("作者", style = MaterialTheme.typography.titleSmall)
            Image(
                painterResource(Res.drawable.author_avatar),
                contentDescription = "amSakayuri 的头像",
                modifier = Modifier.size(84.dp).background(colors.surface, CircleShape)
                    .padding(4.dp).clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
            Text("amSakayuri", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                AuthorLink("个人 GitHub", Res.drawable.lucide_github) { uriHandler.openUri("https://github.com/amSakayuri/amSakayuri") }
                AuthorLink("个人博客", Res.drawable.lucide_book_open) { uriHandler.openUri("https://blog.amsakayuri.cn") }
                AuthorLink("爱发电赞助", Res.drawable.lucide_heart) { uriHandler.openUri("https://afdian.com/a/amSakayuri") }
            }
        }
    }
}

@Composable
private fun AuthorLink(label: String, icon: DrawableResource, onClick: () -> Unit) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
    ) {
        FilledTonalIconButton(onClick = onClick) {
            Icon(painterResource(icon), contentDescription = label, modifier = Modifier.size(18.dp))
        }
    }
}
