package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.core.net.toUri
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.EventSeat
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Loyalty
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.AppLanguage
import com.example.model.DietaryTag
import com.example.model.PhaseTag
import com.example.model.PublicMenuItemDto
import com.example.model.PublicStorefrontDto
import com.example.model.UserSession
import com.example.ui.components.EmptyStateScreen
import com.example.ui.components.LanguageSwitcherBar
import com.example.ui.components.PhaseBadge
import com.example.ui.components.ProductMediaStage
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
import com.example.util.ExternalIntents
import com.example.util.Formatters

private enum class CustomerHomeTab { DISCOVER, FAVORITES, PROFILE }

@Composable
fun CustomerExperienceScreen(
  storefronts: List<PublicStorefrontDto>,
  selectedBusinessId: String?,
  favoriteItemIds: Set<String>,
  language: AppLanguage,
  isReducedDataMode: Boolean,
  session: UserSession?,
  onSelectBusiness: (String?, String?) -> Unit,
  onToggleFavorite: (String, String) -> Unit,
  onLanguageChange: (AppLanguage) -> Unit,
  onToggleReducedData: (Boolean) -> Unit,
  onOpenAuth: () -> Unit,
  onLogout: () -> Unit,
  onOpenSettings: () -> Unit,
  onShowToast: (String) -> Unit,
  onOpenInAppMap: ((String) -> Unit)? = null,
) {
  val selectedStorefront = storefronts.find { it.id == selectedBusinessId || it.slug == selectedBusinessId }

  if (selectedStorefront == null) {
    CustomerHomeContainer(
      storefronts = storefronts,
      favoriteItemIds = favoriteItemIds,
      language = language,
      isReducedDataMode = isReducedDataMode,
      session = session,
      onOpenStorefront = { bizId, source -> onSelectBusiness(bizId, source) },
      onToggleFavorite = onToggleFavorite,
      onLanguageChange = onLanguageChange,
      onToggleReducedData = onToggleReducedData,
      onOpenAuth = onOpenAuth,
      onLogout = onLogout,
      onOpenSettings = onOpenSettings,
    )
  } else {
    StorefrontMenuView(
      storefront = selectedStorefront,
      favoriteItemIds = favoriteItemIds,
      language = language,
      isReducedDataMode = isReducedDataMode,
      onBackToDirectory = { onSelectBusiness(null, null) },
      onToggleFavorite = { itemId -> onToggleFavorite(selectedStorefront.id, itemId) },
      onShowToast = onShowToast,
      onOpenInAppMap = { onOpenInAppMap?.invoke(selectedStorefront.id) },
    )
  }
}

@Composable
private fun CustomerHomeContainer(
  storefronts: List<PublicStorefrontDto>,
  favoriteItemIds: Set<String>,
  language: AppLanguage,
  isReducedDataMode: Boolean,
  session: UserSession?,
  onOpenStorefront: (String, String?) -> Unit,
  onToggleFavorite: (String, String) -> Unit,
  onLanguageChange: (AppLanguage) -> Unit,
  onToggleReducedData: (Boolean) -> Unit,
  onOpenAuth: () -> Unit,
  onLogout: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  var activeTab by remember { mutableStateOf(CustomerHomeTab.DISCOVER) }

  Column(modifier = Modifier.fillMaxSize()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 16.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      PhaseBadge(PhaseTag.LIVE)
      FilterChip(
        selected = activeTab == CustomerHomeTab.DISCOVER,
        onClick = { activeTab = CustomerHomeTab.DISCOVER },
        label = { Text(AmalStrings.get(language, "discover_jimma")) },
        modifier = Modifier.testTag("cust_tab_discover"),
      )
      FilterChip(
        selected = activeTab == CustomerHomeTab.FAVORITES,
        onClick = { activeTab = CustomerHomeTab.FAVORITES },
        label = { Text("${AmalStrings.get(language, "favorites")} (${favoriteItemIds.size})") },
        modifier = Modifier.testTag("cust_tab_favorites"),
      )
      FilterChip(
        selected = activeTab == CustomerHomeTab.PROFILE,
        onClick = { activeTab = CustomerHomeTab.PROFILE },
        label = { Text(AmalStrings.get(language, "profile")) },
        modifier = Modifier.testTag("cust_tab_profile"),
      )
    }

    when (activeTab) {
      CustomerHomeTab.DISCOVER -> BusinessDiscoveryList(
        storefronts = storefronts,
        language = language,
        isReducedDataMode = isReducedDataMode,
        onOpenStorefront = { onOpenStorefront(it, "DIRECTORY_OPEN") },
        onSimulateQrScan = { onOpenStorefront("kebena", "SIMULATED_QR") },
      )
      CustomerHomeTab.FAVORITES -> FavoritesList(
        storefronts = storefronts,
        favoriteItemIds = favoriteItemIds,
        language = language,
        onOpenStorefront = { onOpenStorefront(it, null) },
        onToggleFavorite = onToggleFavorite,
        onBrowseMenus = { activeTab = CustomerHomeTab.DISCOVER },
      )
      CustomerHomeTab.PROFILE -> CustomerProfileTab(
        language = language,
        isReducedDataMode = isReducedDataMode,
        session = session,
        onLanguageChange = onLanguageChange,
        onToggleReducedData = onToggleReducedData,
        onOpenAuth = onOpenAuth,
        onLogout = onLogout,
        onOpenSettings = onOpenSettings,
      )
    }
  }
}

