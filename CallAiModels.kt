package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PlanTier(val displayName: String, val priceLabel: String, val billingPeriod: String) {
    FREE("Free Plan", "$0", "per week"),
    PREMIUM_MONTHLY("Premium Monthly", "$9.99", "per month"),
    PREMIUM_YEARLY("Premium Yearly", "$79.99", "per year");

    companion object {
        fun safeParse(raw: String?): PlanTier =
            entries.firstOrNull { it.name == raw } ?: FREE
    }
}

enum class ScreeningAction(val label: String, val description: String) {
    ALLOW("Allow through", "Ring normally while logging caller details"),
    SILENCE("Silence call", "Mute ringing and send to assistant / voicemail"),
    REJECT("Block call", "Reject incoming call automatically");

    companion object {
        fun safeParse(raw: String?): ScreeningAction =
            entries.firstOrNull { it.name == raw } ?: SILENCE
    }
}

enum class CallStatus(val label: String) {
    SCREENED("Screened"),
    AI_HANDLED("AI Handled"),
    USER_TAKEOVER("Took Over"),
    MISSED("Missed"),
    SPAM_BLOCKED("Blocked");

    companion object {
        fun safeParse(raw: String?): CallStatus =
            entries.firstOrNull { it.name == raw } ?: SCREENED
    }
}

enum class CallSourceType(val label: String) {
    SCREENING_SERVICE("Android Call Screening"),
    LIVE_SESSION("Live AI Session"),
    USER_LOGGED("Logged Call");

    companion object {
        fun safeParse(raw: String?): CallSourceType =
            entries.firstOrNull { it.name == raw } ?: LIVE_SESSION
    }
}

enum class SpeakerRole(val label: String) {
    CALLER("Caller"),
    AI("Call AI"),
    USER("You");

    companion object {
        fun safeParse(raw: String?): SpeakerRole =
            entries.firstOrNull { it.name == raw } ?: CALLER
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val photoUrl: String? = null,
    val onboardingDone: Boolean = false,
    val planTier: String = PlanTier.FREE.name,
    val trialUsed: Boolean = false,
    val trialActive: Boolean = false,
    val trialEndsAtMillis: Long = 0L,
    val callsUsedThisPeriod: Long = 0L,
    val callForwardingNumber: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val tier: PlanTier get() = PlanTier.safeParse(planTier)
    val effectivePremium: Boolean
        get() = tier != PlanTier.FREE &&
            (!trialActive || trialEndsAtMillis > System.currentTimeMillis())
}

@Keep
@IgnoreExtraProperties
data class AssistantConfig(
    @DocumentId val id: String = "assistant",
    val userId: String = "",
    val assistantEnabled: Boolean = true,
    val screenUnknownOnly: Boolean = true,
    val autoTakeoverPrompt: Boolean = true,
    val selectedVoiceId: String = "aria_warm",
    val selectedLanguageCode: String = "en-US",
    val greetingMessage: String = DEFAULT_GREETING,
    val customInstructions: String = DEFAULT_INSTRUCTIONS,
    val spamAction: String = ScreeningAction.SILENCE.name,
    val unknownAction: String = ScreeningAction.ALLOW.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val spamPolicy: ScreeningAction get() = ScreeningAction.safeParse(spamAction)
    val unknownPolicy: ScreeningAction get() = ScreeningAction.safeParse(unknownAction)

    companion object {
        const val DEFAULT_GREETING =
            "Hello, I am Call AI assisting right now. May I ask who is calling and how I can help?"
        const val DEFAULT_INSTRUCTIONS =
            "Be polite, concise, and professional. Ask the caller's full name, company if relevant, reason for calling, and whether it is urgent. Never share private personal information."
    }
}

@Keep
@IgnoreExtraProperties
data class CallRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val callerName: String = "",
    val callerNumber: String = "",
    val callStatus: String = CallStatus.AI_HANDLED.name,
    val purposeTag: String = "General",
    val summary: String = "",
    val detailedSummary: String? = null,
    val extractedInfo: String? = null,
    val followUpNote: String? = null,
    val importantFlag: Boolean = false,
    val durationSeconds: Long = 0L,
    val transcriptPreview: String? = null,
    val sourceType: String = CallSourceType.LIVE_SESSION.name,
    val startedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val status: CallStatus get() = CallStatus.safeParse(callStatus)
    val source: CallSourceType get() = CallSourceType.safeParse(sourceType)
}

@Keep
@IgnoreExtraProperties
data class TranscriptLine(
    @DocumentId val id: String = "",
    val userId: String = "",
    val speaker: String = SpeakerRole.CALLER.name,
    val text: String = "",
    val orderIndex: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val role: SpeakerRole get() = SpeakerRole.safeParse(speaker)
}

@Keep
@IgnoreExtraProperties
data class FollowUpReminder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val callId: String = "",
    val title: String = "",
    val dueLabel: String = "Today",
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PlanConfig(
    @DocumentId val id: String = "",
    val tier: String = PlanTier.FREE.name,
    val callLimit: Long = 5L,
    val maxDurationMinutes: Long = 3L,
    val historyDays: Long = 7L,
    val voiceLimit: Long = 1L,
    val languageLimit: Long = 2L,
    val adsEnabled: Boolean = true,
    val customInstructionsEnabled: Boolean = false,
    val fullTranscriptEnabled: Boolean = false,
    val priceLabel: String = "$0 / week",
) {
    val planTier: PlanTier get() = PlanTier.safeParse(tier)
}

