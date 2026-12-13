package com.example.data.security

import com.example.model.EntitlementFeature
import com.example.model.PlanEntitlement
import com.example.model.SubscriptionLifecycleStatus
import com.example.model.SubscriptionPlan

object EntitlementEngine {

  val defaultConfigs: Map<SubscriptionPlan, PlanEntitlement> = mapOf(
    SubscriptionPlan.STANDARD to PlanEntitlement(
      plan = SubscriptionPlan.STANDARD,
      maxProducts = 30,
      maxBranches = 1,
      maxVideos = 0,
      monthlyPriceEtb = 0,
      features = setOf(
        EntitlementFeature.DIGITAL_MENU_QR,
        EntitlementFeature.MULTI_LANGUAGE,
      ),
    ),
    SubscriptionPlan.PREMIUM to PlanEntitlement(
      plan = SubscriptionPlan.PREMIUM,
      maxProducts = 150,
      maxBranches = 1,
      maxVideos = 15,
      monthlyPriceEtb = null, // Configurable in pilot; never hardcoded as final price
      features = setOf(
        EntitlementFeature.DIGITAL_MENU_QR,
        EntitlementFeature.MULTI_LANGUAGE,
        EntitlementFeature.CUSTOM_QR_POSTERS,
        EntitlementFeature.ANALYTICS_OVERVIEW,
        EntitlementFeature.VIDEO_PRODUCT_MEDIA,
      ),
    ),
    SubscriptionPlan.PREMIUM_PLUS to PlanEntitlement(
      plan = SubscriptionPlan.PREMIUM_PLUS,
      maxProducts = 1000,
      maxBranches = 10,
      maxVideos = 100,
      monthlyPriceEtb = null,
      features = EntitlementFeature.entries.toSet(),
    ),
  )

  fun getEffectiveEntitlements(
    plan: SubscriptionPlan,
    status: SubscriptionLifecycleStatus,
    configs: Map<SubscriptionPlan, PlanEntitlement> = defaultConfigs,
  ): PlanEntitlement {
    val effectivePlan = when (status) {
      SubscriptionLifecycleStatus.ACTIVE, SubscriptionLifecycleStatus.GRACE -> plan
      SubscriptionLifecycleStatus.EXPIRED, SubscriptionLifecycleStatus.DOWNGRADED -> SubscriptionPlan.STANDARD
    }
    return configs[effectivePlan] ?: defaultConfigs.getValue(SubscriptionPlan.STANDARD)
  }

  fun hasFeature(entitlement: PlanEntitlement, feature: EntitlementFeature): Boolean =
    feature in entitlement.features

  fun checkLimit(entitlement: PlanEntitlement, currentCount: Int, requestedDelta: Int = 1): Boolean =
    currentCount + requestedDelta <= entitlement.maxProducts
}
