package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Fastfood
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocalBar
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.VerifiedUser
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AmalDemoData
import com.example.model.AppLanguage
import com.example.model.LocalizedText
import com.example.model.PhaseTag
import com.example.model.PlanEntitlement
import com.example.model.SubscriptionPlan
import com.example.ui.components.AmalLogoMark
import com.example.ui.components.PhaseBadge
import com.example.ui.localization.AmalStrings
import com.example.ui.theme.Emerald
import com.example.ui.theme.Forest
import com.example.ui.theme.Gold
import com.example.ui.theme.GoldDarkText
import com.example.ui.theme.GoldSoft
import com.example.ui.theme.Mint
import com.example.ui.theme.MintSoft
import com.example.ui.theme.Pine
import com.example.util.Formatters

private enum class PublicSubTab(val label: LocalizedText) {
  HOME(LocalizedText("Home", "መነሻ", "Mana")),
  FOR_CUSTOMERS(LocalizedText("For Customers", "ለደንበኞች", "Maamiltootaaf")),
  FOR_BUSINESSES(LocalizedText("For Businesses", "ለንግዶች", "Daldalaaf")),
  PRICING(LocalizedText("Pricing", "ዋጋ", "Gatii")),
  CONTACT_LEGAL(LocalizedText("Help & Legal", "እገዛ እና ህግ", "Gargaarsa")),
}

@Composable
fun PublicSiteScreen(
  language: AppLanguage,
  planEntitlements: Map<SubscriptionPlan, PlanEntitlement>,
  isSignedIn: Boolean,
  onOpenAuth: () -> Unit,
  onSeeDemoStorefront: () -> Unit,
  onSubmitInquiry: (String, String, String) -> Unit,
) {
  var selectedSubTab by remember { mutableStateOf(PublicSubTab.HOME) }

  Column(modifier = Modifier.fillMaxSize()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 16.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      PhaseBadge(phase = PhaseTag.LIVE)
      PublicSubTab.entries.forEach { tab ->
        FilterChip(
          selected = selectedSubTab == tab,
          onClick = { selectedSubTab = tab },
          label = { Text(tab.label.get(language)) },
          modifier = Modifier.testTag("public_tab_${tab.name}"),
        )
      }
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      when (selectedSubTab) {
        PublicSubTab.HOME -> {
          item {
            HeroSection(
              language = language,
              isSignedIn = isSignedIn,
              onStartFree = onOpenAuth,
              onSeeDemo = onSeeDemoStorefront,
            )
          }
          item { SevenCategoriesSection(language, onSeeDemoStorefront) }
          item { ThreeStepHowItWorksSection(language) }
          item { TrustStripSection(language) }
          item {
            PricingTeaserCard(
              language = language,
              onSeeFullPricing = { selectedSubTab = PublicSubTab.PRICING },
            )
          }
        }
        PublicSubTab.FOR_CUSTOMERS -> {
          item { CustomerExplainerSection(language, onSeeDemoStorefront) }
        }
        PublicSubTab.FOR_BUSINESSES -> {
          item { SevenCategoriesSection(language, onSeeDemoStorefront) }
          item { ThreeStepHowItWorksSection(language) }
          item { HonestPhaseComparisonSection(language) }
        }
        PublicSubTab.PRICING -> {
          item {
            PricingComparisonSection(
              planEntitlements = planEntitlements,
              onChoosePlan = onOpenAuth,
            )
          }
        }
        PublicSubTab.CONTACT_LEGAL -> {
          item { AboutHelpLegalSection(onSubmitInquiry) }
        }
      }
    }
  }
}

