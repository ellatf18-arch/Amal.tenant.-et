package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.ExperienceArea
import com.example.model.MemberRole
import com.example.ui.components.LanguageSwitcherBar
import com.example.ui.localization.AmalStrings
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedSoft
import com.example.ui.theme.Emerald
import com.example.ui.theme.Forest
import com.example.ui.theme.Gold
import com.example.ui.theme.GoldDarkText
import com.example.ui.theme.GoldSoft
import com.example.ui.theme.Mint
import com.example.ui.theme.MintSoft
import com.example.ui.theme.Pine
import com.example.ui.theme.TextMutedOnForest
import com.example.ui.theme.WarningAmber
import com.example.util.Formatters
import com.example.viewmodel.AmalUiState

data class AmalNotificationItem(
  val id: String,
  val title: String,
  val body: String,
  val timestampText: String,
  val badge: String,
  val isUrgent: Boolean,
  val icon: ImageVector,
  val targetExperience: ExperienceArea,
)

fun buildNotificationsForState(state: AmalUiState): List<AmalNotificationItem> {
  val items = mutableListOf<AmalNotificationItem>()
  val session = state.session

  // 1. Pending staff invitations belonging strictly to the signed-in user
  if (session != null) {
    state.staffMembers
      .filter { it.userEmail.equals(session.email, ignoreCase = true) && it.status == "PENDING" }
      .forEach { invite ->
        val bizName = state.allBusinesses.find { it.id == invite.businessId }?.name ?: invite.businessId
        items += AmalNotificationItem(
          id = "invite_${invite.membershipId}",
          title = "Staff invitation from $bizName",
          body = "Role: ${invite.role.title.get(state.language)} — tap to claim in Employee Portal.",
          timestampText = "Action needed",
          badge = "INVITE",
          isUrgent = true,
          icon = Icons.Rounded.Badge,
          targetExperience = ExperienceArea.EMPLOYEE,
        )
      }
  }

  // 2. Manual bank transfer queue statuses (Admin sees pending queue; Business owner/manager sees own business only)
  if (session?.isPlatformAdmin == true) {
    state.paymentQueue
      .filter { it.status == "PENDING_REVIEW" }
      .forEach { pay ->
        items += AmalNotificationItem(
          id = "pay_admin_${pay.id}",
          title = "Bank proof awaiting review: ${pay.businessName}",
          body = "${pay.requestedPlan.displayName} · ${pay.amountEtb} · Ref ${pay.referenceCode}" +
            if (pay.hasDuplicateWarning) " (Duplicate ref flagged)" else "",
          timestampText = Formatters.formatAddisTime(pay.submittedAtMillis),
          badge = if (pay.hasDuplicateWarning) "DUPLICATE" else "REVIEW",
          isUrgent = true,
          icon = Icons.Rounded.Payments,
          targetExperience = ExperienceArea.ADMIN,
        )
      }

    // 3. Dual-controlled support requests / active grants for Platform Admin
    state.supportGrants
      .filter { it.status == "PENDING_APPROVAL" || it.status == "ACTIVE" }
      .forEach { grant ->
        items += AmalNotificationItem(
          id = "grant_${grant.id}",
          title = if (grant.status == "PENDING_APPROVAL") {
            "2nd admin approval requested: ${grant.businessName}"
          } else {
            "Active scoped support grant: ${grant.businessName}"
          },
          body = "Requested by ${grant.requesterEmail} · Reason: ${grant.reason}",
          timestampText = "${grant.durationMinutes}m window",
          badge = grant.status,
          isUrgent = grant.status == "PENDING_APPROVAL",
          icon = Icons.Rounded.AdminPanelSettings,
          targetExperience = ExperienceArea.ADMIN,
        )
      }
  } else if (session?.activeBusinessId != null) {
    state.paymentQueue
      .filter { it.businessId == session.activeBusinessId }
      .take(4)
      .forEach { pay ->
        items += AmalNotificationItem(
          id = "pay_biz_${pay.id}",
          title = "Subscription request (${pay.requestedPlan.displayName}): ${pay.status}",
          body = "${pay.bankName} · Ref ${pay.referenceCode}" +
            (pay.rejectionReason?.let { " · Reason: $it" } ?: ""),
          timestampText = Formatters.formatAddisTime(pay.submittedAtMillis),
          badge = pay.status,
          isUrgent = pay.status == "PENDING_REVIEW" || pay.status == "REJECTED",
          icon = Icons.Rounded.Payments,
          targetExperience = ExperienceArea.BUSINESS,
        )
      }
  }

  // 4. Scoped recent audit log events (only for Admin or Owner/Manager of active tenant)
  val scopedAudits = when {
    session?.isPlatformAdmin == true -> state.auditLog.take(5)
    session?.activeBusinessId != null &&
      (session.activeRole == MemberRole.OWNER || session.activeRole == MemberRole.MANAGER) ->
      state.auditLog.filter { it.businessId == session.activeBusinessId }.take(4)
    else -> emptyList()
  }
  scopedAudits.forEach { entry ->
    items += AmalNotificationItem(
      id = "audit_${entry.id}",
      title = entry.action,
      body = "${entry.actorEmail} → ${entry.target}",
      timestampText = Formatters.formatAddisTime(entry.timestampMillis),
      badge = "AUDIT",
      isUrgent = false,
      icon = Icons.Rounded.Security,
      targetExperience = if (session?.isPlatformAdmin == true) ExperienceArea.ADMIN else ExperienceArea.BUSINESS,
    )
  }

  // 5. Public directory / saved favorites summary (always safe for diners & guests)
  if (state.publicStorefronts.isNotEmpty()) {
    items += AmalNotificationItem(
      id = "public_directory_status",
      title = "${state.publicStorefronts.size} Jimma storefronts live on QR menu",
      body = if (state.favoriteItemIds.isNotEmpty()) {
        "You have ${state.favoriteItemIds.size} saved favorite dishes cached offline in Room."
      } else {
        "Tap to scan a table QR or browse restaurants, cafés, bakeries, and hotels."
      },
      timestampText = "AMAL Digital Menu",
      badge = "LIVE",
      isUrgent = false,
      icon = Icons.Rounded.QrCode2,
      targetExperience = ExperienceArea.CUSTOMER,
    )
  }

  return items
}

