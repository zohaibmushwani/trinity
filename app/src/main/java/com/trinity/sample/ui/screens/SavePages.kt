package com.trinity.sample.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.data.model.Cover
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.TextLook
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.engine.ExportPlan
import com.trinity.sample.engine.OverlayPainter
import com.trinity.sample.engine.Picture
import com.trinity.sample.engine.SavePart
import com.trinity.sample.engine.Scene
import com.trinity.sample.engine.StillRenderer
import com.trinity.sample.ui.components.BigButton
import com.trinity.sample.ui.components.GlassButton
import com.trinity.sample.ui.components.GlowBackdrop
import com.trinity.sample.ui.components.MovieStrip
import com.trinity.sample.ui.components.PictureChoice
import com.trinity.sample.ui.components.ScreenTitle
import com.trinity.sample.ui.components.StripGrip
import com.trinity.sample.ui.components.moved
import com.trinity.sample.ui.components.press
import com.trinity.sample.ui.theme.Fill
import com.trinity.sample.ui.theme.Glass
import com.trinity.sample.ui.theme.GlassEdge
import com.trinity.sample.ui.theme.Smoke
import com.trinity.sample.ui.theme.SoundAmber
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary

/** A page that opens from the save screen: its name, the video, and what is chosen below it. */
@Composable
private fun SavePage(title: String, picture: Bitmap?, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    GlowBackdrop(picture, fadeFrom = 0.5f)
    Column(Modifier.fillMaxSize().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        ScreenTitle(title, onBack, "save_page_back")
        content()
    }
}

@Composable
private fun ColumnScope.Stage(project: EditorSnapshot, content: @Composable () -> Unit) {
    Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
        val shape = RoundedCornerShape(20.dp)
        Box(
            Modifier.aspectRatio(ExportPlan.aspect(project), matchHeightConstraintsFirst = ExportPlan.aspect(project) < 1f)
                .shadow(24.dp, shape, ambientColor = Color.Black, spotColor = Color.Black).background(Color.Black, shape).clip(shape).border(1.dp, GlassEdge, shape)
        ) { content() }
    }
}

/** Choosing the part to save. [part] null is the whole video. */
@Composable
fun PartPage(
    project: EditorSnapshot, picture: Bitmap?, part: SavePart?, position: () -> Long, isPlaying: Boolean,
    onPart: (SavePart?) -> Unit, onSeek: (Long) -> Unit, onPlay: (SavePart) -> Unit, onPause: () -> Unit, onBack: () -> Unit,
    video: @Composable () -> Unit
) {
    val total = project.totalDurationMs
    // Kept here, so that a handle can rest on the very end without the part turning into "whole video" under the finger.
    val shown = part ?: SavePart(0L, total)
    fun nudge(grip: StripGrip, by: Long) {
        val next = shown.moved(grip, (if (grip == StripGrip.START) shown.startMs else shown.endMs) + by, total)
        onPart(next)
        onSeek(if (grip == StripGrip.START) next.startMs else next.endMs)
    }
    SavePage(stringResource(R.string.save_part_title), picture, onBack) {
        Stage(project) { Box(Modifier.fillMaxSize().press { if (isPlaying) onPause() else onPlay(shown) }) { video() } }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                stringResource(R.string.save_part_length, MediaUtils.formatCompactDuration(shown.lengthMs)), Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium, color = TextPrimary
            )
            GlassButton(
                if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, stringResource(if (isPlaying) R.string.pause else R.string.play),
                { if (isPlaying) onPause() else onPlay(shown) }, active = true, side = 52.dp
            )
        }
        MovieStrip(
            project, position, onSeek, stringResource(R.string.save_part_strip), Modifier.padding(horizontal = 12.dp, vertical = 8.dp).testTag("part_strip"),
            shown, { _, next -> onPart(next) }, picture
        )
        // Side by side, unless large text needs the room.
        val ends: @Composable (Modifier) -> Unit = { modifier ->
            NudgeRow(stringResource(R.string.save_part_start), shown.startMs, modifier) { nudge(StripGrip.START, it) }
            NudgeRow(stringResource(R.string.save_part_end), shown.endMs, modifier) { nudge(StripGrip.END, it) }
        }
        if (LocalDensity.current.fontScale < 1.3f) Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { ends(Modifier.weight(1f)) }
        else Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { ends(Modifier.fillMaxWidth()) }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigButton(stringResource(R.string.save_part_whole), { onPart(null) }, Modifier.weight(1f).testTag("part_whole"), fill = Fill.Clear, enabled = part != null)
            BigButton(stringResource(R.string.action_done), onBack, Modifier.weight(1f).testTag("part_done"))
        }
    }
}

