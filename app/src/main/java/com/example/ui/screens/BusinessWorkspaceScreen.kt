package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.core.net.toUri
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.security.EntitlementEngine
import com.example.model.AppLanguage
import com.example.model.BusinessProfile
import com.example.model.DietaryTag
import com.example.model.EntitlementFeature
import com.example.model.MemberRole
import com.example.model.PaymentReviewItem
import com.example.model.PhaseTag
import com.example.model.PlanEntitlement
import com.example.model.StaffMemberRecord
import com.example.model.SubscriptionPlan
import com.example.model.UserSession
import com.example.ui.components.GenuineQrCodeCanvas
import com.example.ui.components.LanguageSplitBar
import com.example.ui.components.PhaseBadge
import com.example.ui.components.QrScanTrendChart
import com.example.ui.localization.AmalStrings
import com.example.ui.theme.DangerRed
import com.example.ui.theme.ForestCard
import com.example.ui.theme.ForestElevated
import com.example.ui.theme.Gold
import com.example.ui.theme.GoldDarkText
import com.example.ui.theme.GoldSoft
import com.example.ui.theme.Mint
import com.example.ui.theme.TextMutedOnForest
import com.example.util.Formatters
import com.example.util.QrExportUtil

enum class BusinessSubTab(val key: String) {
  DASHBOARD("biz_dashboard"),
  PROFILE("biz_profile"),
  CATEGORIES("biz_categories"),
  CATALOG("biz_catalog"),
  QR_STUDIO("biz_qr"),
  STAFF("biz_staff"),
  BILLING("biz_billing"),
  FUTURE("biz_future"),
}

