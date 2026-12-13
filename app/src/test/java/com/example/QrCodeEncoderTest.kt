package com.example

import com.example.util.QrCodeEncoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QrCodeEncoderTest {

  @Test
  fun `encodes standard amal storefront url into compliant ISO 18004 matrix`() {
    val url = "https://amal.et/m/kebena-coffee-house"
    val matrix = QrCodeEncoder.encode(url)
    assertTrue("Matrix size must be >= 21 and odd (4v+17)", matrix.size >= 21 && matrix.size % 4 == 1)
    assertTrue("Structural ISO/IEC 18004 compliance must pass", QrCodeEncoder.validateStructuralCompliance(matrix))
  }

  @Test
  fun `encodes longer slug urls up to version 9 reliably`() {
    val url = "https://amal.et/m/jimma-grand-hospitality-executive-restaurant-and-bakery-menu"
    val matrix = QrCodeEncoder.encode(url)
    assertEquals(17 + matrix.version * 4, matrix.size)
    assertTrue(QrCodeEncoder.validateStructuralCompliance(matrix))
  }

  @Test
  fun `different urls produce distinct QR bitmaps`() {
    val m1 = QrCodeEncoder.encode("https://amal.et/m/kebena-coffee-house")
    val m2 = QrCodeEncoder.encode("https://amal.et/m/abay-restaurant")
    var diffCount = 0
    val minSize = minOf(m1.size, m2.size)
    for (r in 0 until minSize) {
      for (c in 0 until minSize) {
        if (m1.get(r, c) != m2.get(r, c)) diffCount++
      }
    }
    assertTrue("Distinct URLs must yield distinct modules", diffCount > 20)
  }

  @Test
  fun `top-left finder pattern center is black and quiet border around finder is white`() {
    val m = QrCodeEncoder.encode("https://amal.et/m/genet")
    assertTrue(m.get(3, 3))
    assertFalse(m.get(1, 1))
    assertFalse(m.get(7, 3))
    assertFalse(m.get(3, 7))
  }
}