@Composable
private fun BusinessDiscoveryList(
  storefronts: List<PublicStorefrontDto>,
  language: AppLanguage,
  isReducedDataMode: Boolean,
  onOpenStorefront: (String) -> Unit,
  onSimulateQrScan: () -> Unit,
) {
  var searchQuery by remember { mutableStateOf("") }
  var categoryFilter by remember { mutableStateOf("All") }
  val categories = listOf("All", "Coffee House", "Restaurant", "Bakery", "Hotel", "Juice Shop")

  val filtered = storefronts.filter { biz ->
    val catMatches = categoryFilter == "All" || biz.category.en.equals(categoryFilter, ignoreCase = true)
    val q = searchQuery.trim()
    val queryMatches = q.isEmpty() ||
      biz.name.contains(q, ignoreCase = true) ||
      biz.address.contains(q, ignoreCase = true) ||
      biz.tagline.get(language).contains(q, ignoreCase = true)
    catMatches && queryMatches
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Surface(shape = RoundedCornerShape(22.dp), color = Forest) {
        Column(
          modifier = Modifier.background(Brush.linearGradient(listOf(Forest, Pine))).padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(AmalStrings.get(language, "discover_jimma"), style = MaterialTheme.typography.titleLarge, color = Color.White)
            PhaseBadge(PhaseTag.LIVE)
          }
          Text(
            "Zero-login QR menus across Jimma. Tap a venue or test a live table QR scan.",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFD1EAE0),
          )
          Button(
            onClick = onSimulateQrScan,
            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = GoldDarkText),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("simulate_qr_scan_button"),
          ) {
            Icon(Icons.Rounded.QrCodeScanner, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Scan Table QR → Kebena Coffee House", fontWeight = FontWeight.Bold)
          }
        }
      }
    }

    item {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        placeholder = { Text(AmalStrings.get(language, "search_businesses")) },
        modifier = Modifier.fillMaxWidth().testTag("discover_search_input"),
        singleLine = true,
      )
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        categories.forEach { cat ->
          FilterChip(
            selected = categoryFilter == cat,
            onClick = { categoryFilter = cat },
            label = { Text(cat) },
          )
        }
      }
    }

    if (filtered.isEmpty()) {
      item {
        EmptyStateScreen(language = language, onReset = {
          searchQuery = ""
          categoryFilter = "All"
        })
      }
    } else {
      items(filtered, key = { it.id }) { biz ->
        Surface(
          modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenStorefront(biz.id) }
            .testTag("discovery_card_${biz.id}"),
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).background(Color(biz.accentHex)),
              contentAlignment = Alignment.Center,
            ) {
              if (!biz.coverImageUri.isNullOrBlank() && !isReducedDataMode) {
                AsyncImage(
                  model = biz.coverImageUri.toUri(),
                  contentDescription = biz.name,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize(),
                )
              } else {
                Text(biz.coverInitials, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
              }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(biz.name, style = MaterialTheme.typography.titleSmall)
                Surface(shape = RoundedCornerShape(6.dp), color = if (biz.isOpen) MintSoft else DangerRedSoft) {
                  Text(
                    if (biz.isOpen) AmalStrings.get(language, "open_now") else AmalStrings.get(language, "closed_now"),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (biz.isOpen) Forest else DangerRed,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                  )
                }
                if (biz.isDemo) {
                  Surface(shape = RoundedCornerShape(6.dp), color = GoldSoft) {
                    Text("DEMO", style = MaterialTheme.typography.labelSmall, color = GoldDarkText, modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp))
                  }
                }
              }
              Text("${biz.category.get(language)} · ${biz.address}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text(biz.tagline.get(language), style = MaterialTheme.typography.labelSmall, color = Emerald)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun FavoritesList(
  storefronts: List<PublicStorefrontDto>,
  favoriteItemIds: Set<String>,
  language: AppLanguage,
  onOpenStorefront: (String) -> Unit,
  onToggleFavorite: (String, String) -> Unit,
  onBrowseMenus: () -> Unit,
) {
  val favoritePairs = remember(storefronts, favoriteItemIds) {
    storefronts.flatMap { s ->
      s.items.filter { it.id in favoriteItemIds }.map { s to it }
    }
  }
  if (favoritePairs.isEmpty()) {
    EmptyStateScreen(language = language, onReset = onBrowseMenus)
    return
  }
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    items(favoritePairs, key = { it.second.id }) { (biz, item) ->
      Surface(
        modifier = Modifier.fillMaxWidth().clickable { onOpenStorefront(biz.id) },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Row(
          modifier = Modifier.padding(14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(item.name.get(language), style = MaterialTheme.typography.titleSmall)
            Text("${biz.name} · ${Formatters.formatEtb(item.priceEtb)}", style = MaterialTheme.typography.bodySmall, color = Emerald)
          }
          IconButton(
            onClick = { onToggleFavorite(biz.id, item.id) },
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Icon(Icons.Rounded.Favorite, contentDescription = "Remove favorite", tint = DangerRed)
          }
        }
      }
    }
  }
}

