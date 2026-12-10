package com.escudocall.app.data.system

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CallLog
import androidx.core.content.ContextCompat
import com.escudocall.app.domain.model.CallDirectionStatus

data class SystemCallLogEntry(
    val id: Long,
    val number: String,
    val cachedName: String?,
    val status: CallDirectionStatus,
    val timestamp: Long,
    val durationSeconds: Long
)

class CallLogReader(private val context: Context) {

    fun hasPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALL_LOG
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun readIncomingCallLog(limit: Int = 250): List<SystemCallLogEntry> {
        if (!hasPermission()) return emptyList()
        val entries = mutableListOf<SystemCallLogEntry>()

        val projection = arrayOf(
            CallLog.Calls._ID,
            CallLog.Calls.NUMBER,
            CallLog.Calls.CACHED_NAME,
            CallLog.Calls.TYPE,
            CallLog.Calls.DATE,
            CallLog.Calls.DURATION
        )

        // Include incoming, missed, rejected, and blocked calls (exclude outgoing)
        val selection = "${CallLog.Calls.TYPE} IN (?, ?, ?, ?)"
        val selectionArgs = arrayOf(
            CallLog.Calls.INCOMING_TYPE.toString(),
            CallLog.Calls.MISSED_TYPE.toString(),
            CallLog.Calls.REJECTED_TYPE.toString(),
            CallLog.Calls.BLOCKED_TYPE.toString()
        )

        try {
            context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${CallLog.Calls.DATE} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(CallLog.Calls._ID)
                val numIdx = cursor.getColumnIndex(CallLog.Calls.NUMBER)
                val nameIdx = cursor.getColumnIndex(CallLog.Calls.CACHED_NAME)
                val typeIdx = cursor.getColumnIndex(CallLog.Calls.TYPE)
                val dateIdx = cursor.getColumnIndex(CallLog.Calls.DATE)
                val durIdx = cursor.getColumnIndex(CallLog.Calls.DURATION)

                while (cursor.moveToNext() && entries.size < limit) {
                    val id = if (idIdx >= 0) cursor.getLong(idIdx) else continue
                    val number = (if (numIdx >= 0) cursor.getString(numIdx) else null).orEmpty()
                    val cachedName = (if (nameIdx >= 0) cursor.getString(nameIdx) else null)
                        ?.takeIf { it.isNotBlank() }
                    val type = if (typeIdx >= 0) cursor.getInt(typeIdx) else CallLog.Calls.INCOMING_TYPE
                    val date = if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L
                    val duration = if (durIdx >= 0) cursor.getLong(durIdx) else 0L

                    val status = when (type) {
                        CallLog.Calls.MISSED_TYPE -> CallDirectionStatus.MISSED
                        CallLog.Calls.BLOCKED_TYPE -> CallDirectionStatus.BLOCKED
                        CallLog.Calls.REJECTED_TYPE -> CallDirectionStatus.REJECTED
                        else -> CallDirectionStatus.INCOMING
                    }

                    entries.add(
                        SystemCallLogEntry(
                            id = id,
                            number = number,
                            cachedName = cachedName,
                            status = status,
                            timestamp = date,
                            durationSeconds = duration
                        )
                    )
                }
            }
        } catch (_: Exception) {
            // Safely return whatever was read
        }

        return entries
    }
}
