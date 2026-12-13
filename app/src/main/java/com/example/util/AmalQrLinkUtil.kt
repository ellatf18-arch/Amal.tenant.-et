package com.example.util

import android.graphics.Bitmap
import java.nio.charset.StandardCharsets
import java.util.Locale

enum class QrLinkTarget(val displayLabel: String) {
  STOREFRONT_MENU("Storefront Menu"),
  TABLE_MENU("Table Link"),
  COUNTER_PICKUP("Counter / Pickup"),
}

/**
 * Immutable output produced by [AmalQrLinkUtil.generate], containing the canonical AMAL
 * deep-link URL (`https://amal.et/m/<slug>` with optional `?table=<id>`), its ISO/IEC 18004
 * QR matrix, and encoding telemetry for live Admin & Business previews.
 */
data class Iso18004QrPayload(
  val businessId: String,
  val businessName: String,
  val normalizedSlug: String,
  val tableLabel: String?,
  val tableParam: String?,
  val targetType: QrLinkTarget,
  val url: String,
  val ecLevel: QrErrorCorrection,
  val matrix: QrMatrix,
  val payloadBytes: Int,
  val quietZoneModules: Int = 4,
) {
  val specSummary: String
    get() = "ISO/IEC 18004 · v${matrix.version} (${matrix.size}×${matrix.size}) · EC-${ecLevel.code} · Mask ${matrix.maskPattern}"

  val effectiveBadgeLabel: String
    get() = if (tableLabel.isNullOrBlank()) targetType.displayLabel else tableLabel
}

/**
 * ISO/IEC 18004 QR Code Generation Utility for instant storefront and table menu linking.
 * Generates canonical URLs (`https://amal.et/m/<slug>` and `https://amal.et/m/<slug>?table=<token>`)
 * and pure-Kotlin Reed-Solomon QR matrices with configurable Error Correction levels (L/M/Q/H).
 */
object AmalQrLinkUtil {
  const val BASE_MENU_URL = "https://amal.et/m/"

  val DEFAULT_TABLE_PRESETS: List<String> = listOf(
    "Table 01",
    "Table 02",
    "Table 04",
    "Table 08",
    "VIP-1",
    "Counter",
  )

  fun normalizeSlug(raw: String): String {
    val cleaned = raw.trim()
      .lowercase(Locale.ROOT)
      .replace(Regex("[^a-z0-9-]+"), "-")
      .replace(Regex("-{2,}"), "-")
      .trim('-')
    return cleaned.ifBlank { "menu" }
  }

  fun normalizeTableParam(raw: String?): String? {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return null
    val cleaned = trimmed
      .lowercase(Locale.ROOT)
      .replace(Regex("[^a-z0-9_-]+"), "-")
      .replace(Regex("-{2,}"), "-")
      .trim('-')
      .take(24)
    return cleaned.ifBlank { null }
  }

  fun buildMenuUrl(slug: String, tableLabel: String? = null): String {
    val cleanSlug = normalizeSlug(slug)
    val cleanTable = normalizeTableParam(tableLabel)
    return if (cleanTable == null) {
      "$BASE_MENU_URL$cleanSlug"
    } else {
      "$BASE_MENU_URL$cleanSlug?table=$cleanTable"
    }
  }

  fun generate(
    businessId: String,
    businessName: String,
    slug: String,
    tableLabel: String? = null,
    ecLevel: QrErrorCorrection = QrErrorCorrection.M,
  ): Iso18004QrPayload {
    val cleanSlug = normalizeSlug(slug)
    val trimmedLabel = tableLabel?.trim()?.takeIf { it.isNotEmpty() }
    val tableParam = normalizeTableParam(trimmedLabel)
    val url = buildMenuUrl(cleanSlug, trimmedLabel)
    val targetType = when {
      tableParam == null -> QrLinkTarget.STOREFRONT_MENU
      tableParam.contains("counter") || tableParam.contains("pickup") -> QrLinkTarget.COUNTER_PICKUP
      else -> QrLinkTarget.TABLE_MENU
    }
    val matrix = QrCodeEncoder.encode(url, ecLevel)
    val byteCount = url.toByteArray(StandardCharsets.UTF_8).size

    return Iso18004QrPayload(
      businessId = businessId,
      businessName = businessName,
      normalizedSlug = cleanSlug,
      tableLabel = trimmedLabel,
      tableParam = tableParam,
      targetType = targetType,
      url = url,
      ecLevel = ecLevel,
      matrix = matrix,
      payloadBytes = byteCount,
    )
  }

  fun renderBitmap(
    payload: Iso18004QrPayload,
    pixelSize: Int = 720,
    quietModules: Int = payload.quietZoneModules,
  ): Bitmap = QrExportUtil.renderQrMatrixBitmap(
    matrix = payload.matrix,
    pixelSize = pixelSize,
    quietModules = quietModules,
  )
}
