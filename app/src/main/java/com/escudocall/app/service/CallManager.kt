package com.escudocall.app.service

import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import com.escudocall.app.domain.model.NumberCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class CallerLabel(val name: String?, val category: NumberCategory, val reason: String)

data class CallSnapshot(
    val call: Call,
    val state: Int,
    val number: String,
    val connectTimeMillis: Long,
    val label: CallerLabel?
) {
    val isRinging: Boolean get() = state == Call.STATE_RINGING
}

/** Live calls handed over by [EscudoInCallService]. Mutated only on the main thread (Telecom callbacks). */
object CallManager {
    private val tracked = mutableListOf<Call>()
    private val labels = mutableMapOf<Call, CallerLabel>()

    private val _calls = MutableStateFlow<List<CallSnapshot>>(emptyList())
    val calls: StateFlow<List<CallSnapshot>> = _calls.asStateFlow()

    private val _audioState = MutableStateFlow<CallAudioState?>(null)
    val audioState: StateFlow<CallAudioState?> = _audioState.asStateFlow()

    /** True while InCallActivity is on screen, so the incoming-call heads-up doesn't cover it. */
    private val _uiVisible = MutableStateFlow(false)
    val uiVisible: StateFlow<Boolean> = _uiVisible.asStateFlow()

    internal var service: InCallService? = null

    private val callback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) = publish()
        override fun onDetailsChanged(call: Call, details: Call.Details) = publish()
    }

    fun add(call: Call) {
        tracked += call
        call.registerCallback(callback)
        publish()
    }

    fun remove(call: Call) {
        call.unregisterCallback(callback)
        tracked -= call
        labels -= call
        publish()
    }

    fun setLabel(call: Call, label: CallerLabel) {
        if (call !in tracked) return
        labels[call] = label
        publish()
    }

    fun setUiVisible(visible: Boolean) {
        _uiVisible.value = visible
    }

    fun setAudioState(state: CallAudioState?) {
        _audioState.value = state
    }

    fun setMuted(muted: Boolean) {
        service?.setMuted(muted)
    }

    @Suppress("DEPRECATION") // still honored on API 34+, replacement needs CallEndpoint plumbing
    fun setAudioRoute(route: Int) {
        service?.setAudioRoute(route)
    }

    /** The call the screen is about: ringing first, then the live one, then anything not on hold. */
    fun primary(calls: List<CallSnapshot>): CallSnapshot? =
        calls.firstOrNull { it.isRinging }
            ?: calls.firstOrNull { it.state == Call.STATE_ACTIVE }
            ?: calls.firstOrNull { it.state != Call.STATE_HOLDING }
            ?: calls.firstOrNull()

    /** Reject if ringing, otherwise hang up. Used by the notification action. */
    fun hangUpPrimary() {
        val primary = primary(_calls.value) ?: return
        if (primary.isRinging) primary.call.reject(false, null) else primary.call.disconnect()
    }

    @Suppress("DEPRECATION") // Call.getState() works on every API level; details.state needs 31+
    private fun publish() {
        _calls.value = tracked.map { call ->
            val details: Call.Details? = call.details
            CallSnapshot(
                call = call,
                state = call.state,
                number = details?.handle?.schemeSpecificPart.orEmpty(),
                connectTimeMillis = details?.connectTimeMillis ?: 0L,
                label = labels[call]
            )
        }
    }
}
