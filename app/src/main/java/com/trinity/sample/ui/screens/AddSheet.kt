package com.trinity.sample.ui.screens

import android.graphics.Bitmap
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trinity.sample.R
import com.trinity.sample.ui.components.StudioIcons
import com.trinity.sample.ui.components.press
import com.trinity.sample.ui.theme.Fill
import kotlin.math.abs
import kotlin.math.sin

/** Everything that can be put into a video. */
enum class AddKind(@StringRes val label: Int, val fill: Brush) {
    MEDIA(R.string.add_media, Fill.Sky),
    TEXT(R.string.tool_text, Fill.Rose),
    MUSIC(R.string.mix_music, Fill.Amber),
    VOICE(R.string.add_voice, Fill.Coral),
    SOUND_EFFECT(R.string.add_sound_effect, Fill.Amber),
    STICKER(R.string.add_sticker, Fill.Rose),
    OVERLAY(R.string.lane_overlay, Fill.Sea),
    EFFECT(R.string.add_effect, Fill.Violet)
}

/** One tile for each thing that can be added, with a small picture of what it will be. */
@Composable
internal fun AddPanel(frame: Bitmap?, onAdd: (AddKind) -> Unit) {
    val picture = remember(frame) { frame?.asImageBitmap() }
    val scale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
        val columns = when {
            maxWidth >= 600.dp -> 8
            scale > 1.3f -> 3
            else -> 4
        }
        Column(Modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AddKind.entries.chunked(columns).forEach { row ->
                Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { kind ->
                        val shape = RoundedCornerShape(20.dp)
                        Column(
                            Modifier.weight(1f).fillMaxHeight().press { onAdd(kind) }.clip(shape).background(kind.fill).heightIn(min = 96.dp)
                                .testTag("add_${kind.name.lowercase()}").padding(start = 6.dp, end = 6.dp, top = 9.dp, bottom = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
                        ) {
                            Box(Modifier.size(50.dp, 42.dp).clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
                                when (kind) {
                                    AddKind.MEDIA -> {
                                        Card(Modifier.offset(x = (-9).dp, y = 1.dp).rotate(-12f).size(28.dp, 34.dp))
                                        Card(Modifier.offset(x = 6.dp).rotate(7f).size(28.dp, 36.dp), picture)
                                    }
                                    AddKind.OVERLAY -> {
                                        Card(Modifier.size(48.dp, 36.dp), picture)
                                        Card(Modifier.align(Alignment.BottomEnd).size(24.dp, 20.dp))
                                    }
                                    AddKind.TEXT -> Text("Aa", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 32.sp / scale)
                                    AddKind.STICKER -> Text("😎", fontSize = 32.sp / scale)
                                    AddKind.MUSIC -> Bars()
                                    AddKind.VOICE -> Icon(Icons.Rounded.Mic, null, tint = Color.White, modifier = Modifier.size(38.dp))
                                    AddKind.SOUND_EFFECT -> Icon(Icons.Rounded.Bolt, null, tint = Color.White, modifier = Modifier.size(40.dp))
                                    AddKind.EFFECT -> Icon(Icons.Rounded.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(36.dp))
                                }
                            }
                            Text(
                                stringResource(kind.label), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = Color.White,
                                textAlign = TextAlign.Center, maxLines = 3, minLines = if (columns < 8) 2 else 1
                            )
                        }
                    }
                    repeat(columns - row.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** A little photo with a white edge. */
@Composable
private fun Card(modifier: Modifier, picture: ImageBitmap? = null) {
    Box(modifier.background(Color.White, RoundedCornerShape(7.dp)).padding(2.dp).clip(RoundedCornerShape(5.dp)).background(Fill.Violet), contentAlignment = Alignment.Center) {
        if (picture != null) Image(picture, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Icon(StudioIcons.Clip, null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(12.dp))
    }
}

@Composable
private fun Bars() = Canvas(Modifier.fillMaxSize().padding(horizontal = 3.dp)) {
    val wide = 4.dp.toPx()
    val count = 7
    for (i in 0 until count) {
        val high = size.height * (0.3f + 0.7f * abs(sin(i * 1.15f + 0.6f)))
        drawRoundRect(Color.White, Offset(i * (size.width - wide) / (count - 1), (size.height - high) / 2), Size(wide, high), CornerRadius(wide / 2))
    }
}
