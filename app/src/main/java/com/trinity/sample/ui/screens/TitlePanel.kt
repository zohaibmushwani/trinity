package com.trinity.sample.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatAlignLeft
import androidx.compose.material.icons.automirrored.rounded.FormatAlignRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatLineSpacing
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LineWeight
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.RoundedCorner
import androidx.compose.material.icons.rounded.SpaceBar
import androidx.compose.material.icons.rounded.SouthEast
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.data.model.TextLook
import com.trinity.sample.data.model.TextOverlayItem
import com.trinity.sample.data.model.TextSide
import com.trinity.sample.data.model.TextStylePreset
import com.trinity.sample.data.model.TitleStyle
import com.trinity.sample.data.repository.TitleStyles
import com.trinity.sample.engine.Letters
import com.trinity.sample.engine.OverlayPainter
import com.trinity.sample.engine.Picture
import com.trinity.sample.engine.Scene
import com.trinity.sample.engine.TextFonts
import com.trinity.sample.ui.components.ColourChooser
import com.trinity.sample.ui.components.Dial
import com.trinity.sample.ui.components.DialPanel
import com.trinity.sample.ui.components.GlassButton
import com.trinity.sample.ui.components.Tabs
import com.trinity.sample.ui.components.press
import com.trinity.sample.ui.theme.Fill
import com.trinity.sample.ui.theme.Glass
import com.trinity.sample.ui.theme.Ink
import com.trinity.sample.ui.theme.TextPlum
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import com.trinity.sample.ui.viewmodel.titleStyle
import com.trinity.sample.ui.viewmodel.withLook
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class TitleTab(@StringRes val label: Int) {
    STYLES(R.string.title_styles), FONT(R.string.title_font), COLOUR(R.string.title_colour), EDGE(R.string.title_edge),
    LIGHT(R.string.title_shadow_glow), BACK(R.string.title_back), LAYOUT(R.string.title_layout)
}

/** What the title panel can do. Changes with true are still under the finger. */
interface TitleActions {
    /** The words in the project now, which can be newer than those on screen. */
    fun textNow(): String?
    fun type(text: String)
    fun change(isDragging: Boolean, change: (TextOverlayItem) -> TextOverlayItem)
    fun endGesture()
    fun saveStyle(style: TitleStyle)
    fun removeStyle(id: String)
    fun addFont(file: Uri)
    fun done()
}

/**
 * Words and look of one title. The title itself is on the video, where every change is seen at
 * once, so with the keyboard open there is only the field and the row of tabs here.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TitlePanel(
    item: TextOverlayItem, frame: Bitmap?, ownStyles: List<TitleStyle>, actions: TitleActions, isTyping: Boolean = WindowInsets.isImeVisible, startTab: Int = 0
) {
    var tab by rememberSaveable { mutableIntStateOf(startTab) }
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val type = {
        focus.requestFocus()
        keyboard?.show()
        Unit
    }
    LaunchedEffect(item.id) { type() }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WordsField(item, actions, Modifier.weight(1f).focusRequester(focus))
            Box(Modifier.size(48.dp).press { actions.done() }.testTag("panel_done"), contentAlignment = Alignment.Center) {
                Box(Modifier.size(40.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Check, stringResource(R.string.action_done), tint = Ink, modifier = Modifier.size(24.dp))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            GlassButton(Icons.Rounded.Keyboard, stringResource(R.string.title_keyboard), type, Modifier.padding(start = 12.dp, end = 6.dp).testTag("title_keyboard"), active = isTyping)
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()).selectableGroup().padding(end = 12.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                TitleTab.entries.forEach { one ->
                    PillTab(stringResource(one.label), !isTyping && one.ordinal == tab, Modifier.testTag("title_tab_${one.name.lowercase()}")) {
                        tab = one.ordinal
                        keyboard?.hide()
                        focusManager.clearFocus()
                    }
                }
            }
        }
        if (!isTyping) Box(Modifier.fillMaxWidth().weight(1f)) {
            val hint = stringResource(R.string.title_sample)
            val words = remember(item.text, hint) { tileWords(item.text).ifEmpty { hint } }
            when (TitleTab.entries[tab]) {
                TitleTab.STYLES -> StylesTab(item, words, frame, ownStyles, actions)
                TitleTab.FONT -> FontTab(item, words, frame, actions)
                TitleTab.COLOUR -> Scrolling { ColourTab(item, actions) }
                TitleTab.EDGE -> Scrolling { EdgeTab(item, actions) }
                TitleTab.LIGHT -> Scrolling { LightTab(item, actions) }
                TitleTab.BACK -> Scrolling { BackTab(item, actions) }
                TitleTab.LAYOUT -> Scrolling { LayoutTab(item, actions) }
            }
        }
    }
}

/** The first words, as many as can be read on a small tile. */
internal fun tileWords(text: String): String {
    val words = text.trim().split(Regex("\\s+"))
    val all = words.drop(1).fold(words.first()) { sofar, word -> if (sofar.length + word.length < 13) "$sofar $word" else return sofar }
    return all.substring(0, Letters.visibleEnd(all, 24)).ifEmpty { all }
}

