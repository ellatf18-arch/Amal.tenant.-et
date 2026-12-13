package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SignalCellularAlt1Bar
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppLanguage
import com.example.model.PhaseTag
import com.example.model.UiStateMode
import com.example.ui.localization.AmalStrings
import com.example.ui.theme.AmalMotion
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedSoft
import com.example.ui.theme.Emerald
import com.example.ui.theme.Forest
import com.example.ui.theme.FutureSlate
import com.example.ui.theme.FutureSlateSoft
import com.example.ui.theme.Gold
import com.example.ui.theme.GoldDarkText
import com.example.ui.theme.GoldSoft
import com.example.ui.theme.Mint
import com.example.ui.theme.MintSoft
import com.example.ui.theme.NotoSansEthiopicFamily
import com.example.ui.theme.Pine
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.rememberReducedMotion
import com.example.util.QrCodeEncoder

@Composable
fun AmalLogoMark(
  modifier: Modifier = Modifier,
  iconSize: Dp = 32.dp,
  showArabic: Boolean = true,
  lightText: Boolean = false,
) {
  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Canvas(
      modifier = Modifier
        .size(iconSize)
        .clip(RoundedCornerShape(9.dp))
        .semantics { contentDescription = "AMAL emblem" },
    ) {
      drawRect(brush = Brush.linearGradient(listOf(Forest, Pine)))
      val w = size.width
      val h = size.height
      drawArc(
        color = Gold,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(w * 0.2f, h * 0.34f),
        size = Size(w * 0.6f, h * 0.6f),
      )
      drawLine(
        color = Gold,
        start = Offset(w * 0.16f, h * 0.72f),
        end = Offset(w * 0.84f, h * 0.72f),
        strokeWidth = w * 0.06f,
        cap = StrokeCap.Round,
      )
      val leaf = Path().apply {
        moveTo(w * 0.5f, h * 0.16f)
        cubicTo(w * 0.69f, h * 0.28f, w * 0.74f, h * 0.52f, w * 0.5f, h * 0.70f)
        cubicTo(w * 0.26f, h * 0.52f, w * 0.31f, h * 0.28f, w * 0.5f, h * 0.16f)
        close()
      }
      drawPath(leaf, color = Mint)
      drawLine(
        color = Forest,
        start = Offset(w * 0.5f, h * 0.32f),
        end = Offset(w * 0.5f, h * 0.70f),
        strokeWidth = w * 0.045f,
        cap = StrokeCap.Round,
      )
    }
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Text(
        text = "AMAL",
        style = MaterialTheme.typography.titleMedium.copy(
          fontWeight = FontWeight.Bold,
          letterSpacing = 1.2.sp,
        ),
        color = if (lightText) Color.White else MaterialTheme.colorScheme.onSurface,
      )
      if (showArabic) {
        Text(
          text = "أمل",
          style = MaterialTheme.typography.titleSmall.copy(
            fontWeight = FontWeight.Bold,
            color = Gold,
          ),
        )
      }
    }
  }
}

