package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.core.net.toUri
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.AdminTenantMetadata
import com.example.model.AuditEntry
import com.example.model.BusinessProfile
import com.example.model.PaymentReviewItem
import com.example.model.PhaseTag
import com.example.model.SupportAccessGrant
import com.example.model.UserSession
import com.example.ui.components.AdminQrPreviewCard
import com.example.ui.components.PhaseBadge
import com.example.ui.theme.DangerRed
import com.example.ui.theme.ForestCard
import com.example.ui.theme.ForestElevated
import com.example.ui.theme.Gold
import com.example.ui.theme.GoldDarkText
import com.example.ui.theme.GoldSoft
import com.example.ui.theme.Mint
import com.example.ui.theme.TextMutedOnForest
import com.example.ui.theme.WarningAmber
import com.example.util.Formatters

enum class AdminSubTab(val label: String) {
  OVERVIEW("Overview"),
  QR_LINKS("QR Linker"),
  TENANTS_CONFIG("Tenants (Metadata)"),
  PAYMENTS("Payment Queue"),
  SUPPORT_ACCESS("Dual Support Access"),
  AUDIT_SECURITY("Audit Log"),
}

@Composable
fun PlatformAdminScreen(
  session: UserSession?,
  tenants: List<AdminTenantMetadata>,
  paymentQueue: List<PaymentReviewItem>,
  auditLog: List<AuditEntry>,
  standardLimitDraft: Int,
  supportGrants: List<SupportAccessGrant>,
  inspectedSnapshot: BusinessProfile?,
  nowMillis: Long,
  onOpenAuth: () -> Unit,
  onApprovePayment: (String) -> Unit,
  onRejectPayment: (String, String) -> Unit,
  onUpdateStandardDraft: (Int) -> Unit,
  onRequestSupportAccess: (String, String, Int) -> Unit,
  onApproveSupportAccess: (String) -> Unit,
  onReadSnapshotWithGrant: (String, String) -> Unit,
  onEndSupportAccess: (String) -> Unit,
  onOpenStorefrontMenu: (businessId: String, tableLabel: String?) -> Unit = { _, _ -> },
  onShowToast: (String) -> Unit = {},
) {
  if (session == null || !session.isPlatformAdmin) {
    WorkspaceAuthRequiredCard(
      title = "Platform Admin Authentication Required",
      body = "Sign in with a verified Platform Admin account (e.g. DEMO selam.admin@amal.et or founder.admin@amal.et) to access metadata oversight, bank queue, and dual-controlled support grants.",
      onOpenAuth = onOpenAuth,
    )
    return
  }

  var activeTab by remember { mutableStateOf(AdminSubTab.OVERVIEW) }
  var tenantQuery by remember { mutableStateOf("") }
  var auditFilter by remember { mutableStateOf("") }
  var selectedQrBusinessId by remember(tenants) {
    mutableStateOf(tenants.firstOrNull()?.businessId ?: "kebena")
  }

  Column(modifier = Modifier.fillMaxSize()) {
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      PhaseBadge(PhaseTag.LIVE)
      AdminSubTab.entries.forEach { tab ->
        FilterChip(
          selected = activeTab == tab,
          onClick = { activeTab = tab },
          label = { Text(tab.label) },
          modifier = Modifier.testTag("admin_tab_${tab.name}"),
        )
      }
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize().testTag("admin_content_list"),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      when (activeTab) {
        AdminSubTab.OVERVIEW -> {
          item {
            val pendingPayments = paymentQueue.count { it.status == "PENDING_REVIEW" }
            val activeGrants = supportGrants.count { it.status == "ACTIVE" && it.expiresAtMillis > nowMillis }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Text("AMAL Platform Control Room (${session.email})", style = MaterialTheme.typography.titleLarge, color = Color.White)
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminKpi("Tenants", "${tenants.size}", "${tenants.count { !it.isDemo }} live · ${tenants.count { it.isDemo }} demo", Modifier.weight(1f))
                AdminKpi("Pending Payments", "$pendingPayments", "Manual bank queue", Modifier.weight(1f))
              }
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminKpi("Active Grants", "$activeGrants", "Dual-controlled", Modifier.weight(1f))
                AdminKpi("Audit Events", "${auditLog.size}", "Immutable log", Modifier.weight(1f))
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                  onClick = { activeTab = AdminSubTab.PAYMENTS },
                  colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = GoldDarkText),
                  modifier = Modifier.weight(1f).height(48.dp),
                ) {
                  Text("Payment Queue ($pendingPayments)", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                  onClick = { activeTab = AdminSubTab.SUPPORT_ACCESS },
                  modifier = Modifier.weight(1f).height(48.dp),
                ) {
                  Text("Support Access")
                }
              }
            }
          }
          item {
            AdminQrPreviewCard(
              tenants = tenants,
              selectedBusinessId = selectedQrBusinessId,
              onSelectBusinessId = { selectedQrBusinessId = it },
              onOpenStorefrontMenu = onOpenStorefrontMenu,
              onShowToast = onShowToast,
            )
          }
        }
        AdminSubTab.QR_LINKS -> item {
          AdminQrPreviewCard(
            tenants = tenants,
            selectedBusinessId = selectedQrBusinessId,
            onSelectBusinessId = { selectedQrBusinessId = it },
            onOpenStorefrontMenu = onOpenStorefrontMenu,
            onShowToast = onShowToast,
          )
        }
        AdminSubTab.TENANTS_CONFIG -> {
          item {
            OutlinedTextField(
              value = tenantQuery,
              onValueChange = { tenantQuery = it },
              label = { Text("Search tenants (metadata only)") },
              modifier = Modifier.fillMaxWidth(),
              singleLine = true,
            )
          }
          item {
            Surface(shape = RoundedCornerShape(12.dp), color = ForestElevated) {
              Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.VisibilityOff, contentDescription = null, tint = Gold, modifier = Modifier.size(18.dp))
                Text(
                  "Zero-Trust Metadata Isolation: Admins see name, slug, category, plan & status only — private menus, analytics & receipts stay locked unless a dual-approved grant is active.",
                  style = MaterialTheme.typography.labelSmall,
                  color = Gold,
                )
              }
            }
          }
          items(tenants.filter { it.name.contains(tenantQuery, ignoreCase = true) }, key = { it.businessId }) { t ->
            Surface(shape = RoundedCornerShape(16.dp), color = ForestCard, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(t.name, style = MaterialTheme.typography.titleSmall, color = Color.White)
                  Text("${t.categoryEn} · /m/${t.slug} · ${t.status.name}", style = MaterialTheme.typography.bodySmall, color = TextMutedOnForest)
                }
                Surface(shape = RoundedCornerShape(8.dp), color = Mint.copy(alpha = 0.2f)) {
                  Text(t.plan.displayName, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = Mint, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
                OutlinedButton(
                  onClick = {
                    selectedQrBusinessId = t.businessId
                    activeTab = AdminSubTab.QR_LINKS
                  },
                  modifier = Modifier.height(48.dp).testTag("admin_tenant_qr_btn_${t.businessId}"),
                ) {
                  Text("QR", color = Gold)
                }
              }
            }
          }
          item {
            StandardLimitsDraftEditor(standardLimitDraft, onUpdateStandardDraft)
          }
        }
        AdminSubTab.PAYMENTS -> {
          items(paymentQueue, key = { it.id }) { item ->
            PaymentReviewCard(
              item = item,
              onApprove = { onApprovePayment(item.id) },
              onReject = { reason -> onRejectPayment(item.id, reason) },
            )
          }
        }
        AdminSubTab.SUPPORT_ACCESS -> {
          item {
            SupportAccessSection(
              session = session,
              tenants = tenants,
              grants = supportGrants,
              inspectedSnapshot = inspectedSnapshot,
              nowMillis = nowMillis,
              onRequestGrant = onRequestSupportAccess,
              onApproveGrant = onApproveSupportAccess,
              onReadSnapshot = onReadSnapshotWithGrant,
              onEndGrant = onEndSupportAccess,
            )
          }
        }
        AdminSubTab.AUDIT_SECURITY -> {
          item {
            Surface(shape = RoundedCornerShape(18.dp), color = ForestCard, border = BorderStroke(1.dp, WarningAmber)) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  Icon(Icons.Rounded.Security, contentDescription = null, tint = Gold)
                  Text("Zero-Trust Security Audit Stream", style = MaterialTheme.typography.titleSmall, color = Color.White)
                }
                Text("All timestamps in Africa/Addis_Ababa (EAT). Sensitive admin actions, revocations, and support inspections are logged.", style = MaterialTheme.typography.bodySmall, color = TextMutedOnForest)
              }
            }
          }
          item {
            OutlinedTextField(
              value = auditFilter,
              onValueChange = { auditFilter = it },
              label = { Text("Filter audit log (actor, action, target)") },
              modifier = Modifier.fillMaxWidth(),
              singleLine = true,
            )
          }
          items(
            auditLog.filter {
              auditFilter.isBlank() ||
                it.actorEmail.contains(auditFilter, ignoreCase = true) ||
                it.action.contains(auditFilter, ignoreCase = true) ||
                it.target.contains(auditFilter, ignoreCase = true)
            },
            key = { it.id },
          ) { entry ->
            Surface(shape = RoundedCornerShape(14.dp), color = ForestCard, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
              Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  Text(entry.actorEmail, style = MaterialTheme.typography.labelMedium, color = Mint)
                  Text(Formatters.formatAddisTime(entry.timestampMillis), style = MaterialTheme.typography.labelSmall, color = TextMutedOnForest)
                }
                Text(entry.action, style = MaterialTheme.typography.bodySmall, color = Color.White)
                Text("Target: ${entry.target} · IP: ${entry.sourceIp}", style = MaterialTheme.typography.labelSmall, color = Gold)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AdminKpi(label: String, value: String, hint: String, modifier: Modifier = Modifier) {
  Surface(modifier = modifier, shape = RoundedCornerShape(16.dp), color = ForestCard, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Text(label, style = MaterialTheme.typography.labelSmall, color = TextMutedOnForest)
      Text(value, style = MaterialTheme.typography.headlineSmall, color = Mint)
      Text(hint, style = MaterialTheme.typography.labelSmall, color = Gold)
    }
  }
}

