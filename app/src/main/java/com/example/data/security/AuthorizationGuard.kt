package com.example.data.security

import com.example.model.MemberRole
import com.example.model.SupportAccessGrant
import com.example.model.UserSession

class AuthorizationException(message: String) : SecurityException(message)

enum class TenantPermission {
  READ_PRIVATE_ANALYTICS,
  MANAGE_PROFILE,
  MANAGE_CATEGORIES,
  CREATE_OR_EDIT_PRODUCTS,
  DELETE_PRODUCTS,
  TOGGLE_AVAILABILITY,
  GENERATE_QR,
  INVITE_OR_REVOKE_STAFF,
  SUBMIT_SUBSCRIPTION_PAYMENT,
  MANAGE_ORGANIZATION,
}

object AuthorizationGuard {

  fun requireAuthenticated(session: UserSession?, nowMillis: Long = System.currentTimeMillis()): UserSession {
    if (session == null) throw AuthorizationException("Authentication required")
    if (session.expiresAtMillis <= nowMillis) throw AuthorizationException("Session expired")
    if (session.activeRole == MemberRole.REVOKED) throw AuthorizationException("Membership revoked")
    return session
  }

  fun requireTenantPermission(
    session: UserSession?,
    targetBusinessId: String,
    permission: TenantPermission,
    nowMillis: Long = System.currentTimeMillis(),
  ): UserSession {
    val s = requireAuthenticated(session, nowMillis)
    if (s.activeBusinessId != targetBusinessId) {
      throw AuthorizationException("Cross-tenant access denied for business $targetBusinessId")
    }
    if (!roleAllows(s.activeRole, permission)) {
      throw AuthorizationException("Role ${s.activeRole} lacks permission $permission")
    }
    return s
  }

  fun requirePlatformAdmin(session: UserSession?, nowMillis: Long = System.currentTimeMillis()): UserSession {
    val s = requireAuthenticated(session, nowMillis)
    if (!s.isPlatformAdmin || s.activeRole != MemberRole.PLATFORM_ADMIN) {
      throw AuthorizationException("Platform admin role required")
    }
    return s
  }

  fun requireDualApprovedSupportGrant(
    session: UserSession?,
    targetBusinessId: String,
    grant: SupportAccessGrant?,
    nowMillis: Long = System.currentTimeMillis(),
  ): SupportAccessGrant {
    val admin = requirePlatformAdmin(session, nowMillis)
    if (grant == null) throw AuthorizationException("Support access grant required for private tenant data")
    if (grant.businessId != targetBusinessId) throw AuthorizationException("Support grant does not match target tenant")
    if (grant.requesterUserId != admin.userId) throw AuthorizationException("Support grant belongs to another admin")
    if (grant.approverUserId.isNullOrBlank() || grant.approverUserId == grant.requesterUserId) {
      throw AuthorizationException("Dual-control approval by a distinct approver is required")
    }
    if (grant.status != "ACTIVE" || grant.expiresAtMillis <= nowMillis) {
      throw AuthorizationException("Support access grant is inactive or expired")
    }
    return grant
  }

  fun canApprovePayment(reviewer: UserSession?, submitterUserId: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
    val admin = runCatching { requirePlatformAdmin(reviewer, nowMillis) }.getOrNull() ?: return false
    return admin.userId != submitterUserId
  }

  fun roleAllows(role: MemberRole, permission: TenantPermission): Boolean = when (role) {
    MemberRole.OWNER, MemberRole.ORG_ADMIN -> true
    MemberRole.MANAGER -> permission != TenantPermission.INVITE_OR_REVOKE_STAFF &&
      permission != TenantPermission.SUBMIT_SUBSCRIPTION_PAYMENT &&
      permission != TenantPermission.MANAGE_ORGANIZATION
    MemberRole.MENU_EDITOR -> permission == TenantPermission.CREATE_OR_EDIT_PRODUCTS ||
      permission == TenantPermission.TOGGLE_AVAILABILITY ||
      permission == TenantPermission.MANAGE_CATEGORIES
    MemberRole.CUSTOMER, MemberRole.PLATFORM_ADMIN, MemberRole.REVOKED -> false
  }
}
