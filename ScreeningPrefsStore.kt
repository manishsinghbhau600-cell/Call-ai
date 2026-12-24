package com.example.telephony

import android.content.Context
import com.example.data.model.ScreeningAction
import org.json.JSONArray
import org.json.JSONObject

data class ScreeningEvent(
    val number: String,
    val action: String,
    val reason: String,
    val timestampMillis: Long,
)

object ScreeningPrefsStore {
    private const val PREFS_NAME = "call_ai_screening_prefs"
    private const val KEY_ENABLED = "assistant_enabled"
    private const val KEY_UNKNOWN_ONLY = "screen_unknown_only"
    private const val KEY_SPAM_ACTION = "spam_action"
    private const val KEY_UNKNOWN_ACTION = "unknown_action"
    private const val KEY_EVENTS = "pending_events"

    fun saveSettings(
        context: Context,
        enabled: Boolean,
        screenUnknownOnly: Boolean,
        spamAction: ScreeningAction,
        unknownAction: ScreeningAction,
    ) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, enabled)
            .putBoolean(KEY_UNKNOWN_ONLY, screenUnknownOnly)
            .putString(KEY_SPAM_ACTION, spamAction.name)
            .putString(KEY_UNKNOWN_ACTION, unknownAction.name)
            .apply()
    }

    fun isEnabled(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, true)

    fun screenUnknownOnly(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_UNKNOWN_ONLY, true)

    fun spamAction(context: Context): ScreeningAction =
        ScreeningAction.safeParse(
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_SPAM_ACTION, ScreeningAction.SILENCE.name)
        )

    fun unknownAction(context: Context): ScreeningAction =
        ScreeningAction.safeParse(
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_UNKNOWN_ACTION, ScreeningAction.ALLOW.name)
        )

    fun recordEvent(context: Context, event: ScreeningEvent) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val arr = try {
            JSONArray(prefs.getString(KEY_EVENTS, "[]"))
        } catch (_: Exception) {
            JSONArray()
        }
        arr.put(
            JSONObject().apply {
                put("number", event.number)
                put("action", event.action)
                put("reason", event.reason)
                put("timestampMillis", event.timestampMillis)
            }
        )
        // Keep last 50 local screening events until synced to Firestore
        val trimmed = JSONArray()
        val start = (arr.length() - 50).coerceAtLeast(0)
        for (i in start until arr.length()) trimmed.put(arr.get(i))
        prefs.edit().putString(KEY_EVENTS, trimmed.toString()).apply()
    }

    fun drainEvents(context: Context): List<ScreeningEvent> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_EVENTS, "[]") ?: "[]"
        val out = mutableListOf<ScreeningEvent>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                out.add(
                    ScreeningEvent(
                        number = obj.optString("number", "Private Number"),
                        action = obj.optString("action", "ALLOW"),
                        reason = obj.optString("reason", "Screened"),
                        timestampMillis = obj.optLong("timestampMillis", System.currentTimeMillis()),
                    )
                )
            }
        } catch (_: Exception) {
        }
        if (out.isNotEmpty()) {
            prefs.edit().putString(KEY_EVENTS, "[]").apply()
        }
        return out
    }
}
