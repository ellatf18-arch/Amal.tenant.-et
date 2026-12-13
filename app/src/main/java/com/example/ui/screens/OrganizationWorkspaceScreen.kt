package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.BusinessProfile
import com.example.model.MemberRole
import com.example.model.OrganizationSummary
import com.example.model.PhaseTag
import com.example.model.SubscriptionPlan
import com.example.model.UserSession
import com.example.ui.components.PhaseBadge
import com.example.ui.theme.ForestCard
import com.example.ui.theme.ForestElevated
import com.example.ui.theme.Gold
import com.example.ui.theme.GoldDarkText
import com.example.ui.theme.Mint
import com.example.ui.theme.TextMutedOnForest

@Composable
fun OrganizationWorkspaceScreen(
  session: UserSession?,
  organizations: List<OrganizationSummary>,
  activeBusiness: BusinessProfile?,
  onOpenAuth: () -> Unit,
  onSwitchBusiness: (String) -> Unit,
  onCreateBranch: (String, String, String, String, String) -> Unit,
) {
  if (session == null) {
    WorkspaceAuthRequiredCard(
      title = "Organization Sign-In Required",
      body = "Sign in as an Organization Admin (e.g. DEMO org.admin@jimma-group.et) to view multi-business and branch structures.",
      onOpenAuth = onOpenAuth,
    )
    return
  }

  val visibleOrgs = organizations.filter { org ->
    org.ownerUserId == session.userId || org.id == session.activeOrganizationId || session.isPlatformAdmin
  }

  var branchName by remember { mutableStateOf("") }
  var branchCode by remember { mutableStateOf("") }
  var branchAddress by remember { mutableStateOf("") }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Surface(shape = RoundedCornerShape(20.dp), color = ForestCard, border = BorderStroke(1.dp, Gold.copy(alpha = 0.6f))) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Rounded.AccountTree, contentDescription = null, tint = Gold)
              Text("Organization & Multi-Branch Domain", style = MaterialTheme.typography.titleMedium, color = Color.White)
            }
            PhaseBadge(PhaseTag.FUTURE)
          }
          Text(
            "Ownership, RBAC Memberships, and Operational Departments are strictly separated. Full multi-branch inventory & finance roll out in Phase 4–5 (PREMIUM++).",
            style = MaterialTheme.typography.bodySmall,
            color = TextMutedOnForest,
          )
        }
      }
    }

    if (visibleOrgs.isEmpty()) {
      item {
        Surface(shape = RoundedCornerShape(18.dp), color = ForestCard, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
          Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("No Organization Hierarchy Linked", style = MaterialTheme.typography.titleSmall, color = Color.White)
            Text(
              "Your current account (${session.email}) operates as a single-business tenant. Upgrade to PREMIUM++ or sign in as org.admin@jimma-group.et to inspect the Jimma Hospitality Group demo.",
              style = MaterialTheme.typography.bodySmall,
              color = TextMutedOnForest,
            )
          }
        }
      }
    } else {
      items(visibleOrgs, key = { it.id }) { org ->
        Surface(shape = RoundedCornerShape(20.dp), color = ForestCard, border = BorderStroke(1.dp, Mint.copy(alpha = 0.45f))) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Rounded.Apartment, contentDescription = null, tint = Mint)
              Column {
                Text(org.name, style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text("Slug: ${org.slug} · ${org.branches.size} branches", style = MaterialTheme.typography.labelSmall, color = Mint)
              }
            }
            org.branches.forEach { br ->
              Surface(shape = RoundedCornerShape(14.dp), color = ForestElevated) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(12.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                      Icon(Icons.Rounded.Business, contentDescription = null, tint = Gold)
                      Text("${br.name} (${br.code})", style = MaterialTheme.typography.titleSmall, color = Color.White)
                    }
                    Text("${br.businessName} · ${br.address} · ${br.departmentCount} depts", style = MaterialTheme.typography.labelSmall, color = TextMutedOnForest)
                  }
                  if (session.activeBusinessId != br.businessId && session.activeRole == MemberRole.ORG_ADMIN) {
                    OutlinedButton(onClick = { onSwitchBusiness(br.businessId) }) {
                      Text("Open")
                    }
                  }
                }
              }
            }

            if (activeBusiness != null && activeBusiness.plan == SubscriptionPlan.PREMIUM_PLUS &&
              (session.activeRole == MemberRole.ORG_ADMIN || session.activeRole == MemberRole.OWNER)
            ) {
              Text("Add Branch (PREMIUM++ Enabled)", style = MaterialTheme.typography.titleSmall, color = Gold)
              OutlinedTextField(value = branchName, onValueChange = { branchName = it }, label = { Text("Branch Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
              OutlinedTextField(value = branchCode, onValueChange = { branchCode = it }, label = { Text("Branch Code (e.g. JIM-02)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
              OutlinedTextField(value = branchAddress, onValueChange = { branchAddress = it }, label = { Text("Address") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
              Button(
                onClick = {
                  onCreateBranch(org.id, activeBusiness.id, branchName, branchCode, branchAddress)
                  if (branchName.isNotBlank()) { branchName = ""; branchCode = ""; branchAddress = "" }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = GoldDarkText),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("create_branch_btn"),
              ) {
                Text("Create Branch", fontWeight = FontWeight.Bold)
              }
            }
          }
        }
      }
    }
  }
}
