package com.trinity.sample.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.trinity.sample.R
import com.trinity.sample.ui.components.drawFilling
import com.trinity.sample.ui.components.press
import com.trinity.sample.ui.theme.Glass
import com.trinity.sample.ui.theme.StudioSurfaceHigh
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary

/** Shown while a clip is written backwards. Nothing else can be changed until it is done or stopped. */
@Composable
internal fun ReverseProgress(share: Float, picture: Bitmap?, onCancel: () -> Unit) {
    val view = LocalView.current
    DisposableEffect(view) {
        val before = view.keepScreenOn
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = before }
    }
    Dialog(onCancel, DialogProperties(dismissOnClickOutside = false)) { ReverseCard(share, picture, onCancel) }
}

@Composable
internal fun ReverseCard(share: Float, picture: Bitmap?, onCancel: () -> Unit) {
    val still = remember(picture) { picture?.asImageBitmap() }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(StudioSurfaceHigh).verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(Modifier.size(132.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(112.dp).clip(CircleShape)) {
                if (still != null) drawFilling(still)
                drawRect(Color.Black, alpha = 0.45f)
            }
            CircularProgressIndicator({ share }, Modifier.fillMaxSize(), color = Color.White, strokeWidth = 5.dp, trackColor = Glass)
            Icon(Icons.Rounded.FastRewind, null, tint = Color.White, modifier = Modifier.size(44.dp))
        }
        Text(percent(share), style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
        Text(stringResource(R.string.reverse_title), style = MaterialTheme.typography.titleMedium, color = TextPrimary, textAlign = TextAlign.Center)
        Text(stringResource(R.string.reverse_once), style = MaterialTheme.typography.bodyMedium, color = TextSecondary, textAlign = TextAlign.Center)
        Box(
            Modifier.press(onClick = onCancel).background(Glass, CircleShape).heightIn(min = 48.dp).padding(horizontal = 28.dp).testTag("reverse_cancel"),
            contentAlignment = Alignment.Center
        ) { Text(stringResource(R.string.cancel), style = MaterialTheme.typography.labelLarge, color = TextPrimary) }
    }
}
