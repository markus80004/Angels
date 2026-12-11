package com.escudocall.app.domain.model

import androidx.compose.runtime.Immutable

enum class CallDirectionStatus {
    INCOMING,
    MISSED,
    BLOCKED,
    REJECTED
}

@Immutable
data class CallRecord(
    val id: String,
    val rawNumber: String,
    val normalizedNumber: String,
    val formattedNumber: String,
    val displayName: String?,
    val displayTitle: String,
    val avatarInitials: String,
    val formattedTime: String,
    val category: NumberCategory,
    val status: CallDirectionStatus,
    val timestamp: Long,
    val durationSeconds: Long,
    val isSavedContact: Boolean,
    val isBlockedNumber: Boolean,
    val isVipNumber: Boolean,
    val reason: String? = null,
    val organization: String? = null
)

@Immutable
data class SmsRecord(
    val id: Long,
    val sender: String,
    val normalizedSender: String,
    val displayName: String?,
    val displayTitle: String,
    val avatarInitials: String,
    val formattedTime: String,
    val body: String,
    val timestamp: Long,
    val category: NumberCategory,
    val isSavedContact: Boolean,
    val isBlockedSender: Boolean,
    val reason: String? = null,
    val otpCode: String? = null,
    val isRead: Boolean = true
)

@Immutable
data class ContactRecord(
    val contactId: Long,
    val lookupKey: String,
    val name: String,
    val phoneNumber: String,
    val normalizedNumber: String,
    val formattedNumber: String,
    val avatarInitials: String,
    val organization: String? = null,
    val isVip: Boolean = false,
    val isBlocked: Boolean = false
)

@Immutable
data class DashboardStats(
    val blockedCalls: Int = 0,
    val spamTotal: Int = 0,
    val businessTotal: Int = 0,
    val contactsTotal: Int = 0
)

@Immutable
data class CallFilterCounts(
    val all: Int = 0,
    val spam: Int = 0,
    val business: Int = 0,
    val contact: Int = 0,
    val blocked: Int = 0
)

@Immutable
data class SmsFilterCounts(
    val all: Int = 0,
    val spam: Int = 0,
    val business: Int = 0,
    val contact: Int = 0,
    val unknown: Int = 0
)

@Immutable
data class DashboardSnapshot(
    val contacts: List<ContactRecord> = emptyList(),
    val calls: List<CallRecord> = emptyList(),
    val smsMessages: List<SmsRecord> = emptyList(),
    val stats: DashboardStats = DashboardStats(),
    val callCounts: CallFilterCounts = CallFilterCounts(),
    val smsCounts: SmsFilterCounts = SmsFilterCounts(),
    val vipContactsCount: Int = 0
)

@Immutable
data class ProtectionSettings(
    val mode: ProtectionMode = ProtectionMode.IDENTIFY_AND_DECIDE,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val blockAction: BlockAction = BlockAction.REJECT_SILENT,
    val blockPrivateNumbers: Boolean = true,
    val autoBlockKnownSpamInIdentifyMode: Boolean = false,
    val showOverlayDuringCall: Boolean = true,
    val showOverlayForContacts: Boolean = true,
    val showPostCallSummary: Boolean = true,
    val allowRepeatedEmergencyCalls: Boolean = false,
    val alertOnSpamSms: Boolean = true,
    val scheduleEnabled: Boolean = false,
    val scheduleStartHour: Int = 22,
    val scheduleStartMinute: Int = 0,
    val scheduleEndHour: Int = 7,
    val scheduleEndMinute: Int = 0
)
