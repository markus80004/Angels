package com.escudocall.app.service

import android.telecom.Call
import android.telecom.CallScreeningService
import android.telecom.TelecomManager
import com.escudocall.app.EscudoCallApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
                // History write happens after respondToCall so it never delays ringing.
                val evaluation = container.repository.evaluateAndLogIncomingCall(
                    rawNumber = rawNumber,
                    recordInHistory = false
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

                    // As the phone app, InCallActivity already shows the caller; an overlay would cover it
                    val isPhoneApp = getSystemService(TelecomManager::class.java)?.defaultDialerPackage == packageName
                    if (decision.shouldShowOverlay && !isPhoneApp) {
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
                // Telecom unbinds right after respondToCall and onDestroy cancels serviceScope,
                // so this deferred write must not be cancellable (repeat-call detection reads it).
                withContext(NonCancellable) { container.repository.recordScreenedCall(evaluation) }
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