@Composable
private fun WordsField(item: TextOverlayItem, actions: TitleActions, modifier: Modifier) {
    var field by rememberSaveable(item.id, stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(item.text, TextRange(item.text.length))) }
    // Undo changes the words from outside. A letter that is typed comes back here late, and is not that.
    LaunchedEffect(item.text) { if (item.text != field.text && item.text == actions.textNow()) field = TextFieldValue(item.text, TextRange(item.text.length)) }
    val hint = stringResource(R.string.text_title_hint)
    BasicTextField(
        field, {
            val isNew = it.text != field.text
            field = it
            if (isNew) actions.type(it.text)
        },
        modifier = modifier.semantics { contentDescription = hint }.testTag("title_field"), maxLines = 3, cursorBrush = SolidColor(TextPlum),
        textStyle = MaterialTheme.typography.titleMedium.copy(color = TextPrimary, textDirection = TextDirection.Content),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        decorationBox = { words ->
            Box(Modifier.clip(RoundedCornerShape(20.dp)).background(Glass).heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 10.dp), contentAlignment = Alignment.CenterStart) {
                if (field.text.isEmpty()) Text(hint, style = MaterialTheme.typography.titleMedium, color = TextSecondary, modifier = Modifier.clearAndSetSemantics { })
                Box(Modifier.fillMaxWidth()) { words() }
            }
        }
    )
}

/** One of many tabs in a row that scrolls. */
@Composable
internal fun PillTab(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = 48.dp).clip(CircleShape).selectable(selected, role = Role.Tab, onClick = onClick).padding(vertical = 4.dp)
            .background(if (selected) Color.White else Color.Transparent, CircleShape).heightIn(min = 40.dp).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) Ink else TextPrimary, maxLines = 1) }
}

@Composable
private fun Scrolling(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 2.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = content)

// --- Tiles that are drawn by the same painter as the video ---

/** Words in a look on the user's own picture. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LookTile(
    words: String, style: TitleStyle, name: String, frame: Bitmap?, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier,
    label: String? = null, onLongClick: (() -> Unit)? = null, longClickLabel: String? = null
) {
    val shape = RoundedCornerShape(18.dp)
    BoxWithConstraints(
        modifier.fillMaxWidth().height(68.dp).border(3.dp, if (selected) Color.White else Color.Transparent, shape).padding(4.dp).clip(RoundedCornerShape(14.dp)).background(Fill.Slate)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick, onLongClickLabel = longClickLabel, role = Role.RadioButton)
            .semantics { contentDescription = name; this.selected = selected },
        contentAlignment = Alignment.Center
    ) {
        if (frame != null) {
            Image(frame.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
        }
        val wide = constraints.maxWidth
        val room = if (label == null) 1f else 0.72f
        val high = (constraints.maxHeight * room).roundToInt()
        val drawn by produceState<Bitmap?>(null, words, style, wide, high) {
            value = withContext(Dispatchers.Default) {
                OverlayPainter.paint(Picture.Text(words, TextStylePreset.PILL, style.colorHex, 0.36f, style.look.copy(side = TextSide.CENTER)), wide, high)
            }
        }
        drawn?.let {
            Image(it.asImageBitmap(), null, contentScale = ContentScale.None, alignment = Alignment.Center, modifier = Modifier.fillMaxWidth().height(with(LocalDensity.current) { high.toDp() }).align(Alignment.TopCenter))
        }
        if (label != null) Text(
            label, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 4.dp, vertical = 1.dp).clearAndSetSemantics { }
        )
    }
}

/** The first tile of a list: adds something of the user's own to it. */
@Composable
private fun AddTile(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().heightIn(min = 68.dp).padding(4.dp).press(onClick = onClick).background(Fill.Rose, RoundedCornerShape(14.dp)).padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun TileGrid(content: LazyGridScope.() -> Unit) = LazyVerticalGrid(
    GridCells.Adaptive(100.dp), Modifier.fillMaxSize().testTag("title_tiles"), contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 14.dp), content = content
)

