package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.AppLanguage
import com.example.model.BlueprintSection
import com.example.model.ExperienceArea
import com.example.model.UiStateMode
import com.example.ui.components.AmalLogoMark
import com.example.ui.components.PrototypeTopBar
import com.example.ui.components.StateOverlayWrapper
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BlueprintsScreen
import com.example.ui.screens.BusinessWorkspaceScreen
import com.example.ui.screens.CustomerExperienceScreen
import com.example.ui.screens.EmployeeWorkspaceScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OrganizationWorkspaceScreen
import com.example.ui.screens.PlatformAdminScreen
import com.example.ui.screens.PublicSiteScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WelcomeOnboardingScreen
import com.example.ui.screens.buildNotificationsForState
import com.example.ui.theme.AmalTheme
import com.example.ui.theme.Forest
import com.example.viewmodel.AmalViewModel

class MainActivity : ComponentActivity() {
  private var deepLinkSlugState by mutableStateOf<String?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    extractDeepLinkSlug(intent)?.let { deepLinkSlugState = it }
    setContent {
      val context = LocalContext.current
      val container = remember { AppContainer.getInstance(context) }
      val vm: AmalViewModel = viewModel(
        factory = AmalViewModel.factory(container.repository, container.preferences),
      )
      LaunchedEffect(deepLinkSlugState) {
        val slug = deepLinkSlugState
        if (!slug.isNullOrBlank()) {
          vm.handleDeepLinkSlug(slug)
          deepLinkSlugState = null
        }
      }
      AmalPlatformApp(vm)
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    extractDeepLinkSlug(intent)?.let { deepLinkSlugState = it }
  }

  private fun extractDeepLinkSlug(intent: Intent?): String? {
    val data = intent?.data ?: return null
    val path = data.path ?: return null
    return if (path.startsWith("/m/")) path.removePrefix("/m/").trim('/').takeIf { it.isNotEmpty() } else null
  }
}

