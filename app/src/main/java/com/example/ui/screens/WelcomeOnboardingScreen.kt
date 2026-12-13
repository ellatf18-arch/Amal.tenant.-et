package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppLanguage
import com.example.model.LocalizedText
import com.example.ui.components.AmalLogoMark
import com.example.ui.components.LanguageSwitcherBar
import com.example.ui.localization.AmalStrings
import com.example.ui.theme.Emerald
import com.example.ui.theme.Forest
import com.example.ui.theme.Gold
import com.example.ui.theme.GoldDarkText
import com.example.ui.theme.Mint
import com.example.ui.theme.MintSoft
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.Pine
import com.example.ui.theme.TextMutedOnForest
import com.example.ui.theme.WarmOffWhite
import kotlinx.coroutines.launch

private data class OnboardingPageSpec(
  val icon: ImageVector,
  val badge: LocalizedText,
  val title: LocalizedText,
  val description: LocalizedText,
  val accentColor: Color,
)

private val onboardingPages = listOf(
  OnboardingPageSpec(
    icon = Icons.Rounded.QrCodeScanner,
    badge = LocalizedText("01 · CUSTOMER", "01 · ደንበኛ", "01 · MAAMILA"),
    title = LocalizedText(
      "Zero-Login QR Menus",
      "ያለ መግቢያ የQR ሜኑዎች",
      "Meenuu QR Seensa Malee",
    ),
    description = LocalizedText(
      "Diners scan a table QR or browse Jimma cafés, restaurants, and hotels in seconds — no account required.",
      "ተመጋቢዎች በሰከንዶች ውስጥ የጠረጴዛ QR ስካን በማድረግ የጅማ ካፌዎችን፣ ምግብ ቤቶችን እና ሆቴሎችን ያለ መለያ ይመለከታሉ።",
      "Maamiltoonni sekondii keessatti QR minjaalaa skaan gochuun kaaffee, mana nyaataa fi hoteela Jimmaa ilaalu.",
    ),
    accentColor = Emerald,
  ),
  OnboardingPageSpec(
    icon = Icons.Rounded.Print,
    badge = LocalizedText("02 · OWNER STUDIO", "02 · የባለቤት ስቱዲዮ", "02 · ABBAA QABEENYAA"),
    title = LocalizedText(
      "Live Catalog & Printable QR Posters",
      "ቀጥታ ሜኑ እና የሚታተሙ QR ፖስተሮች",
      "Meenuu Kallattii fi Poostara QR Maxxanfamu",
    ),
    description = LocalizedText(
      "Update prices, fasting labels, and out-of-stock switches anytime, then export real ISO-18004 PNG & PDF table posters.",
      "ዋጋዎችን፣ የጾም/ፍስግ ምልክቶችን እና የክምችት ሁኔታን በማንኛውም ጊዜ ያዘምኑ፤ የሚታተሙ PNG እና PDF ፖስተሮችን ያጋሩ።",
      "Gatii, mallattoo soomaa fi dhiyeessii yeroo barbaaddan haaromsaa; poostara PNG fi PDF qoodaa.",
    ),
    accentColor = Gold,
  ),
  OnboardingPageSpec(
    icon = Icons.Rounded.Language,
    badge = LocalizedText("03 · ETHIOPIA READY", "03 · ለኢትዮጵያ ዝግጁ", "03 · ITOOPHIYAAF QOPHII"),
    title = LocalizedText(
      "EN · አማርኛ · Afaan Oromo + Offline",
      "EN · አማርኛ · Afaan Oromo + ከመስመር ውጭ",
      "EN · አማርኛ · Afaan Oromo + Sarara Ala",
    ),
    description = LocalizedText(
      "Built for Jimma hospitality with Reduced-Data Mode for 2G/3G, Room offline cache, and tenant-isolated staff roles.",
      "ለጅማ መስተንግዶ በዝቅተኛ ዳታ ሁነታ (2G/3G)፣ ከመስመር ውጭ መረጃ እና ደህንነቱ የተጠበቀ የቡድን ፈቃድ የተገነባ።",
      "Keessummeessuu Jimmaaf Haala Daataa Xiqqaa (2G/3G), kuusaa sarara alaa fi gahee hojjettootaa eegamaa qabu.",
    ),
    accentColor = Mint,
  ),
)