@Composable
fun PhaseBadge(
  phase: PhaseTag,
  modifier: Modifier = Modifier,
) {
  val bg = if (phase.isLive) MintSoft else GoldSoft
  val fg = if (phase.isLive) Forest else GoldDarkText
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(99.dp),
    color = bg,
    border = BorderStroke(1.dp, if (phase.isLive) Mint.copy(alpha = 0.5f) else Gold.copy(alpha = 0.6f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Box(
        modifier = Modifier
          .size(7.dp)
          .clip(CircleShape)
          .background(if (phase.isLive) Emerald else WarningAmber),
      )
      Text(
        text = phase.label,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = fg,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
fun LanguageSwitcherBar(
  current: AppLanguage,
  onSelect: (AppLanguage) -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.testTag("language_switcher"),
    shape = RoundedCornerShape(99.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Row(
      modifier = Modifier.padding(2.dp),
      horizontalArrangement = Arrangement.spacedBy(2.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      AppLanguage.entries.forEach { lang ->
        val selected = lang == current
        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(99.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
            .clickable { onSelect(lang) }
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("lang_chip_${lang.name}"),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = lang.shortCode,
            style = MaterialTheme.typography.labelMedium.copy(
              fontFamily = if (lang == AppLanguage.AM) NotoSansEthiopicFamily else MaterialTheme.typography.labelMedium.fontFamily,
              fontWeight = FontWeight.Bold,
            ),
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
fun PrototypeTopBar(
  language: AppLanguage,
  uiStateMode: UiStateMode,
  isDarkForest: Boolean,
  userEmail: String?,
  isDemoSession: Boolean,
  unreadNotificationCount: Int,
  onLanguageChange: (AppLanguage) -> Unit,
  onOpenNotifications: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenBlueprints: () -> Unit,
  onOpenStateSimulator: () -> Unit,
  onOpenAiHub: (() -> Unit)? = null,
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .background(MaterialTheme.colorScheme.surface)
      .padding(horizontal = 12.dp, vertical = 6.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      AmalLogoMark(lightText = isDarkForest)
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        IconButton(
          onClick = onOpenNotifications,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("open_notifications_button"),
        ) {
          BadgedBox(
            badge = {
              if (unreadNotificationCount > 0) {
                Badge(containerColor = Gold, contentColor = GoldDarkText) {
                  Text(unreadNotificationCount.coerceAtMost(99).toString())
                }
              }
            },
          ) {
            Icon(
              imageVector = Icons.Rounded.Notifications,
              contentDescription = "Open notifications",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        IconButton(
          onClick = onOpenSettings,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("open_settings_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Settings,
            contentDescription = "Open settings and profile",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        LanguageSwitcherBar(current = language, onSelect = onLanguageChange)
      }
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (isDemoSession) {
        Surface(shape = RoundedCornerShape(8.dp), color = GoldSoft) {
          Text(
            text = AmalStrings.get(language, "demo_badge"),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = GoldDarkText,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }
      if (userEmail != null) {
        Surface(shape = RoundedCornerShape(8.dp), color = MintSoft) {
          Text(
            text = userEmail,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = Forest,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }
      Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
          .clickable { onOpenBlueprints() }
          .testTag("open_blueprints_button"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.AccountTree,
            contentDescription = "Open architecture blueprints",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(14.dp),
          )
          Text(
            text = "Architecture",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (uiStateMode != UiStateMode.NORMAL) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
          .clickable { onOpenStateSimulator() }
          .testTag("state_simulator_button"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Tune,
            contentDescription = "Simulate network or UI states",
            tint = if (uiStateMode != UiStateMode.NORMAL) Gold else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp),
          )
          Text(
            text = if (uiStateMode != UiStateMode.NORMAL) uiStateMode.label else "Network Mode",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (uiStateMode != UiStateMode.NORMAL) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      if (onOpenAiHub != null) {
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = GoldSoft,
          border = BorderStroke(1.dp, Gold),
          modifier = Modifier
            .clickable { onOpenAiHub() }
            .testTag("open_ai_assistant_button"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.AutoAwesome,
              contentDescription = "Open AMAL AI Assistant and Jimma Map",
              tint = GoldDarkText,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = AmalStrings.get(language, "ai_hub_title"),
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = GoldDarkText,
            )
          }
        }
      }
    }
  }
}

@Composable
fun StateOverlayWrapper(
  mode: UiStateMode,
  language: AppLanguage,
  onResetToNormal: () -> Unit,
  onRequireSignIn: () -> Unit,
  content: @Composable () -> Unit,
) {
  Column(modifier = Modifier.fillMaxSize()) {
    if (mode == UiStateMode.OFFLINE) {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        color = WarningAmber,
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Rounded.CloudOff, contentDescription = "Offline", tint = Color.White)
            Text(
              text = when (language) {
                AppLanguage.EN -> "Offline — showing cached Room data"
                AppLanguage.AM -> "ከመስመር ውጭ — የተቀመጠው መረጃ እየታየ ነው"
                AppLanguage.OM -> "Sarara ala — odeeffannoon kuufame mul'achaa jira"
              },
              style = MaterialTheme.typography.labelMedium,
              color = Color.White,
            )
          }
          OutlinedButton(
            onClick = onResetToNormal,
            border = BorderStroke(1.dp, Color.White),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Text(AmalStrings.get(language, "retry"))
          }
        }
      }
    }
    if (mode == UiStateMode.SLOW_NETWORK) {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Pine,
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(Icons.Rounded.SignalCellularAlt1Bar, contentDescription = "Low bandwidth", tint = Gold)
          Text(
            text = when (language) {
              AppLanguage.EN -> "Reduced-Data Mode active: videos paused, compact layout enabled"
              AppLanguage.AM -> "ዝቅተኛ ዳታ ሁነታ በርቷል፡ ቪዲዮዎች ቆመዋል"
              AppLanguage.OM -> "Haalli Daataa Xiqqaa banaadha: viidiyoon dhaabbatee jira"
            },
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
          )
        }
      }
    }

    when (mode) {
      UiStateMode.LOADING -> LoadingSkeletonScreen(language, onResetToNormal)
      UiStateMode.EMPTY -> EmptyStateScreen(language, onResetToNormal)
      UiStateMode.ERROR -> ErrorStateScreen(language, onResetToNormal)
      UiStateMode.PERMISSION_DENIED -> PermissionDeniedScreen(language, onResetToNormal)
      UiStateMode.SESSION_EXPIRED -> SessionExpiredScreen(language, onRequireSignIn)
      UiStateMode.NORMAL, UiStateMode.OFFLINE, UiStateMode.SLOW_NETWORK -> content()
    }
  }
}

@Composable
private fun LoadingSkeletonScreen(language: AppLanguage, onReset: () -> Unit) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(20.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(140.dp)
        .clip(RoundedCornerShape(18.dp))
        .background(MaterialTheme.colorScheme.surfaceVariant),
    )
    repeat(4) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier = Modifier
            .size(64.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Box(
            modifier = Modifier
              .fillMaxWidth(0.65f)
              .height(16.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(MaterialTheme.colorScheme.surfaceVariant),
          )
          Box(
            modifier = Modifier
              .fillMaxWidth(0.9f)
              .height(12.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(MaterialTheme.colorScheme.surfaceVariant),
          )
        }
      }
    }
    OutlinedButton(
      onClick = onReset,
      modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
    ) {
      Text(AmalStrings.get(language, "retry"))
    }
  }
}

@Composable
fun EmptyStateScreen(language: AppLanguage, onReset: () -> Unit) {
  Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
      Column(
        modifier = Modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Icon(Icons.Rounded.Inbox, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
        Text(AmalStrings.get(language, "empty_title"), style = MaterialTheme.typography.titleMedium)
        Text(AmalStrings.get(language, "empty_body"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = onReset, modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()) {
          Text(AmalStrings.get(language, "clear_filters"))
        }
      }
    }
  }
}

@Composable
private fun ErrorStateScreen(language: AppLanguage, onReset: () -> Unit) {
  Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.4f)),
    ) {
      Column(
        modifier = Modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = DangerRed, modifier = Modifier.size(48.dp))
        Text(AmalStrings.get(language, "error_title"), style = MaterialTheme.typography.titleMedium)
        Text(AmalStrings.get(language, "error_body"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(
          onClick = onReset,
          colors = ButtonDefaults.buttonColors(containerColor = DangerRed, contentColor = Color.White),
          modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
        ) {
          Text(AmalStrings.get(language, "retry"))
        }
      }
    }
  }
}

@Composable
private fun PermissionDeniedScreen(language: AppLanguage, onReset: () -> Unit) {
  Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
      Column(
        modifier = Modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier = Modifier.size(56.dp).clip(CircleShape).background(DangerRedSoft),
          contentAlignment = Alignment.Center,
        ) {
          Icon(Icons.Rounded.Lock, contentDescription = null, tint = DangerRed)
        }
        Text(AmalStrings.get(language, "permission_denied_title"), style = MaterialTheme.typography.titleMedium)
        Text(AmalStrings.get(language, "permission_denied_body"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = onReset, modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()) {
          Text(AmalStrings.get(language, "see_demo"))
        }
      }
    }
  }
}

@Composable
private fun SessionExpiredScreen(language: AppLanguage, onSignIn: () -> Unit) {
  Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, Gold),
    ) {
      Column(
        modifier = Modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null, tint = Emerald, modifier = Modifier.size(48.dp))
        Text(AmalStrings.get(language, "session_expired_title"), style = MaterialTheme.typography.titleMedium)
        Text(AmalStrings.get(language, "session_expired_body"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = onSignIn, modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()) {
          Text(AmalStrings.get(language, "sign_in"))
        }
      }
    }
  }
}

