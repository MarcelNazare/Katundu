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
  val lowStock: Color,
  val lowStockContainer: Color,
  val outOfStock: Color,
  val outOfStockContainer: Color,
  val profit: Color,
)

private val LightSemanticColors =
  SemanticColors(
    inStock = InStockGreenLight,
    inStockContainer = InStockContainerLight,
    lowStock = LowStockAmberLight,
    lowStockContainer = LowStockContainerLight,
    outOfStock = OutOfStockRedLight,
    outOfStockContainer = OutOfStockContainerLight,
    profit = ProfitEmeraldLight,
  )

private val DarkSemanticColors =
  SemanticColors(
    inStock = InStockGreenDark,
    inStockContainer = InStockContainerDark,
    lowStock = LowStockAmberDark,
    lowStockContainer = LowStockContainerDark,
    outOfStock = OutOfStockRedDark,
    outOfStockContainer = OutOfStockContainerDark,
    profit = ProfitEmeraldDark,
  )

val LocalSemanticColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme =
  lightColorScheme(
    primary = TealPrimaryLight,
    onPrimary = TealOnPrimaryLight,
    primaryContainer = TealPrimaryContainerLight,
    onPrimaryContainer = TealOnPrimaryContainerLight,
    secondary = CopperSecondaryLight,
    onSecondary = CopperOnSecondaryLight,
    secondaryContainer = CopperSecondaryContainerLight,
    onSecondaryContainer = CopperOnSecondaryContainerLight,
    tertiary = HarvestTertiaryLight,
    onTertiary = HarvestOnTertiaryLight,
    tertiaryContainer = HarvestTertiaryContainerLight,
    onTertiaryContainer = HarvestOnTertiaryContainerLight,
    background = ParchmentBackgroundLight,
    onBackground = InkOnBackgroundLight,
    surface = SurfaceLight,
    onSurface = InkOnBackgroundLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    surfaceContainerLowest = SurfaceContainerLowestLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight,
  )

private val DarkColorScheme =
  darkColorScheme(
    primary = TealPrimaryDark,
    onPrimary = TealOnPrimaryDark,
    primaryContainer = TealPrimaryContainerDark,
    onPrimaryContainer = TealOnPrimaryContainerDark,
    secondary = CopperSecondaryDark,
    onSecondary = CopperOnSecondaryDark,
    secondaryContainer = CopperSecondaryContainerDark,
    onSecondaryContainer = CopperOnSecondaryContainerDark,
    tertiary = HarvestTertiaryDark,
    onTertiary = HarvestOnTertiaryDark,
    tertiaryContainer = HarvestTertiaryContainerDark,
    onTertiaryContainer = HarvestOnTertiaryContainerDark,
    background = ObsidianBackgroundDark,
    onBackground = BoneOnBackgroundDark,
    surface = SurfaceDark,
    onSurface = BoneOnBackgroundDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    surfaceContainerLowest = SurfaceContainerLowestDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark,
  )

val AppShapes =
  Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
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
