package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.AmalDemoData
import com.example.model.AppLanguage
import com.example.model.LocalizedText
import com.example.ui.components.AmalLogoMark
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

private enum class AuthTab { SIGN_IN, SIGN_UP, RESET_PASSWORD }

@Composable
fun AuthScreen(
  language: AppLanguage,
  authError: String?,
  generatedResetToken: String?,
  onSignIn: (String, String) -> Unit,
  onSignUp: (
    email: String,
    password: String,
    fullName: String,
    createNewBusiness: Boolean,
    businessName: String?,
    category: LocalizedText,
    cityAddress: String,
    phone: String,
  ) -> Unit,
  onRequestReset: (String) -> Unit,
  onCompleteReset: (String, String, String) -> Unit,
  onCancel: () -> Unit,
  googleSignInContent: (@Composable () -> Unit)? = null,
) {
  BackHandler { onCancel() }

  var activeTab by remember { mutableStateOf(AuthTab.SIGN_IN) }
  var email by remember { mutableStateOf("") }
  var password by remember { mutableStateOf("") }
  var showPassword by remember { mutableStateOf(false) }

  // Sign-Up fields
  var fullName by remember { mutableStateOf("") }
  var createNewBusiness by remember { mutableStateOf(true) }
  var businessName by remember { mutableStateOf("") }
  var selectedCategory by remember { mutableStateOf(AmalDemoData.sevenCategories.first()) }
  var cityAddress by remember { mutableStateOf("Jimma, Ethiopia") }
  var phone by remember { mutableStateOf("+251 47 000 0000") }

  // Reset fields
  var resetCode by remember { mutableStateOf("") }
  var newPassword by remember { mutableStateOf("") }

  LazyColumn(
    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Surface(shape = RoundedCornerShape(22.dp), color = Forest) {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(onClick = onCancel, modifier = Modifier.minimumInteractiveComponentSize()) {
              Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            AmalLogoMark(iconSize = 28.dp, lightText = true)
          }
          Text(
            text = when (language) {
              AppLanguage.EN -> "Secure AMAL Authentication"
              AppLanguage.AM -> "ደህንነቱ የተጠበቀ የአመል መግቢያ"
              AppLanguage.OM -> "Seensa Nageenyaa AMAL"
            },
            style = MaterialTheme.typography.headlineSmall,
            color = Color.White,
          )
          Text(
            text = "Customers browse menus without signing in. Sign in only for Business, Staff, Organization, or Platform Admin workspaces.",
            style = MaterialTheme.typography.bodySmall,
            color = Mint,
          )
        }
      }
    }

    item {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
          selected = activeTab == AuthTab.SIGN_IN,
          onClick = { activeTab = AuthTab.SIGN_IN },
          label = { Text(AmalStrings.get(language, "sign_in")) },
          modifier = Modifier.testTag("auth_tab_signin"),
        )
        FilterChip(
          selected = activeTab == AuthTab.SIGN_UP,
          onClick = { activeTab = AuthTab.SIGN_UP },
          label = { Text(AmalStrings.get(language, "sign_up")) },
          modifier = Modifier.testTag("auth_tab_signup"),
        )
        FilterChip(
          selected = activeTab == AuthTab.RESET_PASSWORD,
          onClick = { activeTab = AuthTab.RESET_PASSWORD },
          label = { Text(AmalStrings.get(language, "forgot_password")) },
          modifier = Modifier.testTag("auth_tab_reset"),
        )
      }
    }

    if (authError != null) {
      item {
        Surface(shape = RoundedCornerShape(14.dp), color = DangerRedSoft, border = BorderStroke(1.dp, DangerRed)) {
          Text(
            text = authError,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
            color = DangerRed,
            modifier = Modifier.fillMaxWidth().padding(12.dp),
          )
        }
      }
    }

    when (activeTab) {
      AuthTab.SIGN_IN -> {
        item {
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
              OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email address") },
                modifier = Modifier.fillMaxWidth().testTag("auth_email_input"),
                singleLine = true,
              )
              OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password") },
                modifier = Modifier.fillMaxWidth().testTag("auth_password_input"),
                singleLine = true,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                  IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                      imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                      contentDescription = "Toggle password visibility",
                    )
                  }
                },
              )
              Button(
                onClick = { onSignIn(email, password) },
                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = GoldDarkText),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("auth_signin_submit"),
              ) {
                Text(AmalStrings.get(language, "sign_in"), fontWeight = FontWeight.Bold)
              }
              if (googleSignInContent != null) {
                Text(
                  text = "or",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.align(Alignment.CenterHorizontally),
                )
                googleSignInContent()
              }
            }
          }
        }

        // Clearly labeled DEMO quick-fill helper (never silently bypasses password verification)
        item {
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = GoldSoft,
            border = BorderStroke(1.dp, Gold),
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                "DEMO ACCOUNTS (Dev / Evaluation Only — fills verified credentials)",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = GoldDarkText,
              )
              AmalDemoData.demoAccounts.forEach { acc ->
                Surface(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                      email = acc.email
                      password = acc.password
                    }
                    .testTag("demo_fill_${acc.email}"),
                  shape = RoundedCornerShape(12.dp),
                  color = Color.White,
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                  Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(acc.label, style = MaterialTheme.typography.labelLarge, color = Forest)
                      Text("${acc.email} · ${acc.roleLabel}", style = MaterialTheme.typography.labelSmall, color = Emerald)
                    }
                    Text("Fill", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = GoldDarkText)
                  }
                }
              }
            }
          }
        }
      }

      AuthTab.SIGN_UP -> {
        item {
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Surface(shape = RoundedCornerShape(12.dp), color = MintSoft) {
                Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  Icon(Icons.Rounded.Lock, contentDescription = null, tint = Forest, modifier = Modifier.size(18.dp))
                  Text(
                    "Tenant Isolation Rule: Creating a new business provisions an isolated tenant on STANDARD. Joining an existing team requires a Staff Invitation.",
                    style = MaterialTheme.typography.labelSmall,
                    color = Forest,
                  )
                }
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                  selected = createNewBusiness,
                  onClick = { createNewBusiness = true },
                  label = { Text("Create my business") },
                  modifier = Modifier.weight(1f),
                )
                FilterChip(
                  selected = !createNewBusiness,
                  onClick = { createNewBusiness = false },
                  label = { Text("Join via staff invite") },
                  modifier = Modifier.weight(1f),
                )
              }
              OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it },
                label = { Text("Full name") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
              )
              OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email address") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
              )
              OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password (min 8 chars)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                  IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = "Toggle password")
                  }
                },
              )
              if (createNewBusiness) {
                OutlinedTextField(
                  value = businessName,
                  onValueChange = { businessName = it },
                  label = { Text("New business name") },
                  modifier = Modifier.fillMaxWidth().testTag("signup_business_name"),
                  singleLine = true,
                )
                OutlinedTextField(
                  value = cityAddress,
                  onValueChange = { cityAddress = it },
                  label = { Text("Address (e.g. Kochi Road, Jimma)") },
                  modifier = Modifier.fillMaxWidth(),
                  singleLine = true,
                )
                OutlinedTextField(
                  value = phone,
                  onValueChange = { phone = it },
                  label = { Text("Phone (+251 ...)") },
                  modifier = Modifier.fillMaxWidth(),
                  singleLine = true,
                )
              }
              Button(
                onClick = {
                  onSignUp(
                    email, password, fullName, createNewBusiness,
                    if (createNewBusiness) businessName else null,
                    selectedCategory, cityAddress, phone,
                  )
                },
                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = GoldDarkText),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("auth_signup_submit"),
              ) {
                Text(
                  if (createNewBusiness) "Create Isolated Business" else "Create Account",
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
        }
      }

      AuthTab.RESET_PASSWORD -> {
        item {
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Text("Local Password Reset", style = MaterialTheme.typography.titleMedium)
              OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Account email") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
              )
              OutlinedButton(
                onClick = { onRequestReset(email) },
                modifier = Modifier.fillMaxWidth().height(48.dp),
              ) {
                Text("Generate Reset Token (Local Simulation)")
              }
              if (generatedResetToken != null) {
                Surface(shape = RoundedCornerShape(10.dp), color = GoldSoft) {
                  Text(
                    "Local Demo Reset Code (no SMTP email server): $generatedResetToken",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = GoldDarkText,
                    modifier = Modifier.padding(10.dp),
                  )
                }
              }
              OutlinedTextField(
                value = resetCode,
                onValueChange = { resetCode = it },
                label = { Text("Reset token") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
              )
              OutlinedTextField(
                value = newPassword,
                onValueChange = { newPassword = it },
                label = { Text("New password (min 8 chars)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
              )
              Button(
                onClick = { onCompleteReset(email, resetCode, newPassword) },
                modifier = Modifier.fillMaxWidth().height(48.dp),
              ) {
                Text("Update Password")
              }
            }
          }
        }
      }
    }
  }
}
