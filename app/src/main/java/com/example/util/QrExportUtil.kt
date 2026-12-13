package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import androidx.core.graphics.createBitmap
import androidx.core.graphics.toColorInt
import java.io.File
import java.io.FileOutputStream

object QrExportUtil {

  fun renderQrMatrixBitmap(matrix: QrMatrix, pixelSize: Int = 720, quietModules: Int = 4): Bitmap {
    val totalModules = matrix.size + quietModules * 2
    val cell = pixelSize.toFloat() / totalModules.toFloat()
    val bitmap = createBitmap(pixelSize, pixelSize)
    val canvas = Canvas(bitmap)
    canvas.drawColor(Color.WHITE)

    val paint = Paint().apply {
      color = Color.BLACK // High contrast black modules on white for reliable low-light camera scanning
      style = Paint.Style.FILL
      isAntiAlias = false
    }
    for (r in 0 until matrix.size) {
      for (c in 0 until matrix.size) {
        if (matrix.get(r, c)) {
          val left = (c + quietModules) * cell
          val top = (r + quietModules) * cell
          canvas.drawRect(left, top, left + cell, top + cell, paint)
        }
      }
    }
    return bitmap
  }

  fun renderBrandedPosterBitmap(
    businessName: String,
    publicUrl: String,
    templateStyle: String,
    matrix: QrMatrix,
    widthPx: Int = 1080,
    heightPx: Int = 1480,
    tableLabel: String? = null,
  ): Bitmap {
    val bmp = createBitmap(widthPx, heightPx)
    val canvas = Canvas(bmp)
    canvas.drawColor("#FAF9F5".toColorInt())

    val forestPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = "#08261B".toColorInt() }
    val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = "#F5B82E".toColorInt() }
    val emeraldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = "#15803D".toColorInt() }

    // Header band
    canvas.drawRect(0f, 0f, widthPx.toFloat(), 250f, forestPaint)

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      textSize = 54f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
    }
    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = "#F5B82E".toColorInt()
      textSize = 30f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
    }
    val headerTag = if (tableLabel.isNullOrBlank()) {
      "AMAL أمل · $templateStyle"
    } else {
      "AMAL أمل · $templateStyle · $tableLabel"
    }
    canvas.drawText(headerTag, widthPx / 2f, 92f, subPaint)
    canvas.drawText(businessName, widthPx / 2f, 175f, titlePaint)

    // Gold accent rule
    canvas.drawRect(120f, 250f, widthPx - 120f, 260f, goldPaint)

    // Scannable QR Bitmap centered with white quiet-zone card
    val qrSize = 720
    val qrBitmap = renderQrMatrixBitmap(matrix, pixelSize = qrSize, quietModules = 4)
    val qrLeft = (widthPx - qrSize) / 2f
    val qrTop = 340f
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = "#DDE5DF".toColorInt()
      style = Paint.Style.STROKE
      strokeWidth = 6f
    }
    val cardRect = RectF(qrLeft - 24f, qrTop - 24f, qrLeft + qrSize + 24f, qrTop + qrSize + 24f)
    canvas.drawRoundRect(cardRect, 28f, 28f, Paint().apply { color = Color.WHITE })
    canvas.drawRoundRect(cardRect, 28f, 28f, borderPaint)
    canvas.drawBitmap(qrBitmap, qrLeft, qrTop, null)

    val scanHintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = "#08261B".toColorInt()
      textSize = 36f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
    }
    val scanPrompt = if (tableLabel.isNullOrBlank()) {
      "Scan to View Digital Menu"
    } else {
      "Scan for $tableLabel Digital Menu"
    }
    canvas.drawText(scanPrompt, widthPx / 2f, qrTop + qrSize + 110f, scanHintPaint)

    val langHintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = emeraldPaint.color
      textSize = 28f
      textAlign = Paint.Align.CENTER
    }
    canvas.drawText("English · አማርኛ · Afaan Oromo", widthPx / 2f, qrTop + qrSize + 165f, langHintPaint)

    val urlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = "#4B6156".toColorInt()
      textSize = 26f
      textAlign = Paint.Align.CENTER
    }
    canvas.drawText(publicUrl, widthPx / 2f, heightPx - 95f, urlPaint)
    canvas.drawText(
      "ISO/IEC 18004 · v${matrix.version} (${matrix.size}x${matrix.size}) · EC-${matrix.ecLevel.code}",
      widthPx / 2f,
      heightPx - 45f,
      urlPaint,
    )
    return bmp
  }

  fun exportPosterPng(
    context: Context,
    slug: String,
    businessName: String,
    publicUrl: String,
    templateStyle: String,
    ecLevel: QrErrorCorrection = QrErrorCorrection.M,
    tableLabel: String? = null,
  ): File {
    val matrix = QrCodeEncoder.encode(publicUrl, ecLevel)
    val poster = renderBrandedPosterBitmap(
      businessName = businessName,
      publicUrl = publicUrl,
      templateStyle = templateStyle,
      matrix = matrix,
      tableLabel = tableLabel,
    )
    val dir = File(context.cacheDir, "qr_exports").apply { mkdirs() }
    val tableSuffix = AmalQrLinkUtil.normalizeTableParam(tableLabel)?.let { "-$it" }.orEmpty()
    val outFile = File(dir, "amal-qr-${AmalQrLinkUtil.normalizeSlug(slug)}$tableSuffix.png")
    FileOutputStream(outFile).use { fos ->
      poster.compress(Bitmap.CompressFormat.PNG, 100, fos)
    }
    return outFile
  }

  fun exportPosterPdf(
    context: Context,
    slug: String,
    businessName: String,
    publicUrl: String,
    templateStyle: String,
    ecLevel: QrErrorCorrection = QrErrorCorrection.M,
    tableLabel: String? = null,
  ): File {
    val matrix = QrCodeEncoder.encode(publicUrl, ecLevel)
    val poster = renderBrandedPosterBitmap(
      businessName = businessName,
      publicUrl = publicUrl,
      templateStyle = templateStyle,
      matrix = matrix,
      widthPx = 1190,
      heightPx = 1684,
      tableLabel = tableLabel,
    )
    val dir = File(context.cacheDir, "qr_exports").apply { mkdirs() }
    val tableSuffix = AmalQrLinkUtil.normalizeTableParam(tableLabel)?.let { "-$it" }.orEmpty()
    val outFile = File(dir, "amal-qr-${AmalQrLinkUtil.normalizeSlug(slug)}$tableSuffix.pdf")

    val nativeSuccess = runCatching {
      val doc = PdfDocument()
      try {
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val destRect = RectF(0f, 0f, 595f, 842f)
        page.canvas.drawBitmap(poster, null, destRect, Paint(Paint.FILTER_BITMAP_FLAG))
        doc.finishPage(page)
        FileOutputStream(outFile).use { fos -> doc.writeTo(fos) }
      } finally {
        runCatching { doc.close() }
      }
      true
    }.getOrDefault(false)

    if (!nativeSuccess) {
      writeSinglePageImagePdf(poster, outFile)
    }
    return outFile
  }

  private fun writeSinglePageImagePdf(bitmap: Bitmap, outFile: File) {
    val jpegBytes = java.io.ByteArrayOutputStream().use { baos ->
      bitmap.compress(Bitmap.CompressFormat.JPEG, 92, baos)
      baos.toByteArray()
    }
    val w = bitmap.width
    val h = bitmap.height
    val contentStream = "q\n595 0 0 842 0 0 cm\n/Im0 Do\nQ\n".toByteArray(Charsets.US_ASCII)

    val offsets = mutableListOf<Int>()
    val baos = java.io.ByteArrayOutputStream()
    fun writeAscii(s: String) = baos.write(s.toByteArray(Charsets.US_ASCII))

    writeAscii("%PDF-1.4\n")
    offsets += baos.size()
    writeAscii("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")
    offsets += baos.size()
    writeAscii("2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n")
    offsets += baos.size()
    writeAscii("3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /XObject << /Im0 4 0 R >> >> /Contents 5 0 R >>\nendobj\n")
    offsets += baos.size()
    writeAscii("4 0 obj\n<< /Type /XObject /Subtype /Image /Width $w /Height $h /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length ${jpegBytes.size} >>\nstream\n")
    baos.write(jpegBytes)
    writeAscii("\nendstream\nendobj\n")
    offsets += baos.size()
    writeAscii("5 0 obj\n<< /Length ${contentStream.size} >>\nstream\n")
    baos.write(contentStream)
    writeAscii("endstream\nendobj\n")

    val xrefOffset = baos.size()
    writeAscii("xref\n0 ${offsets.size + 1}\n0000000000 65535 f \n")
    offsets.forEach { off ->
      writeAscii(String.format(java.util.Locale.US, "%010d 00000 n \n", off))
    }
    writeAscii("trailer\n<< /Size ${offsets.size + 1} /Root 1 0 R >>\nstartxref\n$xrefOffset\n%%EOF\n")
    FileOutputStream(outFile).use { fos -> fos.write(baos.toByteArray()) }
  }

  fun shareFile(context: Context, file: File, mimeType: String, title: String): Boolean =
    runCatching {
      val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
      val intent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
      context.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
      true
    }.getOrDefault(false)
}
