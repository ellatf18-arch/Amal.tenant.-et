package com.example

import com.example.data.security.EntitlementEngine
import com.example.model.AppLanguage
import com.example.model.EntitlementFeature
import com.example.model.SubscriptionLifecycleStatus
import com.example.model.SubscriptionPlan
import com.example.ui.localization.AmalStrings
import com.example.util.Formatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EntitlementAndFormatterTest {

  @Test
  fun `expired or downgraded premium reverts to standard limits and features`() {
    val activePrem = EntitlementEngine.getEffectiveEntitlements(SubscriptionPlan.PREMIUM, SubscriptionLifecycleStatus.ACTIVE)
    assertTrue(EntitlementEngine.hasFeature(activePrem, EntitlementFeature.VIDEO_PRODUCT_MEDIA))
    assertEquals(150, activePrem.maxProducts)

    val expiredPrem = EntitlementEngine.getEffectiveEntitlements(SubscriptionPlan.PREMIUM, SubscriptionLifecycleStatus.EXPIRED)
    assertEquals(SubscriptionPlan.STANDARD, expiredPrem.plan)
    assertEquals(30, expiredPrem.maxProducts)
    assertFalse(EntitlementEngine.hasFeature(expiredPrem, EntitlementFeature.VIDEO_PRODUCT_MEDIA))

    val downgraded = EntitlementEngine.getEffectiveEntitlements(SubscriptionPlan.PREMIUM_PLUS, SubscriptionLifecycleStatus.DOWNGRADED)
    assertEquals(SubscriptionPlan.STANDARD, downgraded.plan)
  }

  @Test
  fun `product limit enforcement stops at boundary`() {
    val standard = EntitlementEngine.getEffectiveEntitlements(SubscriptionPlan.STANDARD, SubscriptionLifecycleStatus.ACTIVE)
    assertTrue(EntitlementEngine.checkLimit(standard, 29, 1))
    assertFalse(EntitlementEngine.checkLimit(standard, 30, 1))
  }

  @Test
  fun `formatters handle integer ETB, slugs, email validation, and Addis Ababa time`() {
    assertEquals("ETB 1,450", Formatters.formatEtb(1450))
    assertEquals("Configurable", Formatters.formatEtbNullable(null))
    assertEquals("kebena-coffee-house", Formatters.slugify("  Kebena Coffee House!! "))
    assertTrue(Formatters.isValidEmail("dawit.owner@kebena.et"))
    assertFalse(Formatters.isValidEmail("not-an-email"))
    assertTrue(Formatters.formatAddisTime(1_700_000_000_000L).endsWith("EAT"))
  }

  @Test
  fun `core UI strings are localized across EN, AM, and OM`() {
    val keys = listOf("tagline", "sign_in", "discover_jimma", "direct_pay_policy", "clear_filters")
    keys.forEach { k ->
      AppLanguage.entries.forEach { lang ->
        assertTrue("Missing localization for $k in $lang", AmalStrings.get(lang, k).isNotBlank())
      }
    }
  }
}