@Composable
private fun HeroSection(
  language: AppLanguage,
  isSignedIn: Boolean,
  onStartFree: () -> Unit,
  onSeeDemo: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(24.dp),
    color = Forest,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier
        .background(Brush.linearGradient(listOf(Forest, Pine, Color(0xFF134B36))))
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(shape = RoundedCornerShape(99.dp), color = Color.White.copy(alpha = 0.12f)) {
          Text(
            text = "Jimma, Oromia · Ethiopia → Global",
            style = MaterialTheme.typography.labelSmall,
            color = Mint,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }
        AmalLogoMark(iconSize = 24.dp, lightText = true)
      }

      Text(
        text = AmalStrings.get(language, "tagline"),
        style = MaterialTheme.typography.displaySmall,
        color = Color.White,
      )

      Text(
        text = when (language) {
          AppLanguage.EN -> "Launch a fast, 3-language Digital Menu & printable QR storefront for your restaurant, coffee house, bakery, juice bar, or hotel on Amal.et."
          AppLanguage.AM -> "ለምግብ ቤትዎ፣ ቡና ቤትዎ፣ ዳቦ ቤትዎ ወይም ሆቴልዎ ባለ 3 ቋንቋ ዲጂታል ሜኑ እና የQR መለያ በደቂቃዎች ይፍጠሩ።"
          AppLanguage.OM -> "Mana nyaataa, mana bunaa, mana daabboo ykn hoteela keessaniif meenuu QR afaan 3 saffisaan qopheessaa."
        },
        style = MaterialTheme.typography.bodyMedium,
        color = Color(0xFFD1EAE0),
      )

      Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFFFAF9F5),
        border = BorderStroke(2.dp, Mint.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text(
                text = "Kebena Coffee House · Jimma",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = Forest,
              )
              Text(
                text = "DEMO storefront · Zero-login QR menu · ETB currency",
                style = MaterialTheme.typography.labelSmall,
                color = Emerald,
              )
            }
            Surface(shape = RoundedCornerShape(8.dp), color = MintSoft) {
              Text(
                "QR LIVE",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = Forest,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniMockMenuPill("Macchiato", Formatters.formatEtb(55), Modifier.weight(1f))
            MiniMockMenuPill("Spris", Formatters.formatEtb(60), Modifier.weight(1f))
            MiniMockMenuPill("Sambusa", Formatters.formatEtb(25), Modifier.weight(1f))
          }
        }
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
          onClick = onStartFree,
          colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = GoldDarkText),
          modifier = Modifier.weight(1f).height(48.dp).testTag("hero_start_free_btn"),
        ) {
          Text(
            if (isSignedIn) "Account & Tenants" else AmalStrings.get(language, "start_free"),
            fontWeight = FontWeight.Bold,
          )
        }
        OutlinedButton(
          onClick = onSeeDemo,
          border = BorderStroke(1.5.dp, Mint),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
          modifier = Modifier.weight(1f).height(48.dp).testTag("hero_see_demo_btn"),
        ) {
          Text(AmalStrings.get(language, "see_demo"))
        }
      }
    }
  }
}

@Composable
private fun MiniMockMenuPill(name: String, price: String, modifier: Modifier = Modifier) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(12.dp),
    color = Color.White,
    border = BorderStroke(1.dp, Color(0xFFDDE5DF)),
  ) {
    Column(modifier = Modifier.padding(8.dp)) {
      Text(name, style = MaterialTheme.typography.labelMedium, color = Forest, maxLines = 1)
      Text(price, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = Emerald)
    }
  }
}

@Composable
private fun SevenCategoriesSection(language: AppLanguage, onExplore: () -> Unit) {
  val icons: List<ImageVector> = listOf(
    Icons.Rounded.Coffee,
    Icons.Rounded.Restaurant,
    Icons.Rounded.Hotel,
    Icons.Rounded.LocalBar,
    Icons.Rounded.Fastfood,
    Icons.Rounded.Storefront,
    Icons.Rounded.Restaurant,
  )
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Text(
      text = when (language) {
        AppLanguage.EN -> "Built for 7 hospitality & food categories"
        AppLanguage.AM -> "ለ7 የምግብ እና መስተንግዶ ዘርፎች የተዘጋጀ"
        AppLanguage.OM -> "Gosa daldala nyaataa fi keessummeessuu 7f"
      },
      style = MaterialTheme.typography.titleLarge,
    )
    AmalDemoData.sevenCategories.chunked(2).forEachIndexed { rowIdx, pair ->
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        pair.forEachIndexed { colIdx, cat ->
          val icon = icons[(rowIdx * 2 + colIdx).coerceAtMost(icons.lastIndex)]
          Surface(
            modifier = Modifier.weight(1f).clickable { onExplore() },
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Box(
                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(MintSoft),
                contentAlignment = Alignment.Center,
              ) {
                Icon(icon, contentDescription = null, tint = Emerald, modifier = Modifier.size(20.dp))
              }
              Text(cat.get(language), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            }
          }
        }
        if (pair.size == 1) Spacer(Modifier.weight(1f))
      }
    }
  }
}

