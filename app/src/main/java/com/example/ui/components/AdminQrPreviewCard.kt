package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.TableRestaurant
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AdminTenantMetadata
import com.example.ui.theme.DangerRed
import com.example.ui.theme.ForestCard
import com.example.ui.theme.ForestElevated
import com.example.ui.theme.Gold
import com.example.ui.theme.GoldDarkText
import com.example.ui.theme.GoldSoft
import com.example.ui.theme.Mint
import com.example.ui.theme.TextMutedOnForest
import com.example.util.AmalQrLinkUtil
import com.example.util.QrErrorCorrection
import com.example.util.QrExportUtil

/**
 * Admin ISO/IEC 18004 QR Code Generator & Instant Storefront / Table Menu Preview Card.
 * Operates strictly on zero-trust public tenant metadata ([AdminTenantMetadata]).
 */
@Composable
fun AdminQrPreviewCard(
  tenants: List<AdminTenantMetadata>,
  selectedBusinessId: String,
  onSelectBusinessId: (String) -> Unit,
  onOpenStorefrontMenu: (businessId: String, tableLabel: String?) -> Unit,
  onShowToast: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (tenants.isEmpty()) return

  val context = LocalContext.current
  @Suppress("DEPRECATION")
  val clipboardManager = LocalClipboardManager.current

  val selectedTenant = tenants.firstOrNull { it.businessId == selectedBusinessId } ?: tenants.first()
  var tableLabelInput by rememberSaveable { mutableStateOf("Table 01") }
  var ecLevel by rememberSaveable { mutableStateOf(QrErrorCorrection.M) }

  val payloadResult = remember(selectedTenant.businessId, selectedTenant.slug, tableLabelInput, ecLevel) {
    runCatching {
      AmalQrLinkUtil.generate(
        businessId = selectedTenant.businessId,
        businessName = selectedTenant.name,
        slug = selectedTenant.slug,
        tableLabel = tableLabelInput,
        ecLevel = ecLevel,
      )
    }
  }

  Surface(
    modifier = modifier.fillMaxWidth().testTag("admin_qr_preview_card"),
    shape = RoundedCornerShape(22.dp),
    color = ForestCard,
    border = BorderStroke(1.5.dp, Gold.copy(alpha = 0.75f)),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = Gold, modifier = Modifier.size(24.dp))
          Column {
            Text(
              text = "ISO-18004 QR Menu Linker",
              style = MaterialTheme.typography.titleMedium,
              color = Color.White,
            )
            Text(
              text = "Instant table & storefront menu linking (metadata-only)",
              style = MaterialTheme.typography.labelSmall,
              color = TextMutedOnForest,
            )
          }
        }
        Surface(shape = RoundedCornerShape(8.dp), color = GoldSoft) {
          Text(
            text = "ISO/IEC 18004",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = GoldDarkText,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      // Storefront selector
      Text("Target Storefront", style = MaterialTheme.typography.labelMedium, color = Mint)
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        tenants.forEach { tenant ->
          FilterChip(
            selected = tenant.businessId == selectedTenant.businessId,
            onClick = { onSelectBusinessId(tenant.businessId) },
            label = { Text(tenant.name, maxLines = 1) },
            modifier = Modifier.testTag("admin_qr_tenant_${tenant.businessId}"),
          )
        }
      }

      // Instant table / station presets
      Text("Table / Counter Link Target", style = MaterialTheme.typography.labelMedium, color = Mint)
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FilterChip(
          selected = tableLabelInput.isBlank(),
          onClick = { tableLabelInput = "" },
          label = { Text("Storefront Root") },
          modifier = Modifier.testTag("admin_qr_preset_root"),
        )
        AmalQrLinkUtil.DEFAULT_TABLE_PRESETS.forEach { preset ->
          FilterChip(
            selected = tableLabelInput.equals(preset, ignoreCase = true),
            onClick = { tableLabelInput = preset },
            label = { Text(preset) },
            modifier = Modifier.testTag("admin_qr_preset_${preset.lowercase().replace(" ", "_")}"),
          )
        }
      }

      OutlinedTextField(
        value = tableLabelInput,
        onValueChange = { if (it.length <= 24) tableLabelInput = it },
        label = { Text("Custom Table / Station Code (optional)") },
        placeholder = { Text("e.g. Table 04, Patio-2, VIP-1") },
        leadingIcon = { Icon(Icons.Rounded.TableRestaurant, contentDescription = null, tint = Gold) },
        trailingIcon = {
          if (tableLabelInput.isNotEmpty()) {
            IconButton(
              onClick = { tableLabelInput = "" },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_qr_clear_table_btn"),
            ) {
              Icon(Icons.Rounded.Clear, contentDescription = "Clear table code", tint = TextMutedOnForest)
            }
          }
        },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("admin_qr_table_input"),
      )

      // Error correction selector
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("ECC:", style = MaterialTheme.typography.labelMedium, color = TextMutedOnForest)
        QrErrorCorrection.entries.forEach { level ->
          FilterChip(
            selected = ecLevel == level,
            onClick = { ecLevel = level },
            label = { Text(level.code) },
            modifier = Modifier.testTag("admin_qr_ec_${level.code}"),
          )
        }
      }

      val payload = payloadResult.getOrNull()
      if (payload == null) {
        Surface(shape = RoundedCornerShape(14.dp), color = ForestElevated, border = BorderStroke(1.dp, DangerRed)) {
          Text(
            text = payloadResult.exceptionOrNull()?.message ?: "Unable to encode QR payload",
            style = MaterialTheme.typography.bodySmall,
            color = DangerRed,
            modifier = Modifier.fillMaxWidth().padding(12.dp),
          )
        }
      } else {
        // Live QR Preview Surface
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(18.dp),
          color = ForestElevated,
          border = BorderStroke(1.dp, Mint.copy(alpha = 0.45f)),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Surface(shape = RoundedCornerShape(99.dp), color = Mint.copy(alpha = 0.18f)) {
              Text(
                text = "${payload.targetType.displayLabel} · ${payload.effectiveBadgeLabel}",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = Mint,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
              )
            }

            GenuineQrCodeCanvas(
              publicUrl = payload.url,
              ecLevel = payload.ecLevel,
              modifier = Modifier.size(188.dp).testTag("admin_qr_canvas"),
            )

            Text(
              text = payload.businessName,
              style = MaterialTheme.typography.titleMedium,
              color = Color.White,
              textAlign = TextAlign.Center,
            )

            Text(
              text = payload.url,
              style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
              color = Gold,
              textAlign = TextAlign.Center,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.testTag("admin_qr_url_text"),
            )

            Text(
              text = "${payload.specSummary} · ${payload.payloadBytes}B UTF-8 (${payload.ecLevel.recoveryHint})",
              style = MaterialTheme.typography.labelSmall,
              color = TextMutedOnForest,
              textAlign = TextAlign.Center,
              modifier = Modifier.testTag("admin_qr_spec_text"),
            )
          }
        }

        // Instant link & export action buttons (48dp touch targets)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = { onOpenStorefrontMenu(payload.businessId, payload.tableLabel) },
            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = GoldDarkText),
            modifier = Modifier.weight(1f).height(48.dp).testTag("admin_qr_open_menu_btn"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text("Open Menu", fontWeight = FontWeight.Bold, maxLines = 1)
          }
          OutlinedButton(
            onClick = {
              clipboardManager.setText(AnnotatedString(payload.url))
              onShowToast("Copied QR link: ${payload.url}")
            },
            modifier = Modifier.weight(1f).height(48.dp).testTag("admin_qr_copy_link_btn"),
          ) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp), tint = Mint)
            Spacer(Modifier.width(6.dp))
            Text("Copy Link", color = Color.White, maxLines = 1)
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = {
              val file = QrExportUtil.exportPosterPng(
                context = context,
                slug = payload.normalizedSlug,
                businessName = payload.businessName,
                publicUrl = payload.url,
                templateStyle = payload.targetType.displayLabel,
                ecLevel = payload.ecLevel,
                tableLabel = payload.tableLabel,
              )
              val shared = QrExportUtil.shareFile(context, file, "image/png", "Share AMAL ISO-18004 QR PNG")
              onShowToast(if (shared) "Exported QR PNG: ${file.name}" else "Saved QR PNG: ${file.name}")
            },
            modifier = Modifier.weight(1f).height(48.dp).testTag("admin_qr_export_png_btn"),
          ) {
            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp), tint = Gold)
            Spacer(Modifier.width(6.dp))
            Text("Export PNG", color = Color.White, maxLines = 1)
          }
          OutlinedButton(
            onClick = {
              val file = QrExportUtil.exportPosterPdf(
                context = context,
                slug = payload.normalizedSlug,
                businessName = payload.businessName,
                publicUrl = payload.url,
                templateStyle = payload.targetType.displayLabel,
                ecLevel = payload.ecLevel,
                tableLabel = payload.tableLabel,
              )
              val shared = QrExportUtil.shareFile(context, file, "application/pdf", "Share AMAL ISO-18004 QR PDF")
              onShowToast(if (shared) "Exported QR PDF: ${file.name}" else "Saved QR PDF: ${file.name}")
            },
            modifier = Modifier.weight(1f).height(48.dp).testTag("admin_qr_export_pdf_btn"),
          ) {
            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp), tint = Mint)
            Spacer(Modifier.width(6.dp))
            Text("Export PDF", color = Color.White, maxLines = 1)
          }
        }
      }
    }
  }
}