@Composable
fun BusinessWorkspaceScreen(
  session: UserSession?,
  business: BusinessProfile?,
  staffMembers: List<StaffMemberRecord>,
  paymentQueue: List<PaymentReviewItem>,
  planEntitlements: Map<SubscriptionPlan, PlanEntitlement>,
  languageSplit: Triple<Int, Int, Int>,
  language: AppLanguage,
  onOpenAuth: () -> Unit,
  onUpdateProfile: (String, String, String, String, String, String, String, String?, String?, Boolean, String?, String?, String?, String?) -> Unit,
  onAddCategory: (String, String, String) -> Unit,
  onMoveCategory: (String, Int) -> Unit,
  onDeleteCategory: (String) -> Unit,
  onAddProduct: (String?, String, String, String, String, String, Int, String?, DietaryTag, String?, String?) -> Unit,
  onToggleAvailability: (String) -> Unit,
  onDeleteProduct: (String) -> Unit,
  onInviteStaff: (String, String, MemberRole) -> Unit,
  onRevokeStaff: (String) -> Unit,
  onSubmitBankTransfer: (SubscriptionPlan, String, String, String, String?) -> Unit,
  onJumpToCustomerPreview: () -> Unit,
  onShowToast: (String) -> Unit,
) {
  if (session == null) {
    WorkspaceAuthRequiredCard(
      title = "Business Owner Sign-In Required",
      body = "Sign in or create an isolated business account to manage your digital storefront, QR posters, staff, and bank subscriptions.",
      onOpenAuth = onOpenAuth,
    )
    return
  }

  if (business == null || (session.activeRole != MemberRole.OWNER && session.activeRole != MemberRole.ORG_ADMIN && session.activeRole != MemberRole.MANAGER)) {
    WorkspaceAuthRequiredCard(
      title = "No Business Owner Workspace Active",
      body = "Your account (${session.email}) currently holds role ${session.activeRole.title.en}. Create an isolated business or open Staff Portal if invited.",
      onOpenAuth = onOpenAuth,
    )
    return
  }

  val entitlement = EntitlementEngine.getEffectiveEntitlements(business.plan, business.subscriptionStatus, planEntitlements)
  var activeTab by remember { mutableStateOf(BusinessSubTab.DASHBOARD) }

  Column(modifier = Modifier.fillMaxSize()) {
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      PhaseBadge(PhaseTag.LIVE)
      BusinessSubTab.entries.forEach { tab ->
        FilterChip(
          selected = activeTab == tab,
          onClick = { activeTab = tab },
          label = { Text(AmalStrings.get(language, tab.key)) },
          modifier = Modifier.testTag("biz_tab_${tab.name}"),
        )
      }
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      when (activeTab) {
        BusinessSubTab.DASHBOARD -> item {
          BentoDashboardSection(
            business = business,
            entitlement = entitlement,
            languageSplit = languageSplit,
            onOpenQr = { activeTab = BusinessSubTab.QR_STUDIO },
            onOpenCatalog = { activeTab = BusinessSubTab.CATALOG },
            onOpenPreview = onJumpToCustomerPreview,
          )
        }
        BusinessSubTab.PROFILE -> item {
          ProfileEditorSection(business = business, onSave = onUpdateProfile)
        }
        BusinessSubTab.CATEGORIES -> {
          item {
            CategoryAddCard(onAdd = onAddCategory)
          }
          items(business.categories, key = { it.id }) { cat ->
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = ForestCard,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(cat.name.get(language), style = MaterialTheme.typography.titleSmall, color = Color.White)
                  Text("${cat.name.en} · ${cat.name.am} · ${cat.name.om}", style = MaterialTheme.typography.labelSmall, color = TextMutedOnForest)
                }
                Row {
                  IconButton(onClick = { onMoveCategory(cat.id, -1) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", tint = Mint)
                  }
                  IconButton(onClick = { onMoveCategory(cat.id, 1) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", tint = Mint)
                  }
                  IconButton(onClick = { onDeleteCategory(cat.id) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete category", tint = DangerRed)
                  }
                }
              }
            }
          }
        }
        BusinessSubTab.CATALOG -> {
          item {
            CatalogAddFormCard(
              business = business,
              entitlement = entitlement,
              language = language,
              onAddProduct = onAddProduct,
            )
          }
          items(business.items, key = { it.id }) { item ->
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = ForestCard,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                if (!item.mainImageUri.isNullOrBlank()) {
                  AsyncImage(
                    model = item.mainImageUri.toUri(),
                    contentDescription = item.name.get(language),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)),
                  )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                  Text(item.name.get(language), style = MaterialTheme.typography.titleSmall, color = Color.White)
                  Text(
                    "${Formatters.formatEtb(item.priceEtb)} · ${item.categoryName.get(language)}${if (!item.promoVideoUri.isNullOrBlank()) " · Video" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMutedOnForest,
                  )
                }
                Switch(checked = item.isAvailable, onCheckedChange = { onToggleAvailability(item.id) })
                IconButton(onClick = { onDeleteProduct(item.id) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                  Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete product", tint = DangerRed)
                }
              }
            }
          }
        }
        BusinessSubTab.QR_STUDIO -> item {
          QrStudioSection(
            business = business,
            onJumpToCustomerPreview = onJumpToCustomerPreview,
            onShowToast = onShowToast,
          )
        }
        BusinessSubTab.STAFF -> item {
          StaffManagementSection(
            business = business,
            members = staffMembers.filter { it.businessId == business.id },
            onInvite = onInviteStaff,
            onRevoke = onRevokeStaff,
          )
        }
        BusinessSubTab.BILLING -> item {
          val bizPayments = paymentQueue.filter { it.businessId == business.id }
          SubscriptionBillingSection(
            business = business,
            entitlement = entitlement,
            submissions = bizPayments,
            onSubmit = onSubmitBankTransfer,
          )
        }
        BusinessSubTab.FUTURE -> item {
          BusinessFutureModulesCard(business.isHotelPreview)
        }
      }
    }
  }
}

