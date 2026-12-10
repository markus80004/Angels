package com.escudocall.app.service

import android.telecom.Call
import android.telecom.CallScreeningService
import com.escudocall.app.EscudoCallApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class EscudoCallScreeningService : CallScreeningService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onScreenCall(callDetails: Call.Details) {
        // Only screen incoming calls; never interfere with outgoing calls
        if (callDetails.callDirection != Call.Details.DIRECTION_INCOMING) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }

        val rawNumber = callDetails.handle?.schemeSpecificPart
        val app = application as? EscudoCallApp
        if (app == null) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }

        val container = app.container
        serviceScope.launch {
            try {
                val evaluation = container.repository.evaluateAndLogIncomingCall(
                    rawNumber = rawNumber,
                    recordInHistory = true
                )
                val decision = evaluation.decision
                val classification = decision.classification

                val responseBuilder = CallResponse.Builder()
                if (decision.shouldBlock) {
                    if (decision.shouldSilenceOnly) {
                        responseBuilder
                            .setDisallowCall(false)
                            .setSilenceCall(true)
                            .setSkipNotification(true)
                    } else {
                        responseBuilder
                            .setDisallowCall(true)
                            .setRejectCall(true)
                            .setSkipCallLog(false)
                            .setSkipNotification(true)
                    }
                    respondToCall(callDetails, responseBuilder.build())

                    container.notificationHelper.showBlockedCallNotification(
                        rawNumber = evaluation.rawNumber,
                        displayName = classification.displayLabel,
                        reason = decision.decisionReason
                    )
                } else {
                    responseBuilder.setDisallowCall(false)
                    respondToCall(callDetails, responseBuilder.build())

                    if (decision.shouldShowOverlay) {
                        val overlayShown = container.overlayManager.showIncomingCall(
                            OverlayCallerInfo(
                                rawNumber = evaluation.rawNumber,
                                displayName = classification.displayLabel ?: evaluation.contactName,
                                category = classification.category,
                                reason = classification.reason,
                                isSavedContact = evaluation.isSavedContact,
                                isSimulated = false
                            )
                        )
                        // Always provide notification fallback if overlay permission isn't granted
                        if (!overlayShown) {
                            container.notificationHelper.showCallerIdNotification(
                                rawNumber = evaluation.rawNumber,
                                displayName = classification.displayLabel ?: evaluation.contactName,
                                category = classification.category,
                                reason = classification.reason,
                                isSavedContact = evaluation.isSavedContact
                            )
                        }
                    }
                }
            } catch (_: Exception) {
                // Fail-open so we never accidentally drop an emergency/valid call on error
                respondToCall(callDetails, CallResponse.Builder().build())
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
