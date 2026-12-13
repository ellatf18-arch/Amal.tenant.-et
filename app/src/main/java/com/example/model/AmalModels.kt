package com.example.model

enum class AppLanguage(val label: String, val shortCode: String) {
  EN("English", "EN"),
  AM("አማርኛ", "አማ"),
  OM("Afaan Oromo", "OM"),
}

data class LocalizedText(
  val en: String,
  val am: String,
  val om: String,
) {
  fun get(language: AppLanguage): String =
    when (language) {
      AppLanguage.EN -> en
      AppLanguage.AM -> am.ifBlank { en }
      AppLanguage.OM -> om.ifBlank { en }
    }
}

enum class PhaseTag(val label: String, val isLive: Boolean) {
  LIVE("MVP LIVE", true),
  FUTURE("FUTURE · Phase 4–5", false),
}

enum class ExperienceArea(
  val title: LocalizedText,
  val isDarkForest: Boolean,
  val phase: PhaseTag,
) {
  PUBLIC(LocalizedText("Public Site", "ዋና ገጽ", "Fuula Duraa"), false, PhaseTag.LIVE),
  CUSTOMER(LocalizedText("Customer", "ደንበኛ", "Maamila"), false, PhaseTag.LIVE),
  BUSINESS(LocalizedText("Business", "ንግድ", "Daldala"), true, PhaseTag.LIVE),
  EMPLOYEE(LocalizedText("Staff", "ሰራተኛ", "Hojjetaa"), true, PhaseTag.LIVE),
  ORGANIZATION(LocalizedText("Organization", "ድርጅት", "Dhaabbata"), true, PhaseTag.FUTURE),
  ADMIN(LocalizedText("Admin", "አስተዳዳሪ", "Bulchiinsa"), true, PhaseTag.LIVE),
}

enum class BlueprintSection(val label: String) {
  DIAGRAM("6-Experience Map"),
  THREE_LANG("3-Lang Matrix"),
  DESIGN_SYSTEM("Design System"),
  PHASE_MAP("Milestone Scope"),
  SECURITY_TESTS("Security Matrix"),
  INFRASTRUCTURE("PostgreSQL & Infra"),
}

enum class UiStateMode(val label: String) {
  NORMAL("Live Workspace"),
  LOADING("Loading Skeleton"),
  OFFLINE("Offline Cached Mode"),
  SLOW_NETWORK("Reduced-Data Mode (2G/3G)"),
  EMPTY("Empty State"),
  ERROR("Error State"),
  PERMISSION_DENIED("Permission Denied"),
  SESSION_EXPIRED("Session Expired"),
}

enum class DietaryTag(val label: LocalizedText) {
  NONE(LocalizedText("Standard", "መደበኛ", "Idilee")),
  FASTING(LocalizedText("Fasting (ጾም)", "ጾም", "Sooma")),
  NON_FASTING(LocalizedText("Non-fasting (ፍስግ)", "ፍስግ", "Fissig")),
}

enum class SubscriptionPlan(val displayName: String) {
  STANDARD("STANDARD"),
  PREMIUM("PREMIUM"),
  PREMIUM_PLUS("PREMIUM++"),
}

enum class SubscriptionLifecycleStatus {
  ACTIVE,
  GRACE,
  EXPIRED,
  DOWNGRADED,
}

enum class EntitlementFeature {
  DIGITAL_MENU_QR,
  MULTI_LANGUAGE,
  CUSTOM_QR_POSTERS,
  ANALYTICS_OVERVIEW,
  VIDEO_PRODUCT_MEDIA,
  ONLINE_ORDERS,
  RESERVATIONS,
  ORGANIZATION_BRANCHES,
  INVENTORY_PROCUREMENT_FINANCE,
  HOTEL_OPERATIONS,
}

data class PlanEntitlement(
  val plan: SubscriptionPlan,
  val maxProducts: Int,
  val maxBranches: Int,
  val maxVideos: Int,
  val monthlyPriceEtb: Int?, // Nullable so unapproved prices are never hardcoded as final
  val features: Set<EntitlementFeature>,
)

enum class UpgradeStatus(val label: String) {
  NOT_STARTED("Current Plan Active"),
  BANK_INSTRUCTIONS("Transfer Reference Issued"),
  PENDING_REVIEW("Pending Manual Review"),
  APPROVED("Approved by AMAL Admin"),
  REJECTED("Rejected — Action Needed"),
}

enum class MemberRole(val title: LocalizedText, val permissionsSummary: String) {
  CUSTOMER(LocalizedText("Customer", "ደንበኛ", "Maamila"), "Public browsing, favorites, personal profile"),
  MENU_EDITOR(LocalizedText("Menu Editor", "የሜኑ አርታዒ", "Gulaalaa Meenuu"), "Product & availability edits only · No analytics or billing"),
  MANAGER(LocalizedText("Manager", "ሥራ አስኪያጅ", "Hoggantaa"), "Catalog, categories, QR & scan stats · No billing or owner settings"),
  OWNER(LocalizedText("Owner", "ባለቤት", "Abbaa Qabeenyaa"), "Full business control, staff invites, billing & QR"),
  ORG_ADMIN(LocalizedText("Organization Admin", "የድርጅት አስተዳዳሪ", "Bulchaa Dhaabbataa"), "Multi-business & branch governance"),
  PLATFORM_ADMIN(LocalizedText("Platform Admin", "የመድረክ አስተዳዳሪ", "Bulchaa Waltajjii"), "Metadata oversight, payment review & dual-approved support"),
  REVOKED(LocalizedText("Access Revoked", "ፈቃድ ተነስቷል", "Hayyamni Haqameera"), "Membership revoked — all protected access blocked immediately"),
}