@Composable
fun WorkspaceAuthRequiredCard(title: String, body: String, onOpenAuth: () -> Unit) {
  Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
    Surface(shape = RoundedCornerShape(22.dp), color = ForestCard, border = BorderStroke(1.dp, Gold)) {
      Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Rounded.Lock, contentDescription = null, tint = Gold, modifier = Modifier.size(40.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, color = Color.White)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = TextMutedOnForest)
        Button(
          onClick = onOpenAuth,
          colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = GoldDarkText),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("workspace_auth_gate_btn"),
        ) {
          Text("Sign In or Create Account", fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}

@Composable
private fun BentoDashboardSection(
  business: BusinessProfile,
  entitlement: PlanEntitlement,
  languageSplit: Triple<Int, Int, Int>,
  onOpenQr: () -> Unit,
  onOpenCatalog: () -> Unit,
  onOpenPreview: () -> Unit,
) {
  val topItem = business.items.maxByOrNull { it.viewsLast7Days }
  val quotaRatio = if (entitlement.maxProducts <= 0) 1f else (business.items.size.toFloat() / entitlement.maxProducts.toFloat()).coerceIn(0f, 1f)

  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Surface(shape = RoundedCornerShape(20.dp), color = ForestCard, border = BorderStroke(1.dp, Mint.copy(alpha = 0.45f))) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            Text(business.name, style = MaterialTheme.typography.titleMedium, color = Color.White)
            Text("Plan: ${business.plan.displayName} (${business.subscriptionStatus.name})", style = MaterialTheme.typography.labelMedium, color = Mint)
          }
          Surface(shape = RoundedCornerShape(8.dp), color = GoldSoft) {
            Text(
              if (business.isDemo) "DEMO TENANT" else "LIVE TENANT",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = GoldDarkText,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }
        LinearProgressIndicator(progress = { quotaRatio }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(99.dp)), color = Mint, trackColor = ForestElevated)
        Text("Catalog Quota: ${business.items.size} / ${entitlement.maxProducts} products", style = MaterialTheme.typography.labelSmall, color = TextMutedOnForest)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(onClick = onOpenQr, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = GoldDarkText), modifier = Modifier.weight(1f).height(48.dp)) {
            Text("QR Studio", fontWeight = FontWeight.Bold)
          }
          OutlinedButton(onClick = onOpenPreview, modifier = Modifier.weight(1f).height(48.dp)) {
            Text("Customer View")
          }
        }
      }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      BentoStatCard("QR Scans (7d)", "${business.qrScans7d}", "${business.qrScansTotal} total", Modifier.weight(1f))
      BentoStatCard("QR Scans (30d)", "${business.qrScans30d}", topItem?.name?.en ?: "No items", Modifier.weight(1f))
    }

    Surface(shape = RoundedCornerShape(18.dp), color = ForestCard, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Weekly Scan Velocity", style = MaterialTheme.typography.titleSmall, color = Color.White)
        QrScanTrendChart(
          values = listOf(18, 29, 34, 41, 52, 60, business.qrScans7d.coerceAtMost(99).coerceAtLeast(12)),
          labels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"),
        )
        Text("Customer Language Mix (Live Recorded Scans)", style = MaterialTheme.typography.labelMedium, color = Color.White)
        LanguageSplitBar(omCount = languageSplit.first, amCount = languageSplit.second, enCount = languageSplit.third)
        OutlinedButton(onClick = onOpenCatalog, modifier = Modifier.fillMaxWidth().height(48.dp)) {
          Text("Manage Products & Stock")
        }
      }
    }
  }
}

@Composable
private fun BentoStatCard(label: String, value: String, hint: String, modifier: Modifier = Modifier) {
  Surface(modifier = modifier, shape = RoundedCornerShape(16.dp), color = ForestCard, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(label, style = MaterialTheme.typography.labelSmall, color = TextMutedOnForest)
      Text(value, style = MaterialTheme.typography.headlineSmall, color = Mint)
      Text(hint, style = MaterialTheme.typography.labelSmall, color = Gold)
    }
  }
}

