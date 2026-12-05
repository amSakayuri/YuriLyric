package cn.amsakayuri.music.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.painterResource
import yurilyric.shared.generated.resources.Res
import yurilyric.shared.generated.resources.lucide_chevron_right
import yurilyric.shared.generated.resources.lucide_share

@Composable
internal fun ThemeScreen(
    library: PlayerThemeLibrary,
    onChange: (PlayerThemeLibrary) -> Boolean,
    onImport: (() -> PlayerTheme?)?,
    onExport: ((PlayerTheme) -> Boolean)?,
    storageWarning: String?,
) {
    val latestLibrary by rememberUpdatedState(library)
    val saveLibrary by rememberUpdatedState(onChange)
    var expanded by rememberSaveable { mutableStateOf<Int?>(null) }
    val listState = rememberLazyListState()
    var feedback by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }
    fun save(next: PlayerThemeLibrary): Boolean {
        val saved = saveLibrary(next)
        failed = !saved
        feedback = if (saved) null else "无法保存主题，请检查主题目录的写入权限。"
        return saved
    }
    fun add(theme: PlayerTheme) {
        val current = latestLibrary
        if (save(current.copy(themes = current.themes + theme))) {
            expanded = current.themes.size
            listState.requestScrollToItem(current.themes.size)
        }
    }
    val actions: @Composable () -> Unit = {
        val shape = RoundedCornerShape(8.dp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            Button(onClick = {
                val current = latestLibrary
                val names = current.themes.mapTo(hashSetOf()) { it.name }
                val name = generateSequence(1) { it + 1 }
                    .map { if (it == 1) "新主题" else "新主题 $it" }.first { it !in names }
                add(current.active.copy(name = name))
            }, shape = shape) { Text("添加主题") }
            FilledTonalButton(onClick = {
                runCatching { onImport?.invoke() }.onSuccess { imported ->
                    if (imported != null) add(imported)
                }
                    .onFailure {
                        feedback = "无法导入主题，请检查 JSON 格式、版本与色值。"
                        failed = true
                    }
            }, shape = shape, enabled = onImport != null) { Text("导入主题") }
        }
    }
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 1000.dp).fillMaxSize().padding(horizontal = 24.dp)) {
            BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 12.dp)) {
                val title: @Composable () -> Unit = {
                    Text("主题", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                }
                if (maxWidth >= 480.dp) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        title()
                        actions()
                    }
                } else {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        title()
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { actions() }
                    }
                }
            }
            storageWarning?.let { Text(it, Modifier.padding(bottom = 8.dp), color = colors.error) }
            feedback?.let {
                Text(it, Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.bodySmall,
                    color = if (failed) colors.error else colors.onSurfaceVariant)
            }
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                state = listState,
                contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(library.themes) { index, theme ->
                    ThemeCard(
                        theme, isDefault = index == 0, active = index == library.activeIndex, expanded = index == expanded,
                        toggleExpanded = { expanded = if (index == expanded) null else index },
                        apply = { save(latestLibrary.copy(activeIndex = index)) },
                        export = onExport?.let { exportTheme ->
                            {
                                val selected = latestLibrary.themes[index]
                                runCatching { exportTheme(selected) }.onSuccess { exported ->
                                    if (exported) {
                                        feedback = "已导出「${selected.name}」。"
                                        failed = false
                                    }
                                }.onFailure {
                                    feedback = "无法导出主题，请检查所选文件的位置和写入权限。"
                                    failed = true
                                }
                            }
                        },
                        update = { if (theme != it) save(latestLibrary.update(index, it)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeCard(
    theme: PlayerTheme,
    isDefault: Boolean,
    active: Boolean,
    expanded: Boolean,
    toggleExpanded: () -> Unit,
    apply: () -> Unit,
    export: (() -> Unit)?,
    update: (PlayerTheme) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val headerInteractions = remember { MutableInteractionSource() }
    val contentInteractions = remember { MutableInteractionSource() }
    val hovered by headerInteractions.collectIsHoveredAsState()
    val focused by contentInteractions.collectIsFocusedAsState()
    val arrowRotation by animateFloatAsState(if (expanded) 90f else 0f)
    val headerColor by animateColorAsState(
        targetValue = when {
            hovered || focused -> colors.surfaceContainer
            expanded -> colors.surfaceContainerLow
            else -> colors.surface
        },
        animationSpec = tween(150),
    )
    Surface(shape = RoundedCornerShape(14.dp), color = colors.surface) {
        Column {
            Row(Modifier.fillMaxWidth().hoverable(headerInteractions).background(headerColor).padding(end = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(
                    Modifier.weight(1f).clickable(
                        interactionSource = contentInteractions,
                        indication = null,
                        onClickLabel = if (expanded) "收起${theme.name}" else "编辑${theme.name}",
                        role = Role.Button,
                        onClick = toggleExpanded,
                    ).padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(theme.name, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (isDefault) Text("默认", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PaletteSwatches(theme, dark = false)
                        PaletteSwatches(theme, dark = true)
                    }
                }
                if (active) {
                    Text("使用中", Modifier.clip(RoundedCornerShape(8.dp)).background(colors.primaryContainer)
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                        color = colors.onPrimaryContainer, style = MaterialTheme.typography.labelMedium)
                } else {
                    TextButton(onClick = apply, shape = RoundedCornerShape(8.dp)) { Text("使用主题") }
                }
                TooltipBox(
                    positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
                    tooltip = { PlainTooltip { Text("导出主题") } },
                    state = rememberTooltipState(),
                ) {
                    TextButton(
                        onClick = { export?.invoke() },
                        enabled = export != null,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(painterResource(Res.drawable.lucide_share), "导出主题：${theme.name}", Modifier.size(16.dp))
                    }
                }
                TextButton(onClick = toggleExpanded, shape = RoundedCornerShape(8.dp), contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(36.dp)) {
                    Icon(painterResource(Res.drawable.lucide_chevron_right),
                        if (expanded) "收起主题配色" else "展开主题配色",
                        Modifier.size(16.dp).rotate(arrowRotation))
                }
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(180), expandFrom = Alignment.Top) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(150), shrinkTowards = Alignment.Top) + fadeOut(tween(150)),
            ) { ThemeEditor(theme, update) }
        }
    }
}

@Composable
private fun PaletteSwatches(theme: PlayerTheme, dark: Boolean) {
    val roles = listOf(ThemeColorRole.Background, ThemeColorRole.SurfaceContainer, ThemeColorRole.Primary,
        ThemeColorRole.SecondaryContainer, ThemeColorRole.Tertiary)
    Row(
        Modifier.clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.outlineVariant).padding(1.dp),
    ) {
        for (role in roles) {
            Box(Modifier.width(10.dp).height(12.dp).background(themeColor(theme.rgb(role, dark))))
        }
    }
}

private enum class ThemeEditorPane(val label: String) {
    Light("浅色"), Dark("深色"), NowPlaying("Now Playing"),
}

@Composable
private fun ThemeEditor(theme: PlayerTheme, update: (PlayerTheme) -> Unit) {
    var pane by rememberSaveable { mutableStateOf(ThemeEditorPane.Light) }
    var group by rememberSaveable { mutableStateOf(ThemeColorGroup.Accent) }
    var name by remember(theme.name) { mutableStateOf(theme.name) }
    Column(
        Modifier.fillMaxWidth().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { input ->
                if (input.length <= ThemeNameLimit && input.none(Char::isISOControl)) {
                    name = input
                    val cleaned = input.trim()
                    if (cleaned.isNotEmpty()) update(theme.copy(name = cleaned))
                }
            },
            label = { Text("主题名称") },
            singleLine = true,
            isError = name.isBlank(),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.widthIn(max = 350.dp).fillMaxWidth(),
        )
        Text("输入完整的 6 位 HEX 色值后自动保存。", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        ThemeChoices(ThemeEditorPane.entries, pane, { it.label }) { pane = it }
        if (pane != ThemeEditorPane.NowPlaying) {
            ThemeChoices(ThemeColorGroup.entries, group, { it.label }) { group = it }
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columns = when {
                maxWidth >= 720.dp -> 3
                maxWidth >= 440.dp -> 2
                else -> 1
            }
            val width = (maxWidth - 8.dp * (columns - 1)) / columns - 1.dp
            val field = Modifier.width(width)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                maxItemsInEachRow = columns) {
                if (pane == ThemeEditorPane.NowPlaying) {
                    for (role in ImmersiveColorRole.entries) {
                        SettingColor(role.label, theme.rgb(role), field) { rgb ->
                            update(theme.copy(immersive = theme.immersive + (role to rgb)))
                        }
                    }
                } else {
                    val dark = pane == ThemeEditorPane.Dark
                    for (role in ThemeColorRole.entries) {
                        if (role.group != group) continue
                        SettingColor(role.label, theme.rgb(role, dark), field) { rgb ->
                            update(if (dark) theme.copy(dark = theme.dark + (role to rgb))
                                else theme.copy(light = theme.light + (role to rgb)))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> ThemeChoices(options: List<T>, selected: T, label: (T) -> String, choose: (T) -> Unit) {
    val colors = MaterialTheme.colorScheme
    FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (option in options) {
            val active = option == selected
            Text(
                label(option),
                Modifier.clip(RoundedCornerShape(8.dp))
                    .background(if (active) colors.primaryContainer else colors.surfaceContainerLow)
                    .selectable(active, role = Role.RadioButton, onClick = { choose(option) })
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelMedium,
                color = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant,
            )
        }
    }
}
