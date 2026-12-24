package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AssistantConfig
import com.example.data.model.CallAiCatalog
import com.example.data.model.CallRecord
import com.example.data.model.FollowUpReminder
import com.example.data.model.PlanConfig
import com.example.data.model.UserProfile
import com.example.telephony.CallRoleManager
import com.example.ui.components.AnimatedVoiceWaveform
import com.example.ui.components.CallAiCard
import com.example.ui.components.CallListItemCard
import com.example.ui.components.FreePlanAdSlotBanner
import com.example.ui.components.LocalArtwork
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberSurface
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.IceBlueContainer

@Composable
fun HomeDashboardScreen(
    profile: UserProfile?,
    config: AssistantConfig,
    planConfig: PlanConfig,
    calls: List<CallRecord>,
    reminders: List<FollowUpReminder>,
    onToggleAssistant: (Boolean) -> Unit,
    onStartLiveCall: () -> Unit,
    onOpenCallDetails: (String) -> Unit,
    onOpenCallHistory: () -> Unit,
    onOpenAssistantSettings: () -> Unit,
    onOpenVoices: () -> Unit,
    onOpenLanguages: () -> Unit,
    onOpenInstructions: () -> Unit,
    onOpenPlans: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onToggleReminder: (FollowUpReminder) -> Unit,
) {
    val context = LocalContext.current
    val roleHeld = remember(context) { CallRoleManager.isCallScreeningRoleHeld(context) }
    val usedCalls = profile?.callsUsedThisPeriod ?: 0L
    val limitCalls = planConfig.callLimit.coerceAtLeast(1L)
    val remainingCalls = (limitCalls - usedCalls).coerceAtLeast(0L)
    val progress = (usedCalls.toFloat() / limitCalls.toFloat()).coerceIn(0f, 1f)
    val isPremium = profile?.effectivePremium == true
    val firstName = profile?.displayName?.substringBefore(" ").orEmpty().ifBlank { "there" }
    val activeVoice = CallAiCatalog.voiceById(config.selectedVoiceId)
    val activeLang = CallAiCatalog.languageByCode(config.selectedLanguageCode)
    val pendingReminders = reminders.filter { !it.completed }.take(3)

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Hello, $firstName",
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        Text(
                            text = if (config.assistantEnabled) "Call AI is ready to screen incoming calls"
                            else "Call AI screening is currently paused",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    StatusPill(
                        label = if (isPremium) {
                            if (profile?.trialActive == true) "3-Day Trial" else "Premium"
                        } else "Free",
                        containerColor = if (isPremium) EmeraldSurface else MaterialTheme.colorScheme.primaryContainer,
                        contentColor = if (isPremium) EmeraldSuccess else MaterialTheme.colorScheme.onPrimaryContainer,
                        icon = Icons.Rounded.WorkspacePremium,
                    )
                }
            }

            // Hero AI Assistant Status Card
            item {
                CallAiCard(
                    modifier = Modifier.testTag("assistant_status_card"),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(Color(0xFFFFFFFF), Color(0xFFEAF3FF))
                                )
                            ),
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (config.assistantEnabled) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.surfaceContainerHigh
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            Icons.Rounded.GraphicEq,
                                            contentDescription = "Assistant status",
                                            tint = if (config.assistantEnabled) Color.White
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = if (config.assistantEnabled) "Assistant Active" else "Assistant Paused",
                                            style = MaterialTheme.typography.titleLarge,
                                        )
                                        Text(
                                            text = "${activeVoice.name} • ${activeLang.name}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Switch(
                                    checked = config.assistantEnabled,
                                    onCheckedChange = onToggleAssistant,
                                    modifier = Modifier.testTag("assistant_master_switch"),
                                )
                            }

                            Spacer(Modifier.height(14.dp))
                            AnimatedVoiceWaveform(
                                active = config.assistantEnabled,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp),
                            )
                            Spacer(Modifier.height(14.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Button(
                                    onClick = onStartLiveCall,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("start_live_ai_session_button"),
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Live AI Call")
                                }
                                StatusPill(
                                    label = if (roleHeld) "Role Active" else "Enable Screening",
                                    containerColor = if (roleHeld) EmeraldSurface else AmberSurface,
                                    contentColor = if (roleHeld) EmeraldSuccess else AmberWarning,
                                    icon = Icons.Rounded.Shield,
                                )
                            }
                            if (!roleHeld) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "Tap Privacy & Permissions to grant Android Call Screening role for real incoming calls.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.clickable(onClick = onOpenPrivacy),
                                )
                            }
                        }
                    }
                }
            }

            // Visual Hero Banner
            item {
                CallAiCard(onClick = onOpenPlans) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        LocalArtwork(
                            drawableRes = R.drawable.img_hero_assistant,
                            contentDescription = "Call AI premium assistant",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(112.dp),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(112.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            Color(0xF0FFFFFF),
                                            Color(0xCCEEF5FF),
                                            Color(0x22EEF5FF),
                                        )
                                    )
                                ),
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(16.dp),
                        ) {
                            Text(
                                text = if (isPremium) "${profile?.tier?.displayName ?: "Premium"} Active" else "Try Premium Free for 3 Days",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (isPremium) "100 calls/mo • 6 voices • Full transcripts"
                                else "Unlock 100 calls/mo, 6 AI voices & full transcripts",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Stats & Allowance Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CallAiCard(modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Calls Handled",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${calls.size}",
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "${calls.count { it.importantFlag }} important",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    CallAiCard(
                        modifier = Modifier.weight(1.3f),
                        onClick = onOpenPlans,
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Remaining",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "$usedCalls / $limitCalls",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "$remainingCalls left",
                                style = MaterialTheme.typography.headlineMedium,
                            )
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = IceBlueContainer,
                            )
                        }
                    }
                }
            }

            // Quick Settings Tiles
            item {
                Text(
                    text = "Quick Personalization",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickTile(Icons.Rounded.Tune, "Rules", Modifier.weight(1f), onOpenAssistantSettings, "quick_rules")
                    QuickTile(Icons.Rounded.RecordVoiceOver, "Voices", Modifier.weight(1f), onOpenVoices, "quick_voices")
                    QuickTile(Icons.Rounded.Language, "Language", Modifier.weight(1f), onOpenLanguages, "quick_lang")
                    QuickTile(Icons.Rounded.AutoAwesome, "Prompt", Modifier.weight(1f), onOpenInstructions, "quick_prompt")
                }
            }

            if (planConfig.adsEnabled) {
                item { FreePlanAdSlotBanner(onUpgrade = onOpenPlans) }
            }

            // Follow-up Reminders
            if (pendingReminders.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text("Follow-Up Reminders", style = MaterialTheme.typography.titleMedium)
                    }
                }
                item {
                    CallAiCard {
                        Column {
                            pendingReminders.forEachIndexed { i, rem ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onToggleReminder(rem) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    IconButton(onClick = { onToggleReminder(rem) }) {
                                        Icon(
                                            imageVector = if (rem.completed) Icons.Rounded.CheckCircle
                                            else Icons.Rounded.RadioButtonUnchecked,
                                            contentDescription = "Toggle reminder",
                                            tint = if (rem.completed) EmeraldSuccess
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rem.title, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            rem.dueLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                if (i < pendingReminders.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                }
                            }
                        }
                    }
                }
            }

            // Recent Calls Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Recent Calls", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = onOpenCallHistory) {
                        Text("View all")
                    }
                }
            }

            if (calls.isEmpty()) {
                item {
                    CallAiCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            LocalArtwork(
                                drawableRes = R.drawable.img_empty_calls,
                                contentDescription = "No calls yet",
                                modifier = Modifier
                                    .size(110.dp)
                                    .clip(RoundedCornerShape(20.dp)),
                            )
                            Spacer(Modifier.height(10.dp))
                            Text("No calls yet", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Launch a Live AI Call session to experience Gemini screening, or enable Call Screening role for real incoming calls.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(calls.take(4), key = { it.id }) { call ->
                    CallListItemCard(
                        record = call,
                        onClick = { onOpenCallDetails(call.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickTile(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    testTag: String,
) {
    CallAiCard(
        modifier = modifier.testTag(testTag),
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
            }
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}
