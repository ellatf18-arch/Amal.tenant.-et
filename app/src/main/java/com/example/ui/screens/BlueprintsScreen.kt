package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AmalDemoData
import com.example.model.AppLanguage
import com.example.model.BlueprintSection
import com.example.model.ExperienceArea
import com.example.model.PhaseTag
import com.example.ui.components.AmalLogoMark
import com.example.ui.components.PhaseBadge
import com.example.ui.components.QrScanTrendChart
import com.example.ui.theme.CardLight
import com.example.ui.theme.Emerald
import com.example.ui.theme.Forest
import com.example.ui.theme.Gold
import com.example.ui.theme.GoldDarkText
import com.example.ui.theme.Mint
import com.example.ui.theme.NotoSansEthiopicFamily
import com.example.ui.theme.Pine
import com.example.ui.theme.SoftGray
import com.example.ui.theme.WarmOffWhite

@Composable
fun BlueprintsScreen(
  activeSection: BlueprintSection,
  onSelectSection: (BlueprintSection) -> Unit,
  onJumpToExperience: (ExperienceArea, String?) -> Unit,
  onClose: () -> Unit,
) {
  BackHandler { onClose() }

  Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    Row(
      modifier = Modifier.fillMaxWidth().background(Forest).padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = onClose, modifier = Modifier.minimumInteractiveComponentSize()) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to app", tint = Color.White)
      }
      Column {
        Text("AMAL 2027 Architecture Blueprints", style = MaterialTheme.typography.titleMedium, color = Color.White)
        Text("6 Experiences · 3-Lang Matrix · Design System · PostgreSQL RLS", style = MaterialTheme.typography.labelSmall, color = Mint)
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      BlueprintSection.entries.forEach { sec ->
        FilterChip(
          selected = sec == activeSection,
          onClick = { onSelectSection(sec) },
          label = { Text(sec.label) },
          modifier = Modifier.testTag("blueprint_tab_${sec.name}"),
        )
      }
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      when (activeSection) {
        BlueprintSection.DIAGRAM -> item { SixExperienceConnectionDiagram(onJumpToExperience) }
        BlueprintSection.THREE_LANG -> item { ThreeLanguageComparisonView() }
        BlueprintSection.DESIGN_SYSTEM -> item { DesignSystemSheetView() }
        BlueprintSection.PHASE_MAP -> item { PhaseMapView() }
        BlueprintSection.SECURITY_TESTS -> item { SecurityMatrixView() }
        BlueprintSection.INFRASTRUCTURE -> item { InfrastructureView() }
      }
    }
  }
}

@Composable
private fun SixExperienceConnectionDiagram(onJump: (ExperienceArea, String?) -> Unit) {
  val nodes = listOf(
    Triple("1 · Public Site", "Marketing, Pricing, Sign Up & Contact Desk", ExperienceArea.PUBLIC),
    Triple("2 · Customer Experience", "Zero-login Discovery, /m/<slug> Storefront & Direct Pay Info", ExperienceArea.CUSTOMER),
    Triple("3 · Business Workspace", "Owner/Manager Catalog, Photo/Video Media, ISO QR Export & Bank Proof", ExperienceArea.BUSINESS),
    Triple("4 · Staff Workspace", "Invite Claim, MENU_EDITOR vs MANAGER Role Scope & Immediate Revoke", ExperienceArea.EMPLOYEE),
    Triple("5 · Organization Hierarchy", "Organization → Business → Branch → Department Governance (FUTURE)", ExperienceArea.ORGANIZATION),
    Triple("6 · Platform Admin", "Metadata Oversight, Anti-Self-Approval Queue & Dual Support Grants", ExperienceArea.ADMIN),
  )
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Text("Six-Experience Connected Ecosystem", style = MaterialTheme.typography.titleLarge)
    nodes.forEach { (title, desc, area) ->
      Surface(
        modifier = Modifier.fillMaxWidth().clickable { onJump(area, if (area == ExperienceArea.CUSTOMER) "kebena" else null) },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.2.dp, Emerald),
      ) {
        Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          PhaseBadge(area.phase)
        }
      }
    }
  }
}

