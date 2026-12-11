package com.escudocall.app.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.ContactsContract
import android.telecom.Call
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import com.escudocall.app.MainActivity
import com.escudocall.app.R
import com.escudocall.app.domain.PhoneNumberNormalizer
import com.escudocall.app.domain.model.NumberCategory
import com.escudocall.app.ui.call.InCallActivity

class NotificationHelper(private val context: Context) {

    companion object {
        const val CHANNEL_CALLER_ID = "escudocall_caller_id"
        const val CHANNEL_BLOCKED = "escudocall_blocked"
        const val CHANNEL_SMS_SPAM = "escudocall_sms_spam"
        const val CHANNEL_CALLS = "escudocall_calls"
        const val CHANNEL_ONGOING_CALL = "escudocall_ongoing_call"

        const val NOTIF_ID_CALLER_ID = 1001
        const val NOTIF_ID_CALL = 1002
        const val NOTIF_ID_BLOCKED_BASE = 2000
        const val NOTIF_ID_SMS_SPAM_BASE = 3000
    }

    fun createChannels() {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val callerIdChannel = NotificationChannel(
            CHANNEL_CALLER_ID,
            context.getString(R.string.notification_channel_caller_id),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Muestra quién te está llamando con acciones rápidas para bloquear o agregar."
            enableVibration(false)
        }

        val blockedChannel = NotificationChannel(
            CHANNEL_BLOCKED,
            context.getString(R.string.notification_channel_blocked),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Resumen silencioso de llamadas bloqueadas automáticamente."
        }

        val smsSpamChannel = NotificationChannel(
            CHANNEL_SMS_SPAM,
            context.getString(R.string.notification_channel_sms_spam),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alertas cuando recibes un SMS sospechoso de spam o phishing."
        }

        val callsChannel = NotificationChannel(
            CHANNEL_CALLS,
            "Llamadas",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Llamada entrante y llamada en curso cuando EscudoCall es tu app de Teléfono."
            setSound(null, null) // Telecom already plays the ringtone
            enableVibration(false)
        }

        val ongoingCallChannel = NotificationChannel(
            CHANNEL_ONGOING_CALL,
            "Llamada en curso",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Acceso rápido a la llamada activa para volver o colgar."
        }

        manager.createNotificationChannel(callsChannel)
        manager.createNotificationChannel(ongoingCallChannel)
        manager.createNotificationChannel(callerIdChannel)
        manager.createNotificationChannel(blockedChannel)
        manager.createNotificationChannel(smsSpamChannel)
    }

