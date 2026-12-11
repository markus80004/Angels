package com.escudocall.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface BlockedNumberDao {
    @Query("SELECT * FROM blocked_numbers ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<BlockedNumberEntity>>

    @Query("SELECT * FROM blocked_numbers")
    suspend fun getAll(): List<BlockedNumberEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: BlockedNumberEntity)

    @Query("DELETE FROM blocked_numbers WHERE normalizedNumber = :normalizedNumber")
    suspend fun deleteByNumber(normalizedNumber: String)
}

@Dao
interface ClassifiedNumberDao {
    @Query("SELECT * FROM classified_numbers ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ClassifiedNumberEntity>>

    @Query("SELECT * FROM classified_numbers")
    suspend fun getAll(): List<ClassifiedNumberEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: ClassifiedNumberEntity)

    @Query("DELETE FROM classified_numbers WHERE normalizedNumber = :normalizedNumber")
    suspend fun deleteByNumber(normalizedNumber: String)
}

@Dao
interface VipNumberDao {
    @Query("SELECT * FROM vip_numbers ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<VipNumberEntity>>

    @Query("SELECT * FROM vip_numbers")
    suspend fun getAll(): List<VipNumberEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: VipNumberEntity)

    @Query("DELETE FROM vip_numbers WHERE normalizedNumber = :normalizedNumber")
    suspend fun deleteByNumber(normalizedNumber: String)
}

@Dao
interface ScreenedCallDao {
    @Query("SELECT * FROM screened_calls ORDER BY timestamp DESC LIMIT 300")
    fun observeRecent(): Flow<List<ScreenedCallEntity>>

    @Query("SELECT * FROM screened_calls WHERE timestamp >= :sinceTimestamp ORDER BY timestamp DESC")
    suspend fun getCallsSince(sinceTimestamp: Long): List<ScreenedCallEntity>

    @Query("SELECT COUNT(*) FROM screened_calls WHERE wasBlocked = 1")
    fun observeTotalBlockedCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(call: ScreenedCallEntity): Long

    @Query("DELETE FROM screened_calls")
    suspend fun clearAll()
}

@Dao
interface TrackedSmsDao {
    @Query("SELECT * FROM tracked_sms ORDER BY timestamp DESC LIMIT 200")
    fun observeRecent(): Flow<List<TrackedSmsEntity>>

    @Query("SELECT * FROM tracked_sms ORDER BY timestamp DESC LIMIT 200")
    suspend fun getRecentOnce(): List<TrackedSmsEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(sms: TrackedSmsEntity): Long
}

@Dao
abstract class ContactGroupDao {
    @Query("SELECT * FROM contact_groups ORDER BY name COLLATE NOCASE")
    abstract fun observeGroups(): Flow<List<ContactGroupEntity>>

    @Query("SELECT * FROM contact_group_members")
    abstract fun observeMembers(): Flow<List<ContactGroupMemberEntity>>

    @Query("SELECT id FROM contact_groups WHERE name = :name COLLATE NOCASE LIMIT 1")
    abstract suspend fun findIdByName(name: String): Long?

    @Insert
    abstract suspend fun insertGroup(group: ContactGroupEntity): Long

    @Query("UPDATE contact_groups SET name = :name WHERE id = :id")
    abstract suspend fun renameGroup(id: Long, name: String)

    @Query("DELETE FROM contact_groups WHERE id = :id")
    protected abstract suspend fun deleteGroupRow(id: Long)

    @Query("DELETE FROM contact_group_members WHERE groupId = :groupId")
    protected abstract suspend fun clearMembers(groupId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertMembers(members: List<ContactGroupMemberEntity>)

    @Query("DELETE FROM contact_group_members WHERE groupId = :groupId AND lookupKey = :lookupKey")
    abstract suspend fun removeMember(groupId: Long, lookupKey: String)

    @Transaction
    open suspend fun deleteGroup(id: Long) {
        clearMembers(id)
        deleteGroupRow(id)
    }

    @Transaction
    open suspend fun replaceMembers(groupId: Long, lookupKeys: Collection<String>) {
        clearMembers(groupId)
        insertMembers(lookupKeys.map { ContactGroupMemberEntity(groupId, it) })
    }
}
