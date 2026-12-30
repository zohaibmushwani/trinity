package com.trinity.sample.ui.components

import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.trinity.sample.ui.theme.Glass
import com.trinity.sample.ui.theme.Ink
import com.trinity.sample.ui.theme.TextPrimary
import kotlinx.coroutines.launch

/** Some choices that belong together. */
class ChoiceGroup<T>(val name: String, val items: List<T>)

/**
 * Many choices in one row. The names of the groups stay above it: they show where the row is, and
 * a tap goes to that group. [selected] is brought into sight when it changes. [before] stays in
 * place before the names.
 */
@Composable
fun <T> GroupedChoices(
    groups: List<ChoiceGroup<T>>, selected: T?, key: (T) -> Any, modifier: Modifier = Modifier,
    before: (@Composable () -> Unit)? = null, item: @Composable (T) -> Unit
) {
    val all = remember(groups) { groups.flatMap { it.items } }
    val starts = remember(groups) { groups.runningFold(0) { at, group -> at + group.items.size } }
    val at = all.indexOfFirst { selected != null && key(it) == key(selected) }
    val list = rememberLazyListState((at - 1).coerceAtLeast(0))
    val names = rememberLazyListState()
    val scope = rememberCoroutineScope()
    // The last groups may be too short to reach the start of the row, so a tap decides until the row is dragged.
    var tapped by remember { mutableStateOf<Int?>(null) }
    val isDragged by list.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(isDragged) { if (isDragged) tapped = null }
    LaunchedEffect(at) {
        if (at < 0) return@LaunchedEffect
        val seen = list.layoutInfo.visibleItemsInfo
        val isWhole = seen.any { it.index == at && it.offset >= 0 && it.offset + it.size <= list.layoutInfo.viewportEndOffset }
        if (seen.isNotEmpty() && !isWhole) list.animateScrollToItem((at - 1).coerceAtLeast(0))
    }
    val here by remember(groups) {
        derivedStateOf {
            val middle = list.layoutInfo.viewportEndOffset / 2
            val index = list.layoutInfo.visibleItemsInfo.lastOrNull { it.offset <= middle }?.index ?: list.firstVisibleItemIndex
            starts.indexOfLast { it <= index }.coerceIn(groups.indices)
        }
    }
    val shown = tapped?.takeIf { it in groups.indices } ?: here
    LaunchedEffect(shown) { names.animateScrollToItem((shown - 1).coerceAtLeast(0)) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (before != null) Box(Modifier.padding(start = 12.dp)) { before() }
            LazyRow(
                Modifier.testTag("groups"), names, horizontalArrangement = Arrangement.spacedBy(2.dp),
                contentPadding = PaddingValues(horizontal = if (before == null) 12.dp else 6.dp)
            ) {
                itemsIndexed(groups) { i, group ->
                    Box(
                        Modifier.heightIn(min = 48.dp).selectable(i == shown, role = Role.Tab) {
                            tapped = i
                            scope.launch { list.animateScrollToItem(starts[i]) }
                        }.testTag("group_$i"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            group.name, style = MaterialTheme.typography.labelLarge, color = if (i == shown) Ink else TextPrimary, maxLines = 1,
                            modifier = Modifier.clip(CircleShape).background(if (i == shown) Color.White else Glass)
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
        LazyRow(state = list, horizontalArrangement = Arrangement.spacedBy(2.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
            items(all, key = key) { item(it) }
        }
    }
}

/** Wide enough for one word of a name, also when the text is large. */
@Composable
fun choiceWidth(): Dp = 80.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.5f)