    fun canPostNotifications(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showCallerIdNotification(
        rawNumber: String,
        displayName: String?,
        category: NumberCategory,
        reason: String,
        isSavedContact: Boolean
    ) {
        if (!canPostNotifications()) return

        val formatted = PhoneNumberNormalizer.formatForDisplay(rawNumber)
        val title = "${category.label}: ${displayName ?: formatted}"
        val content = if (displayName != null) "$formatted · $reason" else reason

        val openAppIntent = PendingIntent.getActivity(
            context,
            101,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra("tab", "calls")
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_CALLER_ID)
            .setSmallIcon(R.drawable.ic_shield_notification)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)

        if (!PhoneNumberNormalizer.isPrivateOrEmpty(rawNumber)) {
            val blockIntent = Intent(context, CallActionReceiver::class.java).apply {
                action = CallActionReceiver.ACTION_BLOCK_NUMBER
                putExtra(CallActionReceiver.EXTRA_NUMBER, rawNumber)
                putExtra(CallActionReceiver.EXTRA_NOTIFICATION_ID, NOTIF_ID_CALLER_ID)
            }
            val blockPending = PendingIntent.getBroadcast(
                context,
                rawNumber.hashCode(),
                blockIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Bloquear", blockPending)

            if (!isSavedContact) {
                val addIntent = Intent(ContactsContract.Intents.Insert.ACTION).apply {
                    type = ContactsContract.RawContacts.CONTENT_TYPE
                    putExtra(ContactsContract.Intents.Insert.PHONE, rawNumber)
                    if (!displayName.isNullOrBlank()) {
                        putExtra(ContactsContract.Intents.Insert.NAME, displayName)
                    }
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                val addPending = PendingIntent.getActivity(
                    context,
                    rawNumber.hashCode() + 1,
                    addIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(0, "Agregar contacto", addPending)
            }
        }

        try {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_CALLER_ID, builder.build())
        } catch (_: SecurityException) {
            // Ignored if notification permission revoked
        }
    }

    fun showBlockedCallNotification(
        rawNumber: String,
        displayName: String?,
        reason: String
    ) {
        if (!canPostNotifications()) return

        val formatted = PhoneNumberNormalizer.formatForDisplay(rawNumber)
        val openAppIntent = PendingIntent.getActivity(
            context,
            202,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra("tab", "calls")
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_BLOCKED)
            .setSmallIcon(R.drawable.ic_shield_notification)
            .setContentTitle("Llamada bloqueada: ${displayName ?: formatted}")
            .setContentText(reason)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(true)
            .setSilent(true)
            .setContentIntent(openAppIntent)
            .build()

        val notifId = NOTIF_ID_BLOCKED_BASE + ((System.currentTimeMillis() / 1000) % 500).toInt()
        try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
        } catch (_: SecurityException) {
            // Ignored
        }
    }

    fun showSpamSmsNotification(
        sender: String,
        body: String,
        reason: String
    ) {
        if (!canPostNotifications()) return

        val notifId = NOTIF_ID_SMS_SPAM_BASE + (sender.hashCode() and 0x3FF)
        val openSmsIntent = PendingIntent.getActivity(
            context,
            303,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra("tab", "sms")
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val blockIntent = Intent(context, CallActionReceiver::class.java).apply {
            action = CallActionReceiver.ACTION_BLOCK_NUMBER
            putExtra(CallActionReceiver.EXTRA_NUMBER, sender)
            putExtra(CallActionReceiver.EXTRA_NOTE, "Bloqueado por SMS Spam")
            putExtra(CallActionReceiver.EXTRA_NOTIFICATION_ID, notifId)
        }
        val blockPending = PendingIntent.getBroadcast(
            context,
            notifId,
            blockIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val preview = body.take(120)
        val notification = NotificationCompat.Builder(context, CHANNEL_SMS_SPAM)
            .setSmallIcon(R.drawable.ic_shield_notification)
            .setContentTitle("Alerta SMS Spam de $sender")
            .setContentText("$reason · $preview")
            .setStyle(NotificationCompat.BigTextStyle().bigText("$reason\n\"$preview\""))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openSmsIntent)
            .addAction(0, "Bloquear remitente", blockPending)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
        } catch (_: SecurityException) {
            // Ignored
        }
    }

    /** Incoming (full-screen, answer/decline) or ongoing (hang up) call notification while we are the phone app. */
    fun showCallNotification(call: CallSnapshot) {
        if (!canPostNotifications()) return

        val title = call.label?.name ?: PhoneNumberNormalizer.formatForDisplay(call.number)
        val openCall = PendingIntent.getActivity(
            context,
            301,
            Intent(context, InCallActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val hangUp = PendingIntent.getBroadcast(
            context,
            302,
            Intent(context, CallActionReceiver::class.java).setAction(CallActionReceiver.ACTION_HANG_UP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, if (call.isRinging) CHANNEL_CALLS else CHANNEL_ONGOING_CALL)
            .setSmallIcon(R.drawable.ic_shield_notification)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openCall)

        if (call.isRinging) {
            val answer = PendingIntent.getActivity(
                context,
                303,
                Intent(context, InCallActivity::class.java)
                    .setAction(InCallActivity.ACTION_ANSWER)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val caller = Person.Builder().setName(title).setImportant(true).build()
            // CallStyle on API 31+ is rejected unless it has a full-screen intent (we are not a foreground service)
            builder.setFullScreenIntent(openCall, true)
                .setStyle(NotificationCompat.CallStyle.forIncomingCall(caller, hangUp, answer))
        } else {
            builder.setContentTitle(title)
                .setContentText(if (call.state == Call.STATE_HOLDING) "Llamada en espera" else "Llamada en curso")
                .addAction(0, "Colgar", hangUp)
            if (call.connectTimeMillis > 0) {
                builder.setUsesChronometer(true).setWhen(call.connectTimeMillis)
            }
        }

        try {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_CALL, builder.build())
        } catch (_: SecurityException) {
            // Ignored if notification permission revoked
        }
    }

    fun cancel(notificationId: Int) {
        try {
            NotificationManagerCompat.from(context).cancel(notificationId)
        } catch (_: Exception) {
            // Ignored
        }
    }
}
