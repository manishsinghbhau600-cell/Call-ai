package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.AssistantConfig
import com.example.data.model.CallAiCatalog
import com.example.data.model.SpeakerRole
import com.example.ui.components.AnimatedVoiceWaveform
import com.example.ui.components.CallAiCard
import com.example.ui.components.CallAiTopBar
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDuration
import com.example.ui.theme.AmberSurface
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.IceBlueContainer
import com.example.viewmodel.LiveCallSessionState
import com.example.voice.VoiceAssistantController
import kotlinx.coroutines.delay

@Composable
fun LiveCallScreen(
    state: LiveCallSessionState,
    config: AssistantConfig,
    onBack: () -> Unit,
    onStartSession: (callerName: String, callerNumber: String, speakFn: (String) -> Unit) -> Unit,
    onTickTimer: () -> Unit,
    onSendCallerSpeech: (text: String, speakFn: (String) -> Unit) -> Unit,
    onSendUserMessage: (String) -> Unit,
    onTakeOver: () -> Unit,
    onEndAndSummarize: (onSaved: (String) -> Unit) -> Unit,
    onCallSaved: (String) -> Unit,
) {
    val context = LocalContext.current
    val voiceCtrl = remember(context) { VoiceAssistantController(context) }
    val isListening by voiceCtrl.isListening.collectAsState()
    val voiceOption = CallAiCatalog.voiceById(config.selectedVoiceId)

    var callerNameInput by remember { mutableStateOf("") }
    var callerNumberInput by remember { mutableStateOf("") }
    var messageInput by remember { mutableStateOf("") }
    var micNotice by remember { mutableStateOf<String?>(null) }

    val speakAi: (String) -> Unit = remember(voiceCtrl, voiceOption, config.selectedLanguageCode) {
        { text -> voiceCtrl.speak(text, voiceOption, config.selectedLanguageCode) }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micNotice = null
            voiceCtrl.startListening(
                languageCode = config.selectedLanguageCode,
                onResult = { heard -> onSendCallerSpeech(heard, speakAi) },
                onError = { msg -> micNotice = msg },
            )
        } else {
            micNotice = "Microphone permission denied. Type the caller's words below instead."
        }
    }

    DisposableEffect(Unit) {
        onDispose { voiceCtrl.release() }
    }

    LaunchedEffect(state.active) {
        while (state.active) {
            onTickTimer()
            delay(1000L)
        }
    }

    Scaffold(
        topBar = {
            CallAiTopBar(
                title = if (state.active) "Live AI Call" else "Start Live AI Session",
                onBack = onBack,
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .padding(horizontal = 16.dp),
            ) {
                if (!state.active) {
                    Spacer(Modifier.height(10.dp))
                    CallAiCard {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            StatusPill(
                                label = "Live Gemini AI + Android TTS/STT",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                icon = Icons.Rounded.AutoAwesome,
                            )
                            Text(
                                text = "Run a live voice screening session",
                                style = MaterialTheme.typography.headlineMedium,
                            )
                            Text(
                                text = "Android restricts direct cellular audio capture for third-party apps. This live session runs real Gemini AI replies, on-device speech-to-text, caller intent detection, and automatic Firestore summaries. For PSTN cellular forwarding, configure your SIP number in Profile.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedTextField(
                                value = callerNameInput,
                                onValueChange = { callerNameInput = it },
                                label = { Text("Caller Name (optional)") },
                                placeholder = { Text("e.g., City Dental Clinic") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("live_caller_name_input"),
                            )
                            OutlinedTextField(
                                value = callerNumberInput,
                                onValueChange = { callerNumberInput = it },
                                label = { Text("Caller Number (optional)") },
                                placeholder = { Text("e.g., +1 555 014 8890") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("live_caller_number_input"),
                            )
                            Button(
                                onClick = {
                                    onStartSession(callerNameInput, callerNumberInput, speakAi)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("begin_live_session_button"),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Rounded.PhoneInTalk, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Answer with Call AI")
                            }
                        }
                    }
                } else {
                    // Active Live Call Header
                    CallAiCard(containerColor = MaterialTheme.colorScheme.surface) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(state.callerName, style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        "${state.callerNumber} • ${formatDuration(state.elapsedSeconds)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                StatusPill(
                                    label = if (state.takenOverByUser) "You Took Over" else state.detectedPurpose,
                                    containerColor = if (state.urgentFlag) AmberSurface
                                    else if (state.takenOverByUser) EmeraldSurface
                                    else IceBlueContainer,
                                    contentColor = if (state.urgentFlag) AmberWarning
                                    else if (state.takenOverByUser) EmeraldSuccess
                                    else MaterialTheme.colorScheme.primary,
                                )
                            }
                            AnimatedVoiceWaveform(
                                active = state.aiThinking || isListening,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(34.dp),
                            )
                            if (state.extractedDetails.isNotBlank()) {
                                Text(
                                    text = "Extracted: ${state.extractedDetails}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (state.takeoverSuggested && !state.takenOverByUser) {
                                Surface(
                                    color = AmberSurface,
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.Rounded.Warning, null, tint = AmberWarning, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            "AI recommends taking over this call.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = AmberWarning,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Live Transcript Feed
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(state.lines) { line ->
                            val isAi = line.speaker == SpeakerRole.AI
                            val isUser = line.speaker == SpeakerRole.USER
                            val bg = when {
                                isAi -> MaterialTheme.colorScheme.primaryContainer
                                isUser -> EmeraldSurface
                                else -> MaterialTheme.colorScheme.surface
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = if (line.speaker == SpeakerRole.CALLER) Arrangement.Start else Arrangement.End,
                            ) {
                                Surface(
                                    color = bg,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.widthIn(max = 310.dp),
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = line.speaker.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(text = line.text, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                        if (state.aiThinking) {
                            item {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(vertical = 6.dp),
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Text(
                                        "Call AI is formulating a response...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    val errorText = state.errorMessage ?: micNotice
                    if (!errorText.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        ) {
                            Text(
                                text = errorText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }

                    // Input Bar (Mic + Text)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        IconButton(
                            onClick = {
                                if (isListening) {
                                    voiceCtrl.stopListening()
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        micNotice = null
                                        voiceCtrl.startListening(
                                            languageCode = config.selectedLanguageCode,
                                            onResult = { heard -> onSendCallerSpeech(heard, speakAi) },
                                            onError = { msg -> micNotice = msg },
                                        )
                                    } else {
                                        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            },
                            modifier = Modifier.testTag("live_mic_button"),
                        ) {
                            Icon(
                                imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                contentDescription = if (isListening) "Stop listening" else "Speak as caller",
                                tint = if (isListening) CrimsonDanger else MaterialTheme.colorScheme.primary,
                            )
                        }
                        OutlinedTextField(
                            value = messageInput,
                            onValueChange = { messageInput = it },
                            placeholder = {
                                Text(
                                    if (state.takenOverByUser) "Reply as yourself..."
                                    else "Type caller response..."
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("live_message_input"),
                            shape = RoundedCornerShape(14.dp),
                        )
                        IconButton(
                            onClick = {
                                val text = messageInput
                                messageInput = ""
                                if (state.takenOverByUser) {
                                    onSendUserMessage(text)
                                } else {
                                    onSendCallerSpeech(text, speakAi)
                                }
                            },
                            enabled = messageInput.isNotBlank() && !state.aiThinking && !state.finalizing,
                            modifier = Modifier.testTag("live_send_button"),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send message",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Action Buttons: Take Over & End + Summarize
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onTakeOver,
                            enabled = !state.takenOverByUser && !state.finalizing,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("live_takeover_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text(if (state.takenOverByUser) "Taken Over" else "Take Over")
                        }
                        Button(
                            onClick = { onEndAndSummarize(onCallSaved) },
                            enabled = !state.finalizing,
                            modifier = Modifier
                                .weight(1.3f)
                                .height(50.dp)
                                .testTag("live_end_summarize_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonDanger),
                        ) {
                            if (state.finalizing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Summarizing...")
                            } else {
                                Icon(Icons.Rounded.CallEnd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("End & Summarize")
                            }
                        }
                    }
                }
            }
        }
    }
}