@Composable
fun AmalPlatformApp(viewModel: AmalViewModel) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  var showStateDialog by remember { mutableStateOf(false) }
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(state.toastMessage) {
    val msg = state.toastMessage
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearToast()
    }
  }

  val isDarkForest = state.activeBlueprint == null &&
    !state.showAuthGate &&
    !state.showOnboarding &&
    !state.showNotifications &&
    !state.showSettings &&
    state.currentExperience.isDarkForest
  val isAmharic = state.language == AppLanguage.AM
  val notificationBadgeCount = remember(
    state.notificationsEnabled,
    state.session,
    state.staffMembers,
    state.paymentQueue,
    state.supportGrants,
    state.auditLog,
    state.publicStorefronts,
    state.favoriteItemIds,
  ) {
    if (!state.notificationsEnabled) 0 else buildNotificationsForState(state).size
  }

  if (state.activeBlueprint == null &&
    !state.showAuthGate &&
    !state.showOnboarding &&
    !state.showNotifications &&
    !state.showSettings &&
    state.currentExperience == ExperienceArea.CUSTOMER &&
    state.selectedCustomerBusinessId != null
  ) {
    BackHandler { viewModel.openCustomerStorefront(null, null) }
  }

  AmalTheme(darkForestTheme = isDarkForest, isAmharic = isAmharic) {
    when {
      state.isInitializing -> {
        androidx.compose.material3.Surface(
          modifier = Modifier.fillMaxSize(),
          color = Forest,
        ) {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            AmalLogoMark(iconSize = 48.dp, showArabic = true, lightText = true)
          }
        }
      }
      state.showOnboarding -> {
        Scaffold(
          modifier = Modifier.fillMaxSize(),
          contentWindowInsets = WindowInsets.safeDrawing,
          snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { innerPadding ->
          Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            WelcomeOnboardingScreen(
              language = state.language,
              onLanguageChange = { viewModel.setLanguage(it) },
              onFinishOnboarding = { openAuthAfter -> viewModel.completeOnboarding(openAuthAfter) },
            )
          }
        }
      }
      state.activeBlueprint != null -> {
        Scaffold(
          modifier = Modifier.fillMaxSize(),
          contentWindowInsets = WindowInsets.safeDrawing,
          snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { innerPadding ->
          Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            BlueprintsScreen(
              activeSection = state.activeBlueprint!!,
              onSelectSection = { viewModel.openBlueprint(it) },
              onJumpToExperience = { area, bizId ->
                if (bizId != null) viewModel.openCustomerStorefront(bizId, null)
                else viewModel.selectExperience(area)
              },
              onClose = { viewModel.closeBlueprint() },
            )
          }
        }
      }
      state.showAuthGate -> {
        Scaffold(
          modifier = Modifier.fillMaxSize(),
          contentWindowInsets = WindowInsets.safeDrawing,
          snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { innerPadding ->
          Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            AuthScreen(
              language = state.language,
              authError = state.authError,
              generatedResetToken = state.generatedResetToken,
              onSignIn = { email, pwd -> viewModel.login(email, pwd) },
              onSignUp = { email, pwd, name, createBiz, bizName, cat, city, phone ->
                viewModel.register(email, pwd, name, createBiz, bizName, cat, city, phone)
              },
              onRequestReset = { email -> viewModel.requestPasswordReset(email) },
              onCompleteReset = { email, token, newPwd -> viewModel.completePasswordReset(email, token, newPwd) },
              onCancel = { viewModel.closeAuth() },
            )
          }
        }
      }
      state.showNotifications -> {
        Scaffold(
          modifier = Modifier.fillMaxSize(),
          contentWindowInsets = WindowInsets.safeDrawing,
          snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { innerPadding ->
          Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            NotificationsScreen(
              state = state,
              onClose = { viewModel.closeNotifications() },
              onNavigateToExperience = { area -> viewModel.selectExperience(area) },
              onOpenSettings = { viewModel.openSettings() },
            )
          }
        }
      }
      state.showSettings -> {
        Scaffold(
          modifier = Modifier.fillMaxSize(),
          contentWindowInsets = WindowInsets.safeDrawing,
          snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { innerPadding ->
          Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            SettingsScreen(
              state = state,
              onClose = { viewModel.closeSettings() },
              onLanguageChange = { viewModel.setLanguage(it) },
              onToggleReducedData = { viewModel.setReducedDataMode(it) },
              onToggleNotifications = { viewModel.setNotificationsEnabled(it) },
              onOpenAuth = { viewModel.openAuth() },
              onLogout = { viewModel.logout() },
              onOpenStateSimulator = { showStateDialog = true },
              onOpenBlueprints = { viewModel.openBlueprint(BlueprintSection.DIAGRAM) },
              onReplayOnboarding = { viewModel.replayOnboarding() },
            )
          }
        }
      }
      else -> {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
          val useRail = maxWidth >= 680.dp

          Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
              PrototypeTopBar(
                language = state.language,
                uiStateMode = state.effectiveUiStateMode,
                isDarkForest = isDarkForest,
                userEmail = state.session?.email,
                isDemoSession = state.session?.isDemoAccount ?: false,
                unreadNotificationCount = notificationBadgeCount,
                onLanguageChange = { viewModel.setLanguage(it) },
                onOpenNotifications = { viewModel.openNotifications() },
                onOpenSettings = { viewModel.openSettings() },
                onOpenBlueprints = { viewModel.openBlueprint(BlueprintSection.DIAGRAM) },
                onOpenStateSimulator = { showStateDialog = true },
              )
            },
            bottomBar = {
              if (!useRail) {
                NavigationBar(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                  ExperienceArea.entries.forEach { area ->
                    NavigationBarItem(
                      selected = state.currentExperience == area,
                      onClick = { viewModel.selectExperience(area) },
                      icon = { Icon(areaIcon(area), contentDescription = area.title.en) },
                      label = { Text(area.title.get(state.language), maxLines = 1) },
                      modifier = Modifier.testTag("nav_${area.name}"),
                    )
                  }
                }
              }
            },
          ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
              if (useRail) {
                NavigationRail(modifier = Modifier.fillMaxHeight()) {
                  ExperienceArea.entries.forEach { area ->
                    NavigationRailItem(
                      selected = state.currentExperience == area,
                      onClick = { viewModel.selectExperience(area) },
                      icon = { Icon(areaIcon(area), contentDescription = area.title.en) },
                      label = { Text(area.title.get(state.language), maxLines = 1) },
                      modifier = Modifier.testTag("rail_${area.name}"),
                    )
                  }
                }
              }

              Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                StateOverlayWrapper(
                  mode = state.effectiveUiStateMode,
                  language = state.language,
                  onResetToNormal = {
                    viewModel.setUiStateMode(UiStateMode.NORMAL)
                    viewModel.setReducedDataMode(false)
                  },
                  onRequireSignIn = {
                    viewModel.setUiStateMode(UiStateMode.NORMAL)
                    viewModel.openAuth()
                  },
                ) {
                  when (state.currentExperience) {
                    ExperienceArea.PUBLIC -> PublicSiteScreen(
                      language = state.language,
                      planEntitlements = state.planEntitlements,
                      isSignedIn = state.session != null,
                      onOpenAuth = { viewModel.openAuth() },
                      onSeeDemoStorefront = { viewModel.openCustomerStorefront("kebena", "PUBLIC_DEMO") },
                      onSubmitInquiry = { n, e, m -> viewModel.submitPublicInquiry(n, e, m) },
                    )
                    ExperienceArea.CUSTOMER -> CustomerExperienceScreen(
                      storefronts = state.publicStorefronts,
                      selectedBusinessId = state.selectedCustomerBusinessId,
                      favoriteItemIds = state.favoriteItemIds,
                      language = state.language,
                      isReducedDataMode = state.reducedDataMode || state.uiStateMode == UiStateMode.SLOW_NETWORK,
                      session = state.session,
                      onSelectBusiness = { id, src -> viewModel.openCustomerStorefront(id, src) },
                      onToggleFavorite = { bizId, itemId -> viewModel.toggleFavorite(bizId, itemId) },
                      onLanguageChange = { viewModel.setLanguage(it) },
                      onToggleReducedData = { viewModel.setReducedDataMode(it) },
                      onOpenAuth = { viewModel.openAuth(ExperienceArea.CUSTOMER) },
                      onLogout = { viewModel.logout() },
                      onOpenSettings = { viewModel.openSettings() },
                      onShowToast = { viewModel.showToast(it) },
                    )
                    ExperienceArea.BUSINESS -> BusinessWorkspaceScreen(
                      session = state.session,
                      business = state.activeWorkspaceBusiness,
                      staffMembers = state.staffMembers,
                      paymentQueue = state.paymentQueue,
                      planEntitlements = state.planEntitlements,
                      languageSplit = state.languageSplit,
                      language = state.language,
                      onOpenAuth = { viewModel.openAuth(ExperienceArea.BUSINESS) },
                      onUpdateProfile = { name, tEn, tAm, tOm, hrs, addr, ph, wa, tg, open, cov, tb, cb, cbe ->
                        state.activeWorkspaceBusiness?.let { biz ->
                          viewModel.updateBusinessProfile(biz.id, name, tEn, tAm, tOm, hrs, addr, ph, wa, tg, open, cov, tb, cb, cbe)
                        }
                      },
                      onAddCategory = { en, am, om ->
                        state.activeWorkspaceBusiness?.let { viewModel.addCategory(it.id, en, am, om) }
                      },
                      onMoveCategory = { catId, delta ->
                        state.activeWorkspaceBusiness?.let { viewModel.moveCategory(it.id, catId, delta) }
                      },
                      onDeleteCategory = { catId ->
                        state.activeWorkspaceBusiness?.let { viewModel.deleteCategory(it.id, catId) }
                      },
                      onAddProduct = { catId, en, am, om, desc, ing, price, size, diet, img, vid ->
                        state.activeWorkspaceBusiness?.let { viewModel.addProduct(it.id, catId, en, am, om, desc, ing, price, size, diet, img, vid) }
                      },
                      onToggleAvailability = { itemId ->
                        state.activeWorkspaceBusiness?.let { viewModel.toggleItemAvailability(it.id, itemId) }
                      },
                      onDeleteProduct = { itemId ->
                        state.activeWorkspaceBusiness?.let { viewModel.deleteProduct(it.id, itemId) }
                      },
                      onInviteStaff = { email, fullName, role ->
                        state.activeWorkspaceBusiness?.let { viewModel.inviteStaff(it.id, email, fullName, role) }
                      },
                      onRevokeStaff = { memId ->
                        state.activeWorkspaceBusiness?.let { viewModel.revokeStaff(it.id, memId) }
                      },
                      onSubmitBankTransfer = { plan, bank, ref, amt, uri ->
                        state.activeWorkspaceBusiness?.let { viewModel.submitBankTransfer(it.id, plan, bank, ref, amt, uri) }
                      },
                      onJumpToCustomerPreview = {
                        state.activeWorkspaceBusiness?.let { viewModel.openCustomerStorefront(it.id, null) }
                      },
                      onShowToast = { viewModel.showToast(it) },
                    )
                    ExperienceArea.EMPLOYEE -> EmployeeWorkspaceScreen(
                      session = state.session,
                      assignedBusiness = state.activeWorkspaceBusiness,
                      allBusinesses = state.allBusinesses,
                      staffMembers = state.staffMembers,
                      language = state.language,
                      onOpenAuth = { viewModel.openAuth(ExperienceArea.EMPLOYEE) },
                      onClaimInvitation = { memId -> viewModel.claimInvitation(memId) },
                      onToggleAvailability = { bizId, itemId -> viewModel.toggleItemAvailability(bizId, itemId) },
                    )
                    ExperienceArea.ORGANIZATION -> OrganizationWorkspaceScreen(
                      session = state.session,
                      organizations = state.organizations,
                      activeBusiness = state.activeWorkspaceBusiness,
                      onOpenAuth = { viewModel.openAuth(ExperienceArea.ORGANIZATION) },
                      onSwitchBusiness = { bizId -> viewModel.switchWorkspaceBusiness(bizId) },
                      onCreateBranch = { orgId, bizId, name, code, addr -> viewModel.createBranch(orgId, bizId, name, code, addr) },
                    )
                    ExperienceArea.ADMIN -> PlatformAdminScreen(
                      session = state.session,
                      tenants = state.adminTenants,
                      paymentQueue = state.paymentQueue,
                      auditLog = state.auditLog,
                      standardLimitDraft = state.planEntitlements[com.example.model.SubscriptionPlan.STANDARD]?.maxProducts ?: 30,
                      supportGrants = state.supportGrants,
                      inspectedSnapshot = state.inspectedSupportSnapshot,
                      nowMillis = state.nowMillis,
                      onOpenAuth = { viewModel.openAuth(ExperienceArea.ADMIN) },
                      onApprovePayment = { viewModel.approvePayment(it) },
                      onRejectPayment = { id, reason -> viewModel.rejectPayment(id, reason) },
                      onUpdateStandardDraft = { viewModel.updateStandardLimitDraft(it) },
                      onRequestSupportAccess = { bizId, reason, mins -> viewModel.requestSupportAccess(bizId, reason, mins) },
                      onApproveSupportAccess = { grantId -> viewModel.approveSupportAccess(grantId) },
                      onReadSnapshotWithGrant = { bizId, grantId -> viewModel.readTenantSnapshotWithGrant(bizId, grantId) },
                      onEndSupportAccess = { grantId -> viewModel.endSupportAccess(grantId) },
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    if (showStateDialog) {
      AlertDialog(
        onDismissRequest = { showStateDialog = false },
        title = { Text("Workspace & Network Mode") },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            UiStateMode.entries.forEach { mode ->
              Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(
                  selected = state.effectiveUiStateMode == mode,
                  onClick = {
                    viewModel.setUiStateMode(mode)
                    viewModel.setReducedDataMode(mode == UiStateMode.SLOW_NETWORK)
                    showStateDialog = false
                  },
                )
                Text(mode.label, style = MaterialTheme.typography.bodyMedium)
              }
            }
          }
        },
        confirmButton = {
          TextButton(onClick = { showStateDialog = false }) { Text("Done") }
        },
      )
    }
  }
}

private fun areaIcon(area: ExperienceArea) = when (area) {
  ExperienceArea.PUBLIC -> Icons.Rounded.Language
  ExperienceArea.CUSTOMER -> Icons.Rounded.QrCode2
  ExperienceArea.BUSINESS -> Icons.Rounded.Storefront
  ExperienceArea.EMPLOYEE -> Icons.Rounded.Badge
  ExperienceArea.ORGANIZATION -> Icons.Rounded.AccountTree
  ExperienceArea.ADMIN -> Icons.Rounded.AdminPanelSettings
}
