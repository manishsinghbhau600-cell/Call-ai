package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Help
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.UserProfile
import com.example.telephony.CallRoleManager
import com.example.ui.components.CallAiCard
import com.example.ui.components.CallAiTopBar
import com.example.ui.components.SettingsRowItem
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberSurface
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.CrimsonSurface
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSurface

@Composable
fun ProfileScreen(
    profile: UserProfile?,
    onSaveProfile: (displayName: String, forwardingNumber: String?) -> Unit,
    onOpenPlans: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenHelp: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
) {
    var name by remember(profile?.displayName) { mutableStateOf(profile?.displayName.orEmpty()) }
    var forwarding by remember(profile?.callForwardingNumber) { mutableStateOf(profile?.callForwardingNumber.orEmpty()) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text("Profile & Account", style = MaterialTheme.typography.headlineMedium) }

        item {
            CallAiCard {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.size(54.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Person, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(profile?.displayName?.ifBlank { "Call AI User" } ?: "Call AI User", style = MaterialTheme.typography.titleLarge)
                        Text(profile?.email.orEmpty().ifBlank { "Google Account" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        StatusPill(
                            label = profile?.tier?.displayName ?: "Free Plan",
                            containerColor = if (profile?.effectivePremium == true) EmeraldSurface else MaterialTheme.colorScheme.primaryContainer,
                            contentColor = if (profile?.effectivePremium == true) EmeraldSuccess else MaterialTheme.colorScheme.primary,
                            icon = Icons.Rounded.WorkspacePremium,
                        )
                    }
                }
            }
        }

        item {
            CallAiCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Account & Forwarding", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = forwarding,
                        onValueChange = { forwarding = it },
                        label = { Text("Optional SIP / Carrier Forwarding Number") },
                        placeholder = { Text("+1 555 000 0000") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val mmi = CallRoleManager.buildForwardingMmiCode(forwarding)
                    if (mmi.isNotBlank()) {
                        Text(
                            "Conditional no-answer forwarding MMI code: $mmi (dial manually only after provisioning a real VoIP/SIP backend).",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(
                        onClick = { onSaveProfile(name, forwarding.ifBlank { null }) },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Save Profile")
                    }
                }
            }
        }

        item {
            CallAiCard {
                Column {
                    SettingsRowItem(Icons.Rounded.WorkspacePremium, "Subscription & Trial", "Manage plan limits & 3-day trial", onClick = onOpenPlans, testTag = "profile_plans_row")
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsRowItem(Icons.Rounded.Settings, "App Settings", "Sync screening logs & preferences", onClick = onOpenAppSettings, testTag = "profile_app_settings_row")
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsRowItem(Icons.Rounded.PrivacyTip, "Privacy & Permissions", "Call screening role, mic & recording policy", onClick = onOpenPrivacy, testTag = "profile_privacy_row")
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsRowItem(Icons.AutoMirrored.Rounded.Help, "Help & Support", "Android vs iOS telephony & cost guide", onClick = onOpenHelp, testTag = "profile_help_row")
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button"),
                shape = RoundedCornerShape(12.dp),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, null)
                Spacer(Modifier.width(8.dp))
                Text("Sign Out")
            }
        }

        item {
            Button(
                onClick = { showDeleteDialog = true },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("delete_account_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonSurface, contentColor = CrimsonDanger),
            ) {
                Icon(Icons.Rounded.DeleteForever, null)
                Spacer(Modifier.width(8.dp))
                Text("Delete Account & All Data")
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete Call AI Account?") },
            text = { Text("This permanently deletes your profile, assistant rules, call history, transcripts, and reminders.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteAccount()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonDanger),
                ) { Text("Delete Permanently") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
fun AppSettingsScreen(
    onBack: () -> Unit,
    onSyncScreenedCalls: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenHelp: () -> Unit,
) {
    Scaffold(
        topBar = { CallAiTopBar(title = "App Settings", onBack = onBack) },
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
                        SettingsRowItem(
                            icon = Icons.Rounded.Sync,
                            title = "Sync Screened Calls Now",
                            subtitle = "Upload calls recorded locally by Android CallScreeningService",
                            onClick = onSyncScreenedCalls,
                            testTag = "sync_screened_calls_row",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsRowItem(
                            icon = Icons.Rounded.PrivacyTip,
                            title = "Privacy & Permissions",
                            subtitle = "Manage system roles and legal recording consent",
                            onClick = onOpenPrivacy,
                            testTag = "app_settings_privacy_row",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsRowItem(
                            icon = Icons.AutoMirrored.Rounded.Help,
                            title = "Help & Support",
                            subtitle = "Architecture limits, forwarding & API costs",
                            onClick = onOpenHelp,
                            testTag = "app_settings_help_row",
                        )
                    }
                }
            }
            item {
                CallAiCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Theme & Version", style = MaterialTheme.typography.titleMedium)
                        Text("Premium Light UI • Call AI v1.0", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun PrivacyPermissionsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var roleHeld by remember { mutableStateOf(CallRoleManager.isCallScreeningRoleHeld(context)) }
    var micGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var notifGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        )
    }

    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        roleHeld = CallRoleManager.isCallScreeningRoleHeld(context)
    }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> micGranted = granted }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> notifGranted = granted }

    Scaffold(
        topBar = { CallAiTopBar(title = "Privacy & Permissions", onBack = onBack) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                PermissionCard(
                    icon = Icons.Rounded.Shield,
                    title = "Android Call Screening Role",
                    description = "Required for native CallScreeningService to evaluate incoming calls and apply your spam/unknown rules without becoming default dialer.",
                    granted = roleHeld,
                    buttonLabel = if (roleHeld) "Active" else "Grant Role",
                    onClick = {
                        CallRoleManager.createRequestRoleIntent(context)?.let { roleLauncher.launch(it) }
                    },
                )
            }
            item {
                PermissionCard(
                    icon = Icons.Rounded.Mic,
                    title = "Microphone Access",
                    description = "Used only when you tap the mic button in Live AI Call sessions for on-device speech-to-text.",
                    granted = micGranted,
                    buttonLabel = if (micGranted) "Granted" else "Allow Microphone",
                    onClick = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                )
            }
            item {
                PermissionCard(
                    icon = Icons.Rounded.Notifications,
                    title = "Notifications",
                    description = "Delivers important screened-call alerts and follow-up reminders.",
                    granted = notifGranted,
                    buttonLabel = if (notifGranted) "Allowed" else "Allow Notifications",
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                )
            }
            item {
                CallAiCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Privacy & Recording Consent", style = MaterialTheme.typography.titleMedium)
                        Text("• Zero broad storage, SMS, or contact scraping permissions are requested.", style = MaterialTheme.typography.bodySmall)
                        Text("• Every call record, transcript, and reminder is isolated strictly to your Google account in Cloud Firestore.", style = MaterialTheme.typography.bodySmall)
                        Text("• Call recording / transcription is only legal with applicable consent disclosures; always notify callers.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    buttonLabel: String,
    onClick: () -> Unit,
) {
    CallAiCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
                    Text(title, style = MaterialTheme.typography.titleMedium)
                }
                StatusPill(
                    label = if (granted) "Ready" else "Needed",
                    containerColor = if (granted) EmeraldSurface else AmberSurface,
                    contentColor = if (granted) EmeraldSuccess else AmberWarning,
                )
            }
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(
                onClick = onClick,
                enabled = !granted,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(buttonLabel)
            }
        }
    }
}

@Composable
fun HelpSupportScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = { CallAiTopBar(title = "Help & Support", onBack = onBack) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                HelpSection(
                    title = "How Android Call Screening Works",
                    body = "Android lets Call AI hold ROLE_CALL_SCREENING via CallScreeningService to inspect incoming calls and allow, silence, or reject them. Android does not allow third-party apps to inject two-way AI audio directly into ordinary cellular calls.",
                )
            }
            item {
                HelpSection(
                    title = "What About Two-Way AI Answering & iOS?",
                    body = "On both Android and iOS (where CallKit also blocks controlling cellular audio), full conversational answering over cellular calls requires conditional carrier call forwarding (*61* / *67*) to a VoIP/SIP backend (Twilio, Telnyx, or LiveKit SIP) bridged to real-time STT, Gemini LLM, and neural TTS.",
                )
            }
            item {
                HelpSection(
                    title = "Estimated Production Costs (per active user / mo)",
                    body = "• SIP / VoIP number + inbound audio: ~$3.40–$6.50\n• Real-time Speech-to-Text: ~$1.20–$4.80\n• Gemini LLM summarization & turns: ~$0.05–$0.40\n• Neural Cloud TTS: ~$4.50–$27.00 depending on voice tier",
                )
            }
            item {
                HelpSection(
                    title = "Subscription & Data Deletion",
                    body = "Trial eligibility is enforced once per verified account. All data is stored under your user ID in Firestore and can be permanently deleted anytime from Profile → Delete Account.",
                )
            }
        }
    }
}

@Composable
private fun HelpSection(title: String, body: String) {
    CallAiCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