@Composable
fun WelcomeOnboardingScreen(
  language: AppLanguage,
  onLanguageChange: (AppLanguage) -> Unit,
  onFinishOnboarding: (openAuthAfter: Boolean) -> Unit,
) {
  var showPager by remember { mutableStateOf(false) }

  if (showPager) {
    BackHandler { showPager = false }
    OnboardingPagerPhase(
      language = language,
      onLanguageChange = onLanguageChange,
      onSkip = { onFinishOnboarding(false) },
      onFinishExplore = { onFinishOnboarding(false) },
      onOpenAuth = { onFinishOnboarding(true) },
    )
  } else {
    WelcomeHeroPhase(
      language = language,
      onLanguageChange = onLanguageChange,
      onGetStarted = { showPager = true },
      onSkipToExplore = { onFinishOnboarding(false) },
      onSignIn = { onFinishOnboarding(true) },
    )
  }
}

@Composable
private fun WelcomeHeroPhase(
  language: AppLanguage,
  onLanguageChange: (AppLanguage) -> Unit,
  onGetStarted: () -> Unit,
  onSkipToExplore: () -> Unit,
  onSignIn: () -> Unit,
) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Brush.verticalGradient(listOf(Forest, Pine, Forest))),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 560.dp)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Jimma · Ethiopia → Global",
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
          color = Mint,
        )
        LanguageSwitcherBar(current = language, onSelect = onLanguageChange)
      }

      Spacer(Modifier.height(24.dp))

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        HospitalityCrestIllustration(
          modifier = Modifier
            .size(168.dp)
            .semantics { contentDescription = "AMAL Jimma hospitality illustration" },
        )

        AmalLogoMark(
          iconSize = 44.dp,
          showArabic = true,
          lightText = true,
        )

        Text(
          text = AmalStrings.get(language, "tagline").uppercase(),
          style = MaterialTheme.typography.labelLarge.copy(
            letterSpacing = 1.4.sp,
            fontWeight = FontWeight.Bold,
          ),
          color = Gold,
          textAlign = TextAlign.Center,
        )

        Text(
          text = AmalStrings.get(language, "welcome_subtitle"),
          style = MaterialTheme.typography.bodyLarge,
          color = TextMutedOnForest,
          textAlign = TextAlign.Center,
        )

        Surface(
          shape = RoundedCornerShape(99.dp),
          color = Color.White.copy(alpha = 0.08f),
          border = BorderStroke(1.dp, Mint.copy(alpha = 0.35f)),
        ) {
          Text(
            text = "Digital Menus · ISO-18004 QR · Amal.et",
            style = MaterialTheme.typography.labelMedium,
            color = MintSoft,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
          )
        }
      }

      Spacer(Modifier.height(28.dp))

      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
          onClick = onGetStarted,
          colors = ButtonDefaults.buttonColors(
            containerColor = Gold,
            contentColor = GoldDarkText,
          ),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("welcome_get_started_btn"),
        ) {
          Text(
            text = AmalStrings.get(language, "get_started"),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          )
          Spacer(Modifier.width(8.dp))
          Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = onSignIn,
            border = BorderStroke(1.dp, Mint.copy(alpha = 0.6f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("welcome_sign_in_btn"),
          ) {
            Text(AmalStrings.get(language, "sign_in"))
          }
          TextButton(
            onClick = onSkipToExplore,
            colors = ButtonDefaults.textButtonColors(contentColor = TextMutedOnForest),
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("welcome_skip_btn"),
          ) {
            Text(AmalStrings.get(language, "skip"))
          }
        }
      }
    }
  }
}

