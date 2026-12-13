package com.example.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object Formatters {
  private val addisZone = TimeZone.getTimeZone("Africa/Addis_Ababa")

  fun formatEtb(amountEtb: Int): String {
    val nf = NumberFormat.getIntegerInstance(Locale.US)
    return "ETB ${nf.format(amountEtb)}"
  }

  fun formatEtbNullable(amountEtb: Int?): String =
    if (amountEtb == null) "Configurable" else formatEtb(amountEtb)

  fun formatAddisTime(epochMillis: Long): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm 'EAT'", Locale.US)
    sdf.timeZone = addisZone
    return sdf.format(Date(epochMillis))
  }

  fun slugify(input: String): String {
    val normalized = input.trim().lowercase(Locale.US)
      .replace(Regex("[^a-z0-9]+"), "-")
      .trim('-')
    return normalized.ifEmpty { "amal-business" }
  }

  fun isValidEmail(email: String): Boolean =
    Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$").matches(email.trim())
}
