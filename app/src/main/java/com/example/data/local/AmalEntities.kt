package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "users",
  indices = [Index(value = ["email"], unique = true)],
)
data class UserEntity(
  @PrimaryKey val id: String,
  val email: String,
  val passwordHash: String,
  val fullName: String,
  val isPlatformAdmin: Boolean,
  val isDemoAccount: Boolean,
  val createdAtMillis: Long,
)

@Entity(
  tableName = "sessions",
  indices = [Index(value = ["tokenHash"], unique = true), Index(value = ["userId"])],
)
data class SessionEntity(
  @PrimaryKey val sessionId: String,
  val tokenHash: String,
  val userId: String,
  val activeBusinessId: String?,
  val activeRoleName: String,
  val activeOrganizationId: String?,
  val expiresAtMillis: Long,
)

@Entity(tableName = "password_resets")
data class PasswordResetEntity(
  @PrimaryKey val id: String,
  val userId: String,
  val email: String,
  val tokenHash: String,
  val expiresAtMillis: Long,
  val usedAtMillis: Long?,
)

@Entity(tableName = "organizations")
data class OrganizationEntity(
  @PrimaryKey val id: String,
  val name: String,
  val slug: String,
  val ownerUserId: String,
  val createdAtMillis: Long,
)

@Entity(
  tableName = "businesses",
  indices = [Index(value = ["slug"], unique = true)],
)
data class BusinessEntity(
  @PrimaryKey val id: String,
  val slug: String,
  val organizationId: String?,
  val ownerUserId: String,
  val name: String,
  val categoryEn: String,
  val categoryAm: String,
  val categoryOm: String,
  val taglineEn: String,
  val taglineAm: String,
  val taglineOm: String,
  val isOpen: Boolean,
  val hours: String,
  val address: String,
  val phone: String,
  val whatsappHandle: String?,
  val telegramHandle: String?,
  val coverImageUri: String?,
  val directTelebirr: String?,
  val directCbeBirr: String?,
  val directCbeAccount: String?,
  val planName: String,
  val subscriptionStatusName: String,
  val subscriptionExpiresAtMillis: Long?,
  val qrScansBaselineTotal: Int,
  val qrScansBaseline7d: Int,
  val qrScansBaseline30d: Int,
  val coverInitials: String,
  val accentHex: Long,
  val isHotelPreview: Boolean,
  val isDemo: Boolean,
  val onboardingStep: Int,
)

@Entity(
  tableName = "branches",
  indices = [Index(value = ["organizationId"]), Index(value = ["businessId"])],
)
data class BranchEntity(
  @PrimaryKey val id: String,
  val organizationId: String,
  val businessId: String,
  val name: String,
  val code: String,
  val address: String,
  val departmentCount: Int,
)

@Entity(
  tableName = "memberships",
  indices = [Index(value = ["businessId"]), Index(value = ["userEmail"])],
)
data class MembershipEntity(
  @PrimaryKey val id: String,
  val businessId: String,
  val userId: String?,
  val userEmail: String,
  val fullName: String,
  val roleName: String,
  val status: String, // PENDING, ACTIVE, REVOKED
  val createdAtMillis: Long,
)

@Entity(
  tableName = "menu_categories",
  indices = [Index(value = ["businessId"])],
)
data class MenuCategoryEntity(
  @PrimaryKey val id: String,
  val businessId: String,
  val nameEn: String,
  val nameAm: String,
  val nameOm: String,
  val sortOrder: Int,
)

@Entity(
  tableName = "menu_items",
  indices = [Index(value = ["businessId"]), Index(value = ["categoryId"])],
)
data class MenuItemEntity(
  @PrimaryKey val id: String,
  val businessId: String,
  val categoryId: String,
  val categoryNameEn: String,
  val categoryNameAm: String,
  val categoryNameOm: String,
  val nameEn: String,
  val nameAm: String,
  val nameOm: String,
  val descEn: String,
  val descAm: String,
  val descOm: String,
  val ingredients: String,
  val priceEtb: Int,
  val sizeOptions: String?,
  val dietaryName: String,
  val mainImageUri: String?,
  val galleryUrisCsv: String,
  val promoVideoUri: String?,
  val isAvailable: Boolean,
  val viewsBaseline7d: Int,
)

@Entity(
  tableName = "qr_scan_events",
  indices = [Index(value = ["businessId"]), Index(value = ["scannedAtMillis"])],
)
data class QrScanEventEntity(
  @PrimaryKey val id: String,
  val businessId: String,
  val languageCode: String,
  val source: String,
  val scannedAtMillis: Long,
)

@Entity(
  tableName = "favorites",
  indices = [Index(value = ["businessId"]), Index(value = ["itemId"])],
)
data class FavoriteEntity(
  @PrimaryKey val id: String,
  val businessId: String,
  val itemId: String,
  val userId: String,
  val createdAtMillis: Long,
)

@Entity(
  tableName = "payment_submissions",
  indices = [Index(value = ["businessId"]), Index(value = ["referenceCode"])],
)
data class PaymentSubmissionEntity(
  @PrimaryKey val id: String,
  val businessId: String,
  val businessName: String,
  val submittedByUserId: String,
  val requestedPlanName: String,
  val referenceCode: String,
  val amountEtb: String,
  val bankName: String,
  val receiptImageUri: String?,
  val submittedAtMillis: Long,
  val hasDuplicateWarning: Boolean,
  val status: String, // PENDING_REVIEW, APPROVED, REJECTED
  val rejectionReason: String?,
  val reviewedByUserId: String?,
  val reviewedByEmail: String?,
)

@Entity(tableName = "plan_configs")
data class PlanConfigEntity(
  @PrimaryKey val planName: String,
  val maxProducts: Int,
  val maxBranches: Int,
  val maxVideos: Int,
  val monthlyPriceEtb: Int?,
  val pendingFounderApproval: Boolean,
)

@Entity(tableName = "support_grants")
data class SupportGrantEntity(
  @PrimaryKey val id: String,
  val businessId: String,
  val businessName: String,
  val requesterUserId: String,
  val requesterEmail: String,
  val approverUserId: String?,
  val approverEmail: String?,
  val reason: String,
  val status: String, // PENDING_APPROVAL, ACTIVE, REVOKED, EXPIRED
  val durationMinutes: Int,
  val expiresAtMillis: Long,
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
  @PrimaryKey val id: String,
  val actorEmail: String,
  val businessId: String?,
  val action: String,
  val target: String,
  val timestampMillis: Long,
  val sourceIp: String,
)

@Entity(tableName = "support_inquiries")
data class SupportInquiryEntity(
  @PrimaryKey val id: String,
  val name: String,
  val email: String,
  val message: String,
  val createdAtMillis: Long,
)
