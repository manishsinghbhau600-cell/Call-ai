package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AssistantConfig
import com.example.data.model.CallAiCatalog
import com.example.data.model.CallRecord
import com.example.data.model.CallSourceType
import com.example.data.model.CallStatus
import com.example.data.model.FollowUpReminder
import com.example.data.model.PlanConfig
import com.example.data.model.PlanTier
import com.example.data.model.ScreeningAction
import com.example.data.model.SpeakerRole
import com.example.data.model.TranscriptLine
import com.example.data.model.UserProfile
import com.example.data.repository.CallAiRepository
import com.example.data.repository.GeminiAiRepository
import com.example.telephony.ScreeningPrefsStore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "CallAiVM"
private const val STOP_TIMEOUT_MS = 5_000L

data class LiveTranscriptItem(
    val speaker: SpeakerRole,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
)

data class LiveCallSessionState(
    val active: Boolean = false,
    val callerName: String = "Unknown Caller",
    val callerNumber: String = "+1 (555) 234-8910",
    val startedAtMillis: Long = 0L,
    val elapsedSeconds: Long = 0L,
    val detectedPurpose: String = "Identifying...",
    val extractedDetails: String = "",
    val urgentFlag: Boolean = false,
    val takeoverSuggested: Boolean = false,
    val takenOverByUser: Boolean = false,
    val aiThinking: Boolean = false,
    val finalizing: Boolean = false,
    val lines: List<LiveTranscriptItem> = emptyList(),
    val errorMessage: String? = null,
    val lastSavedCallId: String? = null,
)