@Composable
fun NotificationsScreen(
  state: AmalUiState,
  onClose: () -> Unit,
  onNavigateToExperience: (ExperienceArea) -> Unit,
  onOpenSettings: () -> Unit,
) {
  BackHandler { onClose() }
  val notifications = buildNotificationsForState(state)

  Box(
    modifier = Modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 680.dp),
    ) {
      Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            IconButton(
              onClick = onClose,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("notifications_back_btn"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
              )
            }
            Column {
              Text(
                text = AmalStrings.get(state.language, "notifications_title"),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
              )
              Text(
                text = "${notifications.size} workspace & directory updates",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          Surface(
            shape = RoundedCornerShape(99.dp),
            color = if (state.notificationsEnabled) MintSoft else DangerRedSoft,
            modifier = Modifier.clickable { onOpenSettings() },
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = if (state.notificationsEnabled) Icons.Rounded.Notifications else Icons.Rounded.NotificationsOff,
                contentDescription = null,
                tint = if (state.notificationsEnabled) Forest else DangerRed,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = if (state.notificationsEnabled) "Alerts On" else "Paused",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (state.notificationsEnabled) Forest else DangerRed,
              )
            }
          }
        }
      }

      if (!state.notificationsEnabled) {
        Surface(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
          shape = RoundedCornerShape(16.dp),
          color = GoldSoft,
          border = BorderStroke(1.dp, Gold),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Workspace alert badges are paused in Settings.",
              style = MaterialTheme.typography.bodySmall,
              color = GoldDarkText,
              modifier = Modifier.weight(1f),
            )
            OutlinedButton(
              onClick = onOpenSettings,
              modifier = Modifier.height(48.dp),
            ) {
              Text("Settings")
            }
          }
        }
      }

      if (notifications.isEmpty()) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Notifications,
              contentDescription = null,
              tint = Emerald,
              modifier = Modifier.size(48.dp),
            )
            Text(
              text = AmalStrings.get(state.language, "notifications_empty"),
              style = MaterialTheme.typography.titleMedium,
            )
          }
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          items(notifications, key = { it.id }) { item ->
            Surface(
              modifier = Modifier
                .fillMaxWidth()
                .clickable { onNavigateToExperience(item.targetExperience) }
                .testTag("notification_item_${item.id}"),
              shape = RoundedCornerShape(18.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(
                1.dp,
                if (item.isUrgent) Gold else MaterialTheme.colorScheme.outline,
              ),
            ) {
              Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Box(
                  modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (item.isUrgent) GoldSoft else MintSoft),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = if (item.isUrgent) WarningAmber else Forest,
                  )
                }
                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Surface(
                      shape = RoundedCornerShape(6.dp),
                      color = if (item.isUrgent) GoldSoft else MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                      Text(
                        text = item.badge,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (item.isUrgent) GoldDarkText else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                      )
                    }
                    Text(
                      text = item.timestampText,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                  )
                  Text(
                    text = item.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun SettingsScreen(
  state: AmalUiState,
  onClose: () -> Unit,
  onLanguageChange: (AppLanguage) -> Unit,
  onToggleReducedData: (Boolean) -> Unit,
  onToggleNotifications: (Boolean) -> Unit,
  onOpenAuth: () -> Unit,
  onLogout: () -> Unit,
  onOpenStateSimulator: () -> Unit,
  onOpenBlueprints: () -> Unit,
  onReplayOnboarding: () -> Unit,
  cloudAccountContent: (@Composable () -> Unit)? = null,
) {
  BackHandler { onClose() }
  val session = state.session
  val initials = (session?.fullName ?: "Guest")
    .split(" ")
    .filter { it.isNotBlank() }
    .take(2)
    .joinToString("") { it.first().uppercase() }
    .ifEmpty { "AM" }

  Box(
    modifier = Modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 680.dp),
    ) {
      Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          IconButton(
            onClick = onClose,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("settings_back_btn"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = "Back",
            )
          }
          Text(
            text = AmalStrings.get(state.language, "settings_title"),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
          )
        }
      }

      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .testTag("settings_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Branded Dark Forest Identity Card (Reference Panel #15)
        item {
          Surface(
            shape = RoundedCornerShape(22.dp),
            color = Forest,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(Forest, Pine)))
                .padding(18.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(60.dp)
                  .clip(CircleShape)
                  .background(MintSoft),
                contentAlignment = Alignment.Center,
              ) {
                if (session != null) {
                  Text(
                    text = initials,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Forest,
                  )
                } else {
                  Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = null,
                    tint = Forest,
                    modifier = Modifier.size(30.dp),
                  )
                }
              }
              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = session?.fullName ?: "Guest Diner (Zero-Login QR Mode)",
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                  color = Color.White,
                )
                Text(
                  text = session?.email ?: "Amal.et · No login needed for public menus",
                  style = MaterialTheme.typography.bodySmall,
                  color = TextMutedOnForest,
                )
                Surface(
                  shape = RoundedCornerShape(99.dp),
                  color = GoldSoft,
                ) {
                  Text(
                    text = session?.activeRole?.title?.get(state.language) ?: "Public Diner",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = GoldDarkText,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                  )
                }
              }
            }
          }
        }

        // Account & Sign-In / Sign-Out
        item {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(Icons.Rounded.Storefront, contentDescription = null, tint = Emerald)
                Text(
                  text = AmalStrings.get(state.language, "settings_account"),
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                )
              }
              Text(
                text = if (session != null) {
                  "Signed in on ${state.activeWorkspaceBusiness?.name ?: "AMAL account"}. Switch tenants or sign out safely."
                } else {
                  "Sign in to manage a restaurant, café, or hotel menu, or claim a staff invitation."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              if (session == null) {
                Button(
                  onClick = onOpenAuth,
                  colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = GoldDarkText),
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("settings_auth_btn"),
                ) {
                  Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null)
                  Spacer(Modifier.width(8.dp))
                  Text(
                    "${AmalStrings.get(state.language, "sign_in")} / ${AmalStrings.get(state.language, "sign_up")}",
                    fontWeight = FontWeight.Bold,
                  )
                }
              } else {
                OutlinedButton(
                  onClick = onLogout,
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("settings_auth_btn"),
                ) {
                  Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                  Spacer(Modifier.width(8.dp))
                  Text(AmalStrings.get(state.language, "sign_out"))
                }
              }
            }
          }
        }

        // Google Cloud Sync Card (when Firebase is configured)
        if (cloudAccountContent != null) {
          item {
            cloudAccountContent()
          }
        }

        // Language Card
        item {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = AmalStrings.get(state.language, "settings_language"),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
              )
              LanguageSwitcherBar(current = state.language, onSelect = onLanguageChange)
            }
          }
        }

        // Preferences Toggles (Notifications & Reduced-Data Mode)
        item {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = AmalStrings.get(state.language, "settings_notifications"),
                    style = MaterialTheme.typography.titleSmall,
                  )
                  Text(
                    text = "Show live badge alerts for invites, bank approvals, and security audits",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Switch(
                  checked = state.notificationsEnabled,
                  onCheckedChange = onToggleNotifications,
                  modifier = Modifier.testTag("settings_notifications_switch"),
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = AmalStrings.get(state.language, "reduced_data"),
                    style = MaterialTheme.typography.titleSmall,
                  )
                  Text(
                    text = "Pause menu videos and heavy photos on 2G/3G mobile connections",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Switch(
                  checked = state.reducedDataMode,
                  onCheckedChange = onToggleReducedData,
                  modifier = Modifier.testTag("settings_reduced_data_switch"),
                )
              }
            }
          }
        }

        // Security & Tenant Isolation Summary
        item {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = MintSoft.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, Mint),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(Icons.Rounded.Security, contentDescription = null, tint = Forest)
                Text(
                  text = AmalStrings.get(state.language, "settings_security"),
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = Forest,
                )
              }
              Text(
                text = "• PBKDF2-HMAC-SHA256 salted password hashes & 24h expiring tokens\n" +
                  "• Strict per-business tenant ACLs + immediate staff revocation\n" +
                  "• Public QR DTO strips owner PII, analytics, and subscription tier\n" +
                  "• Two-admin dual approval required for scoped support access",
                style = MaterialTheme.typography.bodySmall,
                color = Forest,
              )
            }
          }
        }

        // Platform Tools & Replay Onboarding
        item {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedButton(
                onClick = onOpenStateSimulator,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(48.dp)
                  .testTag("settings_state_simulator_btn"),
              ) {
                Icon(Icons.Rounded.Tune, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Workspace & Network Mode (${state.effectiveUiStateMode.label})")
              }

              OutlinedButton(
                onClick = onOpenBlueprints,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(48.dp)
                  .testTag("settings_blueprints_btn"),
              ) {
                Icon(Icons.Rounded.AccountTree, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("AMAL Architecture Blueprints")
              }

              OutlinedButton(
                onClick = onReplayOnboarding,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(48.dp)
                  .testTag("settings_replay_onboarding_btn"),
              ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(AmalStrings.get(state.language, "replay_onboarding"))
              }
            }
          }
        }

        item { Spacer(Modifier.height(12.dp)) }
      }
    }
  }
}