/**
 * Genuine ISO/IEC 18004 QR Code Renderer backed by QrCodeEncoder.
 * Renders high-contrast black modules on pure white with a 4-module quiet zone so any camera scans it reliably.
 */
@Composable
fun GenuineQrCodeCanvas(
  publicUrl: String,
  modifier: Modifier = Modifier,
  ecLevel: com.example.util.QrErrorCorrection = com.example.util.QrErrorCorrection.M,
) {
  val matrix = remember(publicUrl, ecLevel) { QrCodeEncoder.encode(publicUrl, ecLevel) }
  Box(
    modifier = modifier
      .clip(RoundedCornerShape(16.dp))
      .background(Color.White)
      .border(2.dp, Mint, RoundedCornerShape(16.dp))
      .padding(10.dp)
      .semantics { contentDescription = "Scannable QR code for $publicUrl" },
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val quiet = 4
      val total = matrix.size + quiet * 2
      val cell = size.minDimension / total.toFloat()
      drawRect(Color.White)
      for (r in 0 until matrix.size) {
        for (c in 0 until matrix.size) {
          if (matrix.get(r, c)) {
            drawRect(
              color = Color.Black,
              topLeft = Offset((c + quiet) * cell, (r + quiet) * cell),
              size = Size(cell + 0.4f, cell + 0.4f),
            )
          }
        }
      }
    }
  }
}

