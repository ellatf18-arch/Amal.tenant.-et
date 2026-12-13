package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.BusinessProfile
import com.example.model.MemberRole
import com.example.model.PhaseTag
import com.example.model.StaffMemberRecord
import com.example.model.UserSession
import com.example.ui.components.PhaseBadge
import com.example.ui.theme.DangerRed
import com.example.ui.theme.ForestCard
import com.example.ui.theme.ForestElevated
import com.example.ui.theme.Gold
import com.example.ui.theme.GoldDarkText
import com.example.ui.theme.Mint
import com.example.ui.theme.TextMutedOnForest
import com.example.util.Formatters

@Composable
fun EmployeeWorkspaceScreen(
  session: UserSession?,
  assignedBusiness: BusinessProfile?,
  allBusinesses: List<BusinessProfile>,
  staffMembers: List<StaffMemberRecord>,
  language: AppLanguage,
  onOpenAuth: () -> Unit,
  onClaimInvitation: (String) -> Unit,
  onToggleAvailability: (String, String) -> Unit,
) {
  if (session == null) {
    WorkspaceAuthRequiredCard(
      title = "Staff Sign-In Required",
      body = "Sign in with the email address invited by your business owner. Staff access is strictly tenant-scoped and never self-selected.",
      onOpenAuth = onOpenAuth,
    )
    return
  }

  val myMemberships = staffMembers.filter { it.userEmail.equals(session.email, ignoreCase = true) }
  val pendingInvites = myMemberships.filter { it.status == "PENDING" }
  val revokedOnly = myMemberships.isNotEmpty() && myMemberships.all { it.status == "REVOKED" }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    if (pendingInvites.isNotEmpty()) {
      items(pendingInvites, key = { it.membershipId }) { invite ->
        val bizName = allBusinesses.find { it.id == invite.businessId }?.name ?: invite.businessId
        Surface(shape = RoundedCornerShape(20.dp), color = ForestCard, border = BorderStroke(1.5.dp, Mint)) {
          Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Rounded.MailOutline, contentDescription = null, tint = Gold)
              Text("Pending Staff Invitation", style = MaterialTheme.typography.titleMedium, color = Color.White)
            }
            Text(
              "You are invited to $bizName as ${invite.role.title.get(language)}.",
              style = MaterialTheme.typography.bodyMedium,
              color = Mint,
            )
            Button(
              onClick = { onClaimInvitation(invite.membershipId) },
              colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = GoldDarkText),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("claim_invite_${invite.membershipId}"),
            ) {
              Text("Accept Invitation", fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }

    if (session.activeRole == MemberRole.REVOKED || revokedOnly) {
      item {
        Surface(shape = RoundedCornerShape(22.dp), color = ForestCard, border = BorderStroke(1.5.dp, DangerRed)) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier = Modifier.size(56.dp).clip(CircleShape).background(DangerRed.copy(alpha = 0.2f)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Rounded.Block, contentDescription = null, tint = DangerRed, modifier = Modifier.size(32.dp))
            }
            Text("Access Revoked", style = MaterialTheme.typography.headlineSmall, color = Color.White)
            Text(
              "Your staff membership has been revoked by the business owner. All protected operations are blocked immediately.",
              style = MaterialTheme.typography.bodyMedium,
              color = TextMutedOnForest,
            )
          }
        }
      }
    } else if (assignedBusiness != null && (session.activeRole == MemberRole.MENU_EDITOR || session.activeRole == MemberRole.MANAGER || session.activeRole == MemberRole.OWNER)) {
      item {
        Surface(shape = RoundedCornerShape(20.dp), color = ForestCard, border = BorderStroke(1.dp, Mint.copy(alpha = 0.45f))) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Text(assignedBusiness.name, style = MaterialTheme.typography.titleMedium, color = Mint)
              PhaseBadge(PhaseTag.LIVE)
            }
            Text(
              "Signed in: ${session.fullName} · Role: ${session.activeRole.title.get(language)}",
              style = MaterialTheme.typography.bodySmall,
              color = Color.White,
            )
            Surface(shape = RoundedCornerShape(10.dp), color = ForestElevated) {
              Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = Gold, modifier = Modifier.size(18.dp))
                Text(session.activeRole.permissionsSummary, style = MaterialTheme.typography.labelSmall, color = Gold)
              }
            }
          }
        }
      }

      // MANAGER sees 7d QR scans; MENU_EDITOR does NOT
      if (session.activeRole == MemberRole.MANAGER || session.activeRole == MemberRole.OWNER) {
        item {
          Surface(shape = RoundedCornerShape(18.dp), color = ForestCard, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
            Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
              Column {
                Text("QR Scans (7d)", style = MaterialTheme.typography.labelSmall, color = TextMutedOnForest)
                Text("${assignedBusiness.qrScans7d}", style = MaterialTheme.typography.headlineSmall, color = Mint)
              }
              Column(horizontalAlignment = Alignment.End) {
                Text("Catalog Items", style = MaterialTheme.typography.labelSmall, color = TextMutedOnForest)
                Text("${assignedBusiness.items.size}", style = MaterialTheme.typography.headlineSmall, color = Color.White)
              }
            }
          }
        }
      }

      item {
        Surface(shape = RoundedCornerShape(18.dp), color = ForestCard, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Menu Availability (Tenant-Scoped)", style = MaterialTheme.typography.titleMedium, color = Color.White)
            assignedBusiness.items.forEach { item ->
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(item.name.get(language), style = MaterialTheme.typography.bodyMedium, color = Color.White)
                  Text(Formatters.formatEtb(item.priceEtb), style = MaterialTheme.typography.labelSmall, color = Mint)
                }
                Switch(
                  checked = item.isAvailable,
                  onCheckedChange = { onToggleAvailability(assignedBusiness.id, item.id) },
                )
              }
            }
          }
        }
      }

      item {
        Surface(shape = RoundedCornerShape(18.dp), color = ForestCard, border = BorderStroke(1.dp, Gold.copy(alpha = 0.5f))) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Text("Staff Operations Previews", style = MaterialTheme.typography.titleMedium, color = Gold)
              PhaseBadge(PhaseTag.FUTURE)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Rounded.CalendarToday, contentDescription = null, tint = TextMutedOnForest, modifier = Modifier.size(18.dp))
              Text("Shift Schedule & Attendance — Coming later", style = MaterialTheme.typography.bodySmall, color = Color.White)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Rounded.TaskAlt, contentDescription = null, tint = TextMutedOnForest, modifier = Modifier.size(18.dp))
              Text("Opening Checklist & Station Tasks — Coming later", style = MaterialTheme.typography.bodySmall, color = Color.White)
            }
          }
        }
      }
    } else if (pendingInvites.isEmpty()) {
      item {
        Surface(shape = RoundedCornerShape(20.dp), color = ForestCard, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
          Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("No Staff Assignment Found", style = MaterialTheme.typography.titleMedium, color = Color.White)
            Text("Ask your business owner to invite ${session.email} from Business → Team.", style = MaterialTheme.typography.bodySmall, color = TextMutedOnForest)
          }
        }
      }
    }
  }
}
