/*
 * Copyright 2025 Google LLC
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.google.ai.edge.gallery.ui.voiceorder

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.ai.edge.gallery.R
import com.google.ai.edge.gallery.data.SAMPLE_RATE
import com.google.ai.edge.gallery.ui.common.chat.AudioRecorderPanel
import com.google.ai.edge.gallery.ui.modelmanager.ModelManagerViewModel
import kotlinx.coroutines.delay
import kotlin.math.pow

/** Navigation destination data */
object VoiceInputDestination {
    val route = "VoiceInputRoute"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceInputScreen(
    onNavigateToHistory: () -> Unit,
    onNavigateToInventory: () -> Unit = {},
    navigateUp: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: VoiceOrderViewModel = hiltViewModel(),
    modelManagerViewModel: ModelManagerViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val modelManagerUiState by modelManagerViewModel.uiState.collectAsStateWithLifecycle()
    
    var showAudioRecorder by remember { mutableStateOf(false) }
    var showPermissionDialog by remember { mutableStateOf(false) }
    
    // Audio recording permission launcher
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            showAudioRecorder = true
        } else {
            showPermissionDialog = true
        }
    }

    // Show success message briefly
    LaunchedEffect(uiState.lastOrderResult) {
        if (uiState.lastOrderResult != null && uiState.showSuccessMessage) {
            delay(3000)
            viewModel.clearSuccessMessage()
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            stringResource(R.string.voice_order_entry),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            stringResource(R.string.voice_order_entry_hindi),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = navigateUp) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(32.dp),
                modifier = Modifier.padding(32.dp)
            ) {
                // Status Text
                Text(
                    text = when {
                        uiState.isProcessing -> stringResource(R.string.processing_order)
                        uiState.isListening -> stringResource(R.string.listening)
                        else -> stringResource(R.string.tap_to_speak)
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = if (uiState.isListening) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )

                // Main Voice Input Button
                VoiceInputButton(
                    isListening = uiState.isListening,
                    isProcessing = uiState.isProcessing,
                    onClick = {
                        when (PackageManager.PERMISSION_GRANTED) {
                            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) -> {
                                showAudioRecorder = true
                            }
                            else -> {
                                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    }
                )

                // Success/Error Message
                uiState.lastOrderResult?.let { result ->
                    if (uiState.showSuccessMessage && result.success && result.productName != null && result.quantity != null) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.order_added,
                                    result.quantity,
                                    result.productName
                                ),
                                modifier = Modifier.padding(16.dp),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    } else if (!result.success) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            )
                        ) {
                            Text(
                                text = result.error ?: stringResource(R.string.order_entry_failed),
                                modifier = Modifier.padding(16.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                // Instructions
                if (!uiState.isListening && !uiState.isProcessing && uiState.lastOrderResult == null) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                stringResource(R.string.voice_order_description),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "Examples:\n• दो बर्गर पचास रुपये\n• एक चाय\n• तीन समोसा",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // Inventory and Sales buttons
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // View Inventory Button
                        Button(
                            onClick = onNavigateToInventory,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                        ) {
                            Text(
                                "View Inventory",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        
                        // View Sales Button (using history navigation)
                        Button(
                            onClick = onNavigateToHistory,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                        ) {
                            Text(
                                "View Sales",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // Whisper transcription note
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                        )
                    ) {
                        Text(
                            text = "Note: Audio transcription managed by Whisper model which not transcribes perfectly alot of the times. Better transcription will be supported once Gemma 3n litert model would support audio decoding in the future!",
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }
    }

    // Audio Recorder Bottom Sheet
    if (showAudioRecorder) {
        ModalBottomSheet(
            onDismissRequest = { showAudioRecorder = false },
        ) {
            AudioRecorderPanel { audioData ->
                showAudioRecorder = false
                // Pass audio data directly to the view model
                modelManagerUiState.selectedModel?.let { model ->
                    viewModel.processVoiceOrder(audioData, model)
                }
            }
        }
    }

    // Permission Dialog
    if (showPermissionDialog) {
        AlertDialog(
            onDismissRequest = { showPermissionDialog = false },
            title = { Text("Microphone Permission Required") },
            text = { Text("This feature requires microphone access to record voice commands.") },
            confirmButton = {
                TextButton(onClick = { showPermissionDialog = false }) {
                    Text("OK")
                }
            }
        )
    }
}

@Composable
private fun VoiceInputButton(
    isListening: Boolean,
    isProcessing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (isListening) 1.2f else 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(1000),
            androidx.compose.animation.core.RepeatMode.Reverse
        )
    )

    FloatingActionButton(
        onClick = onClick,
        modifier = modifier
            .size(120.dp)
            .graphicsLayer(
                scaleX = scale,
                scaleY = scale
            ),
        containerColor = when {
            isProcessing -> MaterialTheme.colorScheme.tertiary
            isListening -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.secondary
        }
    ) {
        when {
            isProcessing -> CircularProgressIndicator(
                color = MaterialTheme.colorScheme.onTertiary,
                modifier = Modifier.size(32.dp)
            )
            isListening -> Icon(
                Icons.Rounded.Stop,
                contentDescription = "Stop",
                modifier = Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.onPrimary
            )
            else -> Icon(
                Icons.Rounded.Mic,
                contentDescription = "Tap to Speak",
                modifier = Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.onSecondary
            )
        }
    }
}
