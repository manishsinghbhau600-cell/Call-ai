package com.example.telephony

import android.os.Build
import android.telecom.Call
import android.telecom.CallScreeningService
import android.util.Log
import com.example.data.model.ScreeningAction

class CallAiScreeningService : CallScreeningService() {

    override fun onScreenCall(callDetails: Call.Details) {
        val number = callDetails.handle?.schemeSpecificPart?.takeIf { it.isNotBlank() } ?: "Unknown"
        val isIncoming = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            callDetails.callDirection == Call.Details.DIRECTION_INCOMING
        } else {
            true
        }

        if (!isIncoming || !ScreeningPrefsStore.isEnabled(this)) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }

        val verificationStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            callDetails.callerNumberVerificationStatus
        } else {
            0
        }
        val failedStirShaken = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            verificationStatus == android.telecom.Connection.VERIFICATION_STATUS_FAILED

        val policy = if (failedStirShaken) {
            ScreeningPrefsStore.spamAction(this)
        } else {
            ScreeningPrefsStore.unknownAction(this)
        }

        val responseBuilder = CallResponse.Builder()
        val reason = when {
            failedStirShaken -> "Failed STIR/SHAKEN verification"
            ScreeningPrefsStore.screenUnknownOnly(this) -> "Incoming call screened"
            else -> "Standard screening rule"
        }

        when (policy) {
            ScreeningAction.REJECT -> {
                responseBuilder
                    .setDisallowCall(true)
                    .setRejectCall(true)
                    .setSkipNotification(false)
            }
            ScreeningAction.SILENCE -> {
                responseBuilder
                    .setSilenceCall(true)
                    .setSkipNotification(false)
            }
            ScreeningAction.ALLOW -> {
                responseBuilder.setDisallowCall(false)
            }
        }

        ScreeningPrefsStore.recordEvent(
            this,
            ScreeningEvent(
                number = number,
                action = policy.name,
                reason = reason,
                timestampMillis = System.currentTimeMillis(),
            ),
        )
        Log.d("CallAiScreening", "Screened incoming call with policy=${policy.name}")
        respondToCall(callDetails, responseBuilder.build())
    }
}
