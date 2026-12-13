package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AmalDatabase
import com.example.data.local.AmalPreferences
import com.example.data.repository.AmalRepository
import com.example.model.ExperienceArea
import com.example.util.AmalQrLinkUtil
import com.example.util.QrCodeEncoder
import com.example.util.QrErrorCorrection
import com.example.util.QrExportUtil
import com.example.util.QrLinkTarget
import com.example.viewmodel.AmalViewModel
import org.junit.After
import org.junit.Assert.assertEquals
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
class Iso18004QrAndAdminTest {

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
  fun `iso18004 encoder validates structural compliance across L M Q H and v7+ payloads`() {
    val shortUrl = "https://amal.et/m/kebena"
    val mediumTableUrl = "https://amal.et/m/kebena-coffee-house?table=table-04"
    // Forces Version 7+ (where Golay 18,6 version info blocks are placed) at EC-H (~66 byte cap) and EC-M
    val longStorefrontUrl = "https://amal.et/m/jimma-royal-hospitality-flagship-lounge?table=terrace-vip-12"

    for (ec in QrErrorCorrection.entries) {
      val mShort = QrCodeEncoder.encode(shortUrl, ec)
      assertTrue("Short failed structural check for EC-$ec", QrCodeEncoder.validateStructuralCompliance(mShort))

      val mTable = QrCodeEncoder.encode(mediumTableUrl, ec)
      assertTrue("Table failed structural check for EC-$ec", QrCodeEncoder.validateStructuralCompliance(mTable))
      assertEquals(ec, mTable.ecLevel)

      val mLong = QrCodeEncoder.encode(longStorefrontUrl, ec)
      assertTrue("Long v7+ failed structural check for EC-$ec (v${mLong.version})", QrCodeEncoder.validateStructuralCompliance(mLong))
      assertTrue("Expected version >= 4 for long payload", mLong.version >= 4)
    }
  }

  @Test
  fun `amal qr link utility normalizes slugs tables renders bitmap and exports files`() {
    val rootPayload = AmalQrLinkUtil.generate(
      businessId = "kebena",
      businessName = "Kebena Coffee House",
      slug = "Kebena Coffee House!",
      tableLabel = "   ",
      ecLevel = QrErrorCorrection.M,
    )
    assertEquals("kebena-coffee-house", rootPayload.normalizedSlug)
    assertNull(rootPayload.tableParam)
    assertEquals(QrLinkTarget.STOREFRONT_MENU, rootPayload.targetType)
    assertEquals("https://amal.et/m/kebena-coffee-house", rootPayload.url)

    val tablePayload = AmalQrLinkUtil.generate(
      businessId = "kebena",
      businessName = "Kebena Coffee House",
      slug = "kebena-coffee-house",
      tableLabel = "Table 08",
      ecLevel = QrErrorCorrection.Q,
    )
    assertEquals("table-08", tablePayload.tableParam)
    assertEquals(QrLinkTarget.TABLE_MENU, tablePayload.targetType)
    assertEquals("https://amal.et/m/kebena-coffee-house?table=table-08", tablePayload.url)
    assertTrue(tablePayload.specSummary.contains("ISO/IEC 18004"))
    assertTrue(tablePayload.specSummary.contains("EC-Q"))

    val counterPayload = AmalQrLinkUtil.generate(
      businessId = "kebena",
      businessName = "Kebena Coffee House",
      slug = "kebena-coffee-house",
      tableLabel = "Pickup Counter",
      ecLevel = QrErrorCorrection.H,
    )
    assertEquals(QrLinkTarget.COUNTER_PICKUP, counterPayload.targetType)

    val bitmap = AmalQrLinkUtil.renderBitmap(tablePayload, pixelSize = 360)
    assertEquals(360, bitmap.width)
    assertEquals(360, bitmap.height)

    val pngFile = QrExportUtil.exportPosterPng(
      context = context,
      slug = tablePayload.normalizedSlug,
      businessName = tablePayload.businessName,
      publicUrl = tablePayload.url,
      templateStyle = tablePayload.targetType.displayLabel,
      ecLevel = tablePayload.ecLevel,
      tableLabel = tablePayload.tableLabel,
    )
    assertTrue(pngFile.name.contains("table-08") && pngFile.length() > 1000L)
  }

  @Test
  fun `admin experience displays iso18004 qr preview card updates table link and opens storefront menu`() {
    val prefs = AmalPreferences(context)
    val vm = AmalViewModel(repository, prefs)
    composeTestRule.setContent {
      AmalPlatformApp(vm)
    }
    composeTestRule.waitForIdle()

    composeTestRule.waitUntil(timeoutMillis = 10_000) {
      composeTestRule.onAllNodesWithTag("welcome_get_started_btn").fetchSemanticsNodes().isNotEmpty() ||
        composeTestRule.onAllNodesWithTag("open_ai_assistant_button").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.runOnUiThread {
      vm.completeOnboarding(openAuthAfter = false)
    }
    composeTestRule.waitForIdle()

    // Navigate to Admin experience via UI -> triggers AuthGate
    composeTestRule.onNodeWithTag("nav_ADMIN").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("auth_email_input").performTextInput("selam.admin@amal.et")
    composeTestRule.onNodeWithTag("auth_password_input").performTextInput("AmalAdmin1#2027")
    composeTestRule.onNodeWithTag("auth_signin_submit").performClick()

    composeTestRule.waitUntil(timeoutMillis = 10_000) {
      composeTestRule.onAllNodesWithTag("admin_content_list").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.waitForIdle()

    // Verify ISO-18004 QR Preview Card is present on Admin Overview
    composeTestRule.onNodeWithTag("admin_content_list")
      .performScrollToNode(hasTestTag("admin_qr_preview_card"))
    composeTestRule.onNodeWithTag("admin_qr_preview_card").assertIsDisplayed()

    // Switch to dedicated QR Linker tab, customize table code, and set Error Correction Level to H
    composeTestRule.onNodeWithTag("admin_tab_QR_LINKS").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_qr_table_input").performScrollTo().performTextClearance()
    composeTestRule.onNodeWithTag("admin_qr_table_input").performScrollTo().performTextInput("Table 12")
    composeTestRule.onNodeWithTag("admin_qr_ec_H").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("admin_qr_url_text")
      .performScrollTo()
      .assertTextContains("?table=table-12", substring = true)
    composeTestRule.onNodeWithTag("admin_qr_spec_text")
      .performScrollTo()
      .assertTextContains("EC-H", substring = true)

    // Click Open Menu to launch the linked storefront immediately
    composeTestRule.onNodeWithTag("admin_qr_open_menu_btn").performScrollTo().performClick()
    composeTestRule.waitUntil(timeoutMillis = 10_000) {
      composeTestRule.onAllNodesWithTag("storefront_map_button").fetchSemanticsNodes().isNotEmpty()
    }
    assertEquals(ExperienceArea.CUSTOMER, vm.uiState.value.currentExperience)
  }
}