/** One end of the part, with small steps for what a finger cannot hit. */
@Composable
private fun NudgeRow(name: String, atMs: Long, modifier: Modifier, onNudge: (Long) -> Unit) {
    Row(modifier.background(Glass, RoundedCornerShape(24.dp)), verticalAlignment = Alignment.CenterVertically) {
        GlassButton(Icons.Rounded.Remove, stringResource(R.string.save_part_earlier, name), { onNudge(-NUDGE_MS) }, fill = Color.Transparent)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(name, style = MaterialTheme.typography.labelMedium, color = TextSecondary, maxLines = 1)
            Text(MediaUtils.formatTimeMs(atMs).removePrefix("0"), style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 1)
        }
        GlassButton(Icons.Rounded.Add, stringResource(R.string.save_part_later, name), { onNudge(NUDGE_MS) }, fill = Color.Transparent)
    }
}

private const val NUDGE_MS = 100L

private class CoverLook(val name: Int, val look: TextLook, val colorHex: String)

private val CoverLooks = listOf(
    CoverLook(R.string.cover_look_edge, TextLook(edgeHex = "#000000"), "#FFFFFF"),
    CoverLook(R.string.cover_look_plain, TextLook(shadowHex = "#000000"), "#FFFFFF"),
    CoverLook(R.string.cover_look_box, TextLook(backHex = "#000000", backOpacity = 0.7f), "#FFFFFF"),
    CoverLook(R.string.cover_look_sun, TextLook(colorEndHex = "#FF7A45", edgeHex = "#2A1600"), "#FFCB52"),
    CoverLook(R.string.cover_look_glow, TextLook(glowHex = "#F567C4"), "#FFFFFF")
)

