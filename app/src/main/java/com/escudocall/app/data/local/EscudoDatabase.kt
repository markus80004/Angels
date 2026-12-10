package com.escudocall.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        BlockedNumberEntity::class,
        ClassifiedNumberEntity::class,
        VipNumberEntity::class,
        ScreenedCallEntity::class,
        TrackedSmsEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class EscudoDatabase : RoomDatabase() {
    abstract fun blockedNumberDao(): BlockedNumberDao
    abstract fun classifiedNumberDao(): ClassifiedNumberDao
    abstract fun vipNumberDao(): VipNumberDao
    abstract fun screenedCallDao(): ScreenedCallDao
    abstract fun trackedSmsDao(): TrackedSmsDao

    companion object {
        @Volatile
        private var INSTANCE: EscudoDatabase? = null

        fun getInstance(context: Context): EscudoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    EscudoDatabase::class.java,
                    "escudocall.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