/** A tile of the user's own. Holding it offers to take it away. */
@Composable
private fun RemovableTile(removeLabel: String, onRemove: () -> Unit, tile: @Composable (onLongClick: () -> Unit) -> Unit) {
    var isAsking by remember { mutableStateOf(false) }
    Box {
        tile { isAsking = true }
        DropdownMenu(isAsking, { isAsking = false }) {
            DropdownMenuItem({ Text(removeLabel) }, leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null) }, onClick = {
                isAsking = false
                onRemove()
            })
        }
    }
}

@Composable
private fun StylesTab(item: TextOverlayItem, words: String, frame: Bitmap?, own: List<TitleStyle>, actions: TitleActions) {
    val now = item.titleStyle
    // The side belongs to the text, not to the look.
    fun isNow(style: TitleStyle) = style.colorHex == now.colorHex && style.look.copy(side = now.look.side) == now.look
    fun use(style: TitleStyle) = actions.change(false) { it.copy(colorHex = style.colorHex, look = style.look.copy(side = it.titleStyle.look.side)) }
    val remove = stringResource(R.string.style_remove)
    TileGrid {
        item(key = "save") { AddTile(Icons.Rounded.BookmarkAdd, stringResource(R.string.style_save), { actions.saveStyle(now) }, Modifier.testTag("style_save")) }
        items(own, key = { it.id }) { style ->
            RemovableTile(remove, { actions.removeStyle(style.id) }) { onLongClick ->
                LookTile(words, style, stringResource(R.string.style_own), frame, isNow(style), { use(style) }, onLongClick = onLongClick, longClickLabel = remove)
            }
        }
        items(TitleStyles.ready, key = { it.id }) { style ->
            val number = TitleStyles.ready.indexOf(style) + 1
            LookTile(words, style, stringResource(R.string.style_number, number), frame, isNow(style), { use(style) }, Modifier.testTag("style_${style.id}"))
        }
    }
}

@Composable
private fun FontTab(item: TextOverlayItem, words: String, frame: Bitmap?, actions: TitleActions) {
    val look = item.titleStyle.look
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) actions.addFont(uri) }
    var removed by remember { mutableIntStateOf(0) }
    // A new font is used at once, so the list is read again when the font of the title changes.
    val own by produceState(emptyList<TextFonts.Own>(), removed, look.fontId) { value = withContext(Dispatchers.IO) { TextFonts.own() } }
    val remove = stringResource(R.string.font_remove)
    fun use(id: String) = actions.change(false) { it.withLook { look -> look.copy(fontId = id) } }
    fun plain(id: String) = TitleStyle(id, "#FFFFFF", TextLook(fontId = id))
    TileGrid {
        item(key = "add") { AddTile(Icons.Rounded.Add, stringResource(R.string.font_add), { picker.launch(FontFiles) }, Modifier.testTag("font_add")) }
        items(own, key = { it.id }) { font ->
            RemovableTile(remove, {
                TextFonts.remove(font)
                removed++
            }) { onLongClick -> LookTile(words, plain(font.id), font.name, frame, look.fontId == font.id, { use(font.id) }, label = font.name, onLongClick = onLongClick, longClickLabel = remove) }
        }
        items(TextFonts.ready, key = { it.id }) { font ->
            val name = stringResource(font.label)
            LookTile(words, plain(font.id), name, frame, look.fontId == font.id, { use(font.id) }, Modifier.testTag("font_${font.id}"), label = name)
        }
    }
}

/** Phones name font files in many ways, some only as "a file". What is not a font is refused afterwards. */
private val FontFiles = arrayOf("font/*", "application/x-font-ttf", "application/x-font-otf", "application/font-sfnt", "application/vnd.ms-opentype", "application/octet-stream")

// --- Colours and lines ---

private fun TitleActions.look(isDragging: Boolean, change: (TextLook) -> TextLook) = change(isDragging) { it.withLook(change) }

