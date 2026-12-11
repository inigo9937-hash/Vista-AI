package com.example.ui

import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RemoveRedEye
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.camera.CameraDeviceItem

@Composable
fun VistaScreen(
    uiState: VistaUiState,
    onAttachTextureView: (TextureView) -> Unit,
    onRefreshCameras: () -> Unit,
    onSelectCamera: (String) -> Unit,
    onRequestCameraPermission: () -> Unit,
    onDescribeNow: () -> Unit,
    onVoiceQuestion: () -> Unit,
    onToggleContinuous: () -> Unit,
    onEnablePocketMode: () -> Unit,
    onDisablePocketMode: () -> Unit,
    onCycleSpeechRate: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background
        ) { innerPadding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                val isWide = maxWidth >= 640.dp
                if (isWide) {
                    WideAssistantLayout(
                        uiState = uiState,
                        onAttachTextureView = onAttachTextureView,
                        onRefreshCameras = onRefreshCameras,
                        onSelectCamera = onSelectCamera,
                        onRequestCameraPermission = onRequestCameraPermission,
                        onDescribeNow = onDescribeNow,
                        onVoiceQuestion = onVoiceQuestion,
                        onToggleContinuous = onToggleContinuous,
                        onEnablePocketMode = onEnablePocketMode,
                        onCycleSpeechRate = onCycleSpeechRate
                    )
                } else {
                    CompactAssistantLayout(
                        uiState = uiState,
                        onAttachTextureView = onAttachTextureView,
                        onRefreshCameras = onRefreshCameras,
                        onSelectCamera = onSelectCamera,
                        onRequestCameraPermission = onRequestCameraPermission,
                        onDescribeNow = onDescribeNow,
                        onVoiceQuestion = onVoiceQuestion,
                        onToggleContinuous = onToggleContinuous,
                        onEnablePocketMode = onEnablePocketMode,
                        onCycleSpeechRate = onCycleSpeechRate
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = uiState.isPocketMode,
            enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMedium)),
            exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium))
        ) {
            PocketShieldOverlay(
                isContinuousMode = uiState.isContinuousMode,
                onUnlock = onDisablePocketMode
            )
        }
    }
}

@Composable
private fun CompactAssistantLayout(
    uiState: VistaUiState,
    onAttachTextureView: (TextureView) -> Unit,
    onRefreshCameras: () -> Unit,
    onSelectCamera: (String) -> Unit,
    onRequestCameraPermission: () -> Unit,
    onDescribeNow: () -> Unit,
    onVoiceQuestion: () -> Unit,
    onToggleContinuous: () -> Unit,
    onEnablePocketMode: () -> Unit,
    onCycleSpeechRate: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        TopAssistantHeader(
            hasExternalCamera = uiState.hasExternalCamera,
            speechRate = uiState.speechRate,
            onCycleSpeechRate = onCycleSpeechRate
        )

        CameraControlCard(
            cameras = uiState.cameras,
            selectedCamera = uiState.selectedCamera,
            hasCameraPermission = uiState.hasCameraPermission,
            isPreviewActive = uiState.isPreviewActive,
            isAnalyzing = uiState.isAnalyzing,
            onAttachTextureView = onAttachTextureView,
            onRefreshCameras = onRefreshCameras,
            onSelectCamera = onSelectCamera,
            onRequestCameraPermission = onRequestCameraPermission,
            previewHeightDp = 196
        )

        LiveTranscriptCard(
            status = uiState.status,
            displayLog = uiState.displayLog,
            lastQuestion = uiState.lastQuestion
        )

        ActionControlsSection(
            isContinuousMode = uiState.isContinuousMode,
            isListening = uiState.isListening,
            isAnalyzing = uiState.isAnalyzing,
            hasCameraPermission = uiState.hasCameraPermission,
            onDescribeNow = onDescribeNow,
            onVoiceQuestion = onVoiceQuestion,
            onToggleContinuous = onToggleContinuous,
            onEnablePocketMode = onEnablePocketMode
        )

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun WideAssistantLayout(
    uiState: VistaUiState,
    onAttachTextureView: (TextureView) -> Unit,
    onRefreshCameras: () -> Unit,
    onSelectCamera: (String) -> Unit,
    onRequestCameraPermission: () -> Unit,
    onDescribeNow: () -> Unit,
    onVoiceQuestion: () -> Unit,
    onToggleContinuous: () -> Unit,
    onEnablePocketMode: () -> Unit,
    onCycleSpeechRate: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        TopAssistantHeader(
            hasExternalCamera = uiState.hasExternalCamera,
            speechRate = uiState.speechRate,
            onCycleSpeechRate = onCycleSpeechRate
        )

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1.15f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CameraControlCard(
                    cameras = uiState.cameras,
                    selectedCamera = uiState.selectedCamera,
                    hasCameraPermission = uiState.hasCameraPermission,
                    isPreviewActive = uiState.isPreviewActive,
                    isAnalyzing = uiState.isAnalyzing,
                    onAttachTextureView = onAttachTextureView,
                    onRefreshCameras = onRefreshCameras,
                    onSelectCamera = onSelectCamera,
                    onRequestCameraPermission = onRequestCameraPermission,
                    previewHeightDp = 240
                )

                LiveTranscriptCard(
                    status = uiState.status,
                    displayLog = uiState.displayLog,
                    lastQuestion = uiState.lastQuestion
                )
            }

            Column(
                modifier = Modifier
                    .weight(0.85f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ActionControlsSection(
                    isContinuousMode = uiState.isContinuousMode,
                    isListening = uiState.isListening,
                    isAnalyzing = uiState.isAnalyzing,
                    hasCameraPermission = uiState.hasCameraPermission,
                    onDescribeNow = onDescribeNow,
                    onVoiceQuestion = onVoiceQuestion,
                    onToggleContinuous = onToggleContinuous,
                    onEnablePocketMode = onEnablePocketMode
                )
            }
        }
    }
}