data class VoiceOption(
    val id: String,
    val name: String,
    val style: String,
    val pitch: Float,
    val speechRate: Float,
    val premiumOnly: Boolean,
    val samplePhrase: String,
)

data class LanguageOption(
    val code: String,
    val name: String,
    val nativeName: String,
    val premiumOnly: Boolean,
)

object CallAiCatalog {
    val defaultPlans: Map<PlanTier, PlanConfig> = mapOf(
        PlanTier.FREE to PlanConfig(
            id = "FREE",
            tier = PlanTier.FREE.name,
            callLimit = 5L,
            maxDurationMinutes = 3L,
            historyDays = 7L,
            voiceLimit = 1L,
            languageLimit = 2L,
            adsEnabled = true,
            customInstructionsEnabled = false,
            fullTranscriptEnabled = false,
            priceLabel = "$0 / week",
        ),
        PlanTier.PREMIUM_MONTHLY to PlanConfig(
            id = "PREMIUM_MONTHLY",
            tier = PlanTier.PREMIUM_MONTHLY.name,
            callLimit = 100L,
            maxDurationMinutes = 15L,
            historyDays = 90L,
            voiceLimit = 6L,
            languageLimit = 10L,
            adsEnabled = false,
            customInstructionsEnabled = true,
            fullTranscriptEnabled = true,
            priceLabel = "$9.99 / month",
        ),
        PlanTier.PREMIUM_YEARLY to PlanConfig(
            id = "PREMIUM_YEARLY",
            tier = PlanTier.PREMIUM_YEARLY.name,
            callLimit = 100L,
            maxDurationMinutes = 15L,
            historyDays = 90L,
            voiceLimit = 6L,
            languageLimit = 10L,
            adsEnabled = false,
            customInstructionsEnabled = true,
            fullTranscriptEnabled = true,
            priceLabel = "$79.99 / year (Save 33%)",
        ),
    )

    val voices: List<VoiceOption> = listOf(
        VoiceOption(
            id = "aria_warm",
            name = "Aria",
            style = "Warm & Clear",
            pitch = 1.0f,
            speechRate = 0.98f,
            premiumOnly = false,
            samplePhrase = "Hello, I am Call AI assisting right now. May I ask who is calling?",
        ),
        VoiceOption(
            id = "david_calm",
            name = "David",
            style = "Calm Executive",
            pitch = 0.88f,
            speechRate = 0.95f,
            premiumOnly = true,
            samplePhrase = "Good day, you have reached the Call AI assistant. How may I direct your message?",
        ),
        VoiceOption(
            id = "maya_bright",
            name = "Maya",
            style = "Friendly & Crisp",
            pitch = 1.12f,
            speechRate = 1.04f,
            premiumOnly = true,
            samplePhrase = "Hi there! Thanks for calling. Could you share your name and reason for calling?",
        ),
        VoiceOption(
            id = "liam_neutral",
            name = "Liam",
            style = "Natural Studio",
            pitch = 0.94f,
            speechRate = 1.0f,
            premiumOnly = true,
            samplePhrase = "Hello, I am screening this call. Please let me know if this is urgent.",
        ),
        VoiceOption(
            id = "sofia_soft",
            name = "Sofia",
            style = "Soft Concierge",
            pitch = 1.06f,
            speechRate = 0.93f,
            premiumOnly = true,
            samplePhrase = "Hello, I am happy to take a note so they can call you back promptly.",
        ),
        VoiceOption(
            id = "noah_concise",
            name = "Noah",
            style = "Fast & Direct",
            pitch = 0.91f,
            speechRate = 1.10f,
            premiumOnly = true,
            samplePhrase = "Hi, Call AI speaking. State your name and purpose briefly, please.",
        ),
    )

    val languages: List<LanguageOption> = listOf(
        LanguageOption("en-US", "English (US)", "English", false),
        LanguageOption("hi-IN", "Hindi", "हिन्दी", false),
        LanguageOption("es-ES", "Spanish", "Español", true),
        LanguageOption("fr-FR", "French", "Français", true),
        LanguageOption("de-DE", "German", "Deutsch", true),
        LanguageOption("pt-BR", "Portuguese", "Português", true),
        LanguageOption("it-IT", "Italian", "Italiano", true),
        LanguageOption("ja-JP", "Japanese", "日本語", true),
        LanguageOption("ko-KR", "Korean", "한국어", true),
        LanguageOption("ar-SA", "Arabic", "العربية", true),
    )

    fun voiceById(id: String): VoiceOption =
        voices.firstOrNull { it.id == id } ?: voices.first()

    fun languageByCode(code: String): LanguageOption =
        languages.firstOrNull { it.code == code } ?: languages.first()
}

data class AiTurnReply(
    val assistantReply: String,
    val detectedPurpose: String,
    val extractedDetails: String,
    val isUrgent: Boolean,
    val shouldOfferTakeover: Boolean,
)

data class AiCallSummaryResult(
    val purposeTag: String,
    val shortSummary: String,
    val detailedSummary: String,
    val extractedInfo: String,
    val importantFlag: Boolean,
    val suggestedFollowUp: String,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
