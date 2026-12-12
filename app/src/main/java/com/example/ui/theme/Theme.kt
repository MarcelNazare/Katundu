package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Immutable
data class SemanticColors(
  val inStock: Color,
  val inStockContainer: Color,
  val inStockBorder: Color,
  val lowStock: Color,
  val lowStockContainer: Color,
  val lowStockBorder: Color,
  val outOfStock: Color,
  val outOfStockContainer: Color,
  val outOfStockBorder: Color,
  val profit: Color,
  val mutedSurface: Color,
  val cardBorder: Color,
)

private val LightSemanticColors =
  SemanticColors(
    inStock = InStockGreenLight,
    inStockContainer = InStockContainerLight,
    inStockBorder = InStockBorderLight,
    lowStock = LowStockAmberLight,
    lowStockContainer = LowStockContainerLight,
    lowStockBorder = LowStockBorderLight,
    outOfStock = OutOfStockRedLight,
    outOfStockContainer = OutOfStockContainerLight,
    outOfStockBorder = OutOfStockBorderLight,
    profit = ProfitEmeraldLight,
    mutedSurface = Zinc100,
    cardBorder = Zinc200,
  )

private val DarkSemanticColors =
  SemanticColors(
    inStock = InStockGreenDark,
    inStockContainer = InStockContainerDark,
    inStockBorder = InStockBorderDark,
    lowStock = LowStockAmberDark,
    lowStockContainer = LowStockContainerDark,
    lowStockBorder = LowStockBorderDark,
    outOfStock = OutOfStockRedDark,
    outOfStockContainer = OutOfStockContainerDark,
    outOfStockBorder = OutOfStockBorderDark,
    profit = ProfitEmeraldDark,
    mutedSurface = Zinc900,
    cardBorder = Zinc800,
  )

val LocalSemanticColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme =
  lightColorScheme(
    primary = ShadcnPrimaryLight,
    onPrimary = ShadcnOnPrimaryLight,
    primaryContainer = ShadcnPrimaryContainerLight,
    onPrimaryContainer = ShadcnOnPrimaryContainerLight,
    secondary = ShadcnSecondaryLight,
    onSecondary = ShadcnOnSecondaryLight,
    secondaryContainer = ShadcnSecondaryContainerLight,
    onSecondaryContainer = ShadcnOnSecondaryContainerLight,
    tertiary = ShadcnTertiaryLight,
    onTertiary = ShadcnOnTertiaryLight,
    tertiaryContainer = ShadcnTertiaryContainerLight,
    onTertiaryContainer = ShadcnOnTertiaryContainerLight,
    background = ShadcnBackgroundLight,
    onBackground = ShadcnOnBackgroundLight,
    surface = ShadcnSurfaceLight,
    onSurface = ShadcnOnBackgroundLight,
    surfaceVariant = ShadcnSurfaceVariantLight,
    onSurfaceVariant = ShadcnOnSurfaceVariantLight,
    surfaceContainerLowest = ShadcnSurfaceContainerLowestLight,
    surfaceContainerLow = ShadcnSurfaceContainerLowLight,
    surfaceContainer = ShadcnSurfaceContainerLight,
    surfaceContainerHigh = ShadcnSurfaceContainerHighLight,
    outline = ShadcnOutlineLight,
    outlineVariant = ShadcnOutlineVariantLight,
    error = ShadcnErrorLight,
    onError = ShadcnOnErrorLight,
    errorContainer = ShadcnErrorContainerLight,
    onErrorContainer = ShadcnOnErrorContainerLight,
  )

private val DarkColorScheme =
  darkColorScheme(
    primary = ShadcnPrimaryDark,
    onPrimary = ShadcnOnPrimaryDark,
    primaryContainer = ShadcnPrimaryContainerDark,
    onPrimaryContainer = ShadcnOnPrimaryContainerDark,
    secondary = ShadcnSecondaryDark,
    onSecondary = ShadcnOnSecondaryDark,
    secondaryContainer = ShadcnSecondaryContainerDark,
    onSecondaryContainer = ShadcnOnSecondaryContainerDark,
    tertiary = ShadcnTertiaryDark,
    onTertiary = ShadcnOnTertiaryDark,
    tertiaryContainer = ShadcnTertiaryContainerDark,
    onTertiaryContainer = ShadcnOnTertiaryContainerDark,
    background = ShadcnBackgroundDark,
    onBackground = ShadcnOnBackgroundDark,
    surface = ShadcnSurfaceDark,
    onSurface = ShadcnOnBackgroundDark,
    surfaceVariant = ShadcnSurfaceVariantDark,
    onSurfaceVariant = ShadcnOnSurfaceVariantDark,
    surfaceContainerLowest = ShadcnSurfaceContainerLowestDark,
    surfaceContainerLow = ShadcnSurfaceContainerLowDark,
    surfaceContainer = ShadcnSurfaceContainerDark,
    surfaceContainerHigh = ShadcnSurfaceContainerHighDark,
    outline = ShadcnOutlineDark,
    outlineVariant = ShadcnOutlineVariantDark,
    error = ShadcnErrorDark,
    onError = ShadcnOnErrorDark,
    errorContainer = ShadcnErrorContainerDark,
    onErrorContainer = ShadcnOnErrorContainerDark,
  )

val AppShapes =
  Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(10.dp),
    extraLarge = RoundedCornerShape(12.dp),
  )

@Composable
fun StockSaleTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }
      darkTheme -> DarkColorScheme
      else -> LightColorScheme
    }

  val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

  CompositionLocalProvider(LocalSemanticColors provides semanticColors) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = AppTypography,
      shapes = AppShapes,
      content = content,
    )
  }
}
