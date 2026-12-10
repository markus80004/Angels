package com.escudocall.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import com.escudocall.app.EscudoCallApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PhoneStateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        val app = context.applicationContext as? EscudoCallApp ?: return

        if (state == TelephonyManager.EXTRA_STATE_IDLE) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val settings = app.container.repository.getCurrentSettings()
                    app.container.overlayManager.onCallEnded(settings.showPostCallSummary)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