@Composable
private fun ThreeStepHowItWorksSection(language: AppLanguage) {
  val steps = listOf(
    Triple("1", LocalizedText("Create isolated storefront", "የተለየ መደብር ይፍጠሩ", "Suuqii addaa uumi"), "Add name, Jimma address, hours & direct payment info"),
    Triple("2", LocalizedText("Build multilingual catalog", "ባለ 3 ቋንቋ ሜኑ ያክሉ", "Meenuu afaan 3 dabali"), "ETB prices, fasting tags, photos & optional promo videos"),
    Triple("3", LocalizedText("Export scannable QR poster", "QR ፖስተር ያትሙ", "Poostarii QR maxxansi"), "Real ISO-18004 PNG/PDF pointing to https://amal.et/m/<slug>"),
  )
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = when (language) {
            AppLanguage.EN -> "How AMAL MVP works in 3 steps"
            AppLanguage.AM -> "አመል በ3 ቀላል ደረጃዎች"
            AppLanguage.OM -> "Akkaataa AMAL itti hojjetu"
          },
          style = MaterialTheme.typography.titleMedium,
        )
        Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = Emerald)
      }
      steps.forEach { (num, title, subtitle) ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          Box(modifier = Modifier.size(32.dp).clip(CircleShape).background(Forest), contentAlignment = Alignment.Center) {
            Text(num, style = MaterialTheme.typography.labelLarge, color = Gold)
          }
          Column {
            Text(title.get(language), style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }
    }
  }
}

@Composable
private fun TrustStripSection(language: AppLanguage) {
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MintSoft.copy(alpha = 0.65f),
    border = BorderStroke(1.dp, Mint.copy(alpha = 0.35f)),
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      TrustRow(Icons.Rounded.VerifiedUser, "Tenant-isolated RBAC & zero-trust privacy across businesses")
      TrustRow(Icons.Rounded.Language, "Full English, አማርኛ & Afaan Oromo menu & UI translation")
      TrustRow(Icons.Rounded.SignalCellularAlt, "2G/3G Reduced-Data Mode & offline Room caching built in")
    }
  }
}

@Composable
private fun TrustRow(icon: ImageVector, text: String) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    Icon(icon, contentDescription = null, tint = Emerald, modifier = Modifier.size(20.dp))
    Text(text, style = MaterialTheme.typography.bodySmall, color = Forest)
  }
}

@Composable
private fun PricingTeaserCard(language: AppLanguage, onSeeFullPricing: () -> Unit) {
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("Local subscription plans (ETB)", style = MaterialTheme.typography.titleMedium)
        Surface(shape = RoundedCornerShape(6.dp), color = GoldSoft) {
          Text("Configurable pilot", style = MaterialTheme.typography.labelSmall, color = GoldDarkText, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
        }
      }
      Text(
        "Start free on STANDARD. Paid upgrades require manual Ethiopian bank transfer & human AMAL admin verification.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      OutlinedButton(onClick = onSeeFullPricing, modifier = Modifier.fillMaxWidth().height(48.dp)) {
        Text("Compare STANDARD, PREMIUM & PREMIUM++")
      }
    }
  }
}

@Composable
private fun CustomerExplainerSection(language: AppLanguage, onOpenDiscovery: () -> Unit) {
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Text("Zero-Registration QR Experience", style = MaterialTheme.typography.titleLarge)
      Text(
        "Guests scan a table QR code on their phone browser (/m/<slug>) or inside the AMAL app — no compulsory sign-up, instant language switching, fasting/non-fasting filters, and direct Telebirr / CBE payment details.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Button(
        onClick = onOpenDiscovery,
        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = GoldDarkText),
        modifier = Modifier.fillMaxWidth().height(48.dp),
      ) {
        Text(AmalStrings.get(language, "see_demo"), fontWeight = FontWeight.Bold)
      }
    }
  }
}

@Composable
private fun HonestPhaseComparisonSection(language: AppLanguage) {
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text("Commercial MVP Lock vs Future Ecosystem", style = MaterialTheme.typography.titleMedium)
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Digital Menu + Scannable QR Posters", style = MaterialTheme.typography.bodyMedium)
        PhaseBadge(PhaseTag.LIVE)
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("3-Language Menu + Fasting Tags + Direct Pay Info", style = MaterialTheme.typography.bodyMedium)
        PhaseBadge(PhaseTag.LIVE)
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("QR Analytics, Team Invites & Bank Review", style = MaterialTheme.typography.bodyMedium)
        PhaseBadge(PhaseTag.LIVE)
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Online Ordering, Tables & Loyalty", style = MaterialTheme.typography.bodyMedium)
        PhaseBadge(PhaseTag.FUTURE)
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Branches, Inventory, Procurement & Hotel Ops", style = MaterialTheme.typography.bodyMedium)
        PhaseBadge(PhaseTag.FUTURE)
      }
    }
  }
}

