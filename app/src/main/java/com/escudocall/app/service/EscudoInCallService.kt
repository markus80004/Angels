package com.escudocall.app.service

import android.content.Intent
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import com.escudocall.app.EscudoCallApp
import com.escudocall.app.ui.call.InCallActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Bound by Telecom while EscudoCall is the default phone app; replaces the system call screen. */
class EscudoInCallService : InCallService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val container get() = (application as EscudoCallApp).container

    override fun onCreate() {
        super.onCreate()
        CallManager.service = this
        scope.launch {
            combine(CallManager.calls, CallManager.uiVisible) { calls, visible ->
                CallManager.primary(calls) to visible
            }.collect { (primary, uiVisible) ->
                if (primary == null || (primary.isRinging && uiVisible)) {
                    container.notificationHelper.cancel(NotificationHelper.NOTIF_ID_CALL)
                } else {
                    container.notificationHelper.showCallNotification(primary)
                }
            }
        }
    }

    override fun onCallAdded(call: Call) {
        CallManager.add(call)
        val rawNumber = call.details?.handle?.schemeSpecificPart
        scope.launch {
            // Name and spam label only; blocking already happened in EscudoCallScreeningService
            val evaluation = try {
                container.repository.evaluateAndLogIncomingCall(rawNumber, recordInHistory = false)
            } catch (_: Exception) {
                return@launch
            }
            val classification = evaluation.decision.classification
            CallManager.setLabel(
                call,
                CallerLabel(
                    name = classification.displayLabel ?: evaluation.contactName,
                    category = classification.category,
                    reason = classification.reason
                )
            )
        }
        // Allowed from background: Telecom-bound InCallService is exempt from activity-start limits
        startActivity(Intent(this, InCallActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    override fun onCallRemoved(call: Call) {
        CallManager.remove(call)
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onCallAudioStateChanged(audioState: CallAudioState?) {
        CallManager.setAudioState(audioState)
    }

    override fun onDestroy() {
        CallManager.service = null
        CallManager.setAudioState(null)
        container.notificationHelper.cancel(NotificationHelper.NOTIF_ID_CALL)
        scope.cancel()
        super.onDestroy()
    }
}