@Composable
private fun ThreeLanguageComparisonView() {
  val kebena = AmalDemoData.businesses.first()
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Text("3-Language Comparison: Kebena Coffee House", style = MaterialTheme.typography.titleLarge)
    AppLanguage.entries.forEach { lang ->
      Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            "${lang.label} (${lang.shortCode})",
            style = MaterialTheme.typography.titleMedium.copy(
              fontFamily = if (lang == AppLanguage.AM) NotoSansEthiopicFamily else MaterialTheme.typography.titleMedium.fontFamily,
            ),
            color = Emerald,
          )
          kebena.items.take(3).forEach { item ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text(
                item.name.get(lang),
                style = MaterialTheme.typography.bodyMedium.copy(
                  fontFamily = if (lang == AppLanguage.AM) NotoSansEthiopicFamily else MaterialTheme.typography.bodyMedium.fontFamily,
                ),
                modifier = Modifier.weight(1f),
              )
              Text("ETB ${item.priceEtb}", style = MaterialTheme.typography.labelLarge, color = Forest)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DesignSystemSheetView() {
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Text("AMAL 2027 Design System", style = MaterialTheme.typography.titleLarge)
    Surface(shape = RoundedCornerShape(18.dp), color = Forest) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AmalLogoMark(iconSize = 34.dp, lightText = true)
        Text("Forest #08261B · Pine #0F3D2E · Emerald #15803D · Mint #22C55E · Gold #F5B82E", style = MaterialTheme.typography.bodySmall, color = Color.White)
      }
    }
    val swatches = listOf(
      "Forest" to Forest, "Pine" to Pine, "Emerald" to Emerald, "Mint" to Mint,
      "Gold" to Gold, "Off-White" to WarmOffWhite, "Soft Gray" to SoftGray, "Card" to CardLight,
    )
    swatches.chunked(2).forEach { pair ->
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        pair.forEach { (name, color) ->
          Surface(modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Box(modifier = Modifier.size(28.dp).clip(CircleShape).background(color))
              Text(name, style = MaterialTheme.typography.labelMedium)
            }
          }
        }
      }
    }
    QrScanTrendChart(values = listOf(12, 20, 28, 24, 34), labels = listOf("D1", "D2", "D3", "D4", "D5"))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Button(onClick = {}, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = GoldDarkText)) { Text("Primary Gold") }
      OutlinedButton(onClick = {}) { Text("Outline") }
    }
  }
}

@Composable
private fun PhaseMapView() {
  val items = listOf(
    Triple("Digital Menu + ISO-18004 QR MVP", "Storefronts, /m/<slug>, 3-lang catalog, PNG/PDF poster export", PhaseTag.LIVE),
    Triple("Direct Business Payments Display", "Optional Telebirr / CBE Birr / CBE info (non-custodial)", PhaseTag.LIVE),
    Triple("Manual Bank Subscription Verification", "Owner uploads bank ref -> Admin verifies (anti-self-approval)", PhaseTag.LIVE),
    Triple("Online Orders, Tables & Loyalty", "Phase 4–5 customer ordering & reservation modules", PhaseTag.FUTURE),
    Triple("Inventory, Procurement, Finance & Hotel", "Phase 5 enterprise & hotel PMS modules", PhaseTag.FUTURE),
  )
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Text("Commercial MVP Lock vs Roadmap", style = MaterialTheme.typography.titleLarge)
    items.forEach { (title, desc, badge) ->
      Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
        Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          PhaseBadge(badge)
        }
      }
    }
  }
}

@Composable
private fun SecurityMatrixView() {
  val rules = listOf(
    "PBKDF2WithHmacSHA256 password hashing & SHA-256 hashed sessions / reset tokens",
    "Strict AuthorizationGuard RBAC: MENU_EDITOR blocked from analytics, billing, staff & profile edits",
    "Cross-tenant boundary enforcement: activeBusinessId checked on every repository write",
    "PublicStorefrontDto strips analytics, billing, plan tier & owner PII before customer render",
    "Immediate staff revocation terminates active session access on next check & restore",
    "Dual-controlled support access: distinct second Platform Admin approval + auto-expiry + audit trail",
  )
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text("Security & Isolation Controls", style = MaterialTheme.typography.titleLarge)
    rules.forEach { rule ->
      Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
        Text(rule, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth().padding(12.dp))
      }
    }
  }
}

@Composable
private fun InfrastructureView() {
  val lines = listOf(
    "On-Device Persistence: Room SQLite (16 relational tables) + DataStore Preferences",
    "Backend Migrations (Deliverable): /backend/db/migrations/001..003 PostgreSQL 16 + FORCE RLS + NOBYPASSRLS",
    "API Contract (Deliverable): /backend/api/openapi.v1.yaml + Retrofit AmalApiService",
    "Public Mobile-Web Storefront (Deliverable): /web-menu/ (<15 KB standalone HTML/CSS/JS)",
    "QR Standard: Pure-Kotlin ISO/IEC 18004 Byte-mode Level-M encoder + Android PdfDocument A4 export",
  )
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text("PostgreSQL RLS, API & Web Deliverables", style = MaterialTheme.typography.titleLarge)
    lines.forEach { line ->
      Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
        Text(line, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth().padding(12.dp))
      }
    }
  }
}
