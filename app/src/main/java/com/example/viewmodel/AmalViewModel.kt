package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AmalPreferences
import com.example.data.repository.AmalRepository
import com.example.data.security.EntitlementEngine
import com.example.model.AdminTenantMetadata
import com.example.model.AppLanguage
import com.example.model.AuditEntry
import com.example.model.BlueprintSection
import com.example.model.BusinessProfile
import com.example.model.DietaryTag
import com.example.model.ExperienceArea
import com.example.model.LocalizedText
import com.example.model.MemberRole
import com.example.model.OrganizationSummary
import com.example.model.PaymentReviewItem
import com.example.model.PlanEntitlement
import com.example.model.PublicStorefrontDto
import com.example.model.StaffMemberRecord
import com.example.model.SubscriptionPlan
import com.example.model.SupportAccessGrant
import com.example.model.UiStateMode
import com.example.model.UserSession
import com.example.ui.screens.AmalAiHubTab
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AmalUiState(
  val isInitializing: Boolean = true,
  val showOnboarding: Boolean = false,
  val showNotifications: Boolean = false,
  val showSettings: Boolean = false,
  val showAiHub: Boolean = false,
  val aiHubInitialTab: AmalAiHubTab = AmalAiHubTab.CHAT,
  val aiHubFocusBusinessId: String? = null,
  val notificationsEnabled: Boolean = true,
  val currentExperience: ExperienceArea = ExperienceArea.PUBLIC,
  val showAuthGate: Boolean = false,
  val postAuthTarget: ExperienceArea? = null,
  val activeBlueprint: BlueprintSection? = null,
  val language: AppLanguage = AppLanguage.EN,
  val reducedDataMode: Boolean = false,
  val uiStateMode: UiStateMode = UiStateMode.NORMAL,
  val session: UserSession? = null,
  val authError: String? = null,
  val generatedResetToken: String? = null,
  val publicStorefronts: List<PublicStorefrontDto> = emptyList(),
  val allBusinesses: List<BusinessProfile> = emptyList(),
  val selectedCustomerBusinessId: String? = null,
  val favoriteItemIds: Set<String> = emptySet(),
  val staffMembers: List<StaffMemberRecord> = emptyList(),
  val organizations: List<OrganizationSummary> = emptyList(),
  val adminTenants: List<AdminTenantMetadata> = emptyList(),
  val paymentQueue: List<PaymentReviewItem> = emptyList(),
  val planEntitlements: Map<SubscriptionPlan, PlanEntitlement> = EntitlementEngine.defaultConfigs,
  val supportGrants: List<SupportAccessGrant> = emptyList(),
  val inspectedSupportSnapshot: BusinessProfile? = null,
  val auditLog: List<AuditEntry> = emptyList(),
  val languageSplit: Triple<Int, Int, Int> = Triple(2, 1, 1),
  val nowMillis: Long = System.currentTimeMillis(),
  val toastMessage: String? = null,
) {
  val activeWorkspaceBusiness: BusinessProfile?
    get() = session?.activeBusinessId?.let { bid -> allBusinesses.find { it.id == bid } }

  val effectiveUiStateMode: UiStateMode
    get() = if (reducedDataMode && uiStateMode == UiStateMode.NORMAL) UiStateMode.SLOW_NETWORK else uiStateMode
}

