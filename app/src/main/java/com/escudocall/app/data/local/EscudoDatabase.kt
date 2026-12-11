package com.escudocall.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        BlockedNumberEntity::class,
        ClassifiedNumberEntity::class,
        VipNumberEntity::class,
        ScreenedCallEntity::class,
        TrackedSmsEntity::class,
        ContactGroupEntity::class,
        ContactGroupMemberEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class EscudoDatabase : RoomDatabase() {
    abstract fun blockedNumberDao(): BlockedNumberDao
    abstract fun classifiedNumberDao(): ClassifiedNumberDao
    abstract fun vipNumberDao(): VipNumberDao
    abstract fun screenedCallDao(): ScreenedCallDao
    abstract fun trackedSmsDao(): TrackedSmsDao
    abstract fun contactGroupDao(): ContactGroupDao

    companion object {
        // v2: contact categories (Familia, Amigos...). Column types must match what Room generates.
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `contact_groups` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `contact_group_members` (`groupId` INTEGER NOT NULL, `lookupKey` TEXT NOT NULL, PRIMARY KEY(`groupId`, `lookupKey`))")
            }
        }

        @Volatile
        private var INSTANCE: EscudoDatabase? = null

        fun getInstance(context: Context): EscudoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    EscudoDatabase::class.java,
                    "escudocall.db"
                ).addMigrations(MIGRATION_1_2).build().also { INSTANCE = it }
            }
        }
    }
}
