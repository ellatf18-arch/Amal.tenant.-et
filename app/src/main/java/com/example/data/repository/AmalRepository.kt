package com.example.data.repository

import com.example.data.AmalDemoData
import com.example.data.local.AmalDao
import com.example.data.local.AmalPreferences
import com.example.data.local.AuditLogEntity
import com.example.data.local.BranchEntity
import com.example.data.local.BusinessEntity
import com.example.data.local.FavoriteEntity
import com.example.data.local.MembershipEntity
import com.example.data.local.MenuCategoryEntity
import com.example.data.local.MenuItemEntity
import com.example.data.local.PasswordResetEntity
import com.example.data.local.PaymentSubmissionEntity
import com.example.data.local.QrScanEventEntity
import com.example.data.local.SessionEntity
import com.example.data.local.SupportGrantEntity
import com.example.data.local.SupportInquiryEntity
import com.example.data.local.UserEntity
import com.example.data.security.AuthorizationException
import com.example.data.security.AuthorizationGuard
import com.example.data.security.EntitlementEngine
import com.example.data.security.PasswordHasher
import com.example.data.security.TenantPermission
import com.example.model.AdminTenantMetadata
import com.example.model.AppLanguage
import com.example.model.AuditEntry
import com.example.model.BranchSummary
import com.example.model.BusinessProfile
import com.example.model.DietaryTag
import com.example.model.EntitlementFeature
import com.example.model.LocalizedText
import com.example.model.MemberRole
import com.example.model.MenuCategory
import com.example.model.MenuItem
import com.example.model.OrganizationSummary
import com.example.model.PaymentReviewItem
import com.example.model.PlanEntitlement
import com.example.model.PublicMenuItemDto
import com.example.model.PublicStorefrontDto
import com.example.model.StaffMemberRecord
import com.example.model.SubscriptionLifecycleStatus
import com.example.model.SubscriptionPlan
import com.example.model.SupportAccessGrant
import com.example.model.UserSession
import com.example.util.Formatters
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID

