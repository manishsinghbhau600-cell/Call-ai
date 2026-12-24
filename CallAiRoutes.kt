package com.example.ui.navigation

object CallAiRoutes {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val AUTH = "auth"
    const val HOME = "home"
    const val ASSISTANT_SETTINGS = "assistant_settings"
    const val LIVE_CALL = "live_call"
    const val CALL_HISTORY = "call_history"
    const val CALL_DETAILS = "call_details/{callId}"
    const val CALL_SUMMARY = "call_summary/{callId}"
    const val FULL_TRANSCRIPT = "full_transcript/{callId}"
    const val VOICE_SELECTION = "voice_selection"
    const val LANGUAGE_SELECTION = "language_selection"
    const val CUSTOM_INSTRUCTIONS = "custom_instructions"
    const val SUBSCRIPTION_PLANS = "subscription_plans"
    const val PAYMENT = "payment/{tier}"
    const val PROFILE = "profile"
    const val APP_SETTINGS = "app_settings"
    const val PRIVACY_PERMISSIONS = "privacy_permissions"
    const val HELP_SUPPORT = "help_support"

    fun callDetails(callId: String) = "call_details/$callId"
    fun callSummary(callId: String) = "call_summary/$callId"
    fun fullTranscript(callId: String) = "full_transcript/$callId"
    fun payment(tier: String) = "payment/$tier"
}
