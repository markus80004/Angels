package com.escudocall.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.escudocall.app.EscudoCallApp
import com.escudocall.app.domain.PhoneNumberNormalizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class CallActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_BLOCK_NUMBER = "com.escudocall.app.action.BLOCK_NUMBER"
        const val ACTION_HANG_UP = "com.escudocall.app.action.HANG_UP"
        const val EXTRA_NUMBER = "extra_number"
        const val EXTRA_NOTE = "extra_note"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_HANG_UP) {
            CallManager.hangUpPrimary()
            return
        }
        if (intent.action != ACTION_BLOCK_NUMBER) return
        val rawNumber = intent.getStringExtra(EXTRA_NUMBER) ?: return
        val note = intent.getStringExtra(EXTRA_NOTE) ?: "Bloqueado desde notificación"
        val notifId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        val app = context.applicationContext as? EscudoCallApp ?: return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.container.repository.blockNumber(rawNumber = rawNumber, note = note)
                if (notifId != -1) {
                    app.container.notificationHelper.cancel(notifId)
                }
                val formatted = PhoneNumberNormalizer.formatForDisplay(rawNumber)
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(
                        context.applicationContext,
                        "Bloqueado: $formatted",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