@Composable
private fun CustomerProfileTab(
  language: AppLanguage,
  isReducedDataMode: Boolean,
  session: UserSession?,
  onLanguageChange: (AppLanguage) -> Unit,
  onToggleReducedData: (Boolean) -> Unit,
  onOpenAuth: () -> Unit,
  onLogout: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Surface(
        shape = RoundedCornerShape(20.dp),
        color = Forest,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(18.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Box(
            modifier = Modifier.size(52.dp).clip(CircleShape).background(MintSoft),
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Rounded.Person, contentDescription = null, tint = Forest, modifier = Modifier.size(28.dp))
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              session?.fullName ?: "Guest Diner (Zero-Login QR Mode)",
              style = MaterialTheme.typography.titleMedium,
              color = Color.White,
            )
            Text(
              session?.email ?: "No account needed to browse menus or save local favorites",
              style = MaterialTheme.typography.bodySmall,
              color = Mint,
            )
          }
        }
      }
    }

    item {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text("Language & Data Preferences", style = MaterialTheme.typography.titleMedium)
          LanguageSwitcherBar(current = language, onSelect = onLanguageChange)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(AmalStrings.get(language, "reduced_data"), style = MaterialTheme.typography.titleSmall)
              Text("Skip product photos & videos for 2G/3G networks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = isReducedDataMode, onCheckedChange = onToggleReducedData)
          }
        }
      }
    }

    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (session == null) {
          Button(
            onClick = onOpenAuth,
            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = GoldDarkText),
            modifier = Modifier.fillMaxWidth().height(48.dp),
          ) {
            Text("${AmalStrings.get(language, "sign_in")} / ${AmalStrings.get(language, "sign_up")}", fontWeight = FontWeight.Bold)
          }
        } else {
          OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Text(AmalStrings.get(language, "sign_out"))
          }
        }
        OutlinedButton(
          onClick = onOpenSettings,
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("customer_open_settings_btn"),
        ) {
          Text(AmalStrings.get(language, "settings_title"))
        }
      }
    }

    item {
      FutureCustomerModulesCard()
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StorefrontMenuView(
  storefront: PublicStorefrontDto,
  favoriteItemIds: Set<String>,
  language: AppLanguage,
  isReducedDataMode: Boolean,
  onBackToDirectory: () -> Unit,
  onToggleFavorite: (String) -> Unit,
  onShowToast: (String) -> Unit,
  onOpenInAppMap: (() -> Unit)? = null,
) {
  val context = LocalContext.current
  var searchQuery by remember { mutableStateOf("") }
  var selectedCategory by remember { mutableStateOf("All") }
  var dietaryFilter by remember { mutableStateOf<DietaryTag?>(null) }
  var inspectedItem by remember { mutableStateOf<PublicMenuItemDto?>(null) }

  val categoryNames = remember(storefront.items, language) {
    listOf("All") + storefront.items.map { it.categoryName.get(language) }.distinct()
  }

  val filteredItems = storefront.items.filter { item ->
    val catOk = selectedCategory == "All" || item.categoryName.get(language) == selectedCategory
    val dietOk = dietaryFilter == null || item.dietary == dietaryFilter
    val q = searchQuery.trim()
    val queryOk = q.isEmpty() ||
      item.name.get(language).contains(q, ignoreCase = true) ||
      item.description.get(language).contains(q, ignoreCase = true) ||
      item.ingredients.contains(q, ignoreCase = true)
    catOk && dietOk && queryOk
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Storefront Header
    item {
      Surface(shape = RoundedCornerShape(22.dp), color = Forest, modifier = Modifier.fillMaxWidth()) {
        Column(
          modifier = Modifier.background(Brush.linearGradient(listOf(Forest, Color(storefront.accentHex), Pine))).padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            IconButton(
              onClick = onBackToDirectory,
              modifier = Modifier.minimumInteractiveComponentSize().clip(CircleShape).background(Color.White.copy(alpha = 0.16f)),
            ) {
              Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to directory", tint = Color.White)
            }
            Surface(shape = RoundedCornerShape(99.dp), color = if (storefront.isOpen) MintSoft else DangerRedSoft) {
              Text(
                text = if (storefront.isOpen) "${AmalStrings.get(language, "open_now")} · ${storefront.hours}" else AmalStrings.get(language, "closed_now"),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (storefront.isOpen) Forest else DangerRed,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              )
            }
          }

          if (!storefront.coverImageUri.isNullOrBlank() && !isReducedDataMode) {
            AsyncImage(
              model = storefront.coverImageUri.toUri(),
              contentDescription = storefront.name,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxWidth().height(130.dp).clip(RoundedCornerShape(14.dp)),
            )
          }

          Text(storefront.name, style = MaterialTheme.typography.headlineMedium, color = Color.White)
          Text(storefront.tagline.get(language), style = MaterialTheme.typography.bodyMedium, color = Color(0xFFD1EAE0))

          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = Gold, modifier = Modifier.size(16.dp))
            Text("${storefront.address} · amal.et/m/${storefront.slug}", style = MaterialTheme.typography.labelMedium, color = Color.White)
          }

          // Real Contact & Map Action Row
          Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
              onClick = { ExternalIntents.dialPhone(context, storefront.phone) },
              colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = GoldDarkText),
              modifier = Modifier.height(48.dp).testTag("storefront_call_button"),
            ) {
              Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text(AmalStrings.get(language, "call"), fontWeight = FontWeight.Bold)
            }
            if (!storefront.whatsappHandle.isNullOrBlank()) {
              OutlinedButton(
                onClick = {
                  if (!ExternalIntents.openWhatsApp(context, storefront.whatsappHandle)) {
                    onShowToast("WhatsApp: ${storefront.whatsappHandle}")
                  }
                },
                border = BorderStroke(1.dp, Mint),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                modifier = Modifier.height(48.dp),
              ) {
                Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("WhatsApp")
              }
            }
            if (!storefront.telegramHandle.isNullOrBlank()) {
              OutlinedButton(
                onClick = {
                  if (!ExternalIntents.openTelegram(context, storefront.telegramHandle)) {
                    onShowToast("Telegram: @${storefront.telegramHandle}")
                  }
                },
                border = BorderStroke(1.dp, Mint),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                modifier = Modifier.height(48.dp),
              ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Telegram")
              }
            }
            OutlinedButton(
              onClick = {
                if (onOpenInAppMap != null) onOpenInAppMap()
                else ExternalIntents.openMap(context, storefront.address, storefront.name)
              },
              border = BorderStroke(1.dp, Mint),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
              modifier = Modifier.height(48.dp).testTag("storefront_map_button"),
            ) {
              Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text(AmalStrings.get(language, "map"))
            }
          }
        }
      }
    }

    // Optional Direct Payment Details Card (Non-custodial)
    if (!storefront.directTelebirr.isNullOrBlank() || !storefront.directCbeBirr.isNullOrBlank() || !storefront.directCbeAccount.isNullOrBlank()) {
      item {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MintSoft.copy(alpha = 0.55f),
          border = BorderStroke(1.dp, Mint),
        ) {
          Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = Forest, modifier = Modifier.size(18.dp))
              Text(AmalStrings.get(language, "direct_pay_title"), style = MaterialTheme.typography.titleSmall, color = Forest)
            }
            storefront.directTelebirr?.let { Text("Telebirr: $it", style = MaterialTheme.typography.bodySmall, color = Forest) }
            storefront.directCbeBirr?.let { Text("CBE Birr: $it", style = MaterialTheme.typography.bodySmall, color = Forest) }
            storefront.directCbeAccount?.let { Text("CBE Account: $it", style = MaterialTheme.typography.bodySmall, color = Forest) }
            Text(AmalStrings.get(language, "direct_pay_policy"), style = MaterialTheme.typography.labelSmall, color = Emerald)
          }
        }
      }
    }

    if (storefront.isHotelPreview) {
      item {
        Surface(shape = RoundedCornerShape(16.dp), color = GoldSoft, border = BorderStroke(1.dp, Gold)) {
          Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Hotel profile preview (Digital room list LIVE · Room bookings FUTURE)", style = MaterialTheme.typography.labelMedium, color = GoldDarkText, modifier = Modifier.weight(1f))
            PhaseBadge(PhaseTag.FUTURE)
          }
        }
      }
    }

    // Search & Filters
    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
          placeholder = { Text(AmalStrings.get(language, "search_menu")) },
          modifier = Modifier.fillMaxWidth().testTag("menu_search_input"),
          singleLine = true,
        )
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          categoryNames.forEach { cat ->
            FilterChip(selected = selectedCategory == cat, onClick = { selectedCategory = cat }, label = { Text(cat) })
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(
            selected = dietaryFilter == null,
            onClick = { dietaryFilter = null },
            label = { Text(AmalStrings.get(language, "all_foods")) },
          )
          FilterChip(
            selected = dietaryFilter == DietaryTag.FASTING,
            onClick = { dietaryFilter = DietaryTag.FASTING },
            label = { Text(DietaryTag.FASTING.label.get(language)) },
            modifier = Modifier.testTag("filter_fasting"),
          )
          FilterChip(
            selected = dietaryFilter == DietaryTag.NON_FASTING,
            onClick = { dietaryFilter = DietaryTag.NON_FASTING },
            label = { Text(DietaryTag.NON_FASTING.label.get(language)) },
          )
        }
      }
    }

    if (filteredItems.isEmpty()) {
      item {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(AmalStrings.get(language, "no_search_results"), style = MaterialTheme.typography.titleSmall)
            Button(
              onClick = {
                searchQuery = ""
                selectedCategory = "All"
                dietaryFilter = null
              },
              modifier = Modifier.height(48.dp).testTag("clear_menu_filters_btn"),
            ) {
              Text(AmalStrings.get(language, "clear_filters"))
            }
          }
        }
      }
    } else {
      items(filteredItems, key = { it.id }) { item ->
        val isFav = item.id in favoriteItemIds
        MenuItemCard(
          item = item,
          isFavorite = isFav,
          language = language,
          isReducedDataMode = isReducedDataMode,
          accentHex = storefront.accentHex,
          onClick = { inspectedItem = item },
          onToggleFavorite = { onToggleFavorite(item.id) },
        )
      }
    }

    item { FutureCustomerModulesCard() }
  }

  if (inspectedItem != null) {
    val item = inspectedItem!!
    val isFav = item.id in favoriteItemIds
    ModalBottomSheet(onDismissRequest = { inspectedItem = null }) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        ProductMediaStage(
          imageUri = item.mainImageUri,
          videoUri = item.promoVideoUri,
          fallbackInitials = item.name.get(language).take(2).uppercase(),
          accentHex = storefront.accentHex,
          isReducedDataMode = isReducedDataMode,
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text(item.name.get(language), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
          IconButton(onClick = { onToggleFavorite(item.id) }, modifier = Modifier.minimumInteractiveComponentSize()) {
            Icon(
              imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
              contentDescription = "Toggle favorite",
              tint = if (isFav) DangerRed else Emerald,
            )
          }
        }
        Text(item.description.get(language), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (item.ingredients.isNotBlank()) {
          Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(AmalStrings.get(language, "ingredients"), style = MaterialTheme.typography.labelMedium, color = Emerald)
              Text(item.ingredients, style = MaterialTheme.typography.bodySmall)
            }
          }
        }
        if (!item.sizeOptions.isNullOrBlank()) {
          Text("Options: ${item.sizeOptions}", style = MaterialTheme.typography.labelLarge, color = Forest)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text(Formatters.formatEtb(item.priceEtb), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = Forest)
          Surface(shape = RoundedCornerShape(99.dp), color = if (item.isAvailable) MintSoft else DangerRedSoft) {
            Text(
              if (item.isAvailable) AmalStrings.get(language, "in_stock") else AmalStrings.get(language, "sold_out"),
              style = MaterialTheme.typography.labelMedium,
              color = if (item.isAvailable) Forest else DangerRed,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
          }
        }
        Spacer(Modifier.height(16.dp))
      }
    }
  }
}

