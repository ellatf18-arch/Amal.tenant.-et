package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val AmalLightColorScheme =
  lightColorScheme(
    primary = Emerald,
    onPrimary = Color.White,
    primaryContainer = MintSoft,
    onPrimaryContainer = Forest,
    secondary = Pine,
    onSecondary = Color.White,
    secondaryContainer = SoftGray,
    onSecondaryContainer = Forest,
    tertiary = Gold,
    onTertiary = GoldDarkText,
    tertiaryContainer = GoldSoft,
    onTertiaryContainer = GoldDarkText,
    background = WarmOffWhite,
    onBackground = InkDark,
    surface = CardLight,
    onSurface = InkDark,
    surfaceVariant = SoftGray,
    onSurfaceVariant = MutedSlate,
    outline = LightBorder,
    error = DangerRed,
    onError = Color.White,
  )

private val AmalForestDarkColorScheme =
  darkColorScheme(
    primary = Mint,
    onPrimary = Forest,
    primaryContainer = Pine,
    onPrimaryContainer = TextOnForest,
    secondary = Emerald,
    onSecondary = Color.White,
    secondaryContainer = ForestElevated,
    onSecondaryContainer = TextOnForest,
    tertiary = Gold,
    onTertiary = GoldDarkText,
    tertiaryContainer = Color(0xFF423007),
    onTertiaryContainer = GoldSoft,
    background = Forest,
    onBackground = TextOnForest,
    surface = ForestDarkSurface,
    onSurface = TextOnForest,
    surfaceVariant = ForestCard,
    onSurfaceVariant = TextMutedOnForest,
    outline = ForestBorder,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
  )

val AmalShapes =
  Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(6.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
  )

@Composable
fun AmalTheme(
  darkForestTheme: Boolean = false,
  isAmharic: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkForestTheme) AmalForestDarkColorScheme else AmalLightColorScheme
  MaterialTheme(
    colorScheme = colorScheme,
    typography = amalTypography(isAmharic = isAmharic),
    shapes = AmalShapes,
    content = content,
  )
}