@Composable
private fun TopAssistantHeader(
    hasExternalCamera: Boolean,
    speechRate: Float,
    onCycleSpeechRate: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                StatusPillBadge(
                    text = if (hasExternalCamera) {
                        stringResource(R.string.badge_usb_detected)
                    } else {
                        stringResource(R.string.badge_ai_ready)
                    },
                    icon = if (hasExternalCamera) Icons.Filled.Usb else Icons.Outlined.AutoAwesome,
                    containerColor = if (hasExternalCamera) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    contentColor = if (hasExternalCamera) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
            }
            Text(
                text = stringResource(R.string.subtitle_assistant),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        val speedLabel = if (speechRate == 1.0f) "1.0×" else "${speechRate}×"
        FilledTonalButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCycleSpeechRate()
            },
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("speech_rate_button"),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface
            )
        ) {
            Icon(
                imageVector = Icons.Filled.Speed,
                contentDescription = stringResource(R.string.tts_speed_label),
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = speedLabel,
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CameraControlCard(
    cameras: List<CameraDeviceItem>,
    selectedCamera: CameraDeviceItem?,
    hasCameraPermission: Boolean,
    isPreviewActive: Boolean,
    isAnalyzing: Boolean,
    onAttachTextureView: (TextureView) -> Unit,
    onRefreshCameras: () -> Unit,
    onSelectCamera: (String) -> Unit,
    onRequestCameraPermission: () -> Unit,
    previewHeightDp: Int
) {
    val haptic = LocalHapticFeedback.current
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.camera_section_title),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ExposedDropdownMenuBox(
                    expanded = menuExpanded,
                    onExpandedChange = {
                        if (cameras.isNotEmpty()) menuExpanded = !menuExpanded
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    val selectedText = selectedCamera?.let {
                        "${it.label} (${it.resolutionLabel})"
                    } ?: stringResource(R.string.camera_none_found)

                    OutlinedTextField(
                        value = selectedText,
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = menuExpanded)
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (selectedCamera?.isExternal == true) {
                                    Icons.Filled.Usb
                                } else {
                                    Icons.Outlined.CameraAlt
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                        ),
                        textStyle = MaterialTheme.typography.bodyMedium,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("camera_selector_dropdown")
                    )

                    ExposedDropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        cameras.forEach { cam ->
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (cam.isExternal) Icons.Filled.Usb else Icons.Filled.CameraAlt,
                                            contentDescription = null,
                                            tint = if (cam.isExternal) {
                                                MaterialTheme.colorScheme.secondary
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            },
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column {
                                            Text(
                                                text = cam.label,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = cam.resolutionLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                },
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    menuExpanded = false
                                    onSelectCamera(cam.id)
                                },
                                modifier = Modifier.testTag("camera_option_${cam.id}")
                            )
                        }
                    }
                }

                FilledTonalIconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onRefreshCameras()
                    },
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("refresh_cameras_button"),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = stringResource(R.string.camera_refresh)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(previewHeightDp.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(Color.Black)
                    .border(
                        width = 1.dp,
                        color = if (isAnalyzing) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                        shape = MaterialTheme.shapes.medium
                    )
            ) {
                val previewDesc = stringResource(R.string.camera_preview_desc)
                AndroidView(
                    factory = { ctx ->
                        TextureView(ctx).also { tv ->
                            tv.contentDescription = previewDesc
                            onAttachTextureView(tv)
                        }
                    },
                    update = { tv ->
                        onAttachTextureView(tv)
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("camera_preview_view")
                )

                if (!hasCameraPermission) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.surface,
                                        MaterialTheme.colorScheme.background
                                    )
                                )
                            )
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CameraAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = stringResource(R.string.permission_camera_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.permission_camera_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Button(
                                onClick = onRequestCameraPermission,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("grant_camera_permission_button")
                            ) {
                                Text(stringResource(R.string.permission_camera_button))
                            }
                        }
                    }
                } else {
                    // Subtle live HUD indicator over viewfinder
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.78f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isPreviewActive) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.tertiary
                                    }
                                )
                        )
                        Text(
                            text = if (selectedCamera?.isExternal == true) "USB-C" else "CAM",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    if (isAnalyzing) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .size(22.dp),
                            strokeWidth = 2.5.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveTranscriptCard(
    status: AssistantStatus,
    displayLog: String,
    lastQuestion: String?
) {
    val accentColor by animateColorAsState(
        targetValue = when (status) {
            AssistantStatus.IDLE -> MaterialTheme.colorScheme.primary
            AssistantStatus.ANALYZING -> MaterialTheme.colorScheme.primary
            AssistantStatus.LISTENING -> MaterialTheme.colorScheme.tertiary
            AssistantStatus.CONTINUOUS -> MaterialTheme.colorScheme.secondary
            AssistantStatus.ERROR -> MaterialTheme.colorScheme.error
        },
        label = "transcriptAccent"
    )

    val statusText = when (status) {
        AssistantStatus.IDLE -> stringResource(R.string.status_idle)
        AssistantStatus.ANALYZING -> stringResource(R.string.status_analyzing)
        AssistantStatus.LISTENING -> stringResource(R.string.status_listening)
        AssistantStatus.CONTINUOUS -> stringResource(R.string.status_continuous)
        AssistantStatus.ERROR -> stringResource(R.string.status_error)
    }

    val statusIcon = when (status) {
        AssistantStatus.IDLE -> Icons.Outlined.CheckCircle
        AssistantStatus.ANALYZING -> Icons.AutoMirrored.Filled.VolumeUp
        AssistantStatus.LISTENING -> Icons.Filled.Mic
        AssistantStatus.CONTINUOUS -> Icons.Filled.DirectionsWalk
        AssistantStatus.ERROR -> Icons.Outlined.ErrorOutline
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                liveRegion = LiveRegionMode.Polite
            }
            .testTag("transcript_log_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 96.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .heightIn(min = 96.dp)
                    .background(accentColor)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = statusText.uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = accentColor
                    )
                }

                Text(
                    text = displayLog,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (!lastQuestion.isNullOrBlank()) {
                    Text(
                        text = stringResource(R.string.log_question_prefix, lastQuestion),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionControlsSection(
    isContinuousMode: Boolean,
    isListening: Boolean,
    isAnalyzing: Boolean,
    hasCameraPermission: Boolean,
    onDescribeNow: () -> Unit,
    onVoiceQuestion: () -> Unit,
    onToggleContinuous: () -> Unit,
    onEnablePocketMode: () -> Unit
) {
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Primary 1-Tap Describe Button
        Button(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onDescribeNow()
            },
            enabled = hasCameraPermission && !isAnalyzing,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .testTag("describe_button"),
            shape = MaterialTheme.shapes.large,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.RemoveRedEye,
                contentDescription = null,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.action_describe_now),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = stringResource(R.string.action_describe_sub),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                )
            }
        }

        // Voice Question Button
        val voiceContainer by animateColorAsState(
            targetValue = if (isListening) {
                MaterialTheme.colorScheme.tertiary
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
            label = "voiceContainer"
        )
        val voiceContent by animateColorAsState(
            targetValue = if (isListening) {
                MaterialTheme.colorScheme.onTertiary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            label = "voiceContent"
        )

        FilledTonalButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onVoiceQuestion()
            },
            enabled = hasCameraPermission,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .testTag("voice_button"),
            shape = MaterialTheme.shapes.large,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = voiceContainer,
                contentColor = voiceContent
            ),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Mic,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = if (isListening) voiceContent else MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = if (isListening) {
                    stringResource(R.string.action_voice_listening)
                } else {
                    stringResource(R.string.action_voice_question)
                },
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
        }

        // Continuous Walk Mode (4-second interval) Button
        val continuousContainer by animateColorAsState(
            targetValue = if (isContinuousMode) {
                MaterialTheme.colorScheme.secondary
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
            label = "continuousContainer"
        )
        val continuousContent by animateColorAsState(
            targetValue = if (isContinuousMode) {
                MaterialTheme.colorScheme.onSecondary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            label = "continuousContent"
        )

        FilledTonalButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onToggleContinuous()
            },
            enabled = hasCameraPermission,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 68.dp)
                .testTag("continuous_button"),
            shape = MaterialTheme.shapes.large,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = continuousContainer,
                contentColor = continuousContent
            ),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.DirectionsWalk,
                contentDescription = null,
                modifier = Modifier.size(26.dp),
                tint = if (isContinuousMode) continuousContent else MaterialTheme.colorScheme.secondary
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isContinuousMode) {
                        stringResource(R.string.action_continuous_on)
                    } else {
                        stringResource(R.string.action_continuous_off)
                    },
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = stringResource(R.string.action_continuous_sub),
                    style = MaterialTheme.typography.bodyMedium,
                    color = continuousContent.copy(alpha = 0.8f)
                )
            }
        }

        // OLED Pocket Shield Button
        FilledTonalButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onEnablePocketMode()
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .testTag("pocket_button"),
            shape = MaterialTheme.shapes.large,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineBrightIfAvailable),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.VisibilityOff,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.action_pocket_shield),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = stringResource(R.string.action_pocket_sub),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private val androidx.compose.material3.ColorScheme.outlineBrightIfAvailable: Color
    get() = outlineVariant

@Composable
private fun StatusPillBadge(
    text: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor
            )
        }
    }
}
