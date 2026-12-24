package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CallRecord
import com.example.data.model.CallStatus
import com.example.data.model.PlanConfig
import com.example.data.model.SpeakerRole
import com.example.data.model.TranscriptLine
import com.example.ui.components.CallAiCard
import com.example.ui.components.CallAiTopBar
import com.example.ui.components.CallListItemCard
import com.example.ui.components.LocalArtwork
import com.example.ui.components.StatusPill
import com.example.ui.components.callStatusColors
import com.example.ui.components.formatCallTime
import com.example.ui.components.formatDuration
import com.example.ui.theme.AmberSurface
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.IceBlueContainer

@Composable
fun CallHistoryScreen(
    calls: List<CallRecord>,
    planConfig: PlanConfig,
    onOpenCallDetails: (String) -> Unit,
    onOpenPlans: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All") }
    val filters = listOf("All", "Important", "AI Handled", "Screened", "Blocked")

    val cutoffMillis = remember(planConfig.historyDays) {
        System.currentTimeMillis() - planConfig.historyDays * 24L * 60L * 60L * 1000L
    }

    val filtered = remember(calls, query, selectedFilter, cutoffMillis) {
        calls.filter { rec ->
            val withinRetention = rec.startedAtMillis == 0L || rec.startedAtMillis >= cutoffMillis
            val matchesQuery = query.isBlank() ||
                rec.callerName.contains(query, true) ||
                rec.callerNumber.contains(query, true) ||
                rec.summary.contains(query, true) ||
                rec.purposeTag.contains(query, true)
            val matchesFilter = when (selectedFilter) {
                "Important" -> rec.importantFlag
                "AI Handled" -> rec.status == CallStatus.AI_HANDLED
                "Screened" -> rec.status == CallStatus.SCREENED
                "Blocked" -> rec.status == CallStatus.SPAM_BLOCKED
                else -> true
            }
            withinRetention && matchesQuery && matchesFilter
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
        ) {
            Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
                Text("Call History", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Showing last ${planConfig.historyDays} days based on your active plan",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search caller, number, or purpose") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("call_history_search_input"),
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filters) { f ->
                        FilterChip(
                            selected = selectedFilter == f,
                            onClick = { selectedFilter = f },
                            label = { Text(f) },
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        LocalArtwork(
                            drawableRes = R.drawable.img_empty_calls,
                            contentDescription = "Empty call history",
                            modifier = Modifier.size(140.dp).clip(RoundedCornerShape(24.dp)),
                        )
                        Spacer(Modifier.height(14.dp))
                        Text("No matching calls", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (query.isNotBlank()) "Try clearing your search or filter."
                            else "Completed AI sessions and screened calls appear here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (planConfig.historyDays <= 7L && calls.size > filtered.size) {
                            Spacer(Modifier.height(12.dp))
                            OutlinedButton(onClick = onOpenPlans) {
                                Text("Unlock 90-Day History")
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(filtered, key = { it.id }) { call ->
                        CallListItemCard(record = call, onClick = { onOpenCallDetails(call.id) })
                    }
                }
            }
        }
    }
}

@Composable
fun CallDetailsScreen(
    record: CallRecord?,
    onBack: () -> Unit,
    onOpenSummary: (String) -> Unit,
    onOpenTranscript: (String) -> Unit,
    onSaveNote: (callId: String, note: String, important: Boolean) -> Unit,
    onAddReminder: (callId: String, title: String, due: String) -> Unit,
    onDeleteCall: (callId: String) -> Unit,
) {
    var noteText by remember(record?.id, record?.followUpNote) {
        mutableStateOf(record?.followUpNote.orEmpty())
    }
    var important by remember(record?.id, record?.importantFlag) {
        mutableStateOf(record?.importantFlag == true)
    }
    var showReminderDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            CallAiTopBar(
                title = "Call Details",
                onBack = onBack,
                actions = {
                    if (record != null) {
                        IconButton(onClick = { important = !important; onSaveNote(record.id, noteText, important) }) {
                            Icon(
                                imageVector = if (important) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = "Toggle important",
                                tint = if (important) AmberWarning else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete call", tint = CrimsonDanger)
                        }
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        if (record == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Call record not found.")
            }
            return@Scaffold
        }

        val (bg, fg) = callStatusColors(record.status)
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                CallAiCard {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill(record.status.label, bg, fg)
                            StatusPill(record.purposeTag, MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.colorScheme.onSurfaceVariant)
                            if (important) StatusPill("Important", AmberSurface, AmberWarning)
                        }
                        Text(record.callerName, style = MaterialTheme.typography.headlineMedium)
                        Text(
                            "${record.callerNumber} • ${formatCallTime(record.startedAtMillis)} • ${formatDuration(record.durationSeconds)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            "Source: ${record.source.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { onOpenSummary(record.id) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("open_call_summary_button"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Summary")
                    }
                    OutlinedButton(
                        onClick = { onOpenTranscript(record.id) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("open_full_transcript_button"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Rounded.Description, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Transcript")
                    }
                }
            }

            item {
                CallAiCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Quick Summary", style = MaterialTheme.typography.titleMedium)
                        Text(
                            record.summary.ifBlank { "No summary recorded." },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (!record.extractedInfo.isNullOrBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Surface(color = IceBlueContainer, shape = RoundedCornerShape(12.dp)) {
                                Text(
                                    text = "Key Details: ${record.extractedInfo}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }
                    }
                }
            }

            item {
                CallAiCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Post-Call Note", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = noteText,
                            onValueChange = { noteText = it },
                            placeholder = { Text("Add context or callback instructions...") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth().testTag("call_note_input"),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onSaveNote(record.id, noteText, important) },
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text("Save Note")
                            }
                            OutlinedButton(
                                onClick = { showReminderDialog = true },
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.NotificationsActive, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Remind Me")
                            }
                        }
                    }
                }
            }
        }

        if (showReminderDialog) {
            var remTitle by remember { mutableStateOf("Follow up with ${record.callerName}") }
            var remDue by remember { mutableStateOf("Tomorrow, 10:00 AM") }
            AlertDialog(
                onDismissRequest = { showReminderDialog = false },
                title = { Text("Add Follow-Up Reminder") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = remTitle, onValueChange = { remTitle = it }, label = { Text("Reminder") })
                        OutlinedTextField(value = remDue, onValueChange = { remDue = it }, label = { Text("When") })
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        onAddReminder(record.id, remTitle, remDue)
                        showReminderDialog = false
                    }) { Text("Save") }
                },
                dismissButton = {
                    TextButton(onClick = { showReminderDialog = false }) { Text("Cancel") }
                },
            )
        }

        if (showDeleteDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteDialog = false },
                title = { Text("Delete Call Record?") },
                text = { Text("This removes the call summary and transcript permanently from your account.") },
                confirmButton = {
                    Button(onClick = {
                        showDeleteDialog = false
                        onDeleteCall(record.id)
                    }) { Text("Delete") }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
                },
            )
        }
    }
}