class CallAiViewModel(
    private val repository: CallAiRepository,
    private val aiRepository: GeminiAiRepository,
    private val currentUserId: String,
) : ViewModel() {

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _errorBanner = MutableStateFlow<String?>(null)
    val errorBanner: StateFlow<String?> = _errorBanner.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _liveSession = MutableStateFlow(LiveCallSessionState())
    val liveSession: StateFlow<LiveCallSessionState> = _liveSession.asStateFlow()

    private val _selectedTranscript = MutableStateFlow<List<TranscriptLine>>(emptyList())
    val selectedTranscript: StateFlow<List<TranscriptLine>> = _selectedTranscript.asStateFlow()
    private var observedTranscriptCallId: String? = null

    val profile: StateFlow<UserProfile?> = repository.observeProfile(currentUserId)
        .catch { e -> handleStreamError("profile", e); emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val assistantConfig: StateFlow<AssistantConfig> = repository.observeAssistantConfig(currentUserId)
        .map { it ?: AssistantConfig(userId = currentUserId) }
        .catch { e -> handleStreamError("assistant config", e); emit(AssistantConfig(userId = currentUserId)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AssistantConfig(userId = currentUserId))

    val calls: StateFlow<List<CallRecord>> = repository.observeCalls(currentUserId)
        .catch { e -> handleStreamError("calls", e); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val reminders: StateFlow<List<FollowUpReminder>> = repository.observeReminders(currentUserId)
        .catch { e -> handleStreamError("reminders", e); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val planConfigs: StateFlow<Map<PlanTier, PlanConfig>> = repository.observePlanConfigs(currentUserId)
        .catch { e -> handleStreamError("plan configs", e); emit(CallAiCatalog.defaultPlans) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), CallAiCatalog.defaultPlans)

    private fun handleStreamError(streamName: String, error: Throwable) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w(TAG, "Stream error on $streamName", root)
        _errorBanner.value = root.localizedMessage ?: "Failed to sync $streamName."
    }

    fun clearMessages() {
        _bannerMessage.value = null
        _errorBanner.value = null
    }

    fun initializeUser(displayName: String, email: String?, photoUrl: String?) {
        viewModelScope.launch {
            repository.ensureUserInitialized(displayName, email, photoUrl)
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Could not initialize account." }
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            repository.completeOnboarding()
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Failed to save onboarding state." }
        }
    }

    fun activePlanConfig(profile: UserProfile?, configs: Map<PlanTier, PlanConfig>): PlanConfig {
        val tier = if (profile?.effectivePremium == true) profile.tier else PlanTier.FREE
        return configs[tier] ?: CallAiCatalog.defaultPlans[PlanTier.FREE]!!
    }

    fun saveAssistantSettings(
        context: Context,
        assistantEnabled: Boolean = assistantConfig.value.assistantEnabled,
        screenUnknownOnly: Boolean = assistantConfig.value.screenUnknownOnly,
        autoTakeoverPrompt: Boolean = assistantConfig.value.autoTakeoverPrompt,
        selectedVoiceId: String = assistantConfig.value.selectedVoiceId,
        selectedLanguageCode: String = assistantConfig.value.selectedLanguageCode,
        greetingMessage: String = assistantConfig.value.greetingMessage,
        customInstructions: String = assistantConfig.value.customInstructions,
        spamAction: ScreeningAction = assistantConfig.value.spamPolicy,
        unknownAction: ScreeningAction = assistantConfig.value.unknownPolicy,
        successToast: String = "Assistant settings saved",
    ) {
        ScreeningPrefsStore.saveSettings(
            context = context,
            enabled = assistantEnabled,
            screenUnknownOnly = screenUnknownOnly,
            spamAction = spamAction,
            unknownAction = unknownAction,
        )
        viewModelScope.launch {
            _busy.value = true
            repository.updateAssistantConfig(
                assistantEnabled = assistantEnabled,
                screenUnknownOnly = screenUnknownOnly,
                autoTakeoverPrompt = autoTakeoverPrompt,
                selectedVoiceId = selectedVoiceId,
                selectedLanguageCode = selectedLanguageCode,
                greetingMessage = greetingMessage,
                customInstructions = customInstructions,
                spamAction = spamAction,
                unknownAction = unknownAction,
            ).onSuccess {
                _bannerMessage.value = successToast
            }.onFailure {
                _errorBanner.value = it.localizedMessage ?: "Failed to update settings."
            }
            _busy.value = false
        }
    }

    fun syncScreenedEvents(context: Context) {
        val events = ScreeningPrefsStore.drainEvents(context)
        if (events.isEmpty()) return
        viewModelScope.launch {
            events.forEach { ev ->
                val status = when (ev.action) {
                    ScreeningAction.REJECT.name -> CallStatus.SPAM_BLOCKED
                    ScreeningAction.SILENCE.name -> CallStatus.SCREENED
                    else -> CallStatus.SCREENED
                }
                repository.saveCallSession(
                    callerName = if (ev.number == "Unknown") "Private Caller" else ev.number,
                    callerNumber = ev.number,
                    status = status,
                    purposeTag = if (status == CallStatus.SPAM_BLOCKED) "Spam" else "Screened",
                    summary = "${ev.reason} (${status.label}).",
                    detailedSummary = "Handled directly by native Android CallScreeningService with policy ${ev.action}.",
                    extractedInfo = ev.reason,
                    importantFlag = false,
                    durationSeconds = 0L,
                    sourceType = CallSourceType.SCREENING_SERVICE,
                    startedAtMillis = ev.timestampMillis,
                    transcript = emptyList(),
                    incrementUsage = false,
                )
            }
            _bannerMessage.value = "Synced ${events.size} screened call(s)."
        }
    }

    fun updateProfile(displayName: String, forwardingNumber: String?) {
        viewModelScope.launch {
            _busy.value = true
            repository.updateProfileDetails(displayName, forwardingNumber)
                .onSuccess { _bannerMessage.value = "Profile updated." }
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Could not save profile." }
            _busy.value = false
        }
    }

    fun startFreeTrial(tier: PlanTier, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            repository.startThreeDayTrial(tier)
                .onSuccess {
                    _bannerMessage.value = "3-day ${tier.displayName} trial activated!"
                    onSuccess()
                }
                .onFailure {
                    _errorBanner.value = it.localizedMessage ?: "Trial unavailable for this account."
                }
            _busy.value = false
        }
    }

    fun cancelSubscriptionToFree() {
        viewModelScope.launch {
            _busy.value = true
            repository.cancelToFreePlan()
                .onSuccess { _bannerMessage.value = "Plan reverted to Free Plan." }
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Could not update subscription." }
            _busy.value = false
        }
    }

    fun observeCallTranscript(callId: String) {
        if (observedTranscriptCallId == callId) return
        observedTranscriptCallId = callId
        viewModelScope.launch {
            repository.observeTranscript(currentUserId, callId)
                .catch { e -> handleStreamError("transcript", e); emit(emptyList()) }
                .collect { _selectedTranscript.value = it }
        }
    }

    fun saveCallNote(callId: String, note: String, importantFlag: Boolean) {
        viewModelScope.launch {
            _busy.value = true
            repository.updateCallNote(callId, note, importantFlag)
                .onSuccess { _bannerMessage.value = "Note saved." }
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Failed to save note." }
            _busy.value = false
        }
    }

    fun deleteCall(callId: String, onDeleted: () -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            repository.deleteCall(callId)
                .onSuccess {
                    _bannerMessage.value = "Call removed."
                    onDeleted()
                }
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Failed to delete call." }
            _busy.value = false
        }
    }

    fun toggleReminder(reminder: FollowUpReminder) {
        viewModelScope.launch {
            repository.toggleReminder(reminder.id, !reminder.completed)
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Could not update reminder." }
        }
    }

    fun addReminder(callId: String, title: String, dueLabel: String) {
        viewModelScope.launch {
            repository.addReminder(callId, title, dueLabel)
                .onSuccess { _bannerMessage.value = "Follow-up reminder added." }
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Failed to add reminder." }
        }
    }

    fun deleteAccount(onDeleted: () -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            repository.deleteAccountData()
                .onSuccess { onDeleted() }
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Account deletion failed. Re-sign in and retry." }
            _busy.value = false
        }
    }

    // --- Live Gemini AI Call Assistant Session ---

    fun startLiveSession(callerName: String, callerNumber: String, onAiSpeak: (String) -> Unit) {
        val cfg = assistantConfig.value
        val greeting = cfg.greetingMessage.ifBlank { AssistantConfig.DEFAULT_GREETING }
        _liveSession.value = LiveCallSessionState(
            active = true,
            callerName = callerName.trim().ifBlank { "Unknown Caller" },
            callerNumber = callerNumber.trim().ifBlank { "Private Number" },
            startedAtMillis = System.currentTimeMillis(),
            elapsedSeconds = 0L,
            detectedPurpose = "Screening...",
            lines = listOf(LiveTranscriptItem(SpeakerRole.AI, greeting)),
        )
        onAiSpeak(greeting)
    }

    fun tickLiveDuration() {
        val state = _liveSession.value
        if (!state.active || state.startedAtMillis == 0L) return
        val secs = ((System.currentTimeMillis() - state.startedAtMillis) / 1000L).coerceAtLeast(0L)
        _liveSession.update { it.copy(elapsedSeconds = secs) }
    }

    fun takeOverLiveCall() {
        _liveSession.update { state ->
            state.copy(
                takenOverByUser = true,
                lines = state.lines + LiveTranscriptItem(
                    SpeakerRole.USER,
                    "You joined the call and took over from Call AI.",
                ),
            )
        }
    }

    fun sendCallerMessage(text: String, onAiSpeak: (String) -> Unit) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val current = _liveSession.value
        if (!current.active || current.aiThinking || current.finalizing) return

        val updatedLines = current.lines + LiveTranscriptItem(SpeakerRole.CALLER, clean)
        if (current.takenOverByUser) {
            _liveSession.update { it.copy(lines = updatedLines, errorMessage = null) }
            return
        }

        _liveSession.update {
            it.copy(lines = updatedLines, aiThinking = true, errorMessage = null)
        }

        val cfg = assistantConfig.value
        val langName = CallAiCatalog.languageByCode(cfg.selectedLanguageCode).name

        viewModelScope.launch {
            val result = aiRepository.generateAssistantTurn(
                callerName = current.callerName,
                callerNumber = current.callerNumber,
                languageName = langName,
                customInstructions = cfg.customInstructions,
                greetingMessage = cfg.greetingMessage,
                transcript = updatedLines.map { it.speaker to it.text },
            )
            result.onSuccess { reply ->
                _liveSession.update { st ->
                    st.copy(
                        aiThinking = false,
                        detectedPurpose = reply.detectedPurpose,
                        extractedDetails = reply.extractedDetails.ifBlank { st.extractedDetails },
                        urgentFlag = st.urgentFlag || reply.isUrgent,
                        takeoverSuggested = st.takeoverSuggested || reply.shouldOfferTakeover,
                        lines = st.lines + LiveTranscriptItem(SpeakerRole.AI, reply.assistantReply),
                    )
                }
                onAiSpeak(reply.assistantReply)
            }.onFailure { err ->
                _liveSession.update { st ->
                    st.copy(
                        aiThinking = false,
                        errorMessage = err.localizedMessage ?: "Gemini AI failed to respond.",
                    )
                }
            }
        }
    }

    fun sendUserMessageDuringTakeover(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        _liveSession.update {
            it.copy(lines = it.lines + LiveTranscriptItem(SpeakerRole.USER, clean))
        }
    }

    fun endAndSummarizeLiveSession(onSaved: (String) -> Unit) {
        val state = _liveSession.value
        if (!state.active || state.finalizing) return

        val elapsed = ((System.currentTimeMillis() - state.startedAtMillis) / 1000L).coerceAtLeast(1L)
        _liveSession.update { it.copy(finalizing = true, errorMessage = null) }

        val cfg = assistantConfig.value
        val langName = CallAiCatalog.languageByCode(cfg.selectedLanguageCode).name
        val transcriptPairs = state.lines.map { it.speaker to it.text }

        viewModelScope.launch {
            val summaryRes = aiRepository.summarizeCall(
                callerName = state.callerName,
                callerNumber = state.callerNumber,
                transcript = transcriptPairs,
                languageName = langName,
            )
            val summary = summaryRes.getOrElse { err ->
                _liveSession.update {
                    it.copy(
                        finalizing = false,
                        errorMessage = err.localizedMessage ?: "Summary generation failed.",
                    )
                }
                return@launch
            }

            val finalStatus = if (state.takenOverByUser) CallStatus.USER_TAKEOVER else CallStatus.AI_HANDLED
            repository.saveCallSession(
                callerName = state.callerName,
                callerNumber = state.callerNumber,
                status = finalStatus,
                purposeTag = summary.purposeTag,
                summary = summary.shortSummary,
                detailedSummary = summary.detailedSummary,
                extractedInfo = summary.extractedInfo,
                importantFlag = summary.importantFlag || state.urgentFlag,
                durationSeconds = elapsed,
                sourceType = CallSourceType.LIVE_SESSION,
                startedAtMillis = state.startedAtMillis,
                transcript = transcriptPairs,
                suggestedFollowUp = summary.suggestedFollowUp.takeIf { it.isNotBlank() },
                incrementUsage = true,
            ).onSuccess { callId ->
                _liveSession.value = LiveCallSessionState(lastSavedCallId = callId)
                _bannerMessage.value = "Call summarized and saved."
                onSaved(callId)
            }.onFailure { err ->
                _liveSession.update {
                    it.copy(
                        finalizing = false,
                        errorMessage = err.localizedMessage ?: "Failed to save call record.",
                    )
                }
            }
        }
    }

    fun dismissLiveSession() {
        _liveSession.value = LiveCallSessionState()
    }
}