data class UserSession(
  val sessionId: String,
  val userId: String,
  val email: String,
  val fullName: String,
  val isPlatformAdmin: Boolean,
  val isDemoAccount: Boolean,
  val activeBusinessId: String?,
  val activeRole: MemberRole,
  val activeOrganizationId: String?,
  val expiresAtMillis: Long,
)

data class MenuCategory(
  val id: String,
  val businessId: String,
  val name: LocalizedText,
  val sortOrder: Int,
)

data class MenuItem(
  val id: String,
  val businessId: String,
  val categoryId: String,
  val categoryName: LocalizedText,
  val name: LocalizedText,
  val description: LocalizedText,
  val ingredients: String,
  val priceEtb: Int,
  val sizeOptions: String? = null,
  val dietary: DietaryTag = DietaryTag.NONE,
  val mainImageUri: String? = null,
  val galleryImageUris: List<String> = emptyList(),
  val promoVideoUri: String? = null,
  val isAvailable: Boolean = true,
  val viewsLast7Days: Int = 0,
)

/**
 * Strictly Public Customer DTO — excludes qrScans, plan tier, viewsLast7Days, and owner PII.
 */
data class PublicMenuItemDto(
  val id: String,
  val categoryId: String,
  val categoryName: LocalizedText,
  val name: LocalizedText,
  val description: LocalizedText,
  val ingredients: String,
  val priceEtb: Int,
  val sizeOptions: String?,
  val dietary: DietaryTag,
  val mainImageUri: String?,
  val galleryImageUris: List<String>,
  val promoVideoUri: String?,
  val isAvailable: Boolean,
)

data class PublicStorefrontDto(
  val id: String,
  val slug: String,
  val name: String,
  val category: LocalizedText,
  val tagline: LocalizedText,
  val isOpen: Boolean,
  val hours: String,
  val address: String,
  val phone: String,
  val whatsappHandle: String?,
  val telegramHandle: String?,
  val coverImageUri: String?,
  val coverInitials: String,
  val accentHex: Long,
  val directTelebirr: String?,
  val directCbeBirr: String?,
  val directCbeAccount: String?,
  val isHotelPreview: Boolean,
  val isDemo: Boolean,
  val items: List<PublicMenuItemDto>,
)

data class BusinessProfile(
  val id: String,
  val slug: String,
  val organizationId: String?,
  val ownerUserId: String,
  val name: String,
  val category: LocalizedText,
  val tagline: LocalizedText,
  val isOpen: Boolean,
  val hours: String,
  val address: String,
  val phone: String,
  val whatsappHandle: String? = null,
  val telegramHandle: String? = null,
  val coverImageUri: String? = null,
  val directTelebirr: String? = null,
  val directCbeBirr: String? = null,
  val directCbeAccount: String? = null,
  val plan: SubscriptionPlan,
  val subscriptionStatus: SubscriptionLifecycleStatus = SubscriptionLifecycleStatus.ACTIVE,
  val subscriptionExpiresAtMillis: Long? = null,
  val qrScansTotal: Int = 0,
  val qrScans7d: Int = 0,
  val qrScans30d: Int = 0,
  val coverInitials: String,
  val accentHex: Long,
  val categories: List<MenuCategory> = emptyList(),
  val items: List<MenuItem> = emptyList(),
  val isHotelPreview: Boolean = false,
  val isDemo: Boolean = false,
)

data class PaymentReviewItem(
  val id: String,
  val businessId: String,
  val businessName: String,
  val requestedPlan: SubscriptionPlan,
  val referenceCode: String,
  val amountEtb: String,
  val bankName: String,
  val receiptImageUri: String?,
  val submittedAtMillis: Long,
  val hasDuplicateWarning: Boolean = false,
  val status: String = "PENDING_REVIEW",
  val rejectionReason: String? = null,
  val reviewedByEmail: String? = null,
)

data class SupportAccessGrant(
  val id: String,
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

data class AuditEntry(
  val id: String,
  val actorEmail: String,
  val businessId: String?,
  val action: String,
  val target: String,
  val timestampMillis: Long,
  val sourceIp: String,
)

data class StaffMemberRecord(
  val membershipId: String,
  val businessId: String,
  val userEmail: String,
  val fullName: String,
  val role: MemberRole,
  val status: String, // PENDING, ACTIVE, REVOKED
)

data class OrganizationSummary(
  val id: String,
  val name: String,
  val slug: String,
  val ownerUserId: String,
  val branches: List<BranchSummary>,
)

data class BranchSummary(
  val id: String,
  val businessId: String,
  val businessName: String,
  val name: String,
  val code: String,
  val address: String,
  val departmentCount: Int,
)

data class AdminTenantMetadata(
  val businessId: String,
  val name: String,
  val slug: String,
  val categoryEn: String,
  val plan: SubscriptionPlan,
  val status: SubscriptionLifecycleStatus,
  val isDemo: Boolean,
)
