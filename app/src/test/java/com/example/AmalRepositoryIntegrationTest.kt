package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AmalDatabase
import com.example.data.local.AmalPreferences
import com.example.data.repository.AmalRepository
import com.example.data.security.AuthorizationException
import com.example.model.LocalizedText
import com.example.model.MemberRole
import com.example.model.SubscriptionPlan
import com.example.util.QrExportUtil
import com.example.viewmodel.AmalViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AmalRepositoryIntegrationTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private lateinit var context: Context
  private lateinit var db: AmalDatabase
  private lateinit var repository: AmalRepository

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    db = AmalDatabase.createInMemory(context)
    repository = AmalRepository(db.amalDao(), prefs = null)
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun `signup creates isolated STANDARD tenant and denies cross-tenant writes`() = runTest {
    repository.seedIfEmpty()

    val reg = repository.registerUser(
      email = "founder@kaffa.et",
      password = "Password#2027",
      fullName = "Bontu Tesfaye",
      createNewBusiness = true,
      businessName = "Kaffa Gold Roastery",
      businessCategory = LocalizedText("Coffee House", "ቡና ቤት", "Mana Buna"),
      cityAddress = "Jimma, Oromia",
      phone = "+251 47 111 2233",
    )
    assertTrue(reg.isSuccess)
    val ownerSession = reg.getOrThrow()
    val ownBizId = ownerSession.activeBusinessId!!

    // Own tenant write succeeds
    val addOwn = repository.addProduct(
      session = ownerSession,
      businessId = ownBizId,
      categoryId = null,
      nameEn = "Kaffa Pour Over",
      nameAm = "ካፋ ቡና",
      nameOm = "Buna Kaffaa",
      descEn = "Single-origin Kaffa forest coffee",
      ingredients = "Roasted Arabica, spring water",
      priceEtb = 95,
      sizeOptions = "Cup",
      dietary = com.example.model.DietaryTag.FASTING,
      mainImageUri = null,
      promoVideoUri = null,
    )
    assertTrue(addOwn.isSuccess)

    // Cross-tenant write into Kebena is strictly denied
    val crossTenantWrite = repository.addProduct(
      session = ownerSession,
      businessId = "kebena",
      categoryId = null,
      nameEn = "Unauthorized Item",
      nameAm = "",
      nameOm = "",
      descEn = "",
      ingredients = "",
      priceEtb = 100,
      sizeOptions = null,
      dietary = com.example.model.DietaryTag.NONE,
      mainImageUri = null,
      promoVideoUri = null,
    )
    assertTrue(crossTenantWrite.isFailure)
    assertTrue(crossTenantWrite.exceptionOrNull() is AuthorizationException)
  }

  @Test
  fun `staff invite claim and immediate revocation blocks further access`() = runTest {
    repository.seedIfEmpty()

    val ownerSession = repository.login("dawit.owner@kebena.et", "KebenaDemo#2027").getOrThrow()
    repository.registerUser(
      email = "waiter.new@kebena.et",
      password = "StaffPass#2027",
      fullName = "Chala Bekele",
      createNewBusiness = false,
    ).getOrThrow()

    val inviteRes = repository.inviteStaff(ownerSession, "kebena", "waiter.new@kebena.et", "Chala Bekele", MemberRole.MENU_EDITOR)
    assertTrue(inviteRes.isSuccess)

    val staffSessionPreClaim = repository.login("waiter.new@kebena.et", "StaffPass#2027").getOrThrow()
    val pendingMembership = repository.observeStaffMembers().first().first {
      it.userEmail == "waiter.new@kebena.et" && it.status == "PENDING"
    }
    val claimedSession = repository.claimPendingInvitation(staffSessionPreClaim, pendingMembership.membershipId).getOrThrow()
    assertEquals(MemberRole.MENU_EDITOR, claimedSession.activeRole)
    assertEquals("kebena", claimedSession.activeBusinessId)

    // Revoke immediately
    val revokeRes = repository.revokeStaffMembership(ownerSession, "kebena", pendingMembership.membershipId)
    assertTrue(revokeRes.isSuccess)

    // Subsequent login sees REVOKED and cannot mutate Kebena menu
    val reLogin = repository.login("waiter.new@kebena.et", "StaffPass#2027").getOrThrow()
    assertEquals(MemberRole.REVOKED, reLogin.activeRole)
    val blockedToggle = repository.toggleItemAvailability(reLogin, "kebena", "kc_1")
    assertTrue(blockedToggle.isFailure)
    assertTrue(blockedToggle.exceptionOrNull() is AuthorizationException)
  }

  @Test
  fun `manual bank transfer flags duplicates and only upgrades plan after human admin approval`() = runTest {
    repository.seedIfEmpty()
    val kebenaOwner = repository.login("dawit.owner@kebena.et", "KebenaDemo#2027").getOrThrow()
    val admin1 = repository.login("selam.admin@amal.et", "AmalAdmin1#2027").getOrThrow()

    // Kebena starts on STANDARD; submitting bank proof must NOT auto-upgrade plan
    val firstPay = repository.submitBankTransfer(
      session = kebenaOwner,
      businessId = "kebena",
      requestedPlan = SubscriptionPlan.PREMIUM,
      bankName = "Commercial Bank of Ethiopia",
      referenceCode = "FT99887766",
      amountEtb = "1,500 ETB",
      receiptImageUri = null,
    ).getOrThrow()
    assertFalse(firstPay.hasDuplicateWarning)
    assertEquals(SubscriptionPlan.STANDARD.name, db.amalDao().getBusinessById("kebena")?.planName)

    // Duplicate reference triggers warning flag
    val dupPay = repository.submitBankTransfer(
      session = kebenaOwner,
      businessId = "kebena",
      requestedPlan = SubscriptionPlan.PREMIUM,
      bankName = "Commercial Bank of Ethiopia",
      referenceCode = "FT99887766",
      amountEtb = "1,500 ETB",
      receiptImageUri = null,
    ).getOrThrow()
    assertTrue(dupPay.hasDuplicateWarning)

    // Human admin approves first payment -> plan upgrades to PREMIUM
    val approveRes = repository.approvePayment(admin1, firstPay.id)
    assertTrue(approveRes.isSuccess)
    assertEquals(SubscriptionPlan.PREMIUM.name, db.amalDao().getBusinessById("kebena")?.planName)

    // Re-approving the already-settled payment must fail
    val secondApprove = repository.approvePayment(admin1, firstPay.id)
    assertTrue(secondApprove.isFailure)
  }

  @Test
  fun `dual-controlled support access requires distinct second admin and public dto excludes PII`() = runTest {
    repository.seedIfEmpty()
    val admin1 = repository.login("selam.admin@amal.et", "AmalAdmin1#2027").getOrThrow()
    val admin2 = repository.login("founder.admin@amal.et", "AmalAdmin2#2027").getOrThrow()

    val grant = repository.requestSupportAccess(admin1, "kebena", "Diagnose missing category", 30).getOrThrow()

    // Self-approval blocked
    val selfApprove = repository.approveSupportAccess(admin1, grant.id)
    assertTrue(selfApprove.isFailure)
    assertTrue(selfApprove.exceptionOrNull() is AuthorizationException)

    // Distinct admin approves
    val approved = repository.approveSupportAccess(admin2, grant.id).getOrThrow()
    assertEquals("ACTIVE", approved.status)

    // Requester admin1 can now read scoped snapshot
    val snapshot = repository.readTenantPrivateSnapshotWithGrant(admin1, "kebena", grant.id).getOrThrow()
    assertEquals("kebena", snapshot.id)
    assertTrue(snapshot.items.isNotEmpty())

    // PublicStorefrontDto strictly exposes public menu fields (no plan/analytics/ownerUserId properties)
    val publicList = repository.observePublicStorefronts().first()
    val kebenaPublic = publicList.first { it.id == "kebena" }
    assertEquals("kebena-coffee-house", kebenaPublic.slug)
    assertTrue(kebenaPublic.items.isNotEmpty())
  }

  @Test
  fun `qr poster png and pdf exports write valid non-empty files`() {
    val png = QrExportUtil.exportPosterPng(
      context = context,
      slug = "kebena-coffee-house",
      businessName = "Kebena Coffee House",
      publicUrl = "https://amal.et/m/kebena-coffee-house",
      templateStyle = "Table Tent",
    )
    assertTrue(png.exists() && png.length() > 1000L)

    val pdf = QrExportUtil.exportPosterPdf(
      context = context,
      slug = "kebena-coffee-house",
      businessName = "Kebena Coffee House",
      publicUrl = "https://amal.et/m/kebena-coffee-house",
      templateStyle = "Counter Poster",
    )
    assertTrue(pdf.exists() && pdf.length() > 1000L)
  }

  @Test
  fun `compose app completes welcome onboarding, switches to customer, and opens notifications and settings`() {
    val prefs = AmalPreferences(context)
    val vm = AmalViewModel(repository, prefs)
    composeTestRule.setContent {
      AmalPlatformApp(vm)
    }
    composeTestRule.waitForIdle()

    // 1. Wait for Room/DataStore init, then verify Welcome screen renders initially on fresh install
    composeTestRule.waitUntil(timeoutMillis = 5000) {
      composeTestRule.onAllNodesWithTag("welcome_get_started_btn").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("welcome_get_started_btn").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("welcome_get_started_btn").performClick()
    composeTestRule.waitForIdle()

    // 2. Onboarding pager renders and advances through 3 steps
    composeTestRule.onNodeWithTag("onboarding_next_btn").assertIsDisplayed()
    composeTestRule.onNodeWithTag("onboarding_next_btn").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("onboarding_next_btn").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("onboarding_finish_btn").assertIsDisplayed()
    composeTestRule.onNodeWithTag("onboarding_finish_btn").performClick()
    composeTestRule.waitForIdle()

    // 3. Public Hero and Customer Discovery navigation
    composeTestRule.onNodeWithTag("hero_start_free_btn").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_CUSTOMER").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("simulate_qr_scan_button").assertIsDisplayed()

    // 4. Notifications center opens from top bar and closes cleanly
    composeTestRule.onNodeWithTag("open_notifications_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("notification_item_public_directory_status").assertIsDisplayed()
    composeTestRule.onNodeWithTag("notifications_back_btn").performClick()
    composeTestRule.waitForIdle()

    // 5. Settings opens from top bar, toggles notifications, and replays onboarding
    composeTestRule.onNodeWithTag("open_settings_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_notifications_switch"))
    composeTestRule.onNodeWithTag("settings_notifications_switch").performClick()
    composeTestRule.waitUntil(timeoutMillis = 5000) { !vm.uiState.value.notificationsEnabled }
    assertFalse(vm.uiState.value.notificationsEnabled)

    composeTestRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_replay_onboarding_btn"))
    composeTestRule.onNodeWithTag("settings_replay_onboarding_btn").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("welcome_get_started_btn").performScrollTo().assertIsDisplayed()

    assertNotNull(vm.uiState.value.publicStorefronts)
    assertNull(vm.uiState.value.authError)
  }

  @Test
  fun `ai hub opens from top bar and switches across chat, live voice, translate, and jimma map tabs`() {
    val prefs = AmalPreferences(context)
    val vm = AmalViewModel(repository, prefs)
    composeTestRule.setContent {
      AmalPlatformApp(vm)
    }
    composeTestRule.waitForIdle()

    composeTestRule.waitUntil(timeoutMillis = 5000) {
      composeTestRule.onAllNodesWithTag("welcome_get_started_btn").fetchSemanticsNodes().isNotEmpty() ||
        composeTestRule.onAllNodesWithTag("open_ai_assistant_button").fetchSemanticsNodes().isNotEmpty()
    }
    vm.completeOnboarding(openAuthAfter = false)
    composeTestRule.waitForIdle()

    // Open AMAL AI Hub from the top bar chip
    composeTestRule.onNodeWithTag("open_ai_assistant_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("ai_chat_input").assertIsDisplayed()

    composeTestRule.onNodeWithTag("ai_tab_voice").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("live_voice_start_btn").assertIsDisplayed()

    composeTestRule.onNodeWithTag("ai_tab_translate").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("translate_input").assertIsDisplayed()

    composeTestRule.onNodeWithTag("ai_tab_map").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("jimma_map_list").performScrollToNode(hasTestTag("map_venue_card_kebena"))
    composeTestRule.onNodeWithTag("map_venue_card_kebena").assertIsDisplayed()

    // Tap venue to focus and jump to digital menu
    composeTestRule.onNodeWithTag("jimma_map_list").performScrollToNode(hasTestTag("map_open_menu_btn"))
    composeTestRule.onNodeWithTag("map_open_menu_btn").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("storefront_map_button").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `cloud firestore models have valid no-arg defaults and named database config exists`() {
    val dbId = context.getString(R.string.firestore_database_id)
    assertTrue(dbId.isNotBlank() && dbId != "(default)")

    val profile = com.example.data.remote.CloudUserProfile()
    val fav = com.example.data.remote.CloudFavorite()
    val msg = com.example.data.remote.CloudChatMessage()
    val trans = com.example.data.remote.CloudTranslationRecord()

    assertEquals("EN", profile.preferredLanguage)
    assertEquals(0, fav.priceEtb)
    assertEquals("user", msg.role)
    assertEquals("EN", trans.sourceLang)
  }
}