class AmalRepository(
  private val dao: AmalDao,
  private val prefs: AmalPreferences? = null,
) {
  private val sessionDurationMillis = 24L * 60L * 60L * 1000L

  suspend fun seedIfEmpty() {
    if (dao.countUsers() == 0 && dao.countBusinesses() == 0) {
      val now = System.currentTimeMillis()
      AmalDemoData.seedUsers(now).forEach { dao.insertUser(it) }
      AmalDemoData.seedOrganizations(now).forEach { dao.insertOrganization(it) }
      dao.insertBusinesses(AmalDemoData.seedBusinessEntities())
      AmalDemoData.seedBranches().forEach { dao.insertBranch(it) }
      dao.insertMemberships(AmalDemoData.seedMemberships(now))
      dao.insertCategories(AmalDemoData.seedCategories())
      dao.insertMenuItems(AmalDemoData.seedMenuItems())
      dao.insertPlanConfigs(AmalDemoData.seedPlanConfigs())
      dao.insertPaymentSubmissions(AmalDemoData.seedPaymentSubmissions(now))
      dao.insertScanEvents(AmalDemoData.seedScanEvents(now))
      dao.insertAuditLogs(AmalDemoData.seedAuditLogs(now))
    }
  }

  // -------------------- Reactive Public & Domain Streams --------------------

  fun observePublicStorefronts(): Flow<List<PublicStorefrontDto>> =
    combine(
      dao.observeBusinesses(),
      dao.observeAllMenuItems(),
    ) { businesses, items ->
      val itemsByBiz = items.groupBy { it.businessId }
      businesses.map { b ->
        PublicStorefrontDto(
          id = b.id,
          slug = b.slug,
          name = b.name,
          category = LocalizedText(b.categoryEn, b.categoryAm, b.categoryOm),
          tagline = LocalizedText(b.taglineEn, b.taglineAm, b.taglineOm),
          isOpen = b.isOpen,
          hours = b.hours,
          address = b.address,
          phone = b.phone,
          whatsappHandle = b.whatsappHandle,
          telegramHandle = b.telegramHandle,
          coverImageUri = b.coverImageUri,
          coverInitials = b.coverInitials,
          accentHex = b.accentHex,
          directTelebirr = b.directTelebirr,
          directCbeBirr = b.directCbeBirr,
          directCbeAccount = b.directCbeAccount,
          isHotelPreview = b.isHotelPreview,
          isDemo = b.isDemo,
          items = (itemsByBiz[b.id] ?: emptyList()).map { it.toPublicDto() },
        )
      }
    }

  fun observeAllBusinessProfiles(): Flow<List<BusinessProfile>> =
    combine(
      dao.observeBusinesses(),
      dao.observeAllCategories(),
      dao.observeAllMenuItems(),
      dao.observeAllScanEvents(),
    ) { businesses, categories, items, scans ->
      val catMap = categories.groupBy { it.businessId }
      val itemMap = items.groupBy { it.businessId }
      val scanMap = scans.groupBy { it.businessId }
      val now = System.currentTimeMillis()
      val sevenDaysAgo = now - 7L * 24L * 60L * 60L * 1000L
      val thirtyDaysAgo = now - 30L * 24L * 60L * 60L * 1000L

      businesses.map { b ->
        val bizScans = scanMap[b.id].orEmpty()
        val extraTotal = bizScans.size
        val extra7d = bizScans.count { it.scannedAtMillis >= sevenDaysAgo }
        val extra30d = bizScans.count { it.scannedAtMillis >= thirtyDaysAgo }

        BusinessProfile(
          id = b.id,
          slug = b.slug,
          organizationId = b.organizationId,
          ownerUserId = b.ownerUserId,
          name = b.name,
          category = LocalizedText(b.categoryEn, b.categoryAm, b.categoryOm),
          tagline = LocalizedText(b.taglineEn, b.taglineAm, b.taglineOm),
          isOpen = b.isOpen,
          hours = b.hours,
          address = b.address,
          phone = b.phone,
          whatsappHandle = b.whatsappHandle,
          telegramHandle = b.telegramHandle,
          coverImageUri = b.coverImageUri,
          directTelebirr = b.directTelebirr,
          directCbeBirr = b.directCbeBirr,
          directCbeAccount = b.directCbeAccount,
          plan = enumOrDefault(b.planName, SubscriptionPlan.STANDARD),
          subscriptionStatus = enumOrDefault(b.subscriptionStatusName, SubscriptionLifecycleStatus.ACTIVE),
          subscriptionExpiresAtMillis = b.subscriptionExpiresAtMillis,
          qrScansTotal = b.qrScansBaselineTotal + extraTotal,
          qrScans7d = b.qrScansBaseline7d + extra7d,
          qrScans30d = b.qrScansBaseline30d + extra30d,
          coverInitials = b.coverInitials,
          accentHex = b.accentHex,
          categories = catMap[b.id].orEmpty().sortedBy { it.sortOrder }.map {
            MenuCategory(it.id, it.businessId, LocalizedText(it.nameEn, it.nameAm, it.nameOm), it.sortOrder)
          },
          items = itemMap[b.id].orEmpty().map { it.toDomain() },
          isHotelPreview = b.isHotelPreview,
          isDemo = b.isDemo,
        )
      }
    }

  fun observePlanEntitlements(): Flow<Map<SubscriptionPlan, PlanEntitlement>> =
    dao.observePlanConfigs().map { list ->
      val base = EntitlementEngine.defaultConfigs.toMutableMap()
      list.forEach { cfg ->
        val plan = enumOrDefault(cfg.planName, SubscriptionPlan.STANDARD)
        val template = base[plan] ?: return@forEach
        base[plan] = template.copy(
          maxProducts = cfg.maxProducts,
          maxBranches = cfg.maxBranches,
          maxVideos = cfg.maxVideos,
          monthlyPriceEtb = cfg.monthlyPriceEtb,
        )
      }
      base
    }

  fun observePaymentQueue(): Flow<List<PaymentReviewItem>> =
    dao.observePaymentSubmissions().map { list ->
      list.map {
        PaymentReviewItem(
          id = it.id,
          businessId = it.businessId,
          businessName = it.businessName,
          requestedPlan = enumOrDefault(it.requestedPlanName, SubscriptionPlan.PREMIUM),
          referenceCode = it.referenceCode,
          amountEtb = it.amountEtb,
          bankName = it.bankName,
          receiptImageUri = it.receiptImageUri,
          submittedAtMillis = it.submittedAtMillis,
          hasDuplicateWarning = it.hasDuplicateWarning,
          status = it.status,
          rejectionReason = it.rejectionReason,
          reviewedByEmail = it.reviewedByEmail,
        )
      }
    }

  fun observeSupportGrants(): Flow<List<SupportAccessGrant>> =
    dao.observeSupportGrants().map { list ->
      list.map {
        SupportAccessGrant(
          id = it.id,
          businessId = it.businessId,
          businessName = it.businessName,
          requesterUserId = it.requesterUserId,
          requesterEmail = it.requesterEmail,
          approverUserId = it.approverUserId,
          approverEmail = it.approverEmail,
          reason = it.reason,
          status = it.status,
          durationMinutes = it.durationMinutes,
          expiresAtMillis = it.expiresAtMillis,
        )
      }
    }

  fun observeAuditLogs(): Flow<List<AuditEntry>> =
    dao.observeAuditLogs().map { list ->
      list.map {
        AuditEntry(
          id = it.id,
          actorEmail = it.actorEmail,
          businessId = it.businessId,
          action = it.action,
          target = it.target,
          timestampMillis = it.timestampMillis,
          sourceIp = it.sourceIp,
        )
      }
    }

  fun observeStaffMembers(): Flow<List<StaffMemberRecord>> =
    dao.observeAllMemberships().map { list ->
      list.map {
        StaffMemberRecord(
          membershipId = it.id,
          businessId = it.businessId,
          userEmail = it.userEmail,
          fullName = it.fullName,
          role = enumOrDefault(it.roleName, MemberRole.CUSTOMER),
          status = it.status,
        )
      }
    }

  fun observeOrganizations(): Flow<List<OrganizationSummary>> =
    combine(
      dao.observeOrganizations(),
      dao.observeBranches(),
      dao.observeBusinesses(),
    ) { orgs, branches, businesses ->
      val bizNames = businesses.associate { it.id to it.name }
      val brByOrg = branches.groupBy { it.organizationId }
      orgs.map { o ->
        OrganizationSummary(
          id = o.id,
          name = o.name,
          slug = o.slug,
          ownerUserId = o.ownerUserId,
          branches = brByOrg[o.id].orEmpty().map { b ->
            BranchSummary(
              id = b.id,
              businessId = b.businessId,
              businessName = bizNames[b.businessId] ?: b.businessId,
              name = b.name,
              code = b.code,
              address = b.address,
              departmentCount = b.departmentCount,
            )
          },
        )
      }
    }

  fun observeAdminMetadata(): Flow<List<AdminTenantMetadata>> =
    dao.observeBusinesses().map { list ->
      list.map {
        AdminTenantMetadata(
          businessId = it.id,
          name = it.name,
          slug = it.slug,
          categoryEn = it.categoryEn,
          plan = enumOrDefault(it.planName, SubscriptionPlan.STANDARD),
          status = enumOrDefault(it.subscriptionStatusName, SubscriptionLifecycleStatus.ACTIVE),
          isDemo = it.isDemo,
        )
      }
    }

  fun observeScanLanguageSplit(): Flow<Triple<Int, Int, Int>> =
    dao.observeAllScanEvents().map { events ->
      val om = events.count { it.languageCode == AppLanguage.OM.name }
      val am = events.count { it.languageCode == AppLanguage.AM.name }
      val en = events.count { it.languageCode == AppLanguage.EN.name }
      Triple(om, am, en)
    }

  fun observeFavoriteItemIds(userId: String): Flow<Set<String>> =
    dao.observeFavoritesForUser(userId).map { list -> list.map { it.itemId }.toSet() }

  // -------------------- Authentication & Sessions --------------------

  suspend fun registerUser(
    email: String,
    password: String,
    fullName: String,
    createNewBusiness: Boolean,
    businessName: String? = null,
    businessCategory: LocalizedText = LocalizedText("Coffee House", "ቡና ቤት", "Mana Buna"),
    cityAddress: String = "Jimma, Ethiopia",
    phone: String = "+251 47 000 0000",
  ): Result<UserSession> = runCatching {
    val cleanEmail = email.trim().lowercase()
    require(Formatters.isValidEmail(cleanEmail)) { "Enter a valid email address." }
    require(password.length >= 8) { "Password must be at least 8 characters." }
    require(fullName.trim().isNotEmpty()) { "Full name is required." }
    require(dao.getUserByEmail(cleanEmail) == null) { "An account with this email already exists." }

    val now = System.currentTimeMillis()
    val userId = "usr_${UUID.randomUUID().toString().take(8)}"
    val user = UserEntity(
      id = userId,
      email = cleanEmail,
      passwordHash = PasswordHasher.hashPassword(password),
      fullName = fullName.trim(),
      isPlatformAdmin = false,
      isDemoAccount = false,
      createdAtMillis = now,
    )
    dao.insertUser(user)

    var createdBizId: String? = null
    var initialRole = MemberRole.CUSTOMER

    if (createNewBusiness) {
      val cleanBizName = businessName?.trim().orEmpty()
      require(cleanBizName.isNotEmpty()) { "Business name is required to create an isolated tenant." }
      val baseSlug = Formatters.slugify(cleanBizName)
      val uniqueSlug = if (dao.getBusinessBySlug(baseSlug) == null) baseSlug else "$baseSlug-${userId.takeLast(4)}"
      val bizId = "biz_${UUID.randomUUID().toString().take(8)}"
      createdBizId = bizId
      initialRole = MemberRole.OWNER

      val initials = cleanBizName.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercaseChar().toString() }.ifEmpty { "AM" }
      dao.insertBusiness(
        BusinessEntity(
          id = bizId,
          slug = uniqueSlug,
          organizationId = null,
          ownerUserId = userId,
          name = cleanBizName,
          categoryEn = businessCategory.en,
          categoryAm = businessCategory.am,
          categoryOm = businessCategory.om,
          taglineEn = "Freshly launched on AMAL Digital Menu",
          taglineAm = "በአመል ዲጂታል ሜኑ የተከፈተ",
          taglineOm = "Meenuu dijiitaalaa AMAL irratti baname",
          isOpen = true,
          hours = "08:00 – 21:00",
          address = cityAddress.trim().ifEmpty { "Jimma, Ethiopia" },
          phone = phone.trim().ifEmpty { "+251 47 000 0000" },
          whatsappHandle = null,
          telegramHandle = null,
          coverImageUri = null,
          directTelebirr = null,
          directCbeBirr = null,
          directCbeAccount = null,
          planName = SubscriptionPlan.STANDARD.name,
          subscriptionStatusName = SubscriptionLifecycleStatus.ACTIVE.name,
          subscriptionExpiresAtMillis = null,
          qrScansBaselineTotal = 0,
          qrScansBaseline7d = 0,
          qrScansBaseline30d = 0,
          coverInitials = initials,
          accentHex = 0xFF15803D,
          isHotelPreview = businessCategory.en.equals("Hotel", ignoreCase = true) || businessCategory.en.equals("Hotels", ignoreCase = true),
          isDemo = false,
          onboardingStep = 1,
        )
      )
      dao.insertCategory(
        MenuCategoryEntity(
          id = "cat_${UUID.randomUUID().toString().take(8)}",
          businessId = bizId,
          nameEn = "Main Menu",
          nameAm = "ዋና ሜኑ",
          nameOm = "Meenuu Ijoo",
          sortOrder = 0,
        )
      )
      dao.insertMembership(
        MembershipEntity(
          id = "mem_${UUID.randomUUID().toString().take(8)}",
          businessId = bizId,
          userId = userId,
          userEmail = cleanEmail,
          fullName = user.fullName,
          roleName = MemberRole.OWNER.name,
          status = "ACTIVE",
          createdAtMillis = now,
        )
      )
      logAudit(cleanEmail, bizId, "Created brand-new isolated tenant ($cleanBizName)", uniqueSlug)
    } else {
      logAudit(cleanEmail, null, "Registered customer / invitee account", cleanEmail)
    }

    createSessionForUser(user, createdBizId, initialRole, null)
  }

  suspend fun login(email: String, password: String): Result<UserSession> = runCatching {
    val cleanEmail = email.trim().lowercase()
    require(Formatters.isValidEmail(cleanEmail)) { "Enter a valid email address." }
    val user = dao.getUserByEmail(cleanEmail)
      ?: throw IllegalArgumentException("Invalid email or password.")
    if (!PasswordHasher.verifyPassword(password, user.passwordHash)) {
      logAudit(cleanEmail, null, "Failed login attempt", cleanEmail)
      throw IllegalArgumentException("Invalid email or password.")
    }

    val memberships = dao.getMembershipsForEmail(cleanEmail)
    val activeMembership = memberships.firstOrNull { it.status == "ACTIVE" }
    val revokedOnly = memberships.isNotEmpty() && memberships.all { it.status == "REVOKED" }

    val role = when {
      user.isPlatformAdmin -> MemberRole.PLATFORM_ADMIN
      activeMembership != null -> enumOrDefault(activeMembership.roleName, MemberRole.CUSTOMER)
      revokedOnly -> MemberRole.REVOKED
      else -> MemberRole.CUSTOMER
    }
    val bizId = activeMembership?.businessId
    val orgId = if (bizId != null) dao.getBusinessById(bizId)?.organizationId else null
    logAudit(cleanEmail, bizId, "Signed in (${role.name})", cleanEmail)
    createSessionForUser(user, bizId, role, orgId)
  }

  suspend fun requestPasswordReset(email: String): Result<String> = runCatching {
    val cleanEmail = email.trim().lowercase()
    require(Formatters.isValidEmail(cleanEmail)) { "Enter a valid email address." }
    val user = dao.getUserByEmail(cleanEmail) ?: throw IllegalArgumentException("Account not found.")
    val rawToken = PasswordHasher.generateToken().take(10).uppercase()
    val now = System.currentTimeMillis()
    dao.insertPasswordReset(
      PasswordResetEntity(
        id = "rst_${UUID.randomUUID().toString().take(8)}",
        userId = user.id,
        email = cleanEmail,
        tokenHash = PasswordHasher.sha256Hex(rawToken),
        expiresAtMillis = now + 15L * 60L * 1000L,
        usedAtMillis = null,
      )
    )
    logAudit(cleanEmail, null, "Requested local password reset token", cleanEmail)
    rawToken
  }

  suspend fun completePasswordReset(email: String, token: String, newPassword: String): Result<Unit> = runCatching {
    val cleanEmail = email.trim().lowercase()
    require(newPassword.length >= 8) { "Password must be at least 8 characters." }
    val record = dao.findValidPasswordReset(cleanEmail, PasswordHasher.sha256Hex(token.trim().uppercase()))
      ?: throw IllegalArgumentException("Invalid or expired reset token.")
    val now = System.currentTimeMillis()
    require(record.expiresAtMillis > now) { "Reset token has expired." }
    dao.updateUserPassword(record.userId, PasswordHasher.hashPassword(newPassword))
    dao.markPasswordResetUsed(record.id, now)
    logAudit(cleanEmail, null, "Completed password reset", cleanEmail)
  }

  suspend fun restoreSession(): UserSession? {
    val token = prefs?.getSessionToken() ?: return null
    val sessionRow = dao.getSessionByTokenHash(PasswordHasher.sha256Hex(token)) ?: return null
    val now = System.currentTimeMillis()
    if (sessionRow.expiresAtMillis <= now) {
      dao.deleteSessionByTokenHash(sessionRow.tokenHash)
      prefs.setSessionToken(null)
      return null
    }
    val user = dao.getUserById(sessionRow.userId) ?: return null

    // Enforce live membership revocation check on restore
    val memberships = dao.getMembershipsForEmail(user.email)
    val effectiveRole = if (user.isPlatformAdmin) {
      MemberRole.PLATFORM_ADMIN
    } else if (sessionRow.activeBusinessId != null) {
      val match = memberships.find { it.businessId == sessionRow.activeBusinessId }
      when (match?.status) {
        "ACTIVE" -> enumOrDefault(match.roleName, MemberRole.CUSTOMER)
        "REVOKED" -> MemberRole.REVOKED
        else -> MemberRole.CUSTOMER
      }
    } else {
      enumOrDefault(sessionRow.activeRoleName, MemberRole.CUSTOMER)
    }

    return UserSession(
      sessionId = sessionRow.sessionId,
      userId = user.id,
      email = user.email,
      fullName = user.fullName,
      isPlatformAdmin = user.isPlatformAdmin,
      isDemoAccount = user.isDemoAccount,
      activeBusinessId = sessionRow.activeBusinessId,
      activeRole = effectiveRole,
      activeOrganizationId = sessionRow.activeOrganizationId,
      expiresAtMillis = sessionRow.expiresAtMillis,
    )
  }

  suspend fun logout() {
    val token = prefs?.getSessionToken()
    if (token != null) {
      dao.deleteSessionByTokenHash(PasswordHasher.sha256Hex(token))
      prefs.setSessionToken(null)
    }
  }

  suspend fun switchWorkspaceBusiness(session: UserSession, targetBusinessId: String): Result<UserSession> = runCatching {
    AuthorizationGuard.requireAuthenticated(session)
    val match = dao.getMembershipsForEmail(session.email).find { it.businessId == targetBusinessId && it.status == "ACTIVE" }
      ?: throw AuthorizationException("You do not have an active membership for business $targetBusinessId")
    val role = enumOrDefault(match.roleName, MemberRole.CUSTOMER)
    dao.updateSessionWorkspace(session.sessionId, targetBusinessId, role.name)
    val orgId = dao.getBusinessById(targetBusinessId)?.organizationId
    session.copy(activeBusinessId = targetBusinessId, activeRole = role, activeOrganizationId = orgId)
  }

  // -------------------- Customer Actions --------------------

  suspend fun recordQrScan(businessId: String, language: AppLanguage, source: String = "QR") {
    dao.insertScanEvent(
      QrScanEventEntity(
        id = "scn_${UUID.randomUUID().toString().take(8)}",
        businessId = businessId,
        languageCode = language.name,
        source = source,
        scannedAtMillis = System.currentTimeMillis(),
      )
    )
  }

  suspend fun toggleFavorite(businessId: String, itemId: String, userId: String): Boolean {
    val existing = dao.findFavorite(itemId, userId)
    return if (existing != null) {
      dao.deleteFavorite(itemId, userId)
      false
    } else {
      dao.insertFavorite(
        FavoriteEntity(
          id = "fav_${UUID.randomUUID().toString().take(8)}",
          businessId = businessId,
          itemId = itemId,
          userId = userId,
          createdAtMillis = System.currentTimeMillis(),
        )
      )
      true
    }
  }

  // -------------------- Tenant-Guarded Business Mutations --------------------

  suspend fun updateBusinessProfile(
    session: UserSession?,
    businessId: String,
    name: String,
    taglineEn: String,
    taglineAm: String,
    taglineOm: String,
    hours: String,
    address: String,
    phone: String,
    whatsapp: String?,
    telegram: String?,
    isOpen: Boolean,
    coverImageUri: String?,
    directTelebirr: String?,
    directCbeBirr: String?,
    directCbeAccount: String?,
  ): Result<Unit> = runCatching {
    val s = AuthorizationGuard.requireTenantPermission(session, businessId, TenantPermission.MANAGE_PROFILE)
    require(name.trim().isNotEmpty()) { "Business name is required." }
    val current = dao.getBusinessById(businessId) ?: error("Business not found")
    dao.updateBusiness(
      current.copy(
        name = name.trim(),
        taglineEn = taglineEn.trim().ifEmpty { current.taglineEn },
        taglineAm = taglineAm.trim().ifEmpty { taglineEn.trim().ifEmpty { current.taglineAm } },
        taglineOm = taglineOm.trim().ifEmpty { taglineEn.trim().ifEmpty { current.taglineOm } },
        hours = hours.trim().ifEmpty { current.hours },
        address = address.trim().ifEmpty { current.address },
        phone = phone.trim().ifEmpty { current.phone },
        whatsappHandle = whatsapp?.trim()?.takeIf { it.isNotEmpty() },
        telegramHandle = telegram?.trim()?.takeIf { it.isNotEmpty() },
        isOpen = isOpen,
        coverImageUri = coverImageUri,
        directTelebirr = directTelebirr?.trim()?.takeIf { it.isNotEmpty() },
        directCbeBirr = directCbeBirr?.trim()?.takeIf { it.isNotEmpty() },
        directCbeAccount = directCbeAccount?.trim()?.takeIf { it.isNotEmpty() },
      )
    )
    logAudit(s.email, businessId, "Updated storefront profile & direct payment details", name.trim())
  }

  suspend fun addCategory(
    session: UserSession?,
    businessId: String,
    nameEn: String,
    nameAm: String,
    nameOm: String,
  ): Result<Unit> = runCatching {
    val s = AuthorizationGuard.requireTenantPermission(session, businessId, TenantPermission.MANAGE_CATEGORIES)
    val cleanEn = nameEn.trim()
    require(cleanEn.isNotEmpty()) { "Category name is required." }
    val existing = dao.getCategoriesForBusiness(businessId)
    val nextOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
    dao.insertCategory(
      MenuCategoryEntity(
        id = "cat_${UUID.randomUUID().toString().take(8)}",
        businessId = businessId,
        nameEn = cleanEn,
        nameAm = nameAm.trim().ifEmpty { cleanEn },
        nameOm = nameOm.trim().ifEmpty { cleanEn },
        sortOrder = nextOrder,
      )
    )
    logAudit(s.email, businessId, "Added menu category", cleanEn)
  }

  suspend fun moveCategory(session: UserSession?, businessId: String, categoryId: String, delta: Int): Result<Unit> = runCatching {
    AuthorizationGuard.requireTenantPermission(session, businessId, TenantPermission.MANAGE_CATEGORIES)
    val list = dao.getCategoriesForBusiness(businessId).sortedBy { it.sortOrder }.toMutableList()
    val idx = list.indexOfFirst { it.id == categoryId }
    val target = idx + delta
    if (idx in list.indices && target in list.indices) {
      val item = list.removeAt(idx)
      list.add(target, item)
      list.forEachIndexed { order, cat ->
        dao.insertCategory(cat.copy(sortOrder = order))
      }
    }
  }

  suspend fun deleteCategory(session: UserSession?, businessId: String, categoryId: String): Result<Unit> = runCatching {
    val s = AuthorizationGuard.requireTenantPermission(session, businessId, TenantPermission.MANAGE_CATEGORIES)
    dao.deleteCategory(categoryId, businessId)
    logAudit(s.email, businessId, "Deleted menu category", categoryId)
  }

  suspend fun addProduct(
    session: UserSession?,
    businessId: String,
    categoryId: String?,
    nameEn: String,
    nameAm: String,
    nameOm: String,
    descEn: String,
    ingredients: String,
    priceEtb: Int,
    sizeOptions: String?,
    dietary: DietaryTag,
    mainImageUri: String?,
    promoVideoUri: String?,
  ): Result<Unit> = runCatching {
    val s = AuthorizationGuard.requireTenantPermission(session, businessId, TenantPermission.CREATE_OR_EDIT_PRODUCTS)
    require(nameEn.trim().isNotEmpty()) { "Product name is required." }
    require(priceEtb > 0) { "Price must be a positive ETB integer." }

    val biz = dao.getBusinessById(businessId) ?: error("Business not found")
    val configs = getEffectiveConfigMap()
    val entitlement = EntitlementEngine.getEffectiveEntitlements(
      plan = enumOrDefault(biz.planName, SubscriptionPlan.STANDARD),
      status = enumOrDefault(biz.subscriptionStatusName, SubscriptionLifecycleStatus.ACTIVE),
      configs = configs,
    )
    val currentItems = dao.getMenuItemsForBusiness(businessId)
    require(EntitlementEngine.checkLimit(entitlement, currentItems.size, 1)) {
      "Plan limit reached (${entitlement.maxProducts} products on ${entitlement.plan.displayName}). Upgrade via Plan & Pay."
    }
    if (!promoVideoUri.isNullOrBlank()) {
      require(EntitlementEngine.hasFeature(entitlement, EntitlementFeature.VIDEO_PRODUCT_MEDIA)) {
        "Promo videos require PREMIUM or higher."
      }
      val videoCount = currentItems.count { !it.promoVideoUri.isNullOrBlank() }
      require(videoCount + 1 <= entitlement.maxVideos) {
        "Video quota reached (${entitlement.maxVideos} max)."
      }
    }

    val categories = dao.getCategoriesForBusiness(businessId)
    val chosenCategory = categories.find { it.id == categoryId } ?: categories.firstOrNull()
    val catId = chosenCategory?.id ?: "cat_default"
    val catEn = chosenCategory?.nameEn ?: "Menu"
    val catAm = chosenCategory?.nameAm ?: "ሜኑ"
    val catOm = chosenCategory?.nameOm ?: "Meenuu"

    val cleanEn = nameEn.trim()
    val cleanDesc = descEn.trim().ifEmpty { "Freshly prepared for our guests in Jimma." }
    dao.insertMenuItem(
      MenuItemEntity(
        id = "item_${UUID.randomUUID().toString().take(8)}",
        businessId = businessId,
        categoryId = catId,
        categoryNameEn = catEn,
        categoryNameAm = catAm,
        categoryNameOm = catOm,
        nameEn = cleanEn,
        nameAm = nameAm.trim().ifEmpty { cleanEn },
        nameOm = nameOm.trim().ifEmpty { cleanEn },
        descEn = cleanDesc,
        descAm = cleanDesc,
        descOm = cleanDesc,
        ingredients = ingredients.trim().ifEmpty { "Fresh local ingredients" },
        priceEtb = priceEtb,
        sizeOptions = sizeOptions?.trim()?.takeIf { it.isNotEmpty() },
        dietaryName = dietary.name,
        mainImageUri = mainImageUri,
        galleryUrisCsv = "",
        promoVideoUri = promoVideoUri,
        isAvailable = true,
        viewsBaseline7d = 0,
      )
    )
    logAudit(s.email, businessId, "Added product ($cleanEn · ETB $priceEtb)", cleanEn)
  }

  suspend fun toggleItemAvailability(session: UserSession?, businessId: String, itemId: String): Result<Unit> = runCatching {
    val s = AuthorizationGuard.requireTenantPermission(session, businessId, TenantPermission.TOGGLE_AVAILABILITY)
    val item = dao.getMenuItemById(itemId, businessId) ?: throw AuthorizationException("Item does not belong to this business")
    dao.updateMenuItemAvailability(itemId, businessId, !item.isAvailable)
    logAudit(s.email, businessId, "Toggled availability -> ${!item.isAvailable}", item.nameEn)
  }

  suspend fun deleteProduct(session: UserSession?, businessId: String, itemId: String): Result<Unit> = runCatching {
    val s = AuthorizationGuard.requireTenantPermission(session, businessId, TenantPermission.DELETE_PRODUCTS)
    dao.deleteMenuItem(itemId, businessId)
    logAudit(s.email, businessId, "Deleted product", itemId)
  }

  // -------------------- Staff Invites & Revocation --------------------

  suspend fun inviteStaff(
    session: UserSession?,
    businessId: String,
    email: String,
    fullName: String,
    role: MemberRole,
  ): Result<Unit> = runCatching {
    val s = AuthorizationGuard.requireTenantPermission(session, businessId, TenantPermission.INVITE_OR_REVOKE_STAFF)
    val cleanEmail = email.trim().lowercase()
    require(Formatters.isValidEmail(cleanEmail)) { "Enter a valid staff email address." }
    require(role == MemberRole.MENU_EDITOR || role == MemberRole.MANAGER) { "Only MENU_EDITOR or MANAGER roles can be invited." }

    val existingUser = dao.getUserByEmail(cleanEmail)
    val existingMembership = dao.getMembershipsForBusiness(businessId).find { it.userEmail.equals(cleanEmail, ignoreCase = true) }
    val membershipId = existingMembership?.id ?: "mem_${UUID.randomUUID().toString().take(8)}"

    dao.insertMembership(
      MembershipEntity(
        id = membershipId,
        businessId = businessId,
        userId = existingUser?.id,
        userEmail = cleanEmail,
        fullName = fullName.trim().ifEmpty { existingUser?.fullName ?: cleanEmail.substringBefore("@") },
        roleName = role.name,
        status = "PENDING",
        createdAtMillis = System.currentTimeMillis(),
      )
    )
    logAudit(s.email, businessId, "Invited staff as ${role.name}", cleanEmail)
  }

  suspend fun revokeStaffMembership(session: UserSession?, businessId: String, membershipId: String): Result<Unit> = runCatching {
    val s = AuthorizationGuard.requireTenantPermission(session, businessId, TenantPermission.INVITE_OR_REVOKE_STAFF)
    val membership = dao.getMembershipById(membershipId) ?: error("Membership not found")
    if (membership.businessId != businessId) throw AuthorizationException("Cannot revoke staff from another business")
    require(membership.roleName != MemberRole.OWNER.name) { "Cannot revoke the primary owner." }

    dao.updateMembershipStatus(membershipId, "REVOKED", MemberRole.REVOKED.name, membership.userId)
    if (membership.userId != null) {
      dao.revokeSessionsForUserBusiness(membership.userId, businessId)
    }
    logAudit(s.email, businessId, "Revoked staff access immediately", membership.userEmail)
  }

  suspend fun claimPendingInvitation(session: UserSession?, membershipId: String): Result<UserSession> = runCatching {
    val s = AuthorizationGuard.requireAuthenticated(session)
    val membership = dao.getMembershipById(membershipId) ?: error("Invitation not found")
    if (!membership.userEmail.equals(s.email, ignoreCase = true)) {
      throw AuthorizationException("Invitation belongs to another email address")
    }
    require(membership.status == "PENDING") { "Invitation is no longer pending (status=${membership.status})." }

    val restoredRole = enumOrDefault(membership.roleName, MemberRole.MENU_EDITOR)
    dao.updateMembershipStatus(membershipId, "ACTIVE", restoredRole.name, s.userId)
    dao.updateSessionWorkspace(s.sessionId, membership.businessId, restoredRole.name)
    logAudit(s.email, membership.businessId, "Accepted staff invitation (${restoredRole.name})", s.email)
    val orgId = dao.getBusinessById(membership.businessId)?.organizationId
    s.copy(activeBusinessId = membership.businessId, activeRole = restoredRole, activeOrganizationId = orgId)
  }

  // -------------------- Manual Bank Transfer Subscriptions --------------------

  suspend fun submitBankTransfer(
    session: UserSession?,
    businessId: String,
    requestedPlan: SubscriptionPlan,
    bankName: String,
    referenceCode: String,
    amountEtb: String,
    receiptImageUri: String?,
  ): Result<PaymentReviewItem> = runCatching {
    val s = AuthorizationGuard.requireTenantPermission(session, businessId, TenantPermission.SUBMIT_SUBSCRIPTION_PAYMENT)
    val cleanRef = referenceCode.trim().uppercase()
    require(cleanRef.length >= 4) { "Enter a valid bank transaction reference." }
    require(bankName.trim().isNotEmpty()) { "Select or enter bank name." }

    val biz = dao.getBusinessById(businessId) ?: error("Business not found")
    val duplicateCount = dao.countPaymentByReference(cleanRef)
    val hasDuplicate = duplicateCount > 0
    val now = System.currentTimeMillis()
    val entity = PaymentSubmissionEntity(
      id = "pay_${UUID.randomUUID().toString().take(8)}",
      businessId = businessId,
      businessName = biz.name,
      submittedByUserId = s.userId,
      requestedPlanName = requestedPlan.name,
      referenceCode = cleanRef,
      amountEtb = amountEtb.trim().ifEmpty { "Configurable pilot fee" },
      bankName = bankName.trim(),
      receiptImageUri = receiptImageUri,
      submittedAtMillis = now,
      hasDuplicateWarning = hasDuplicate,
      status = "PENDING_REVIEW",
      rejectionReason = null,
      reviewedByUserId = null,
      reviewedByEmail = null,
    )
    dao.insertPaymentSubmission(entity)
    logAudit(s.email, businessId, "Submitted manual bank transfer ($cleanRef) — plan remains ${biz.planName} until human review", cleanRef)
    PaymentReviewItem(
      id = entity.id,
      businessId = entity.businessId,
      businessName = entity.businessName,
      requestedPlan = requestedPlan,
      referenceCode = entity.referenceCode,
      amountEtb = entity.amountEtb,
      bankName = entity.bankName,
      receiptImageUri = entity.receiptImageUri,
      submittedAtMillis = entity.submittedAtMillis,
      hasDuplicateWarning = entity.hasDuplicateWarning,
      status = entity.status,
    )
  }

  // -------------------- Organization & Branch Hierarchy --------------------

  suspend fun createBranch(
    session: UserSession?,
    organizationId: String,
    businessId: String,
    branchName: String,
    branchCode: String,
    address: String,
  ): Result<Unit> = runCatching {
    val s = AuthorizationGuard.requireTenantPermission(session, businessId, TenantPermission.MANAGE_ORGANIZATION)
    require(branchName.trim().isNotEmpty()) { "Branch name is required." }
    val biz = dao.getBusinessById(businessId) ?: error("Business not found")
    if (biz.organizationId != organizationId) {
      throw AuthorizationException("Business $businessId does not belong to organization $organizationId")
    }
    val entitlement = EntitlementEngine.getEffectiveEntitlements(
      enumOrDefault(biz.planName, SubscriptionPlan.STANDARD),
      enumOrDefault(biz.subscriptionStatusName, SubscriptionLifecycleStatus.ACTIVE),
      getEffectiveConfigMap(),
    )
    val existingBranches = dao.getBranchesForOrg(organizationId)
    require(existingBranches.size + 1 <= entitlement.maxBranches) {
      "Branch limit reached (${entitlement.maxBranches} max on ${entitlement.plan.displayName})."
    }
    dao.insertBranch(
      BranchEntity(
        id = "br_${UUID.randomUUID().toString().take(8)}",
        organizationId = organizationId,
        businessId = businessId,
        name = branchName.trim(),
        code = branchCode.trim().ifEmpty { "BR-NEW" }.uppercase(),
        address = address.trim().ifEmpty { biz.address },
        departmentCount = 1,
      )
    )
    logAudit(s.email, businessId, "Added organization branch", branchName.trim())
  }

  // -------------------- Platform Admin Actions --------------------

  suspend fun approvePayment(session: UserSession?, paymentId: String): Result<Unit> = runCatching {
    val admin = AuthorizationGuard.requirePlatformAdmin(session)
    val payment = dao.getPaymentById(paymentId) ?: error("Payment submission not found")
    require(payment.status == "PENDING_REVIEW") { "Payment has already been reviewed (${payment.status})." }
    if (!AuthorizationGuard.canApprovePayment(admin, payment.submittedByUserId)) {
      throw AuthorizationException("Admins cannot self-approve their own payment submission")
    }
    dao.updatePaymentDecision(paymentId, "APPROVED", null, admin.userId, admin.email)
    dao.updateBusinessPlan(payment.businessId, payment.requestedPlanName, SubscriptionLifecycleStatus.ACTIVE.name)
    logAudit(admin.email, payment.businessId, "Approved manual bank payment -> ${payment.requestedPlanName}", "${payment.businessName} (${payment.referenceCode})")
  }

  suspend fun rejectPayment(session: UserSession?, paymentId: String, reason: String): Result<Unit> = runCatching {
    val admin = AuthorizationGuard.requirePlatformAdmin(session)
    val payment = dao.getPaymentById(paymentId) ?: error("Payment submission not found")
    require(payment.status == "PENDING_REVIEW") { "Payment has already been reviewed (${payment.status})." }
    val cleanReason = reason.trim().ifEmpty { "Reference mismatch" }
    dao.updatePaymentDecision(paymentId, "REJECTED", cleanReason, admin.userId, admin.email)
    logAudit(admin.email, payment.businessId, "Rejected manual bank payment: $cleanReason", "${payment.businessName} (${payment.referenceCode})")
  }

  suspend fun updateStandardPlanDraft(session: UserSession?, newLimit: Int): Result<Unit> = runCatching {
    val admin = AuthorizationGuard.requirePlatformAdmin(session)
    require(newLimit in 5..100) { "Standard product draft limit must be between 5 and 100." }
    dao.updatePlanMaxProducts(SubscriptionPlan.STANDARD.name, newLimit, pendingApproval = true)
    logAudit(admin.email, null, "Updated STANDARD plan product limit draft to $newLimit", "PlanConfig:STANDARD")
  }

  suspend fun requestSupportAccess(
    session: UserSession?,
    businessId: String,
    reason: String,
    durationMinutes: Int,
  ): Result<SupportAccessGrant> = runCatching {
    val admin = AuthorizationGuard.requirePlatformAdmin(session)
    require(reason.trim().length >= 5) { "Support ticket reason is mandatory." }
    val biz = dao.getBusinessById(businessId) ?: error("Business not found")
    val now = System.currentTimeMillis()
    val grant = SupportGrantEntity(
      id = "sup_${UUID.randomUUID().toString().take(8)}",
      businessId = businessId,
      businessName = biz.name,
      requesterUserId = admin.userId,
      requesterEmail = admin.email,
      approverUserId = null,
      approverEmail = null,
      reason = reason.trim(),
      status = "PENDING_APPROVAL",
      durationMinutes = durationMinutes.coerceIn(5, 60),
      expiresAtMillis = now + durationMinutes.coerceIn(5, 60) * 60_000L,
    )
    dao.insertSupportGrant(grant)
    logAudit(admin.email, businessId, "Requested support access (${grant.durationMinutes}m, awaiting distinct approver)", biz.name)
    SupportAccessGrant(
      id = grant.id,
      businessId = grant.businessId,
      businessName = grant.businessName,
      requesterUserId = grant.requesterUserId,
      requesterEmail = grant.requesterEmail,
      approverUserId = null,
      approverEmail = null,
      reason = grant.reason,
      status = grant.status,
      durationMinutes = grant.durationMinutes,
      expiresAtMillis = grant.expiresAtMillis,
    )
  }

  suspend fun approveSupportAccess(session: UserSession?, grantId: String): Result<SupportAccessGrant> = runCatching {
    val approver = AuthorizationGuard.requirePlatformAdmin(session)
    val grant = dao.getSupportGrantById(grantId) ?: error("Support grant not found")
    require(grant.status == "PENDING_APPROVAL") { "Support grant is no longer pending (${grant.status})." }
    if (grant.requesterUserId == approver.userId) {
      throw AuthorizationException("Dual-control violation: a different platform admin must approve this grant.")
    }
    val now = System.currentTimeMillis()
    val expiresAt = now + grant.durationMinutes * 60_000L
    dao.updateSupportGrantApproval(grantId, "ACTIVE", approver.userId, approver.email, expiresAt)
    logAudit(approver.email, grant.businessId, "Dual-approved ${grant.durationMinutes}m read-only support access for ${grant.requesterEmail}", grant.businessName)
    SupportAccessGrant(
      id = grant.id,
      businessId = grant.businessId,
      businessName = grant.businessName,
      requesterUserId = grant.requesterUserId,
      requesterEmail = grant.requesterEmail,
      approverUserId = approver.userId,
      approverEmail = approver.email,
      reason = grant.reason,
      status = "ACTIVE",
      durationMinutes = grant.durationMinutes,
      expiresAtMillis = expiresAt,
    )
  }

  suspend fun readTenantPrivateSnapshotWithGrant(session: UserSession?, businessId: String, grantId: String): Result<BusinessProfile> = runCatching {
    val g = dao.getSupportGrantById(grantId)?.let {
      SupportAccessGrant(
        id = it.id,
        businessId = it.businessId,
        businessName = it.businessName,
        requesterUserId = it.requesterUserId,
        requesterEmail = it.requesterEmail,
        approverUserId = it.approverUserId,
        approverEmail = it.approverEmail,
        reason = it.reason,
        status = it.status,
        durationMinutes = it.durationMinutes,
        expiresAtMillis = it.expiresAtMillis,
      )
    }
    AuthorizationGuard.requireDualApprovedSupportGrant(session, businessId, g)
    val biz = dao.getBusinessById(businessId) ?: error("Business not found")
    val items = dao.getMenuItemsForBusiness(businessId).map { it.toDomain() }
    logAudit(session!!.email, businessId, "Viewed scoped read-only tenant snapshot under support grant $grantId", biz.name)
    BusinessProfile(
      id = biz.id,
      slug = biz.slug,
      organizationId = biz.organizationId,
      ownerUserId = biz.ownerUserId,
      name = biz.name,
      category = LocalizedText(biz.categoryEn, biz.categoryAm, biz.categoryOm),
      tagline = LocalizedText(biz.taglineEn, biz.taglineAm, biz.taglineOm),
      isOpen = biz.isOpen,
      hours = biz.hours,
      address = biz.address,
      phone = biz.phone,
      plan = enumOrDefault(biz.planName, SubscriptionPlan.STANDARD),
      qrScansTotal = biz.qrScansBaselineTotal,
      qrScans7d = biz.qrScansBaseline7d,
      qrScans30d = biz.qrScansBaseline30d,
      coverInitials = biz.coverInitials,
      accentHex = biz.accentHex,
      items = items,
      isDemo = biz.isDemo,
    )
  }

  suspend fun endSupportAccess(session: UserSession?, grantId: String, expiredAutomatically: Boolean = false): Result<Unit> = runCatching {
    val grant = dao.getSupportGrantById(grantId) ?: return@runCatching
    val status = if (expiredAutomatically) "EXPIRED" else "REVOKED"
    dao.updateSupportGrantStatus(grantId, status)
    val actor = session?.email ?: "system.timer@amal.et"
    logAudit(actor, grant.businessId, "Support access ended ($status)", grant.businessName)
  }

  suspend fun submitPublicInquiry(name: String, email: String, message: String): Result<Unit> = runCatching {
    require(name.trim().isNotEmpty()) { "Name is required." }
    require(Formatters.isValidEmail(email.trim())) { "Enter a valid email address." }
    require(message.trim().length >= 5) { "Please enter your inquiry message." }
    dao.insertSupportInquiry(
      SupportInquiryEntity(
        id = "inq_${UUID.randomUUID().toString().take(8)}",
        name = name.trim(),
        email = email.trim().lowercase(),
        message = message.trim(),
        createdAtMillis = System.currentTimeMillis(),
      )
    )
    logAudit(email.trim().lowercase(), null, "Submitted public contact inquiry", "Support Desk")
  }

  // -------------------- Helpers --------------------

  private suspend fun createSessionForUser(
    user: UserEntity,
    businessId: String?,
    role: MemberRole,
    orgId: String?,
  ): UserSession {
    val rawToken = PasswordHasher.generateToken()
    val now = System.currentTimeMillis()
    val expires = now + sessionDurationMillis
    val sessionId = "ses_${UUID.randomUUID().toString().take(8)}"
    dao.insertSession(
      SessionEntity(
        sessionId = sessionId,
        tokenHash = PasswordHasher.sha256Hex(rawToken),
        userId = user.id,
        activeBusinessId = businessId,
        activeRoleName = role.name,
        activeOrganizationId = orgId,
        expiresAtMillis = expires,
      )
    )
    prefs?.setSessionToken(rawToken)
    return UserSession(
      sessionId = sessionId,
      userId = user.id,
      email = user.email,
      fullName = user.fullName,
      isPlatformAdmin = user.isPlatformAdmin,
      isDemoAccount = user.isDemoAccount,
      activeBusinessId = businessId,
      activeRole = role,
      activeOrganizationId = orgId,
      expiresAtMillis = expires,
    )
  }

  private suspend fun getEffectiveConfigMap(): Map<SubscriptionPlan, PlanEntitlement> {
    val map = EntitlementEngine.defaultConfigs.toMutableMap()
    SubscriptionPlan.entries.forEach { plan ->
      val row = dao.getPlanConfig(plan.name)
      if (row != null) {
        val base = map.getValue(plan)
        map[plan] = base.copy(
          maxProducts = row.maxProducts,
          maxBranches = row.maxBranches,
          maxVideos = row.maxVideos,
          monthlyPriceEtb = row.monthlyPriceEtb,
        )
      }
    }
    return map
  }

  private suspend fun logAudit(actorEmail: String, businessId: String?, action: String, target: String) {
    dao.insertAuditLog(
      AuditLogEntity(
        id = "aud_${UUID.randomUUID().toString().take(8)}",
        actorEmail = actorEmail,
        businessId = businessId,
        action = action,
        target = target,
        timestampMillis = System.currentTimeMillis(),
        sourceIp = "android-local",
      )
    )
  }

  private fun MenuItemEntity.toDomain(): MenuItem = MenuItem(
    id = id,
    businessId = businessId,
    categoryId = categoryId,
    categoryName = LocalizedText(categoryNameEn, categoryNameAm, categoryNameOm),
    name = LocalizedText(nameEn, nameAm, nameOm),
    description = LocalizedText(descEn, descAm, descOm),
    ingredients = ingredients,
    priceEtb = priceEtb,
    sizeOptions = sizeOptions,
    dietary = enumOrDefault(dietaryName, DietaryTag.NONE),
    mainImageUri = mainImageUri,
    galleryImageUris = if (galleryUrisCsv.isBlank()) emptyList() else galleryUrisCsv.split("|"),
    promoVideoUri = promoVideoUri,
    isAvailable = isAvailable,
    viewsLast7Days = viewsBaseline7d,
  )

  private fun MenuItemEntity.toPublicDto(): PublicMenuItemDto = PublicMenuItemDto(
    id = id,
    categoryId = categoryId,
    categoryName = LocalizedText(categoryNameEn, categoryNameAm, categoryNameOm),
    name = LocalizedText(nameEn, nameAm, nameOm),
    description = LocalizedText(descEn, descAm, descOm),
    ingredients = ingredients,
    priceEtb = priceEtb,
    sizeOptions = sizeOptions,
    dietary = enumOrDefault(dietaryName, DietaryTag.NONE),
    mainImageUri = mainImageUri,
    galleryImageUris = if (galleryUrisCsv.isBlank()) emptyList() else galleryUrisCsv.split("|"),
    promoVideoUri = promoVideoUri,
    isAvailable = isAvailable,
  )

  private inline fun <reified T : Enum<T>> enumOrDefault(value: String, fallback: T): T =
    enumValues<T>().firstOrNull { it.name == value } ?: fallback
}
