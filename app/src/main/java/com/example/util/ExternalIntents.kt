package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.net.toUri

object ExternalIntents {
  fun dialPhone(context: Context, phone: String): Boolean {
    val cleaned = phone.trim()
    if (cleaned.isEmpty()) return false
    return runCatching {
      val intent = Intent(Intent.ACTION_DIAL, "tel:$cleaned".toUri())
      context.startActivity(intent)
      true
    }.getOrElse {
      Toast.makeText(context, "Phone: $cleaned", Toast.LENGTH_SHORT).show()
      false
    }
  }

  fun openWhatsApp(context: Context, phoneOrHandle: String): Boolean {
    val digits = phoneOrHandle.filter { it.isDigit() }
    if (digits.isEmpty()) return false
    return runCatching {
      val intent = Intent(Intent.ACTION_VIEW, "https://wa.me/$digits".toUri())
      context.startActivity(intent)
      true
    }.getOrDefault(false)
  }

  fun openTelegram(context: Context, handle: String): Boolean {
    val clean = handle.trim().removePrefix("@")
    if (clean.isEmpty()) return false
    return runCatching {
      val intent = Intent(Intent.ACTION_VIEW, "https://t.me/$clean".toUri())
      context.startActivity(intent)
      true
    }.getOrDefault(false)
  }

  fun openMap(context: Context, address: String, label: String): Boolean {
    val encoded = Uri.encode("$label, $address")
    return runCatching {
      val intent = Intent(Intent.ACTION_VIEW, "geo:0,0?q=$encoded".toUri())
      context.startActivity(intent)
      true
    }.getOrDefault(false)
  }

  fun openUrl(context: Context, url: String): Boolean =
    runCatching {
      val intent = Intent(Intent.ACTION_VIEW, url.toUri())
      context.startActivity(intent)
      true
    }.getOrDefault(false)
}
