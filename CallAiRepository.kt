package com.example.data.repository

import android.content.Context
import com.example.R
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
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.tasks.await

class CallAiRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with Google to access Call AI data.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun assistantDoc(uid: String) = userDoc(uid).collection("settings").document("assistant")
    private fun callsCol(uid: String) = userDoc(uid).collection("calls")
    private fun remindersCol(uid: String) = userDoc(uid).collection("reminders")

    private fun <T> Flow<T>.logFirestoreErrors(
        operationType: OperationType,
        path: String,
        uid: String,
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId"
        emitAll(
            userDoc(userId).snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.GET, path, userId)
        )
    }

    fun observeAssistantConfig(userId: String): Flow<AssistantConfig?> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId/settings/assistant"
        emitAll(
            assistantDoc(userId).snapshots()
                .map { it.toObject(AssistantConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.GET, path, userId)
        )
    }

    fun observeCalls(userId: String): Flow<List<CallRecord>> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId/calls"
        emitAll(
            callsCol(userId)
                .orderBy("startedAtMillis", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CallRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(OperationType.LIST, path, userId)
        )
    }

    fun observeTranscript(userId: String, callId: String): Flow<List<TranscriptLine>> = flow {
        require(userId.isNotBlank() && callId.isNotBlank())
        val path = "users/$userId/calls/$callId/transcript"
        emitAll(
            callsCol(userId).document(callId).collection("transcript")
                .orderBy("orderIndex", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(TranscriptLine::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(OperationType.LIST, path, userId)
        )
    }

    fun observeReminders(userId: String): Flow<List<FollowUpReminder>> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId/reminders"
        emitAll(
            remindersCol(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(FollowUpReminder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(OperationType.LIST, path, userId)
        )
    }

    fun observePlanConfigs(userId: String): Flow<Map<PlanTier, PlanConfig>> = flow {
        require(userId.isNotBlank())
        val path = "plan_configs"
        emitAll(
            db.collection("plan_configs").snapshots()
                .map { snapshot ->
                    val merged = CallAiCatalog.defaultPlans.toMutableMap()
                    snapshot.toObjects(PlanConfig::class.java).forEach { cfg ->
                        merged[cfg.planTier] = cfg
                    }
                    merged.toMap()
                }
                .logFirestoreErrors(OperationType.LIST, path, userId)
        )
    }

    suspend fun ensureUserInitialized(
        displayName: String,
        email: String?,
        photoUrl: String?,
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val docRef = userDoc(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifBlank { "Call AI User" }.take(120)
                val payload = mapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to email?.take(200),
                    "photoUrl" to photoUrl?.take(500),
                    "onboardingDone" to false,
                    "planTier" to PlanTier.FREE.name,
                    "trialUsed" to false,
                    "trialActive" to false,
                    "trialEndsAtMillis" to 0L,
                    "callsUsedThisPeriod" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.set(payload).await()
            }

            val assistantRef = assistantDoc(uid)
            if (!assistantRef.get().await().exists()) {
                val cfgPayload = mapOf(
                    "userId" to uid,
                    "assistantEnabled" to true,
                    "screenUnknownOnly" to true,
                    "autoTakeoverPrompt" to true,
                    "selectedVoiceId" to "aria_warm",
                    "selectedLanguageCode" to "en-US",
                    "greetingMessage" to AssistantConfig.DEFAULT_GREETING,
                    "customInstructions" to AssistantConfig.DEFAULT_INSTRUCTIONS,
                    "spamAction" to ScreeningAction.SILENCE.name,
                    "unknownAction" to ScreeningAction.ALLOW.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                assistantRef.set(cfgPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun completeOnboarding(): Result<Unit> =
        updateProfileFields(mapOf("onboardingDone" to true))

    suspend fun updateProfileDetails(displayName: String, forwardingNumber: String?): Result<Unit> {
        val safeName = displayName.trim().ifBlank { return Result.failure(IllegalArgumentException("Name cannot be empty")) }.take(120)
        val fields = mutableMapOf<String, Any>("displayName" to safeName)
        val cleanForward = forwardingNumber?.trim()?.take(40)
        if (!cleanForward.isNullOrEmpty()) {
            fields["callForwardingNumber"] = cleanForward
        }
        return updateProfileFields(fields)
    }

    private suspend fun updateProfileFields(fields: Map<String, Any>): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val payload = fields.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            userDoc(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun startThreeDayTrial(tier: PlanTier): Result<Unit> {
        require(tier == PlanTier.PREMIUM_MONTHLY || tier == PlanTier.PREMIUM_YEARLY) {
            "Select a Premium Monthly or Yearly plan for the 3-day trial."
        }
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val trialEnds = System.currentTimeMillis() + 3L * 24L * 60L * 60L * 1000L
            userDoc(uid).update(
                mapOf(
                    "planTier" to tier.name,
                    "trialUsed" to true,
                    "trialActive" to true,
                    "trialEndsAtMillis" to trialEnds,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelToFreePlan(): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            userDoc(uid).update(
                mapOf(
                    "planTier" to PlanTier.FREE.name,
                    "trialActive" to false,
                    "trialEndsAtMillis" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAssistantConfig(
        assistantEnabled: Boolean,
        screenUnknownOnly: Boolean,
        autoTakeoverPrompt: Boolean,
        selectedVoiceId: String,
        selectedLanguageCode: String,
        greetingMessage: String,
        customInstructions: String,
        spamAction: ScreeningAction,
        unknownAction: ScreeningAction,
    ): Result<Unit> {
        var path = "users/unknown/settings/assistant"
        return try {
            val uid = requireUserId()
            path = "users/$uid/settings/assistant"
            val cleanGreeting = greetingMessage.trim().ifBlank { AssistantConfig.DEFAULT_GREETING }.take(500)
            val cleanInstructions = customInstructions.trim().take(2000)
            assistantDoc(uid).update(
                mapOf(
                    "assistantEnabled" to assistantEnabled,
                    "screenUnknownOnly" to screenUnknownOnly,
                    "autoTakeoverPrompt" to autoTakeoverPrompt,
                    "selectedVoiceId" to selectedVoiceId.take(64),
                    "selectedLanguageCode" to selectedLanguageCode.take(16),
                    "greetingMessage" to cleanGreeting,
                    "customInstructions" to cleanInstructions,
                    "spamAction" to spamAction.name,
                    "unknownAction" to unknownAction.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCallSession(
        callerName: String,
        callerNumber: String,
        status: CallStatus,
        purposeTag: String,
        summary: String,
        detailedSummary: String,
        extractedInfo: String,
        importantFlag: Boolean,
        durationSeconds: Long,
        sourceType: CallSourceType,
        startedAtMillis: Long,
        transcript: List<Pair<SpeakerRole, String>>,
        suggestedFollowUp: String? = null,
        incrementUsage: Boolean = true,
    ): Result<String> {
        var path = "users/unknown/calls"
        return try {
            val uid = requireUserId()
            val callRef = callsCol(uid).document()
            path = callRef.path
            val preview = transcript.firstOrNull { it.first == SpeakerRole.CALLER }?.second
                ?: transcript.firstOrNull()?.second
                ?: summary

            val callPayload = mapOf<String, Any?>(
                "userId" to uid,
                "callerName" to callerName.trim().ifBlank { "Unknown Caller" }.take(120),
                "callerNumber" to callerNumber.trim().ifBlank { "Private Number" }.take(40),
                "callStatus" to status.name,
                "purposeTag" to purposeTag.trim().ifBlank { "General" }.take(80),
                "summary" to summary.trim().take(1000),
                "detailedSummary" to detailedSummary.trim().take(4000).ifBlank { null },
                "extractedInfo" to extractedInfo.trim().take(2000).ifBlank { null },
                "followUpNote" to null,
                "importantFlag" to importantFlag,
                "durationSeconds" to durationSeconds.coerceIn(0L, 14400L),
                "transcriptPreview" to preview.trim().take(600).ifBlank { null },
                "sourceType" to sourceType.name,
                "startedAtMillis" to startedAtMillis.coerceAtLeast(0L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            val batch = db.batch()
            batch.set(callRef, callPayload)

            transcript.forEachIndexed { idx, (speaker, text) ->
                val cleanText = text.trim().take(2000)
                if (cleanText.isNotEmpty()) {
                    val lineRef = callRef.collection("transcript").document()
                    batch.set(
                        lineRef,
                        mapOf(
                            "userId" to uid,
                            "speaker" to speaker.name,
                            "text" to cleanText,
                            "orderIndex" to idx.toLong(),
                            "createdAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }

            if (!suggestedFollowUp.isNullOrBlank()) {
                val reminderRef = remindersCol(uid).document()
                batch.set(
                    reminderRef,
                    mapOf(
                        "userId" to uid,
                        "callId" to callRef.id,
                        "title" to suggestedFollowUp.trim().take(160),
                        "dueLabel" to if (importantFlag) "Today" else "Tomorrow",
                        "completed" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            if (incrementUsage) {
                batch.update(
                    userDoc(uid),
                    mapOf(
                        "callsUsedThisPeriod" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            batch.commit().await()
            Result.success(callRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCallNote(callId: String, note: String, importantFlag: Boolean): Result<Unit> {
        var path = "users/unknown/calls/$callId"
        return try {
            val uid = requireUserId()
            require(callId.isNotBlank())
            path = "users/$uid/calls/$callId"
            callsCol(uid).document(callId).update(
                mapOf(
                    "followUpNote" to note.trim().take(2000),
                    "importantFlag" to importantFlag,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCall(callId: String): Result<Unit> {
        var path = "users/unknown/calls/$callId"
        return try {
            val uid = requireUserId()
            require(callId.isNotBlank())
            path = "users/$uid/calls/$callId"
            val callRef = callsCol(uid).document(callId)
            val lines = callRef.collection("transcript").get().await()
            val batch = db.batch()
            lines.documents.forEach { batch.delete(it.reference) }
            batch.delete(callRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleReminder(reminderId: String, completed: Boolean): Result<Unit> {
        var path = "users/unknown/reminders/$reminderId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/reminders/$reminderId"
            remindersCol(uid).document(reminderId).update(
                mapOf(
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addReminder(callId: String, title: String, dueLabel: String): Result<Unit> {
        var path = "users/unknown/reminders"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().ifBlank { return Result.failure(IllegalArgumentException("Enter a reminder title")) }.take(160)
            val docRef = remindersCol(uid).document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "callId" to callId.take(128),
                    "title" to cleanTitle,
                    "dueLabel" to dueLabel.trim().ifBlank { "Tomorrow" }.take(60),
                    "completed" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAccountData(): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val callsSnap = callsCol(uid).get().await()
            for (doc in callsSnap.documents) {
                val linesSnap = doc.reference.collection("transcript").get().await()
                val batch = db.batch()
                linesSnap.documents.forEach { batch.delete(it.reference) }
                batch.delete(doc.reference)
                batch.commit().await()
            }
            val remindersSnap = remindersCol(uid).get().await()
            if (!remindersSnap.isEmpty) {
                val batch = db.batch()
                remindersSnap.documents.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            val settingsSnap = userDoc(uid).collection("settings").get().await()
            if (!settingsSnap.isEmpty) {
                val batch = db.batch()
                settingsSnap.documents.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            userDoc(uid).delete().await()
            auth.currentUser?.delete()?.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
