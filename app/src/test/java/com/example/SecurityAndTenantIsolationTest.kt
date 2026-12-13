package com.example

import com.example.data.security.AuthorizationException
import com.example.data.security.AuthorizationGuard
import com.example.data.security.PasswordHasher
import com.example.data.security.TenantPermission
import com.example.model.MemberRole
import com.example.model.SupportAccessGrant
import com.example.model.UserSession
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityAndTenantIsolationTest {

  private val now = 1_700_000_000_000L

  private fun session(
    userId: String = "usr_1",
    bizId: String? = "kebena",
    role: MemberRole = MemberRole.OWNER,
    isAdmin: Boolean = false,
    expiresAt: Long = now + 60_000L,
  ) = UserSession(
    sessionId = "ses_1",
    userId = userId,
    email = "$userId@amal.et",
    fullName = "Test User",
    isPlatformAdmin = isAdmin,
    isDemoAccount = false,
    activeBusinessId = bizId,
    activeRole = role,
    activeOrganizationId = null,
    expiresAtMillis = expiresAt,
  )

  @Test
  fun `pbkdf2 password hashing verifies correct password and rejects wrong password`() {
    val hash = PasswordHasher.hashPassword("AmalStrong#2027")
    assertTrue(hash.startsWith("pbkdf2_sha256\$"))
    assertTrue(PasswordHasher.verifyPassword("AmalStrong#2027", hash))
    assertFalse(PasswordHasher.verifyPassword("WrongPass", hash))
  }

  @Test(expected = AuthorizationException::class)
  fun `cross-tenant access is denied even for business owner`() {
    val ownerOfKebena = session(userId = "usr_dawit", bizId = "kebena", role = MemberRole.OWNER)
    AuthorizationGuard.requireTenantPermission(ownerOfKebena, "abay", TenantPermission.CREATE_OR_EDIT_PRODUCTS, now)
  }

  @Test(expected = AuthorizationException::class)
  fun `menu editor is denied analytics, billing, and staff invite permissions`() {
    val editor = session(bizId = "kebena", role = MemberRole.MENU_EDITOR)
    assertTrue(AuthorizationGuard.roleAllows(MemberRole.MENU_EDITOR, TenantPermission.CREATE_OR_EDIT_PRODUCTS))
    assertTrue(AuthorizationGuard.roleAllows(MemberRole.MENU_EDITOR, TenantPermission.TOGGLE_AVAILABILITY))
    assertFalse(AuthorizationGuard.roleAllows(MemberRole.MENU_EDITOR, TenantPermission.READ_PRIVATE_ANALYTICS))
    assertFalse(AuthorizationGuard.roleAllows(MemberRole.MENU_EDITOR, TenantPermission.INVITE_OR_REVOKE_STAFF))
    assertFalse(AuthorizationGuard.roleAllows(MemberRole.MENU_EDITOR, TenantPermission.SUBMIT_SUBSCRIPTION_PAYMENT))
    AuthorizationGuard.requireTenantPermission(editor, "kebena", TenantPermission.READ_PRIVATE_ANALYTICS, now)
  }

  @Test(expected = AuthorizationException::class)
  fun `revoked staff membership blocks all protected actions immediately`() {
    val revoked = session(bizId = "kebena", role = MemberRole.REVOKED)
    AuthorizationGuard.requireTenantPermission(revoked, "kebena", TenantPermission.TOGGLE_AVAILABILITY, now)
  }

  @Test(expected = AuthorizationException::class)
  fun `expired session is rejected`() {
    val expired = session(expiresAt = now - 1L)
    AuthorizationGuard.requireAuthenticated(expired, now)
  }

  @Test
  fun `admin cannot self-approve own payment submission`() {
    val admin = session(userId = "adm_1", bizId = null, role = MemberRole.PLATFORM_ADMIN, isAdmin = true)
    assertFalse(AuthorizationGuard.canApprovePayment(admin, "adm_1", now))
    assertTrue(AuthorizationGuard.canApprovePayment(admin, "usr_dawit", now))
  }

  @Test(expected = AuthorizationException::class)
  fun `support grant without distinct approver is rejected`() {
    val admin = session(userId = "adm_1", bizId = null, role = MemberRole.PLATFORM_ADMIN, isAdmin = true)
    val selfApproved = SupportAccessGrant(
      id = "sup_1",
      businessId = "kebena",
      businessName = "Kebena",
      requesterUserId = "adm_1",
      requesterEmail = "adm1@amal.et",
      approverUserId = "adm_1",
      approverEmail = "adm1@amal.et",
      reason = "Menu check",
      status = "ACTIVE",
      durationMinutes = 30,
      expiresAtMillis = now + 300_000L,
    )
    AuthorizationGuard.requireDualApprovedSupportGrant(admin, "kebena", selfApproved, now)
  }

  @Test
  fun `support grant with distinct approver and valid expiry succeeds`() {
    val admin = session(userId = "adm_1", bizId = null, role = MemberRole.PLATFORM_ADMIN, isAdmin = true)
    val validGrant = SupportAccessGrant(
      id = "sup_2",
      businessId = "kebena",
      businessName = "Kebena",
      requesterUserId = "adm_1",
      requesterEmail = "adm1@amal.et",
      approverUserId = "adm_2",
      approverEmail = "founder@amal.et",
      reason = "Owner ticket #44",
      status = "ACTIVE",
      durationMinutes = 30,
      expiresAtMillis = now + 300_000L,
    )
    val checked = AuthorizationGuard.requireDualApprovedSupportGrant(admin, "kebena", validGrant, now)
    assertTrue(checked.approverUserId == "adm_2")
  }
}
