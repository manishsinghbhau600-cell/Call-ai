package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AssistantConfig
import com.example.data.model.CallAiCatalog
import com.example.data.model.ScreeningAction
import com.example.ui.components.CallAiCard
import com.example.ui.components.CallAiTopBar
import com.example.ui.components.SettingsRowItem
import com.example.ui.components.StatusPill
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSurface
import com.example.voice.VoiceAssistantController

@Composable
fun AssistantSettingsScreen(
    config: AssistantConfig,
    onBack: () -> Unit,
    onUpdateConfig: (
        assistantEnabled: Boolean,
        screenUnknownOnly: Boolean,
        autoTakeoverPrompt: Boolean,
        spamAction: ScreeningAction,
        unknownAction: ScreeningAction,
    ) -> Unit,
    onOpenVoices: () -> Unit,
    onOpenLanguages: () -> Unit,
    onOpenInstructions: () -> Unit,
) {
    val activeVoice = CallAiCatalog.voiceById(config.selectedVoiceId)
    val activeLang = CallAiCatalog.languageByCode(config.selectedLanguageCode)

    Scaffold(
        topBar = { CallAiTopBar(title = "Assistant Settings", onBack = onBack) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                CallAiCard {
                    Column {
                        ToggleRow(
                            title = "AI Call Screening",
                            subtitle = "Enable native Android screening rules for incoming calls",
                            checked = config.assistantEnabled,
                            onCheckedChange = {
                                onUpdateConfig(it, config.screenUnknownOnly, config.autoTakeoverPrompt, config.spamPolicy, config.unknownPolicy)
                            },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ToggleRow(
                            title = "Screen unknown callers only",
                            subtitle = "Avoid delaying recognized personal contacts",
                            checked = config.screenUnknownOnly,
                            onCheckedChange = {
                                onUpdateConfig(config.assistantEnabled, it, config.autoTakeoverPrompt, config.spamPolicy, config.unknownPolicy)
                            },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ToggleRow(
                            title = "Smart takeover prompt",
                            subtitle = "Highlight urgent calls so you can jump in quickly",
                            checked = config.autoTakeoverPrompt,
                            onCheckedChange = {
                                onUpdateConfig(config.assistantEnabled, config.screenUnknownOnly, it, config.spamPolicy, config.unknownPolicy)
                            },
                        )
                    }
                }
            }

            item {
                Text("Spam Caller Policy (STIR/SHAKEN Failed)", style = MaterialTheme.typography.titleMedium)
            }
            item {
                CallAiCard {
                    Column {
                        ScreeningAction.entries.forEachIndexed { idx, action ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = config.spamPolicy == action,
                                    onClick = {
                                        onUpdateConfig(config.assistantEnabled, config.screenUnknownOnly, config.autoTakeoverPrompt, action, config.unknownPolicy)
                                    },
                                )
                                Column {
                                    Text(action.label, style = MaterialTheme.typography.titleMedium)
                                    Text(action.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (idx < ScreeningAction.entries.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }

            item {
                Text("Unknown Caller Policy", style = MaterialTheme.typography.titleMedium)
            }
            item {
                CallAiCard {
                    Column {
                        ScreeningAction.entries.forEachIndexed { idx, action ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = config.unknownPolicy == action,
                                    onClick = {
                                        onUpdateConfig(config.assistantEnabled, config.screenUnknownOnly, config.autoTakeoverPrompt, config.spamPolicy, action)
                                    },
                                )
                                Column {
                                    Text(action.label, style = MaterialTheme.typography.titleMedium)
                                    Text(action.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (idx < ScreeningAction.entries.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }

            item {
                Text("Personalization", style = MaterialTheme.typography.titleMedium)
            }
            item {
                CallAiCard {
                    Column {
                        SettingsRowItem(
                            icon = Icons.Rounded.RecordVoiceOver,
                            title = "AI Voice",
                            subtitle = "${activeVoice.name} • ${activeVoice.style}",
                            onClick = onOpenVoices,
                            testTag = "settings_voice_row",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsRowItem(
                            icon = Icons.Rounded.Language,
                            title = "Language",
                            subtitle = "${activeLang.name} (${activeLang.nativeName})",
                            onClick = onOpenLanguages,
                            testTag = "settings_language_row",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsRowItem(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "Custom AI Instructions",
                            subtitle = "Personalized greeting & behavior rules",
                            onClick = onOpenInstructions,
                            testTag = "settings_instructions_row",
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun VoiceSelectionScreen(
    selectedVoiceId: String,
    languageCode: String,
    isPremium: Boolean,
    onBack: () -> Unit,
    onSelectVoice: (String) -> Unit,
    onOpenPlans: () -> Unit,
) {
    val context = LocalContext.current
    val voiceCtrl = remember(context) { VoiceAssistantController(context) }
    DisposableEffect(Unit) { onDispose { voiceCtrl.release() } }

    Scaffold(
        topBar = { CallAiTopBar(title = "AI Voice Selection", onBack = onBack) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(
                    "Preview voices using your device text-to-speech engine. Free plans include Aria; Premium unlocks all 6 voice profiles.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(CallAiCatalog.voices, key = { it.id }) { voice ->
                val locked = voice.premiumOnly && !isPremium
                val selected = voice.id == selectedVoiceId
                CallAiCard(
                    containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surface,
                    onClick = { if (locked) onOpenPlans() else onSelectVoice(voice.id) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(voice.name, style = MaterialTheme.typography.titleMedium)
                                if (locked) {
                                    StatusPill("Premium", MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.colorScheme.onSurfaceVariant, Icons.Rounded.Lock)
                                } else if (selected) {
                                    StatusPill("Selected", EmeraldSurface, EmeraldSuccess, Icons.Rounded.CheckCircle)
                                }
                            }
                            Text(voice.style, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(
                            onClick = { voiceCtrl.speak(voice.samplePhrase, voice, languageCode) },
                            modifier = Modifier.testTag("preview_voice_${voice.id}"),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Preview ${voice.name}", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LanguageSelectionScreen(
    selectedLanguageCode: String,
    isPremium: Boolean,
    onBack: () -> Unit,
    onSelectLanguage: (String) -> Unit,
    onOpenPlans: () -> Unit,
) {
    Scaffold(
        topBar = { CallAiTopBar(title = "Language Selection", onBack = onBack) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(
                    "Free plans include English & Hindi. Premium unlocks 10 global assistant languages.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(CallAiCatalog.languages, key = { it.code }) { lang ->
                val locked = lang.premiumOnly && !isPremium
                val selected = lang.code == selectedLanguageCode
                CallAiCard(
                    containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surface,
                    onClick = { if (locked) onOpenPlans() else onSelectLanguage(lang.code) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(lang.name, style = MaterialTheme.typography.titleMedium)
                            Text(lang.nativeName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        when {
                            locked -> StatusPill("Premium", MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.colorScheme.onSurfaceVariant, Icons.Rounded.Lock)
                            selected -> Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = EmeraldSuccess, modifier = Modifier.size(22.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CustomInstructionsScreen(
    config: AssistantConfig,
    customInstructionsEnabled: Boolean,
    onBack: () -> Unit,
    onSave: (greeting: String, instructions: String) -> Unit,
    onOpenPlans: () -> Unit,
) {
    var greeting by remember(config.greetingMessage) { mutableStateOf(config.greetingMessage) }
    var instructions by remember(config.customInstructions) { mutableStateOf(config.customInstructions) }

    Scaffold(
        topBar = { CallAiTopBar(title = "Custom AI Instructions", onBack = onBack) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                CallAiCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Personalized Greeting", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Spoken at the start of every Live AI Call session.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedTextField(
                            value = greeting,
                            onValueChange = { greeting = it.take(500) },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth().testTag("greeting_input"),
                        )
                    }
                }
            }
            item {
                CallAiCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Assistant Behavior Rules", style = MaterialTheme.typography.titleMedium)
                            if (!customInstructionsEnabled) {
                                StatusPill("Premium", MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.colorScheme.onSurfaceVariant, Icons.Rounded.Lock)
                            }
                        }
                        OutlinedTextField(
                            value = instructions,
                            onValueChange = { instructions = it.take(2000) },
                            enabled = customInstructionsEnabled,
                            minLines = 5,
                            placeholder = { Text("e.g., Ask deliveries to leave packages at the front porch...") },
                            modifier = Modifier.fillMaxWidth().testTag("custom_instructions_input"),
                        )
                        if (!customInstructionsEnabled) {
                            Text(
                                "Upgrade to Premium or start the 3-day free trial to edit custom AI instructions.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(onClick = onOpenPlans) { Text("Unlock Custom Instructions") }
                        }
                    }
                }
            }
            item {
                Button(
                    onClick = { onSave(greeting, instructions) },
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_instructions_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("Save Personalization")
                }
            }
        }
    }
}