@Composable
private fun PricingComparisonSection(
  planEntitlements: Map<SubscriptionPlan, PlanEntitlement>,
  onChoosePlan: () -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Surface(shape = RoundedCornerShape(12.dp), color = GoldSoft) {
      Text(
        "AMAL does NOT process customer food payments. Businesses display optional direct Telebirr/CBE details; platform upgrades use manual bank receipt verification.",
        style = MaterialTheme.typography.labelMedium,
        color = GoldDarkText,
        modifier = Modifier.padding(12.dp),
      )
    }
    SubscriptionPlan.entries.forEach { plan ->
      val ent = planEntitlements[plan]
      val isHighlight = plan == SubscriptionPlan.PREMIUM
      Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (isHighlight) Forest else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, if (isHighlight) Gold else MaterialTheme.colorScheme.outline),
      ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
              plan.displayName,
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = if (isHighlight) Gold else MaterialTheme.colorScheme.onSurface,
            )
            PhaseBadge(if (plan == SubscriptionPlan.PREMIUM_PLUS) PhaseTag.FUTURE else PhaseTag.LIVE)
          }
          Text(
            "${Formatters.formatEtbNullable(ent?.monthlyPriceEtb)} · Up to ${ent?.maxProducts ?: 30} products",
            style = MaterialTheme.typography.titleSmall,
            color = if (isHighlight) Color.White else MaterialTheme.colorScheme.primary,
          )
          val bullets = when (plan) {
            SubscriptionPlan.STANDARD -> listOf("Digital storefront + QR poster PNG/PDF", "3 languages (EN / አማ / OM)", "Basic QR storefront")
            SubscriptionPlan.PREMIUM -> listOf("${ent?.maxProducts ?: 150} products & ${ent?.maxVideos ?: 15} promo videos", "7d/30d scan analytics + custom QR", "Manual bank payment verification")
            SubscriptionPlan.PREMIUM_PLUS -> listOf("Multi-branch (${ent?.maxBranches ?: 10} max) & organization tree", "Future: Inventory, Procurement & Finance", "Future: Hotel room operations")
          }
          bullets.forEach { b ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Mint, modifier = Modifier.size(16.dp))
              Text(b, style = MaterialTheme.typography.bodySmall, color = if (isHighlight) Color(0xFFD1EAE0) else MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
          Button(
            onClick = onChoosePlan,
            colors = ButtonDefaults.buttonColors(
              containerColor = if (isHighlight) Gold else MaterialTheme.colorScheme.primary,
              contentColor = if (isHighlight) GoldDarkText else MaterialTheme.colorScheme.onPrimary,
            ),
            modifier = Modifier.fillMaxWidth().height(48.dp),
          ) {
            Text(if (plan == SubscriptionPlan.STANDARD) "Start Free" else "Sign In to Upgrade")
          }
        }
      }
    }
  }
}

@Composable
private fun AboutHelpLegalSection(onSubmitInquiry: (String, String, String) -> Unit) {
  var name by remember { mutableStateOf("") }
  var email by remember { mutableStateOf("") }
  var message by remember { mutableStateOf("") }

  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("About AMAL (أمل — Hope)", style = MaterialTheme.typography.titleMedium)
        Text(
          "AMAL empowers food and hospitality businesses starting in Jimma, Oromia, Ethiopia with clean multilingual digital menus and print-ready QR experiences.",
          style = MaterialTheme.typography.bodyMedium,
        )
      }
    }

    Surface(
      shape = RoundedCornerShape(20.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Contact Jimma Onboarding Desk", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Your name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email address") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = message, onValueChange = { message = it }, label = { Text("How can we help?") }, modifier = Modifier.fillMaxWidth())
        Button(
          onClick = {
            onSubmitInquiry(name, email, message)
            if (name.isNotBlank() && Formatters.isValidEmail(email) && message.length >= 5) {
              name = ""; email = ""; message = ""
            }
          },
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("submit_public_inquiry_btn"),
        ) {
          Text("Send Inquiry")
        }
      }
    }

    Surface(
      shape = RoundedCornerShape(20.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Privacy, Payments & Zero-Trust Policy", style = MaterialTheme.typography.titleMedium)
        Text(
          "• Public storefronts return strictly public DTO fields (no analytics, billing, or owner PII).\n• AMAL does not process customer payments; businesses display optional direct Telebirr/CBE info.\n• Subscription upgrades via bank receipt always require human admin review and anti-self-approval.\n• Platform admins require dual-controlled, time-boxed support grants to inspect private tenant records.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