@Composable
private fun StandardLimitsDraftEditor(currentDraft: Int, onSaveDraft: (Int) -> Unit) {
  var sliderVal by remember(currentDraft) { mutableIntStateOf(currentDraft) }
  Surface(shape = RoundedCornerShape(18.dp), color = ForestCard, border = BorderStroke(1.dp, Gold.copy(alpha = 0.6f))) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text("STANDARD Plan Max Products Config", style = MaterialTheme.typography.titleMedium, color = Color.White)
      Text("Current Draft Limit: $sliderVal products", style = MaterialTheme.typography.bodyMedium, color = Mint)
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(25, 30, 40, 50).forEach { limit ->
          FilterChip(selected = sliderVal == limit, onClick = { sliderVal = limit }, label = { Text("$limit") })
        }
      }
      Button(onClick = { onSaveDraft(sliderVal) }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
        Text("Apply Draft Limit")
      }
    }
  }
}

@Composable
private fun PaymentReviewCard(
  item: PaymentReviewItem,
  onApprove: () -> Unit,
  onReject: (String) -> Unit,
) {
  var rejectReason by remember { mutableStateOf("Reference mismatch") }
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = ForestCard,
    border = BorderStroke(1.dp, if (item.hasDuplicateWarning) WarningAmber else MaterialTheme.colorScheme.outline),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Column(modifier = Modifier.weight(1f)) {
          Text(item.businessName, style = MaterialTheme.typography.titleMedium, color = Color.White)
          Text("Target: ${item.requestedPlan.displayName} · ${item.amountEtb}", style = MaterialTheme.typography.labelMedium, color = Mint)
        }
        Surface(shape = RoundedCornerShape(8.dp), color = ForestElevated) {
          Text(item.status, style = MaterialTheme.typography.labelSmall, color = Gold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
        }
      }
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.AutoMirrored.Rounded.ReceiptLong, contentDescription = null, tint = TextMutedOnForest, modifier = Modifier.size(18.dp))
        Text("Ref: ${item.referenceCode} · ${item.bankName} · ${Formatters.formatAddisTime(item.submittedAtMillis)}", style = MaterialTheme.typography.bodySmall, color = Color.White)
      }
      if (!item.receiptImageUri.isNullOrBlank()) {
        AsyncImage(
          model = item.receiptImageUri.toUri(),
          contentDescription = "Receipt screenshot",
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(12.dp)),
        )
      }
      if (item.hasDuplicateWarning) {
        Surface(shape = RoundedCornerShape(10.dp), color = GoldSoft) {
          Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(18.dp))
            Text("Duplicate Reference Detected: Check ledger carefully before approving.", style = MaterialTheme.typography.labelSmall, color = GoldDarkText)
          }
        }
      }
      if (item.status == "PENDING_REVIEW") {
        OutlinedTextField(
          value = rejectReason,
          onValueChange = { rejectReason = it },
          label = { Text("Reject reason (mandatory if rejecting)") },
          modifier = Modifier.fillMaxWidth(),
          singleLine = true,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(
            onClick = onApprove,
            colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Color(0xFF08261B)),
            modifier = Modifier.weight(1f).height(48.dp).testTag("approve_payment_${item.id}"),
          ) {
            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Approve", fontWeight = FontWeight.Bold)
          }
          OutlinedButton(
            onClick = { onReject(rejectReason) },
            modifier = Modifier.weight(1f).height(48.dp),
          ) {
            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp), tint = DangerRed)
            Spacer(Modifier.width(4.dp))
            Text("Reject", color = DangerRed)
          }
        }
      } else if (item.rejectionReason != null) {
        Text("Rejected: ${item.rejectionReason}", style = MaterialTheme.typography.labelSmall, color = DangerRed)
      }
    }
  }
}