@Composable
private fun OnboardingPagerPhase(
  language: AppLanguage,
  onLanguageChange: (AppLanguage) -> Unit,
  onSkip: () -> Unit,
  onFinishExplore: () -> Unit,
  onOpenAuth: () -> Unit,
) {
  val pagerState = rememberPagerState(pageCount = { onboardingPages.size })
  val scope = rememberCoroutineScope()
  val isLastPage = pagerState.currentPage == onboardingPages.lastIndex

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(WarmOffWhite),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 560.dp)
        .padding(horizontal = 20.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        LanguageSwitcherBar(current = language, onSelect = onLanguageChange)
        TextButton(
          onClick = onSkip,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("onboarding_skip_btn"),
        ) {
          Text(
            text = AmalStrings.get(language, "skip"),
            color = MutedSlate,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }

      HorizontalPager(
        state = pagerState,
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
      ) { pageIndex ->
        val page = onboardingPages[pageIndex]
        Column(
          modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          Surface(
            shape = RoundedCornerShape(28.dp),
            color = Forest,
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 4.dp),
          ) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(Forest, Pine)))
                .padding(28.dp),
              contentAlignment = Alignment.Center,
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
              ) {
                Surface(
                  shape = RoundedCornerShape(99.dp),
                  color = Color.White.copy(alpha = 0.12f),
                ) {
                  Text(
                    text = page.badge.get(language),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = Gold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                  )
                }
                Box(
                  modifier = Modifier
                    .size(92.dp)
                    .clip(CircleShape)
                    .background(page.accentColor.copy(alpha = 0.22f)),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = page.icon,
                    contentDescription = page.title.get(language),
                    tint = if (page.accentColor == Emerald) Mint else page.accentColor,
                    modifier = Modifier.size(46.dp),
                  )
                }
                StorefrontMiniGraphic(pageIndex = pageIndex)
              }
            }
          }

          Spacer(Modifier.height(22.dp))

          Text(
            text = page.title.get(language),
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = Forest,
            textAlign = TextAlign.Center,
          )

          Spacer(Modifier.height(10.dp))

          Text(
            text = page.description.get(language),
            style = MaterialTheme.typography.bodyLarge,
            color = MutedSlate,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp),
          )
        }
      }

      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          repeat(onboardingPages.size) { index ->
            val selected = pagerState.currentPage == index
            Box(
              modifier = Modifier
                .height(8.dp)
                .width(if (selected) 26.dp else 8.dp)
                .clip(CircleShape)
                .background(if (selected) Emerald else Color(0xFFC9D5CD)),
            )
          }
        }

        if (isLastPage) {
          Button(
            onClick = onFinishExplore,
            colors = ButtonDefaults.buttonColors(containerColor = Forest, contentColor = Color.White),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
              .fillMaxWidth()
              .height(52.dp)
              .testTag("onboarding_finish_btn"),
          ) {
            Icon(Icons.Rounded.Storefront, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(
              text = AmalStrings.get(language, "finish_onboarding"),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
          }
          OutlinedButton(
            onClick = onOpenAuth,
            border = BorderStroke(1.dp, Emerald),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Forest),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("onboarding_sign_in_btn"),
          ) {
            Text("${AmalStrings.get(language, "sign_in")} / ${AmalStrings.get(language, "sign_up")}")
          }
        } else {
          Button(
            onClick = {
              scope.launch {
                pagerState.animateScrollToPage((pagerState.currentPage + 1).coerceAtMost(onboardingPages.lastIndex))
              }
            },
            colors = ButtonDefaults.buttonColors(containerColor = Forest, contentColor = Color.White),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
              .fillMaxWidth()
              .height(52.dp)
              .testTag("onboarding_next_btn"),
          ) {
            Text(
              text = AmalStrings.get(language, "next"),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
            Spacer(Modifier.width(8.dp))
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
          }
        }
      }
    }
  }
}

@Composable
private fun HospitalityCrestIllustration(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height

    // Outer ambient ring
    drawCircle(
      color = Mint.copy(alpha = 0.14f),
      radius = w * 0.48f,
      center = Offset(w / 2f, h / 2f),
    )
    drawCircle(
      color = Gold.copy(alpha = 0.22f),
      radius = w * 0.37f,
      center = Offset(w / 2f, h / 2f),
    )

    // Jimma rolling hills silhouette
    val hill = Path().apply {
      moveTo(w * 0.14f, h * 0.68f)
      quadraticTo(w * 0.34f, h * 0.50f, w * 0.54f, h * 0.64f)
      quadraticTo(w * 0.72f, h * 0.46f, w * 0.86f, h * 0.68f)
      lineTo(w * 0.86f, h * 0.76f)
      lineTo(w * 0.14f, h * 0.76f)
      close()
    }
    drawPath(hill, color = Mint.copy(alpha = 0.85f))

    // Coffee Jebena / cup base & golden steam arc
    drawRoundRect(
      color = Gold,
      topLeft = Offset(w * 0.34f, h * 0.54f),
      size = Size(w * 0.32f, h * 0.18f),
      cornerRadius = CornerRadius(18f, 18f),
    )
    drawArc(
      color = Gold,
      startAngle = 200f,
      sweepAngle = 140f,
      useCenter = false,
      topLeft = Offset(w * 0.40f, h * 0.26f),
      size = Size(w * 0.20f, h * 0.22f),
      style = androidx.compose.ui.graphics.drawscope.Stroke(width = w * 0.032f, cap = StrokeCap.Round),
    )
    drawCircle(
      color = MintSoft,
      radius = w * 0.04f,
      center = Offset(w * 0.50f, h * 0.22f),
    )
  }
}

@Composable
private fun StorefrontMiniGraphic(pageIndex: Int) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    val chips = when (pageIndex) {
      0 -> listOf("Kebena Coffee", "Jimma Hotel", "Tabor Bakery")
      1 -> listOf("PNG 1200px", "PDF A4", "ETB Pricing")
      else -> listOf("EN", "አማርኛ", "Afaan Oromo")
    }
    chips.forEach { label ->
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
      ) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall,
          color = Color.White,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
      }
    }
  }
}
