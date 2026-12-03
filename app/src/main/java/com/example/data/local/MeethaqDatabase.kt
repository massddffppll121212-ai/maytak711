package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        LocalUserProfileEntity::class,
        LocalVaultDocEntity::class,
        LocalAgreementEntity::class,
        LocalPaymentEntity::class,
        LocalDisputeEntity::class,
        LocalAuditLogEntity::class,
        LocalSignatureEntity::class,
        LocalAmendmentEntity::class,
        LocalOtpApprovalEntity::class,
        LocalInvitationEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MeethaqDatabase : RoomDatabase() {
    abstract fun meethaqDao(): MeethaqDao

    companion object {
        @Volatile
        private var INSTANCE: MeethaqDatabase? = null

        fun getInstance(context: Context): MeethaqDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MeethaqDatabase::class.java,
                    "meethaq_local.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }

        fun createInMemory(context: Context): MeethaqDatabase {
            return Room.inMemoryDatabaseBuilder(
                context.applicationContext,
                MeethaqDatabase::class.java
            )
                .allowMainThreadQueries()
                .build()
        }
    }
}
