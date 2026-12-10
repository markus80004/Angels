package com.escudocall.app.data.system

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import androidx.core.content.ContextCompat

data class SystemSmsEntry(
    val id: Long,
    val address: String,
    val body: String,
    val timestamp: Long,
    val isRead: Boolean
)

class SmsReader(private val context: Context) {

    fun hasPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun readInboxSms(limit: Int = 250): List<SystemSmsEntry> {
        if (!hasPermission()) return emptyList()
        val messages = mutableListOf<SystemSmsEntry>()

        val projection = arrayOf(
            Telephony.Sms._ID,
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE,
            Telephony.Sms.READ
        )

        try {
            context.contentResolver.query(
                Telephony.Sms.Inbox.CONTENT_URI,
                projection,
                null,
                null,
                "${Telephony.Sms.DATE} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(Telephony.Sms._ID)
                val addrIdx = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                val bodyIdx = cursor.getColumnIndex(Telephony.Sms.BODY)
                val dateIdx = cursor.getColumnIndex(Telephony.Sms.DATE)
                val readIdx = cursor.getColumnIndex(Telephony.Sms.READ)

                while (cursor.moveToNext() && messages.size < limit) {
                    val id = if (idIdx >= 0) cursor.getLong(idIdx) else continue
                    val address = (if (addrIdx >= 0) cursor.getString(addrIdx) else null)
                        ?.trim().orEmpty().ifEmpty { "Desconocido" }
                    val body = (if (bodyIdx >= 0) cursor.getString(bodyIdx) else null).orEmpty()
                    val date = if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L
                    val isRead = if (readIdx >= 0) cursor.getInt(readIdx) == 1 else true

                    messages.add(
                        SystemSmsEntry(
                            id = id,
                            address = address,
                            body = body,
                            timestamp = date,
                            isRead = isRead
                        )
                    )
                }
            }
        } catch (_: Exception) {
            // Safely ignore SecurityException / missing telephony provider
        }

        return messages
    }
}