@Composable
private fun MenuItemCard(
  item: PublicMenuItemDto,
  isFavorite: Boolean,
  language: AppLanguage,
  isReducedDataMode: Boolean,
  accentHex: Long,
  onClick: () -> Unit,
  onToggleFavorite: () -> Unit,
) {
  Surface(
    modifier = Modifier.fillMaxWidth().clickable { onClick() }.testTag("menu_item_${item.id}"),
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (!isReducedDataMode) {
        Box(
          modifier = Modifier.size(60.dp).clip(RoundedCornerShape(14.dp)).background(Color(accentHex).copy(alpha = 0.16f)),
          contentAlignment = Alignment.Center,
        ) {
          if (!item.mainImageUri.isNullOrBlank()) {
            AsyncImage(
              model = item.mainImageUri.toUri(),
              contentDescription = item.name.get(language),
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
          } else {
            Text(item.name.get(language).take(2).uppercase(), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Emerald)
          }
        }
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(item.name.get(language), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f, fill = false))
          if (item.dietary != DietaryTag.NONE) {
            Surface(shape = RoundedCornerShape(6.dp), color = MintSoft) {
              Text(item.dietary.label.get(language), style = MaterialTheme.typography.labelSmall, color = Forest, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
            }
          }
        }
        Text(item.description.get(language), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(Formatters.formatEtb(item.priceEtb), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = Emerald)
          if (!item.isAvailable) {
            Text(AmalStrings.get(language, "sold_out"), style = MaterialTheme.typography.labelSmall, color = DangerRed)
          }
          if (!item.promoVideoUri.isNullOrBlank()) {
            Text("• Video", style = MaterialTheme.typography.labelSmall, color = GoldDarkText)
          }
        }
      }
      IconButton(onClick = onToggleFavorite, modifier = Modifier.minimumInteractiveComponentSize()) {
        Icon(
          imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
          contentDescription = "Save favorite",
          tint = if (isFavorite) DangerRed else MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun FutureCustomerModulesCard() {
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
    border = BorderStroke(1.dp, Gold.copy(alpha = 0.5f)),
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("Upcoming Ecosystem Modules", style = MaterialTheme.typography.titleSmall)
        PhaseBadge(PhaseTag.FUTURE)
      }
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
          Icon(Icons.Rounded.ShoppingBag, contentDescription = null, tint = Emerald)
          Text("Online Order", style = MaterialTheme.typography.labelSmall)
        }
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
          Icon(Icons.Rounded.EventSeat, contentDescription = null, tint = Emerald)
          Text("Table Booking", style = MaterialTheme.typography.labelSmall)
        }
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
          Icon(Icons.Rounded.Loyalty, contentDescription = null, tint = Emerald)
          Text("Loyalty", style = MaterialTheme.typography.labelSmall)
        }
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
          Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = Emerald)
          Text("Delivery", style = MaterialTheme.typography.labelSmall)
        }
      }
    }
  }
}
