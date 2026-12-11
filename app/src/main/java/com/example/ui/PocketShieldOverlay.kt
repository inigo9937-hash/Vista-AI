package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.PocketDimText
import com.example.ui.theme.PureOledBlack

@Composable
fun PocketShieldOverlay(
    isContinuousMode: Boolean,
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val accessibilityDesc = stringResource(R.string.pocket_accessibility_desc)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PureOledBlack)
            .testTag("pocket_shield_overlay")
            .semantics {
                contentDescription = accessibilityDesc
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onUnlock()
                    },
                    onTap = { /* Consume accidental single taps */ },
                    onLongPress = { /* Consume accidental long presses */ }
                )
            }
            .pointerInput(Unit) {
                detectDragGestures { _, _ -> /* Consume accidental pocket swipes */ }
            }
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Lock,
                contentDescription = null,
                tint = PocketDimText,
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.pocket_title),
                style = MaterialTheme.typography.titleLarge,
                color = PocketDimText,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (isContinuousMode) {
                    "${stringResource(R.string.pocket_subtitle)} · ${stringResource(R.string.status_continuous)}"
                } else {
                    stringResource(R.string.pocket_subtitle)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = PocketDimText,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.pocket_unlock_hint),
                style = MaterialTheme.typography.labelLarge,
                color = PocketDimText,
                textAlign = TextAlign.Center
            )
        }
    }
}
