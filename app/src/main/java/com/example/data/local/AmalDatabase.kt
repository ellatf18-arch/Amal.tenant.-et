package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [
    UserEntity::class,
    SessionEntity::class,
    PasswordResetEntity::class,
    OrganizationEntity::class,
    BusinessEntity::class,
    BranchEntity::class,
    MembershipEntity::class,
    MenuCategoryEntity::class,
    MenuItemEntity::class,
    QrScanEventEntity::class,
    FavoriteEntity::class,
    PaymentSubmissionEntity::class,
    PlanConfigEntity::class,
    SupportGrantEntity::class,
    AuditLogEntity::class,
    SupportInquiryEntity::class,
  ],
  version = 1,
  exportSchema = false,
)
abstract class AmalDatabase : RoomDatabase() {
  abstract fun amalDao(): AmalDao

  companion object {
    fun createPersistent(context: Context): AmalDatabase =
      Room.databaseBuilder(
        context.applicationContext,
        AmalDatabase::class.java,
        "amal_platform.db",
      ).fallbackToDestructiveMigration(dropAllTables = true)
        .build()

    fun createInMemory(context: Context): AmalDatabase =
      Room.inMemoryDatabaseBuilder(
        context.applicationContext,
        AmalDatabase::class.java,
      ).allowMainThreadQueries()
        .build()
  }
}