@Composable
private fun ProfileEditorSection(
  business: BusinessProfile,
  onSave: (String, String, String, String, String, String, String, String?, String?, Boolean, String?, String?, String?, String?) -> Unit,
) {
  var name by remember(business.id) { mutableStateOf(business.name) }
  var tagEn by remember(business.id) { mutableStateOf(business.tagline.en) }
  var tagAm by remember(business.id) { mutableStateOf(business.tagline.am) }
  var tagOm by remember(business.id) { mutableStateOf(business.tagline.om) }
  var hours by remember(business.id) { mutableStateOf(business.hours) }
  var address by remember(business.id) { mutableStateOf(business.address) }
  var phone by remember(business.id) { mutableStateOf(business.phone) }
  var whatsapp by remember(business.id) { mutableStateOf(business.whatsappHandle.orEmpty()) }
  var telegram by remember(business.id) { mutableStateOf(business.telegramHandle.orEmpty()) }
  var isOpen by remember(business.id) { mutableStateOf(business.isOpen) }
  var coverUri by remember(business.id) { mutableStateOf(business.coverImageUri) }
  var telebirr by remember(business.id) { mutableStateOf(business.directTelebirr.orEmpty()) }
  var cbeBirr by remember(business.id) { mutableStateOf(business.directCbeBirr.orEmpty()) }
  var cbeAcct by remember(business.id) { mutableStateOf(business.directCbeAccount.orEmpty()) }

  val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
    if (uri != null) coverUri = uri.toString()
  }

  Surface(shape = RoundedCornerShape(20.dp), color = ForestCard, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text("Business Storefront Profile", style = MaterialTheme.typography.titleMedium, color = Color.White)
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("Storefront Open Status", style = MaterialTheme.typography.bodyMedium, color = Color.White)
        Switch(checked = isOpen, onCheckedChange = { isOpen = it })
      }
      OutlinedButton(
        onClick = { coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        modifier = Modifier.fillMaxWidth().height(48.dp),
      ) {
        Icon(Icons.Rounded.Image, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text(if (coverUri == null) "Pick Storefront Cover Photo" else "Change Cover Photo (Attached)")
      }
      OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Business Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
      OutlinedTextField(value = tagEn, onValueChange = { tagEn = it }, label = { Text("Tagline (English)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
      OutlinedTextField(value = tagAm, onValueChange = { tagAm = it }, label = { Text("Tagline (Amharic)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
      OutlinedTextField(value = tagOm, onValueChange = { tagOm = it }, label = { Text("Tagline (Afaan Oromo)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
      OutlinedTextField(value = hours, onValueChange = { hours = it }, label = { Text("Opening Hours") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
      OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
      OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone (+251)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
      OutlinedTextField(value = whatsapp, onValueChange = { whatsapp = it }, label = { Text("WhatsApp (optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
      OutlinedTextField(value = telegram, onValueChange = { telegram = it }, label = { Text("Telegram @handle (optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)

      Text("Direct Customer Payment Display (Non-Custodial)", style = MaterialTheme.typography.titleSmall, color = Gold)
      OutlinedTextField(value = telebirr, onValueChange = { telebirr = it }, label = { Text("Telebirr Merchant / Number") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
      OutlinedTextField(value = cbeBirr, onValueChange = { cbeBirr = it }, label = { Text("CBE Birr Number") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
      OutlinedTextField(value = cbeAcct, onValueChange = { cbeAcct = it }, label = { Text("CBE Bank Account") }, modifier = Modifier.fillMaxWidth(), singleLine = true)

      Button(
        onClick = { onSave(name, tagEn, tagAm, tagOm, hours, address, phone, whatsapp, telegram, isOpen, coverUri, telebirr, cbeBirr, cbeAcct) },
        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = GoldDarkText),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_profile_btn"),
      ) {
        Text("Save Storefront Profile", fontWeight = FontWeight.Bold)
      }
    }
  }
}

@Composable
private fun CategoryAddCard(onAdd: (String, String, String) -> Unit) {
  var en by remember { mutableStateOf("") }
  var am by remember { mutableStateOf("") }
  var om by remember { mutableStateOf("") }
  Surface(shape = RoundedCornerShape(18.dp), color = ForestCard, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text("Add Menu Category", style = MaterialTheme.typography.titleMedium, color = Color.White)
      OutlinedTextField(value = en, onValueChange = { en = it }, label = { Text("Name (English)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
      OutlinedTextField(value = am, onValueChange = { am = it }, label = { Text("Name (አማርኛ)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
      OutlinedTextField(value = om, onValueChange = { om = it }, label = { Text("Name (Afaan Oromo)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
      Button(
        onClick = {
          onAdd(en, am, om)
          if (en.isNotBlank()) { en = ""; am = ""; om = "" }
        },
        modifier = Modifier.fillMaxWidth().height(48.dp),
      ) {
        Text("Add Category")
      }
    }
  }
}

@Composable
private fun CatalogAddFormCard(
  business: BusinessProfile,
  entitlement: PlanEntitlement,
  language: AppLanguage,
  onAddProduct: (String?, String, String, String, String, String, Int, String?, DietaryTag, String?, String?) -> Unit,
) {
  var selectedCategoryId by remember(business.categories) { mutableStateOf(business.categories.firstOrNull()?.id) }
  var nameEn by remember { mutableStateOf("") }
  var nameAm by remember { mutableStateOf("") }
  var nameOm by remember { mutableStateOf("") }
  var descEn by remember { mutableStateOf("") }
  var ingredients by remember { mutableStateOf("") }
  var priceStr by remember { mutableStateOf("") }
  var sizeOptions by remember { mutableStateOf("") }
  var dietary by remember { mutableStateOf(DietaryTag.FASTING) }
  var imageUri by remember { mutableStateOf<String?>(null) }
  var videoUri by remember { mutableStateOf<String?>(null) }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
    if (uri != null) imageUri = uri.toString()
  }
  val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
    if (uri != null) videoUri = uri.toString()
  }

  Surface(shape = RoundedCornerShape(18.dp), color = ForestCard, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text("Add Product (${business.items.size}/${entitlement.maxProducts})", style = MaterialTheme.typography.titleMedium, color = Color.White)
      if (business.categories.isNotEmpty()) {
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          business.categories.forEach { cat ->
            FilterChip(
              selected = selectedCategoryId == cat.id,
              onClick = { selectedCategoryId = cat.id },
              label = { Text(cat.name.get(language)) },
            )
          }
        }
      }
      OutlinedTextField(value = nameEn, onValueChange = { nameEn = it; errorMsg = null }, label = { Text("Item Name (English) *") }, modifier = Modifier.fillMaxWidth().testTag("add_product_name_en"), singleLine = true)
      OutlinedTextField(value = nameAm, onValueChange = { nameAm = it }, label = { Text("Item Name (አማርኛ)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
      OutlinedTextField(value = nameOm, onValueChange = { nameOm = it }, label = { Text("Item Name (Afaan Oromo)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
      OutlinedTextField(value = descEn, onValueChange = { descEn = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
      OutlinedTextField(value = ingredients, onValueChange = { ingredients = it }, label = { Text("Ingredients") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
      OutlinedTextField(value = priceStr, onValueChange = { priceStr = it; errorMsg = null }, label = { Text("Price (ETB integer) *") }, modifier = Modifier.fillMaxWidth().testTag("add_product_price"), singleLine = true)
      OutlinedTextField(value = sizeOptions, onValueChange = { sizeOptions = it }, label = { Text("Size / Portions (optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DietaryTag.entries.forEach { tag ->
          FilterChip(selected = dietary == tag, onClick = { dietary = tag }, label = { Text(tag.label.get(language)) })
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
          onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
          modifier = Modifier.weight(1f).height(48.dp),
        ) {
          Icon(Icons.Rounded.Image, contentDescription = null)
          Spacer(Modifier.width(4.dp))
          Text(if (imageUri == null) "Photo" else "Photo ✓")
        }
        OutlinedButton(
          onClick = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
          enabled = EntitlementEngine.hasFeature(entitlement, EntitlementFeature.VIDEO_PRODUCT_MEDIA),
          modifier = Modifier.weight(1f).height(48.dp),
        ) {
          Icon(Icons.Rounded.Videocam, contentDescription = null)
          Spacer(Modifier.width(4.dp))
          Text(if (videoUri == null) "Video" else "Video ✓")
        }
      }
      if (!EntitlementEngine.hasFeature(entitlement, EntitlementFeature.VIDEO_PRODUCT_MEDIA)) {
        Text("Promo video upload unlocks on PREMIUM.", style = MaterialTheme.typography.labelSmall, color = Gold)
      }

      if (errorMsg != null) {
        Text(errorMsg!!, style = MaterialTheme.typography.labelMedium, color = DangerRed)
      }

      Button(
        onClick = {
          val price = priceStr.trim().toIntOrNull()
          if (nameEn.isBlank()) {
            errorMsg = AmalStrings.get(language, "required_name")
          } else if (price == null || price <= 0) {
            errorMsg = AmalStrings.get(language, "invalid_price")
          } else {
            onAddProduct(selectedCategoryId, nameEn, nameAm, nameOm, descEn, ingredients, price, sizeOptions, dietary, imageUri, videoUri)
            nameEn = ""; nameAm = ""; nameOm = ""; descEn = ""; ingredients = ""; priceStr = ""; sizeOptions = ""; imageUri = null; videoUri = null
          }
        },
        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = GoldDarkText),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("submit_new_product_btn"),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text("Save Product to Menu", fontWeight = FontWeight.Bold)
      }
    }
  }
}

@Composable
private fun QrStudioSection(
  business: BusinessProfile,
  onJumpToCustomerPreview: () -> Unit,
  onShowToast: (String) -> Unit,
) {
  val context = LocalContext.current
  val publicUrl = "https://amal.et/m/${business.slug}"
  var style by remember { mutableStateOf("Table Tent") }

  Surface(shape = RoundedCornerShape(22.dp), color = ForestCard, border = BorderStroke(1.5.dp, Gold)) {
    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("QR Poster Studio (ISO 18004)", style = MaterialTheme.typography.titleMedium, color = Color.White)
        Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = Mint)
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Table Tent", "Counter Poster", "Sticker").forEach { s ->
          FilterChip(selected = style == s, onClick = { style = s }, label = { Text(s) })
        }
      }
      GenuineQrCodeCanvas(publicUrl = publicUrl, modifier = Modifier.size(210.dp))
      Text(business.name, style = MaterialTheme.typography.titleMedium, color = Color.White)
      Text("$style · $publicUrl", style = MaterialTheme.typography.labelMedium, color = Mint)

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
          onClick = {
            val file = QrExportUtil.exportPosterPng(context, business.slug, business.name, publicUrl, style)
            val shared = QrExportUtil.shareFile(context, file, "image/png", "Share AMAL QR PNG")
            onShowToast(if (shared) "Exported PNG: ${file.name}" else "Saved PNG poster: ${file.name}")
          },
          colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = GoldDarkText),
          modifier = Modifier.weight(1f).height(48.dp).testTag("export_qr_png_btn"),
        ) {
          Icon(Icons.Rounded.Download, contentDescription = null)
          Spacer(Modifier.width(4.dp))
          Text("Share PNG", fontWeight = FontWeight.Bold)
        }
        Button(
          onClick = {
            val file = QrExportUtil.exportPosterPdf(context, business.slug, business.name, publicUrl, style)
            val shared = QrExportUtil.shareFile(context, file, "application/pdf", "Print / Share AMAL QR PDF")
            onShowToast(if (shared) "Exported PDF: ${file.name}" else "Saved A4 PDF: ${file.name}")
          },
          modifier = Modifier.weight(1f).height(48.dp).testTag("export_qr_pdf_btn"),
        ) {
          Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
          Spacer(Modifier.width(4.dp))
          Text("Share PDF")
        }
      }
      OutlinedButton(onClick = onJumpToCustomerPreview, modifier = Modifier.fillMaxWidth().height(48.dp)) {
        Text("Test Public Storefront")
      }
    }
  }
}

@Composable
private fun StaffManagementSection(
  business: BusinessProfile,
  members: List<StaffMemberRecord>,
  onInvite: (String, String, MemberRole) -> Unit,
  onRevoke: (String) -> Unit,
) {
  var email by remember { mutableStateOf("") }
  var fullName by remember { mutableStateOf("") }
  var selectedRole by remember { mutableStateOf(MemberRole.MENU_EDITOR) }

  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Surface(shape = RoundedCornerShape(18.dp), color = ForestCard, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Invite Staff to ${business.name}", style = MaterialTheme.typography.titleMedium, color = Color.White)
        OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Staff Full Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Staff Email") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(selected = selectedRole == MemberRole.MENU_EDITOR, onClick = { selectedRole = MemberRole.MENU_EDITOR }, label = { Text("Menu Editor") })
          FilterChip(selected = selectedRole == MemberRole.MANAGER, onClick = { selectedRole = MemberRole.MANAGER }, label = { Text("Manager") })
        }
        Button(
          onClick = {
            onInvite(email, fullName, selectedRole)
            if (Formatters.isValidEmail(email)) { email = ""; fullName = "" }
          },
          colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = GoldDarkText),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("invite_staff_btn"),
        ) {
          Icon(Icons.Rounded.PersonAdd, contentDescription = null)
          Spacer(Modifier.width(6.dp))
          Text("Send Staff Invitation", fontWeight = FontWeight.Bold)
        }
      }
    }

    members.forEach { m ->
      Surface(shape = RoundedCornerShape(14.dp), color = ForestCard, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("${m.fullName} (${m.userEmail})", style = MaterialTheme.typography.titleSmall, color = Color.White)
            Text("${m.role.title.en} · Status: ${m.status}", style = MaterialTheme.typography.labelSmall, color = if (m.status == "REVOKED") DangerRed else Mint)
          }
          if (m.role != MemberRole.OWNER && m.status != "REVOKED") {
            OutlinedButton(onClick = { onRevoke(m.membershipId) }, modifier = Modifier.height(48.dp)) {
              Text("Revoke", color = DangerRed)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SubscriptionBillingSection(
  business: BusinessProfile,
  entitlement: PlanEntitlement,
  submissions: List<PaymentReviewItem>,
  onSubmit: (SubscriptionPlan, String, String, String, String?) -> Unit,
) {
  var targetPlan by remember { mutableStateOf(SubscriptionPlan.PREMIUM) }
  var bankName by remember { mutableStateOf("Commercial Bank of Ethiopia") }
  var refCode by remember { mutableStateOf("") }
  var amount by remember { mutableStateOf("Configurable pilot fee") }
  var receiptUri by remember { mutableStateOf<String?>(null) }

  val receiptPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
    if (uri != null) receiptUri = uri.toString()
  }

  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Surface(shape = RoundedCornerShape(18.dp), color = ForestCard, border = BorderStroke(1.dp, Gold)) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Current Plan: ${business.plan.displayName}", style = MaterialTheme.typography.titleMedium, color = Gold)
        Text("Max Products: ${entitlement.maxProducts} · Max Videos: ${entitlement.maxVideos} · Max Branches: ${entitlement.maxBranches}", style = MaterialTheme.typography.bodySmall, color = Mint)
        Text("Manual bank verification rule: Uploading a receipt NEVER auto-activates a paid plan. An AMAL admin must approve after verifying the transfer.", style = MaterialTheme.typography.labelSmall, color = TextMutedOnForest)
      }
    }

    Surface(shape = RoundedCornerShape(18.dp), color = ForestCard, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Rounded.AccountBalance, contentDescription = null, tint = Mint)
          Text("Submit Bank Transfer Proof", style = MaterialTheme.typography.titleMedium, color = Color.White)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(SubscriptionPlan.PREMIUM, SubscriptionPlan.PREMIUM_PLUS).forEach { p ->
            FilterChip(selected = targetPlan == p, onClick = { targetPlan = p }, label = { Text(p.displayName) })
          }
        }
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf("Commercial Bank of Ethiopia", "Awash Bank", "Bank of Abyssinia").forEach { bank ->
            FilterChip(selected = bankName == bank, onClick = { bankName = bank }, label = { Text(bank) })
          }
        }
        OutlinedTextField(value = refCode, onValueChange = { refCode = it }, label = { Text("Transaction Reference (e.g. FT2612894)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount (ETB)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedButton(
          onClick = { receiptPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
          modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
          Icon(Icons.Rounded.UploadFile, contentDescription = null)
          Spacer(Modifier.width(6.dp))
          Text(if (receiptUri == null) "Attach Receipt Screenshot (Optional)" else "Receipt Screenshot Attached ✓")
        }
        Button(
          onClick = {
            onSubmit(targetPlan, bankName, refCode, amount, receiptUri)
            if (refCode.trim().length >= 4) { refCode = ""; receiptUri = null }
          },
          colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = GoldDarkText),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("submit_bank_receipt_btn"),
        ) {
          Text("Submit for Human Review", fontWeight = FontWeight.Bold)
        }
      }
    }

    submissions.forEach { sub ->
      Surface(shape = RoundedCornerShape(14.dp), color = ForestCard, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text("${sub.referenceCode} → ${sub.requestedPlan.displayName}", style = MaterialTheme.typography.titleSmall, color = Color.White)
          Text("${sub.bankName} · Status: ${sub.status}", style = MaterialTheme.typography.bodySmall, color = Mint)
          if (sub.rejectionReason != null) {
            Text("Rejection note: ${sub.rejectionReason}", style = MaterialTheme.typography.labelSmall, color = DangerRed)
          }
        }
      }
    }
  }
}

@Composable
private fun BusinessFutureModulesCard(isHotel: Boolean) {
  Surface(shape = RoundedCornerShape(20.dp), color = ForestCard, border = BorderStroke(1.dp, Gold.copy(alpha = 0.5f))) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("Phase 4–5 Ecosystem Roadmap", style = MaterialTheme.typography.titleMedium, color = Color.White)
        PhaseBadge(PhaseTag.FUTURE)
      }
      val rows = listOf(
        "Online Orders & Kitchen Tickets",
        "Table Reservations & Floor Plan",
        "Inventory, Recipes & Stock Alerts",
        "Supplier Procurement & Purchase Orders",
        "Financial Ledger & Profit Margin Reports",
        if (isHotel) "Hotel PMS, Check-in & Housekeeping" else "Multi-Branch Organization Management",
      )
      rows.forEach { label ->
        Surface(shape = RoundedCornerShape(10.dp), color = ForestElevated) {
          Row(modifier = Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = Color.White, modifier = Modifier.weight(1f))
            Text("FUTURE", style = MaterialTheme.typography.labelSmall, color = Gold)
          }
        }
      }
    }
  }
}