@Composable
private fun ColourTab(item: TextOverlayItem, actions: TitleActions) {
    var isSecond by rememberSaveable { mutableStateOf(false) }
    val style = item.titleStyle
    Tabs(listOf(stringResource(R.string.colour_letters), stringResource(R.string.colour_blend)), if (isSecond) 1 else 0, { isSecond = it == 1 }, Modifier.fillMaxWidth().padding(horizontal = 16.dp))
    if (isSecond) ColourChooser(style.look.colorEndHex, { hex, drag -> actions.look(drag) { it.copy(colorEndHex = hex) } }, actions::endGesture, onNone = { actions.look(false) { it.copy(colorEndHex = null) } })
    else ColourChooser(style.colorHex, { hex, drag -> actions.change(drag) { title -> title.withLook { it }.copy(colorHex = hex) } }, actions::endGesture)
}

@Composable
private fun EdgeTab(item: TextOverlayItem, actions: TitleActions) {
    val look = item.titleStyle.look
    ColourChooser(look.edgeHex, { hex, drag -> actions.look(drag) { it.copy(edgeHex = hex, edge = it.edge.coerceAtLeast(0.02f)) } }, actions::endGesture, onNone = { actions.look(false) { it.copy(edgeHex = null) } })
    if (look.edgeHex != null) DialPanel(
        listOf(share(R.string.edge_width, Icons.Rounded.LineWeight, look.edge, 0.3f) { v -> actions.look(true) { it.copy(edge = v) } }), TextPlum, actions::endGesture
    )
}

@Composable
private fun LightTab(item: TextOverlayItem, actions: TitleActions) {
    var isGlow by rememberSaveable { mutableStateOf(false) }
    val look = item.titleStyle.look
    Tabs(listOf(stringResource(R.string.light_shadow), stringResource(R.string.light_glow)), if (isGlow) 1 else 0, { isGlow = it == 1 }, Modifier.fillMaxWidth().padding(horizontal = 16.dp))
    if (isGlow) {
        ColourChooser(look.glowHex, { hex, drag -> actions.look(drag) { it.copy(glowHex = hex, glow = it.glow.coerceAtLeast(0.1f)) } }, actions::endGesture, onNone = { actions.look(false) { it.copy(glowHex = null) } })
        if (look.glowHex != null) DialPanel(
            listOf(share(R.string.light_strength, Icons.Rounded.Lightbulb, look.glow, 0.8f) { v -> actions.look(true) { it.copy(glow = v) } }), TextPlum, actions::endGesture
        )
    } else {
        ColourChooser(look.shadowHex, { hex, drag -> actions.look(drag) { it.copy(shadowHex = hex, shadow = it.shadow.coerceAtLeast(0.04f)) } }, actions::endGesture, onNone = { actions.look(false) { it.copy(shadowHex = null) } })
        if (look.shadowHex != null) DialPanel(
            listOf(
                share(R.string.light_distance, Icons.Rounded.SouthEast, look.shadow, 0.4f) { v -> actions.look(true) { it.copy(shadow = v) } },
                share(R.string.light_softness, Icons.Rounded.BlurOn, look.shadowBlur, 1f) { v -> actions.look(true) { it.copy(shadowBlur = v) } }
            ), TextPlum, actions::endGesture
        )
    }
}

@Composable
private fun BackTab(item: TextOverlayItem, actions: TitleActions) {
    val look = item.titleStyle.look
    ColourChooser(look.backHex, { hex, drag -> actions.look(drag) { it.copy(backHex = hex, backOpacity = it.backOpacity.coerceAtLeast(0.2f)) } }, actions::endGesture, onNone = { actions.look(false) { it.copy(backHex = null) } })
    if (look.backHex == null) return
    DialPanel(
        listOf(
            share(R.string.look_opacity, Icons.Rounded.Opacity, look.backOpacity, 1f) { v -> actions.look(true) { it.copy(backOpacity = v) } },
            share(R.string.look_corners, Icons.Rounded.RoundedCorner, look.backRound, 1f) { v -> actions.look(true) { it.copy(backRound = v) } }
        ), TextPlum, actions::endGesture
    )
    Row(
        Modifier.fillMaxWidth().toggleable(look.backFollowsLines, role = Role.Switch) { on -> actions.look(false) { it.copy(backFollowsLines = on) } }.heightIn(min = 52.dp).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(stringResource(R.string.back_each_line), style = MaterialTheme.typography.bodyLarge, color = TextPrimary, modifier = Modifier.weight(1f))
        Switch(look.backFollowsLines, null)
    }
}

