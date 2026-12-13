package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AmalDao {

  // Users & Sessions
  @Query("SELECT COUNT(*) FROM users")
  suspend fun countUsers(): Int

  @Query("SELECT * FROM users WHERE lower(email) = lower(:email) LIMIT 1")
  suspend fun getUserByEmail(email: String): UserEntity?

  @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
  suspend fun getUserById(userId: String): UserEntity?

  @Query("SELECT * FROM users WHERE isPlatformAdmin = 1")
  suspend fun getPlatformAdmins(): List<UserEntity>

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertUser(user: UserEntity)

  @Query("UPDATE users SET passwordHash = :passwordHash WHERE id = :userId")
  suspend fun updateUserPassword(userId: String, passwordHash: String)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSession(session: SessionEntity)

  @Query("SELECT * FROM sessions WHERE tokenHash = :tokenHash LIMIT 1")
  suspend fun getSessionByTokenHash(tokenHash: String): SessionEntity?

  @Query("UPDATE sessions SET activeBusinessId = :businessId, activeRoleName = :roleName WHERE sessionId = :sessionId")
  suspend fun updateSessionWorkspace(sessionId: String, businessId: String?, roleName: String)

  @Query("DELETE FROM sessions WHERE tokenHash = :tokenHash")
  suspend fun deleteSessionByTokenHash(tokenHash: String)

  @Query("DELETE FROM sessions WHERE userId = :userId AND activeBusinessId = :businessId")
  suspend fun revokeSessionsForUserBusiness(userId: String, businessId: String)

  // Password Resets
  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPasswordReset(reset: PasswordResetEntity)

  @Query("SELECT * FROM password_resets WHERE lower(email) = lower(:email) AND tokenHash = :tokenHash AND usedAtMillis IS NULL LIMIT 1")
  suspend fun findValidPasswordReset(email: String, tokenHash: String): PasswordResetEntity?

  @Query("UPDATE password_resets SET usedAtMillis = :usedAt WHERE id = :id")
  suspend fun markPasswordResetUsed(id: String, usedAt: Long)

  // Businesses & Catalog
  @Query("SELECT COUNT(*) FROM businesses")
  suspend fun countBusinesses(): Int

  @Query("SELECT * FROM businesses ORDER BY isDemo DESC, name ASC")
  fun observeBusinesses(): Flow<List<BusinessEntity>>

  @Query("SELECT * FROM businesses ORDER BY isDemo DESC, name ASC")
  suspend fun getAllBusinesses(): List<BusinessEntity>

  @Query("SELECT * FROM businesses WHERE id = :businessId LIMIT 1")
  suspend fun getBusinessById(businessId: String): BusinessEntity?

  @Query("SELECT * FROM businesses WHERE slug = :slug LIMIT 1")
  suspend fun getBusinessBySlug(slug: String): BusinessEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertBusiness(business: BusinessEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertBusinesses(businesses: List<BusinessEntity>)

  @Update
  suspend fun updateBusiness(business: BusinessEntity)

  @Query("UPDATE businesses SET planName = :planName, subscriptionStatusName = :statusName WHERE id = :businessId")
  suspend fun updateBusinessPlan(businessId: String, planName: String, statusName: String)

  @Query("SELECT * FROM menu_categories ORDER BY sortOrder ASC")
  fun observeAllCategories(): Flow<List<MenuCategoryEntity>>

  @Query("SELECT * FROM menu_categories WHERE businessId = :businessId ORDER BY sortOrder ASC")
  suspend fun getCategoriesForBusiness(businessId: String): List<MenuCategoryEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertCategory(category: MenuCategoryEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertCategories(categories: List<MenuCategoryEntity>)

  @Query("DELETE FROM menu_categories WHERE id = :categoryId AND businessId = :businessId")
  suspend fun deleteCategory(categoryId: String, businessId: String)

  @Query("SELECT * FROM menu_items")
  fun observeAllMenuItems(): Flow<List<MenuItemEntity>>

  @Query("SELECT * FROM menu_items WHERE businessId = :businessId")
  suspend fun getMenuItemsForBusiness(businessId: String): List<MenuItemEntity>

  @Query("SELECT * FROM menu_items WHERE id = :itemId AND businessId = :businessId LIMIT 1")
  suspend fun getMenuItemById(itemId: String, businessId: String): MenuItemEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertMenuItem(item: MenuItemEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertMenuItems(items: List<MenuItemEntity>)

  @Query("UPDATE menu_items SET isAvailable = :isAvailable WHERE id = :itemId AND businessId = :businessId")
  suspend fun updateMenuItemAvailability(itemId: String, businessId: String, isAvailable: Boolean)

  @Query("DELETE FROM menu_items WHERE id = :itemId AND businessId = :businessId")
  suspend fun deleteMenuItem(itemId: String, businessId: String)

  // QR Scan Events
  @Query("SELECT * FROM qr_scan_events")
  fun observeAllScanEvents(): Flow<List<QrScanEventEntity>>

  @Query("SELECT * FROM qr_scan_events WHERE businessId = :businessId ORDER BY scannedAtMillis DESC")
  suspend fun getScanEventsForBusiness(businessId: String): List<QrScanEventEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertScanEvent(event: QrScanEventEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertScanEvents(events: List<QrScanEventEntity>)

  // Favorites
  @Query("SELECT * FROM favorites WHERE userId = :userId")
  fun observeFavoritesForUser(userId: String): Flow<List<FavoriteEntity>>

  @Query("SELECT * FROM favorites WHERE itemId = :itemId AND userId = :userId LIMIT 1")
  suspend fun findFavorite(itemId: String, userId: String): FavoriteEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertFavorite(fav: FavoriteEntity)

  @Query("DELETE FROM favorites WHERE itemId = :itemId AND userId = :userId")
  suspend fun deleteFavorite(itemId: String, userId: String)

  // Memberships & Staff
  @Query("SELECT * FROM memberships ORDER BY createdAtMillis DESC")
  fun observeAllMemberships(): Flow<List<MembershipEntity>>

  @Query("SELECT * FROM memberships WHERE businessId = :businessId ORDER BY createdAtMillis DESC")
  suspend fun getMembershipsForBusiness(businessId: String): List<MembershipEntity>

  @Query("SELECT * FROM memberships WHERE lower(userEmail) = lower(:email) ORDER BY createdAtMillis DESC")
  suspend fun getMembershipsForEmail(email: String): List<MembershipEntity>

  @Query("SELECT * FROM memberships WHERE id = :membershipId LIMIT 1")
  suspend fun getMembershipById(membershipId: String): MembershipEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertMembership(membership: MembershipEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertMemberships(memberships: List<MembershipEntity>)

  @Query("UPDATE memberships SET status = :status, roleName = :roleName, userId = :userId WHERE id = :membershipId")
  suspend fun updateMembershipStatus(membershipId: String, status: String, roleName: String, userId: String?)

  // Organizations & Branches
  @Query("SELECT * FROM organizations")
  fun observeOrganizations(): Flow<List<OrganizationEntity>>

  @Query("SELECT * FROM organizations WHERE id = :orgId LIMIT 1")
  suspend fun getOrganizationById(orgId: String): OrganizationEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertOrganization(org: OrganizationEntity)

  @Query("SELECT * FROM branches")
  fun observeBranches(): Flow<List<BranchEntity>>

  @Query("SELECT * FROM branches WHERE organizationId = :orgId")
  suspend fun getBranchesForOrg(orgId: String): List<BranchEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertBranch(branch: BranchEntity)

  // Payment Submissions
  @Query("SELECT * FROM payment_submissions ORDER BY submittedAtMillis DESC")
  fun observePaymentSubmissions(): Flow<List<PaymentSubmissionEntity>>

  @Query("SELECT * FROM payment_submissions WHERE id = :paymentId LIMIT 1")
  suspend fun getPaymentById(paymentId: String): PaymentSubmissionEntity?

  @Query("SELECT COUNT(*) FROM payment_submissions WHERE lower(referenceCode) = lower(:referenceCode)")
  suspend fun countPaymentByReference(referenceCode: String): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPaymentSubmission(payment: PaymentSubmissionEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPaymentSubmissions(payments: List<PaymentSubmissionEntity>)

  @Query(
    "UPDATE payment_submissions SET status = :status, rejectionReason = :reason, reviewedByUserId = :reviewerId, reviewedByEmail = :reviewerEmail WHERE id = :paymentId"
  )
  suspend fun updatePaymentDecision(
    paymentId: String,
    status: String,
    reason: String?,
    reviewerId: String,
    reviewerEmail: String,
  )

  // Plan Configs
  @Query("SELECT * FROM plan_configs")
  fun observePlanConfigs(): Flow<List<PlanConfigEntity>>

  @Query("SELECT * FROM plan_configs WHERE planName = :planName LIMIT 1")
  suspend fun getPlanConfig(planName: String): PlanConfigEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPlanConfigs(configs: List<PlanConfigEntity>)

  @Query("UPDATE plan_configs SET maxProducts = :maxProducts, pendingFounderApproval = :pendingApproval WHERE planName = :planName")
  suspend fun updatePlanMaxProducts(planName: String, maxProducts: Int, pendingApproval: Boolean)

  // Support Grants
  @Query("SELECT * FROM support_grants ORDER BY expiresAtMillis DESC")
  fun observeSupportGrants(): Flow<List<SupportGrantEntity>>

  @Query("SELECT * FROM support_grants WHERE id = :grantId LIMIT 1")
  suspend fun getSupportGrantById(grantId: String): SupportGrantEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSupportGrant(grant: SupportGrantEntity)

  @Query("UPDATE support_grants SET status = :status, approverUserId = :approverId, approverEmail = :approverEmail, expiresAtMillis = :expiresAt WHERE id = :grantId")
  suspend fun updateSupportGrantApproval(
    grantId: String,
    status: String,
    approverId: String?,
    approverEmail: String?,
    expiresAt: Long,
  )

  @Query("UPDATE support_grants SET status = :status WHERE id = :grantId")
  suspend fun updateSupportGrantStatus(grantId: String, status: String)

  // Audit Logs & Support Inquiries
  @Query("SELECT * FROM audit_logs ORDER BY timestampMillis DESC LIMIT 250")
  fun observeAuditLogs(): Flow<List<AuditLogEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAuditLog(log: AuditLogEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAuditLogs(logs: List<AuditLogEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSupportInquiry(inquiry: SupportInquiryEntity)
}
