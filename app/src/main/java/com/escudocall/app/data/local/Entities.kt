package com.escudocall.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "blocked_numbers")
data class BlockedNumberEntity(
    @PrimaryKey
    val normalizedNumber: String,
    val displayNumber: String,
    val note: String = "",
    val isPrefix: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "classified_numbers")
data class ClassifiedNumberEntity(
    @PrimaryKey
    val normalizedNumber: String,
    val categoryName: String,
    val customLabel: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "vip_numbers")
data class VipNumberEntity(
    @PrimaryKey
    val normalizedNumber: String,
    val displayNumber: String,
    val label: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "screened_calls")
data class ScreenedCallEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val rawNumber: String,
    val normalizedNumber: String,
    val displayName: String?,
    val categoryName: String,
    val wasBlocked: Boolean,
    val decisionReason: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "tracked_sms")
data class TrackedSmsEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val sender: String,
    val normalizedSender: String,
    val body: String,
    val categoryName: String,
    val reason: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "contact_groups")
data class ContactGroupEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

/** Membership keyed by the contact's LOOKUP_KEY, which survives re-syncs better than CONTACT_ID. */
@Entity(tableName = "contact_group_members", primaryKeys = ["groupId", "lookupKey"])
data class ContactGroupMemberEntity(
    val groupId: Long,
    val lookupKey: String
)
