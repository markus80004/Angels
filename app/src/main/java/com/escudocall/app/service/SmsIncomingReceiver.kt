package com.escudocall.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.escudocall.app.EscudoCallApp
import com.escudocall.app.domain.model.NumberCategory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SmsIncomingReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        val app = context.applicationContext as? EscudoCallApp ?: return

        // Group multipart SMS messages by originating sender
        val groupedBySender = LinkedHashMap<String, StringBuilder>()
        var timestamp = System.currentTimeMillis()
        for (sms in messages) {
            val sender = sms.displayOriginatingAddress ?: sms.originatingAddress ?: "Desconocido"
            val builder = groupedBySender.getOrPut(sender) { StringBuilder() }
            builder.append(sms.displayMessageBody ?: sms.messageBody ?: "")
            if (sms.timestampMillis > 0) {
                timestamp = sms.timestampMillis
            }
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = app.container.repository.getCurrentSettings()
                for ((sender, bodyBuilder) in groupedBySender) {
                    val body = bodyBuilder.toString()
                    val result = app.container.repository.recordIncomingSms(
                        sender = sender,
                        body = body,
                        timestamp = timestamp
                    )
                    if (settings.alertOnSpamSms && result.category == NumberCategory.SPAM) {
                        app.container.notificationHelper.showSpamSmsNotification(
                            sender = sender,
                            body = body,
                            reason = result.reason
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