@Composable
private fun SupportAccessSection(
  session: UserSession,
  tenants: List<AdminTenantMetadata>,
  grants: List<SupportAccessGrant>,
  inspectedSnapshot: BusinessProfile?,
  nowMillis: Long,
  onRequestGrant: (String, String, Int) -> Unit,
  onApproveGrant: (String) -> Unit,
  onReadSnapshot: (String, String) -> Unit,
  onEndGrant: (String) -> Unit,
) {
  var selectedBizId by remember(tenants) { mutableStateOf(tenants.firstOrNull()?.businessId ?: "kebena") }
  var reason by remember { mutableStateOf("Owner requested menu category recovery") }
  var duration by remember { mutableIntStateOf(30) }

  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Surface(shape = RoundedCornerShape(18.dp), color = ForestElevated, border = BorderStroke(1.dp, Gold)) {
      Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Dual-Controlled Support Policy", style = MaterialTheme.typography.titleSmall, color = Gold)
        Text(
          "Step 1: Admin 1 requests time-boxed access with a ticket reason.\nStep 2: A distinct second Admin (e.g. founder.admin@amal.et) must approve.\nStep 3: Scoped read-only inspection auto-expires and logs every read.",
          style = MaterialTheme.typography.labelSmall,
          color = Color.White,
        )
      }
    }

    if (inspectedSnapshot != null) {
      Surface(shape = RoundedCornerShape(18.dp), color = ForestCard, border = BorderStroke(1.5.dp, Mint)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("Scoped Read-Only Tenant Snapshot: ${inspectedSnapshot.name}", style = MaterialTheme.typography.titleSmall, color = Mint)
          Text("Plan: ${inspectedSnapshot.plan.displayName} · Items: ${inspectedSnapshot.items.size} · 7d Scans: ${inspectedSnapshot.qrScans7d}", style = MaterialTheme.typography.bodySmall, color = Color.White)
          inspectedSnapshot.items.take(4).forEach {
            Text("• ${it.name.en} — ${Formatters.formatEtb(it.priceEtb)}", style = MaterialTheme.typography.labelSmall, color = TextMutedOnForest)
          }
        }
      }
    }

    grants.forEach { grant ->
      val remainingSec = ((grant.expiresAtMillis - nowMillis) / 1000L).coerceAtLeast(0L)
      val canApprove = grant.status == "PENDING_APPROVAL" && grant.requesterUserId != session.userId
      val canInspect = grant.status == "ACTIVE" && grant.requesterUserId == session.userId && remainingSec > 0
      Surface(shape = RoundedCornerShape(16.dp), color = ForestCard, border = BorderStroke(1.dp, if (grant.status == "ACTIVE") Mint else Gold)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Icon(Icons.Rounded.Timer, contentDescription = null, tint = Gold)
              Text("${grant.businessName} · ${grant.status}", style = MaterialTheme.typography.titleSmall, color = Color.White)
            }
            if (grant.status == "ACTIVE") {
              Text("${remainingSec / 60}m ${remainingSec % 60}s", style = MaterialTheme.typography.labelLarge, color = Mint)
            }
          }
          Text("Requested by: ${grant.requesterEmail} · Reason: ${grant.reason}", style = MaterialTheme.typography.bodySmall, color = TextMutedOnForest)
          grant.approverEmail?.let { Text("Approved by distinct admin: $it", style = MaterialTheme.typography.labelSmall, color = Mint) }
          if (grant.status == "PENDING_APPROVAL" && !canApprove) {
            Text("Awaiting approval from a distinct second Platform Admin (sign in as founder.admin@amal.et to approve).", style = MaterialTheme.typography.labelSmall, color = Gold)
          }
          if (canApprove) {
            Button(
              onClick = { onApproveGrant(grant.id) },
              colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Color(0xFF08261B)),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("approve_support_grant_${grant.id}"),
            ) {
              Text("Approve as Distinct Second Admin", fontWeight = FontWeight.Bold)
            }
          }
          if (canInspect) {
            Button(
              onClick = { onReadSnapshot(grant.businessId, grant.id) },
              colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = GoldDarkText),
              modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
              Icon(Icons.Rounded.Visibility, contentDescription = null)
              Spacer(Modifier.width(6.dp))
              Text("Open Scoped Read-Only Snapshot", fontWeight = FontWeight.Bold)
            }
          }
          if (grant.status == "ACTIVE" || grant.status == "PENDING_APPROVAL") {
            OutlinedButton(onClick = { onEndGrant(grant.id) }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
              Text("Revoke / Close Grant")
            }
          }
        }
      }
    }

    Surface(shape = RoundedCornerShape(20.dp), color = ForestCard, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Rounded.SupportAgent, contentDescription = null, tint = Mint)
          Text("Request Support Access", style = MaterialTheme.typography.titleMedium, color = Color.White)
        }
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          tenants.forEach { t ->
            FilterChip(selected = selectedBizId == t.businessId, onClick = { selectedBizId = t.businessId }, label = { Text(t.name) })
          }
        }
        OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Ticket reason (mandatory)") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(15, 30, 60).forEach { m ->
            FilterChip(selected = duration == m, onClick = { duration = m }, label = { Text("${m}m") })
          }
        }
        Button(
          onClick = { onRequestGrant(selectedBizId, reason, duration) },
          colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = GoldDarkText),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("grant_support_access_btn"),
        ) {
          Text("Submit Support Access Request", fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}