/** A dial from nothing to [most], shown as a share of it. */
@Composable
private fun share(@StringRes label: Int, icon: ImageVector, value: Float, most: Float, onChange: (Float) -> Unit) =
    Dial(stringResource(label), icon, value, 0f..most, percent(value / most), onChange = onChange)

@Composable
private fun LayoutTab(item: TextOverlayItem, actions: TitleActions) {
    val look = item.titleStyle.look
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
        for ((side, icon, label) in Sides) OnOff(icon, stringResource(label), look.side == side) { actions.look(false) { it.copy(side = side) } }
        OnOff(Icons.Rounded.FormatItalic, stringResource(R.string.layout_italic), look.isItalic) { actions.look(false) { it.copy(isItalic = !it.isItalic) } }
        OnOff(null, stringResource(R.string.layout_capitals), look.isUpperCase) { actions.look(false) { it.copy(isUpperCase = !it.isUpperCase) } }
    }
    val size = Dial(stringResource(R.string.look_size), Icons.Rounded.OpenInFull, item.scale, 0.4f..4f, percent(item.scale), 1f) { v -> actions.change(true) { it.copy(scale = v) } }
    val lines = Dial(stringResource(R.string.layout_lines), Icons.Rounded.FormatLineSpacing, look.lineSpacing, 0.8f..2f, percent(look.lineSpacing), 1f) { v -> actions.look(true) { it.copy(lineSpacing = v) } }
    val letters = Dial(stringResource(R.string.layout_letters), Icons.Rounded.SpaceBar, look.letterSpacing, -0.05f..0.5f, signed(look.letterSpacing * 100, "%")) { v -> actions.look(true) { it.copy(letterSpacing = v) } }
    // Letters that join have no space between them to change.
    DialPanel(if (Letters.hasJoined(item.text)) listOf(size, lines) else listOf(size, letters, lines), TextPlum, actions::endGesture)
}

private val Sides = listOf(
    Triple(TextSide.LEFT, Icons.AutoMirrored.Rounded.FormatAlignLeft, R.string.layout_left), Triple(TextSide.CENTER, Icons.Rounded.FormatAlignCenter, R.string.layout_middle),
    Triple(TextSide.RIGHT, Icons.AutoMirrored.Rounded.FormatAlignRight, R.string.layout_right)
)

@Composable
private fun OnOff(icon: ImageVector?, label: String, isOn: Boolean, onClick: () -> Unit) {
    val tint = if (isOn) Ink else TextPrimary
    Box(
        Modifier.size(48.dp).clip(CircleShape).background(if (isOn) Color.White else Glass).selectable(isOn, role = Role.Checkbox, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        if (icon != null) Icon(icon, null, tint = tint, modifier = Modifier.size(24.dp))
        else Text("AA", style = MaterialTheme.typography.titleSmall, color = tint, modifier = Modifier.clearAndSetSemantics { })
    }
}

// --- On the video ---

/** Shows where a new title will be, until its first letter. Only here, never in the saved video. */
@Composable
fun TitleHint(item: TextOverlayItem) {
    val hint = stringResource(R.string.text_title_hint)
    val pulse by rememberInfiniteTransition(label = "hint").animateFloat(0.6f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "hint")
    BoxWithConstraints(Modifier.fillMaxSize().clearAndSetSemantics { }) {
        val wide = constraints.maxWidth
        val high = constraints.maxHeight
        val picture = remember(item, wide, high) {
            if (wide == 0 || high == 0) null else OverlayPainter.paint(Scene.text(item.copy(text = hint)).picture as Picture.Text, wide, high)
        } ?: return@BoxWithConstraints
        val density = LocalDensity.current
        Image(
            picture.asImageBitmap(), null,
            Modifier.align(AbsoluteAlignment.TopLeft)
                .absoluteOffset { IntOffset((item.positionX * wide - picture.width / 2f).roundToInt(), (item.positionY * high - picture.height / 2f).roundToInt()) }
                .size(with(density) { picture.width.toDp() }, with(density) { picture.height.toDp() }).alpha(pulse)
        )
    }
}
