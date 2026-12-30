package com.trinity.sample.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.ui.theme.Fill
import com.trinity.sample.ui.theme.InkOnSun
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary

/** The song that plays while recording. [isMicOn] is null when it is over before the next clip. */
@Composable
internal fun SongSheet(title: String, isMicOn: Boolean?, onMic: () -> Unit, onChange: () -> Unit, onRemove: () -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(56.dp).background(Fill.Amber, RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.MusicNote, null, tint = InkOnSun, modifier = Modifier.size(28.dp))
            }
            Column {
                Text(title, style = MaterialTheme.typography.titleLarge, color = TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(stringResource(R.string.camera_song_note), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
        }
        if (isMicOn != null) Row(
            Modifier.fillMaxWidth().toggleable(isMicOn, role = Role.Switch, onValueChange = { onMic() }).heightIn(min = 56.dp).padding(vertical = 6.dp).testTag("song_mic"),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.camera_song_mic), style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                Text(stringResource(R.string.camera_song_mic_note), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
            Switch(isMicOn, null)
        }
        SongRow(Icons.Rounded.SwapHoriz, stringResource(R.string.camera_song_change), "song_change", onChange)
        SongRow(Icons.Rounded.DeleteOutline, stringResource(R.string.camera_song_remove), "song_remove", onRemove)
    }
}

@Composable
private fun SongRow(icon: ImageVector, label: String, tag: String, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 56.dp).testTag(tag),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
) {
    Icon(icon, null, tint = TextPrimary, modifier = Modifier.size(24.dp))
    Text(label, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
}