/** Choosing the picture that stands for the video, and words on it. [cover] null is the first picture. */
@Composable
fun CoverPage(
    project: EditorSnapshot, picture: Bitmap?, cover: Cover?, onSeek: (Long) -> Unit, onDone: (Cover?) -> Unit, onBack: () -> Unit,
    video: @Composable () -> Unit
) {
    var atMs by rememberSaveable { mutableStateOf(cover?.atMs ?: 0L) }
    var words by rememberSaveable { mutableStateOf(cover?.text.orEmpty()) }
    var chosen by rememberSaveable { mutableStateOf(CoverLooks.indexOfFirst { it.look == cover?.look && it.colorHex == cover.colorHex }.coerceAtLeast(0)) }
    val focus = LocalFocusManager.current
    val isLarge = LocalDensity.current.fontScale >= 1.3f
    val made = CoverLooks[chosen].let { Cover(atMs, words.trim(), it.look, it.colorHex) }
    SavePage(stringResource(R.string.cover_title), picture, onBack) {
        Stage(project) {
            video()
            CoverWords(made)
        }
        MovieStrip(
            project, { atMs }, {
                atMs = it
                onSeek(it)
            }, stringResource(R.string.cover_strip), Modifier.padding(horizontal = 12.dp, vertical = 8.dp).testTag("cover_strip"), picture = picture
        )
        OutlinedTextField(
            words, { words = it.take(60) }, Modifier.fillMaxWidth().padding(horizontal = 20.dp).testTag("cover_words"),
            label = { Text(stringResource(R.string.cover_words), maxLines = 1) }, maxLines = 2, shape = RoundedCornerShape(18.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions { focus.clearFocus() }
        )
        if (words.isNotBlank()) Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            CoverLooks.forEachIndexed { i, look ->
                PictureChoice(stringResource(look.name), i == chosen, { chosen = i }, width = if (isLarge) 96.dp else 78.dp, height = 78.dp) {
                    if (picture != null) Image(picture.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    Box(Modifier.fillMaxSize().padding(bottom = 18.dp).scale(2.2f)) { CoverWords(Cover(0L, "Aa", look.look, look.colorHex)) }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigButton(stringResource(R.string.cover_first), { onDone(null) }, Modifier.weight(1f).testTag("cover_first"), fill = Fill.Clear)
            BigButton(stringResource(R.string.action_done), { onDone(made.takeIf { it.atMs > 0 || it.text.isNotEmpty() }) }, Modifier.weight(1f).testTag("cover_done"))
        }
    }
}

/** The words of a cover, painted by the same code that paints the saved one. */
@Composable
private fun CoverWords(cover: Cover) {
    if (cover.text.isBlank()) return
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        if (width == 0 || height == 0) return@BoxWithConstraints
        val painted = remember(cover.copy(atMs = 0), width, height) {
            OverlayPainter.paint(Scene.text(StillRenderer.words(cover)).picture as Picture.Text, width, height).asImageBitmap()
        }
        Image(painted, cover.text, contentScale = ContentScale.None)
    }
}

/** Marks a Premium tool before it is used. */
@Composable
fun PremiumMark(modifier: Modifier = Modifier) {
    Row(
        modifier.background(Fill.Violet, CircleShape).padding(horizontal = 8.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(Icons.Rounded.WorkspacePremium, null, tint = Color.White, modifier = Modifier.size(14.dp))
        Text(stringResource(R.string.premium), style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1)
    }
}

/** What Premium is. Nothing can be bought, and the page says so. */
@Composable
fun PremiumPage(picture: Bitmap?, isOn: Boolean, onChange: (Boolean) -> Unit, onBack: () -> Unit) =
    SavePage(stringResource(R.string.premium), picture, onBack) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically)
        ) {
            Text(stringResource(R.string.premium_not_sold), style = MaterialTheme.typography.displayMedium, color = TextPrimary)
            Column(
                Modifier.fillMaxWidth().background(Smoke, RoundedCornerShape(28.dp)).border(1.dp, GlassEdge, RoundedCornerShape(28.dp)).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Extra(Icons.Rounded.HighQuality, Fill.Sky, R.string.premium_4k, R.string.premium_4k_use)
                Extra(Icons.Rounded.Compress, Fill.Sea, R.string.premium_hevc, R.string.premium_hevc_use)
                Extra(Icons.Rounded.Apps, Fill.Rose, R.string.premium_several, R.string.premium_several_use)
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Glass).toggleable(isOn, role = Role.Switch, onValueChange = onChange)
                    .heightIn(min = 64.dp).padding(horizontal = 18.dp).testTag("premium_switch"),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Rounded.WorkspacePremium, null, tint = SoundAmber)
                Text(stringResource(R.string.premium_try), style = MaterialTheme.typography.titleMedium, color = TextPrimary, modifier = Modifier.weight(1f))
                Switch(isOn, null)
            }
            Text(stringResource(R.string.premium_promise), style = MaterialTheme.typography.bodyMedium, color = TextSecondary, textAlign = TextAlign.Center)
        }
        BigButton(stringResource(R.string.action_done), onBack, Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).testTag("premium_done"), height = 60.dp)
    }

@Composable
private fun Extra(icon: ImageVector, fill: Brush, title: Int, use: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(50.dp).background(fill, RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(26.dp))
        }
        Column {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(stringResource(use), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
    }
}