@Composable
fun QrScanTrendChart(
  values: List<Int>,
  labels: List<String>,
  modifier: Modifier = Modifier,
) {
  val reducedMotion = rememberReducedMotion()
  var visible by remember(values) { mutableStateOf(reducedMotion) }
  LaunchedEffect(values) { visible = true }
  val progress by animateFloatAsState(
    targetValue = if (visible) 1f else 0.15f,
    animationSpec = AmalMotion.feedbackTween(reducedMotion),
    label = "qr_chart_progress",
  )

  val safeValues = if (values.isEmpty()) listOf(0) else values
  val maxVal = (safeValues.maxOrNull() ?: 1).coerceAtLeast(1)
  Column(
    modifier = modifier.semantics {
      contentDescription = "QR scan chart: ${safeValues.zip(labels).joinToString { "${it.second} ${it.first}" }}"
    },
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Canvas(
      modifier = Modifier
        .fillMaxWidth()
        .height(110.dp),
    ) {
      val barWidth = size.width / (safeValues.size * 1.8f)
      val step = size.width / safeValues.size
      safeValues.forEachIndexed { idx, value ->
        val ratio = (value.toFloat() / maxVal.toFloat()) * progress
        val barH = ((size.height - 16f) * ratio).coerceAtLeast(4f)
        val x = idx * step + (step - barWidth) / 2f
        val y = size.height - barH
        drawRoundRect(
          color = if (idx == safeValues.lastIndex) Gold else Mint,
          topLeft = Offset(x, y),
          size = Size(barWidth, barH),
          cornerRadius = CornerRadius(8f, 8f),
        )
      }
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      labels.forEach { lbl ->
        Text(
          text = lbl,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
fun LanguageSplitBar(
  omCount: Int,
  amCount: Int,
  enCount: Int,
) {
  val total = (omCount + amCount + enCount).coerceAtLeast(1)
  val omPct = (omCount * 100) / total
  val amPct = (amCount * 100) / total
  val enPct = (100 - omPct - amPct).coerceAtLeast(0)
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(12.dp)
        .clip(RoundedCornerShape(99.dp)),
    ) {
      Box(modifier = Modifier.weight(omPct.coerceAtLeast(1).toFloat()).fillMaxSize().background(Mint))
      Box(modifier = Modifier.weight(amPct.coerceAtLeast(1).toFloat()).fillMaxSize().background(Gold))
      Box(modifier = Modifier.weight(enPct.coerceAtLeast(1).toFloat()).fillMaxSize().background(FutureSlateSoft))
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text("Afaan Oromo $omPct%", style = MaterialTheme.typography.labelSmall, color = Mint)
      Text("አማርኛ $amPct%", style = MaterialTheme.typography.labelSmall, color = Gold)
      Text("English $enPct%", style = MaterialTheme.typography.labelSmall, color = FutureSlate)
    }
  }
}