class AmalViewModel(
  private val repository: AmalRepository,
  private val prefs: AmalPreferences,
) : ViewModel() {

  private val _uiState = MutableStateFlow(AmalUiState())
  val uiState: StateFlow<AmalUiState> = _uiState.asStateFlow()

  private var guestVisitorId: String = "guest_local"
  private var favoritesJob: Job? = null

  init {
    viewModelScope.launch {
      repository.seedIfEmpty()
      guestVisitorId = prefs.getOrCreateGuestVisitorId()
      val restored = repository.restoreSession()
      val onboarded = prefs.getHasCompletedOnboarding()
      val isDeepLinked = _uiState.value.selectedCustomerBusinessId != null
      _uiState.update {
        it.copy(
          session = restored,
          showOnboarding = !onboarded && !isDeepLinked,
          isInitializing = false,
        )
      }
      observeFavoritesForCurrentActor(restored?.userId ?: guestVisitorId)
    }

    viewModelScope.launch {
      prefs.languageFlow.collect { lang -> _uiState.update { it.copy(language = lang) } }
    }
    viewModelScope.launch {
      prefs.reducedDataFlow.collect { reduced -> _uiState.update { it.copy(reducedDataMode = reduced) } }
    }
    viewModelScope.launch {
      prefs.notificationsEnabledFlow.collect { enabled -> _uiState.update { it.copy(notificationsEnabled = enabled) } }
    }
    viewModelScope.launch {
      repository.observePublicStorefronts().collect { list -> _uiState.update { it.copy(publicStorefronts = list) } }
    }
    viewModelScope.launch {
      repository.observeAllBusinessProfiles().collect { list -> _uiState.update { it.copy(allBusinesses = list) } }
    }
    viewModelScope.launch {
      repository.observeStaffMembers().collect { list -> _uiState.update { it.copy(staffMembers = list) } }
    }
    viewModelScope.launch {
      repository.observeOrganizations().collect { list -> _uiState.update { it.copy(organizations = list) } }
    }
    viewModelScope.launch {
      repository.observeAdminMetadata().collect { list -> _uiState.update { it.copy(adminTenants = list) } }
    }
    viewModelScope.launch {
      repository.observePaymentQueue().collect { list -> _uiState.update { it.copy(paymentQueue = list) } }
    }
    viewModelScope.launch {
      repository.observePlanEntitlements().collect { map -> _uiState.update { it.copy(planEntitlements = map) } }
    }
    viewModelScope.launch {
      repository.observeSupportGrants().collect { list -> _uiState.update { it.copy(supportGrants = list) } }
    }
    viewModelScope.launch {
      repository.observeAuditLogs().collect { list -> _uiState.update { it.copy(auditLog = list) } }
    }
    viewModelScope.launch {
      repository.observeScanLanguageSplit().collect { split -> _uiState.update { it.copy(languageSplit = split) } }
    }

    // Only ticks when an active dual-approved support grant exists
    viewModelScope.launch {
      while (true) {
        delay(1000L)
        val activeGrants = _uiState.value.supportGrants.filter { it.status == "ACTIVE" }
        if (activeGrants.isNotEmpty()) {
          val now = System.currentTimeMillis()
          _uiState.update { it.copy(nowMillis = now) }
          activeGrants.filter { it.expiresAtMillis <= now }.forEach { expired ->
            repository.endSupportAccess(null, expired.id, expiredAutomatically = true)
            _uiState.update {
              if (it.inspectedSupportSnapshot?.id == expired.businessId) {
                it.copy(inspectedSupportSnapshot = null, toastMessage = "Support access expired automatically")
              } else {
                it
              }
            }
          }
        }
      }
    }
  }

  private fun observeFavoritesForCurrentActor(actorId: String) {
    favoritesJob?.cancel()
    favoritesJob = viewModelScope.launch {
      repository.observeFavoriteItemIds(actorId).collect { favs ->
        _uiState.update { it.copy(favoriteItemIds = favs) }
      }
    }
  }

  // -------------------- Navigation & Auth Gate --------------------

  fun selectExperience(area: ExperienceArea) {
    val session = _uiState.value.session
    val needsAuth = area != ExperienceArea.PUBLIC && area != ExperienceArea.CUSTOMER
    if (needsAuth && session == null) {
      _uiState.update {
        it.copy(
          showAuthGate = true,
          postAuthTarget = area,
          activeBlueprint = null,
          showNotifications = false,
          showSettings = false,
          showAiHub = false,
          authError = null,
        )
      }
    } else {
      _uiState.update {
        it.copy(
          currentExperience = area,
          showAuthGate = false,
          activeBlueprint = null,
          showNotifications = false,
          showSettings = false,
          showAiHub = false,
        )
      }
    }
  }

  fun completeOnboarding(openAuthAfter: Boolean = false) {
    viewModelScope.launch { prefs.setHasCompletedOnboarding(true) }
    _uiState.update {
      it.copy(
        showOnboarding = false,
        showAuthGate = openAuthAfter,
        postAuthTarget = if (openAuthAfter) ExperienceArea.BUSINESS else null,
      )
    }
  }

  fun replayOnboarding() {
    _uiState.update {
      it.copy(
        showOnboarding = true,
        showSettings = false,
        showNotifications = false,
        showAiHub = false,
        activeBlueprint = null,
      )
    }
  }

  fun openNotifications() {
    _uiState.update { it.copy(showNotifications = true, showSettings = false, showAiHub = false, activeBlueprint = null) }
  }

  fun closeNotifications() {
    _uiState.update { it.copy(showNotifications = false) }
  }

  fun openSettings() {
    _uiState.update { it.copy(showSettings = true, showNotifications = false, showAiHub = false, activeBlueprint = null) }
  }

  fun closeSettings() {
    _uiState.update { it.copy(showSettings = false) }
  }

  fun openAiHub(tab: AmalAiHubTab = AmalAiHubTab.CHAT, focusBusinessId: String? = null) {
    _uiState.update {
      it.copy(
        showAiHub = true,
        aiHubInitialTab = tab,
        aiHubFocusBusinessId = focusBusinessId,
        showNotifications = false,
        showSettings = false,
        activeBlueprint = null,
      )
    }
  }

  fun closeAiHub() {
    _uiState.update { it.copy(showAiHub = false, aiHubFocusBusinessId = null) }
  }

  fun setNotificationsEnabled(enabled: Boolean) {
    _uiState.update { it.copy(notificationsEnabled = enabled) }
    viewModelScope.launch { prefs.setNotificationsEnabled(enabled) }
  }

  fun openAuth(targetAfterLogin: ExperienceArea? = null) {
    _uiState.update {
      it.copy(
        showAuthGate = true,
        postAuthTarget = targetAfterLogin,
        activeBlueprint = null,
        showNotifications = false,
        showSettings = false,
        showAiHub = false,
        showOnboarding = false,
        authError = null,
      )
    }
  }

  fun closeAuth() {
    _uiState.update { it.copy(showAuthGate = false, postAuthTarget = null, authError = null, generatedResetToken = null) }
  }

  fun openBlueprint(section: BlueprintSection) {
    _uiState.update { it.copy(activeBlueprint = section, showNotifications = false, showSettings = false, showAiHub = false) }
  }

  fun closeBlueprint() {
    _uiState.update { it.copy(activeBlueprint = null) }
  }

  fun setLanguage(lang: AppLanguage) {
    _uiState.update { it.copy(language = lang) }
    viewModelScope.launch { prefs.setLanguage(lang) }
  }

  fun setReducedDataMode(enabled: Boolean) {
    _uiState.update { it.copy(reducedDataMode = enabled) }
    viewModelScope.launch { prefs.setReducedData(enabled) }
  }

  fun setUiStateMode(mode: UiStateMode) {
    _uiState.update { it.copy(uiStateMode = mode) }
  }

  fun openCustomerStorefront(businessId: String?, recordScanSource: String? = null) {
    _uiState.update {
      it.copy(
        currentExperience = ExperienceArea.CUSTOMER,
        showOnboarding = false,
        showAuthGate = false,
        activeBlueprint = null,
        showNotifications = false,
        showSettings = false,
        showAiHub = false,
        selectedCustomerBusinessId = businessId,
      )
    }
    if (businessId != null && recordScanSource != null) {
      viewModelScope.launch {
        repository.recordQrScan(businessId, _uiState.value.language, recordScanSource)
      }
    }
  }

  fun handleDeepLinkSlug(slug: String) {
    viewModelScope.launch {
      repository.seedIfEmpty()
      val match = _uiState.value.publicStorefronts.find { it.slug.equals(slug, ignoreCase = true) || it.id.equals(slug, ignoreCase = true) }
      if (match != null) {
        openCustomerStorefront(match.id, recordScanSource = "DEEP_LINK_QR")
      } else {
        _uiState.update {
          it.copy(
            currentExperience = ExperienceArea.CUSTOMER,
            showOnboarding = false,
            showAiHub = false,
            toastMessage = "Storefront '$slug' not found — showing Jimma directory",
          )
        }
      }
    }
  }

  // -------------------- Authentication Actions --------------------

  fun login(email: String, password: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(authError = null) }
      repository.login(email, password)
        .onSuccess { session ->
          observeFavoritesForCurrentActor(session.userId)
          val destination = resolveDestination(session, _uiState.value.postAuthTarget)
          _uiState.update {
            it.copy(
              session = session,
              showAuthGate = false,
              postAuthTarget = null,
              currentExperience = destination,
              authError = null,
              generatedResetToken = null,
              inspectedSupportSnapshot = null,
              toastMessage = "Signed in as ${session.fullName} (${session.activeRole.title.en})",
            )
          }
        }
        .onFailure { err ->
          _uiState.update { it.copy(authError = err.message ?: "Authentication failed") }
        }
    }
  }

  fun register(
    email: String,
    password: String,
    fullName: String,
    createNewBusiness: Boolean,
    businessName: String?,
    category: LocalizedText,
    cityAddress: String,
    phone: String,
  ) {
    viewModelScope.launch {
      _uiState.update { it.copy(authError = null) }
      repository.registerUser(email, password, fullName, createNewBusiness, businessName, category, cityAddress, phone)
        .onSuccess { session ->
          observeFavoritesForCurrentActor(session.userId)
          val destination = if (createNewBusiness) ExperienceArea.BUSINESS else (_uiState.value.postAuthTarget ?: ExperienceArea.EMPLOYEE)
          _uiState.update {
            it.copy(
              session = session,
              showAuthGate = false,
              postAuthTarget = null,
              currentExperience = destination,
              authError = null,
              generatedResetToken = null,
              inspectedSupportSnapshot = null,
              toastMessage = if (createNewBusiness) "Isolated storefront created on STANDARD plan" else "Account created",
            )
          }
        }
        .onFailure { err ->
          _uiState.update { it.copy(authError = err.message ?: "Registration failed") }
        }
    }
  }

  fun requestPasswordReset(email: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(authError = null, generatedResetToken = null) }
      repository.requestPasswordReset(email)
        .onSuccess { token ->
          _uiState.update { it.copy(generatedResetToken = token, toastMessage = "Local reset code generated (valid 15m)") }
        }
        .onFailure { err ->
          _uiState.update { it.copy(authError = err.message ?: "Reset request failed") }
        }
    }
  }

  fun completePasswordReset(email: String, token: String, newPassword: String) {
    viewModelScope.launch {
      repository.completePasswordReset(email, token, newPassword)
        .onSuccess {
          _uiState.update { it.copy(generatedResetToken = null, authError = null, toastMessage = "Password updated — you may sign in now") }
        }
        .onFailure { err ->
          _uiState.update { it.copy(authError = err.message ?: "Could not reset password") }
        }
    }
  }

  fun logout() {
    viewModelScope.launch {
      repository.logout()
      observeFavoritesForCurrentActor(guestVisitorId)
      _uiState.update {
        it.copy(
          session = null,
          currentExperience = ExperienceArea.PUBLIC,
          showAuthGate = false,
          inspectedSupportSnapshot = null,
          toastMessage = "Signed out securely",
        )
      }
    }
  }

  // -------------------- Customer Actions --------------------

  fun recordQrScan(businessId: String, source: String = "QR") {
    viewModelScope.launch {
      repository.recordQrScan(businessId, _uiState.value.language, source)
    }
  }

  fun toggleFavorite(businessId: String, itemId: String) {
    val actorId = _uiState.value.session?.userId ?: guestVisitorId
    viewModelScope.launch {
      val added = repository.toggleFavorite(businessId, itemId, actorId)
      showToast(if (added) "Saved to Favorites" else "Removed from Favorites")
    }
  }

  // -------------------- Business Workspace Mutations --------------------

  fun updateBusinessProfile(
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
  ) {
    viewModelScope.launch {
      repository.updateBusinessProfile(
        _uiState.value.session, businessId, name, taglineEn, taglineAm, taglineOm,
        hours, address, phone, whatsapp, telegram, isOpen, coverImageUri,
        directTelebirr, directCbeBirr, directCbeAccount,
      ).onSuccess { showToast("Storefront profile saved") }
        .onFailure { showToast(it.message ?: "Permission denied") }
    }
  }

  fun addCategory(businessId: String, nameEn: String, nameAm: String, nameOm: String) {
    viewModelScope.launch {
      repository.addCategory(_uiState.value.session, businessId, nameEn, nameAm, nameOm)
        .onSuccess { showToast("Category added") }
        .onFailure { showToast(it.message ?: "Could not add category") }
    }
  }

  fun moveCategory(businessId: String, categoryId: String, delta: Int) {
    viewModelScope.launch {
      repository.moveCategory(_uiState.value.session, businessId, categoryId, delta)
        .onFailure { showToast(it.message ?: "Permission denied") }
    }
  }

  fun deleteCategory(businessId: String, categoryId: String) {
    viewModelScope.launch {
      repository.deleteCategory(_uiState.value.session, businessId, categoryId)
        .onSuccess { showToast("Category removed") }
        .onFailure { showToast(it.message ?: "Permission denied") }
    }
  }

  fun addProduct(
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
  ) {
    viewModelScope.launch {
      repository.addProduct(
        _uiState.value.session, businessId, categoryId, nameEn, nameAm, nameOm,
        descEn, ingredients, priceEtb, sizeOptions, dietary, mainImageUri, promoVideoUri,
      ).onSuccess { showToast("Added \"$nameEn\" (ETB $priceEtb)") }
        .onFailure { showToast(it.message ?: "Could not add product") }
    }
  }

  fun toggleItemAvailability(businessId: String, itemId: String) {
    viewModelScope.launch {
      repository.toggleItemAvailability(_uiState.value.session, businessId, itemId)
        .onSuccess { showToast("Availability updated") }
        .onFailure { showToast(it.message ?: "Permission denied") }
    }
  }

  fun deleteProduct(businessId: String, itemId: String) {
    viewModelScope.launch {
      repository.deleteProduct(_uiState.value.session, businessId, itemId)
        .onSuccess { showToast("Product deleted") }
        .onFailure { showToast(it.message ?: "Permission denied") }
    }
  }

  fun inviteStaff(businessId: String, email: String, fullName: String, role: MemberRole) {
    viewModelScope.launch {
      repository.inviteStaff(_uiState.value.session, businessId, email, fullName, role)
        .onSuccess { showToast("Invitation created for $email (${role.title.en})") }
        .onFailure { showToast(it.message ?: "Could not invite staff") }
    }
  }

  fun revokeStaff(businessId: String, membershipId: String) {
    viewModelScope.launch {
      repository.revokeStaffMembership(_uiState.value.session, businessId, membershipId)
        .onSuccess { showToast("Staff access revoked immediately") }
        .onFailure { showToast(it.message ?: "Could not revoke staff") }
    }
  }

  fun submitBankTransfer(
    businessId: String,
    requestedPlan: SubscriptionPlan,
    bankName: String,
    referenceCode: String,
    amountEtb: String,
    receiptImageUri: String?,
  ) {
    viewModelScope.launch {
      repository.submitBankTransfer(_uiState.value.session, businessId, requestedPlan, bankName, referenceCode, amountEtb, receiptImageUri)
        .onSuccess {
          val warn = if (it.hasDuplicateWarning) " (Duplicate ref warning flagged)" else ""
          showToast("Receipt submitted for manual review$warn")
        }
        .onFailure { showToast(it.message ?: "Submission failed") }
    }
  }

  // -------------------- Employee & Organization Actions --------------------

  fun claimInvitation(membershipId: String) {
    viewModelScope.launch {
      repository.claimPendingInvitation(_uiState.value.session, membershipId)
        .onSuccess { updatedSession ->
          _uiState.update { it.copy(session = updatedSession, toastMessage = "Joined workspace as ${updatedSession.activeRole.title.en}") }
        }
        .onFailure { showToast(it.message ?: "Could not claim invitation") }
    }
  }

  fun switchWorkspaceBusiness(targetBusinessId: String) {
    val s = _uiState.value.session ?: return
    viewModelScope.launch {
      repository.switchWorkspaceBusiness(s, targetBusinessId)
        .onSuccess { updated -> _uiState.update { it.copy(session = updated, toastMessage = "Switched active tenant") } }
        .onFailure { showToast(it.message ?: "Cannot switch tenant") }
    }
  }

  fun createBranch(organizationId: String, businessId: String, branchName: String, branchCode: String, address: String) {
    viewModelScope.launch {
      repository.createBranch(_uiState.value.session, organizationId, businessId, branchName, branchCode, address)
        .onSuccess { showToast("Branch '$branchName' created") }
        .onFailure { showToast(it.message ?: "Could not create branch") }
    }
  }

  // -------------------- Platform Admin Actions --------------------

  fun approvePayment(paymentId: String) {
    viewModelScope.launch {
      repository.approvePayment(_uiState.value.session, paymentId)
        .onSuccess { showToast("Payment approved & plan activated") }
        .onFailure { showToast(it.message ?: "Approval blocked") }
    }
  }

  fun rejectPayment(paymentId: String, reason: String) {
    viewModelScope.launch {
      repository.rejectPayment(_uiState.value.session, paymentId, reason)
        .onSuccess { showToast("Payment rejected & logged") }
        .onFailure { showToast(it.message ?: "Rejection failed") }
    }
  }

  fun updateStandardLimitDraft(newLimit: Int) {
    viewModelScope.launch {
      repository.updateStandardPlanDraft(_uiState.value.session, newLimit)
        .onSuccess { showToast("Saved STANDARD limit draft ($newLimit items)") }
        .onFailure { showToast(it.message ?: "Admin role required") }
    }
  }

  fun requestSupportAccess(businessId: String, reason: String, durationMinutes: Int) {
    viewModelScope.launch {
      repository.requestSupportAccess(_uiState.value.session, businessId, reason, durationMinutes)
        .onSuccess { showToast("Support request logged — requires second admin approval") }
        .onFailure { showToast(it.message ?: "Support request failed") }
    }
  }

  fun approveSupportAccess(grantId: String) {
    viewModelScope.launch {
      repository.approveSupportAccess(_uiState.value.session, grantId)
        .onSuccess { showToast("Dual-controlled support grant active for ${it.durationMinutes}m") }
        .onFailure { showToast(it.message ?: "Approval blocked") }
    }
  }

  fun readTenantSnapshotWithGrant(businessId: String, grantId: String) {
    viewModelScope.launch {
      repository.readTenantPrivateSnapshotWithGrant(_uiState.value.session, businessId, grantId)
        .onSuccess { snapshot ->
          _uiState.update { it.copy(inspectedSupportSnapshot = snapshot, toastMessage = "Opened scoped read-only snapshot") }
        }
        .onFailure { showToast(it.message ?: "Support grant denied") }
    }
  }

  fun endSupportAccess(grantId: String) {
    viewModelScope.launch {
      repository.endSupportAccess(_uiState.value.session, grantId, expiredAutomatically = false)
        .onSuccess {
          _uiState.update { it.copy(inspectedSupportSnapshot = null, toastMessage = "Support grant closed") }
        }
    }
  }

  fun submitPublicInquiry(name: String, email: String, message: String) {
    viewModelScope.launch {
      repository.submitPublicInquiry(name, email, message)
        .onSuccess { showToast("Inquiry saved — Jimma support desk notified") }
        .onFailure { showToast(it.message ?: "Check inquiry inputs") }
    }
  }

  fun showToast(message: String) {
    _uiState.update { it.copy(toastMessage = message) }
  }

  fun clearToast() {
    _uiState.update { it.copy(toastMessage = null) }
  }

  private fun resolveDestination(session: UserSession, requested: ExperienceArea?): ExperienceArea {
    if (requested != null) return requested
    val hasPendingInvite = _uiState.value.staffMembers.any {
      it.userEmail.equals(session.email, ignoreCase = true) && it.status == "PENDING"
    }
    return when {
      session.isPlatformAdmin -> ExperienceArea.ADMIN
      session.activeRole == MemberRole.ORG_ADMIN -> ExperienceArea.ORGANIZATION
      session.activeRole == MemberRole.OWNER -> ExperienceArea.BUSINESS
      session.activeRole == MemberRole.MANAGER || session.activeRole == MemberRole.MENU_EDITOR || session.activeRole == MemberRole.REVOKED || hasPendingInvite -> ExperienceArea.EMPLOYEE
      else -> ExperienceArea.CUSTOMER
    }
  }

  companion object {
    fun factory(repository: AmalRepository, prefs: AmalPreferences): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
          AmalViewModel(repository, prefs) as T
      }
  }
}