@Composable
fun CallSummaryScreen(
    record: CallRecord?,
    isPremium: Boolean,
    onBack: () -> Unit,
    onOpenPlans: () -> Unit,
) {
    Scaffold(
        topBar = { CallAiTopBar(title = "Call Summary", onBack = onBack) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        if (record == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Call summary unavailable.")
            }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                CallAiCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill(record.purposeTag, MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.primary, Icons.Rounded.AutoAwesome)
                        Text(record.callerName, style = MaterialTheme.typography.headlineMedium)
                        Text(
                            record.summary,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
            item {
                CallAiCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Detailed Breakdown", style = MaterialTheme.typography.titleMedium)
                        if (isPremium) {
                            Text(
                                text = record.detailedSummary?.ifBlank { record.summary } ?: record.summary,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    "Upgrade to Premium or start the 3-day free trial for detailed multi-point call breakdowns.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Button(onClick = onOpenPlans) { Text("View Premium Plans") }
                        }
                    }
                }
            }
            if (!record.extractedInfo.isNullOrBlank()) {
                item {
                    CallAiCard {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Extracted Information", style = MaterialTheme.typography.titleMedium)
                            Text(record.extractedInfo, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FullTranscriptScreen(
    callId: String,
    callerName: String,
    transcript: List<TranscriptLine>,
    fullAccessEnabled: Boolean,
    onLoadTranscript: (String) -> Unit,
    onBack: () -> Unit,
    onOpenPlans: () -> Unit,
) {
    LaunchedEffect(callId) {
        onLoadTranscript(callId)
    }

    val visibleLines = if (fullAccessEnabled) transcript else transcript.take(2)

    Scaffold(
        topBar = { CallAiTopBar(title = "Full Transcript", onBack = onBack) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        if (transcript.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding).padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    "No conversation transcript captured for this call.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(callerName, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
            }
            items(visibleLines, key = { it.id }) { line ->
                val bg = when (line.role) {
                    SpeakerRole.AI -> IceBlueContainer
                    SpeakerRole.USER -> EmeraldSurface
                    SpeakerRole.CALLER -> MaterialTheme.colorScheme.surface
                }
                Surface(color = bg, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = line.role.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(text = line.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            if (!fullAccessEnabled && transcript.size > 2) {
                item {
                    CallAiCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.primary)
                                Text("Preview Limit (${transcript.size - 2} more messages)", style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                "Free plans show short transcript previews. Start your 3-day free trial to read full transcripts.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Button(onClick = onOpenPlans) { Text("Unlock Full Transcripts") }
                        }
                    }
                }
            }
        }
    }
}
