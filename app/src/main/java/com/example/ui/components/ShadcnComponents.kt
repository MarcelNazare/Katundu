package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalSemanticColors

@Composable
fun ShadcnCard(
  modifier: Modifier = Modifier,
  containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
  borderColor: Color = LocalSemanticColors.current.cardBorder,
  contentPadding: Dp = 16.dp,
  onClick: (() -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  val shape = RoundedCornerShape(10.dp)
  val border = BorderStroke(1.dp, borderColor)
  if (onClick != null) {
    Surface(
      onClick = onClick,
      modifier = modifier.fillMaxWidth(),
      shape = shape,
      color = containerColor,
      border = border,
      tonalElevation = 0.dp,
      shadowElevation = 0.dp,
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(contentPadding), content = content)
    }
  } else {
    Surface(
      modifier = modifier.fillMaxWidth(),
      shape = shape,
      color = containerColor,
      border = border,
      tonalElevation = 0.dp,
      shadowElevation = 0.dp,
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(contentPadding), content = content)
    }
  }
}

enum class ShadcnBadgeVariant {
  DEFAULT,
  SECONDARY,
  OUTLINE,
  SUCCESS,
  WARNING,
  DESTRUCTIVE,
}

@Composable
fun ShadcnBadge(
  text: String,
  modifier: Modifier = Modifier,
  variant: ShadcnBadgeVariant = ShadcnBadgeVariant.SECONDARY,
  leadingIcon: (@Composable () -> Unit)? = null,
) {
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current
  val (bg, fg, border) =
    when (variant) {
      ShadcnBadgeVariant.DEFAULT -> Triple(scheme.primary, scheme.onPrimary, scheme.primary)
      ShadcnBadgeVariant.SECONDARY -> Triple(semantic.mutedSurface, scheme.onSurface, semantic.cardBorder)
      ShadcnBadgeVariant.OUTLINE -> Triple(Color.Transparent, scheme.onSurface, semantic.cardBorder)
      ShadcnBadgeVariant.SUCCESS -> Triple(semantic.inStockContainer, semantic.inStock, semantic.inStockBorder)
      ShadcnBadgeVariant.WARNING -> Triple(semantic.lowStockContainer, semantic.lowStock, semantic.lowStockBorder)
      ShadcnBadgeVariant.DESTRUCTIVE -> Triple(semantic.outOfStockContainer, semantic.outOfStock, semantic.outOfStockBorder)
    }

  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(6.dp),
    color = bg,
    contentColor = fg,
    border = BorderStroke(1.dp, border),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      if (leadingIcon != null) {
        leadingIcon()
      }
      Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
fun <T> ShadcnTabs(
  options: List<T>,
  selected: T,
  onSelect: (T) -> Unit,
  labelOf: (T) -> String,
  modifier: Modifier = Modifier,
  tagPrefix: String = "tab",
) {
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(8.dp))
        .background(semantic.mutedSurface)
        .border(1.dp, semantic.cardBorder, RoundedCornerShape(8.dp))
        .padding(3.dp),
    horizontalArrangement = Arrangement.spacedBy(3.dp),
  ) {
    options.forEach { option ->
      val isSelected = option == selected
      val bg by animateColorAsState(
        targetValue = if (isSelected) scheme.surfaceContainerLowest else Color.Transparent,
        label = "tab_bg",
      )
      val textColor = if (isSelected) scheme.onSurface else scheme.onSurfaceVariant
      Box(
        modifier =
          Modifier
            .weight(1f)
            .defaultMinSize(minHeight = 36.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .then(
              if (isSelected) Modifier.border(1.dp, semantic.cardBorder, RoundedCornerShape(6.dp))
              else Modifier
            )
            .clickable { onSelect(option) }
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("${tagPrefix}_${labelOf(option).lowercase().replace(" ", "_")}"),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = labelOf(option),
          style = MaterialTheme.typography.labelLarge,
          fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
          color = textColor,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
fun ShadcnFilterPill(
  selected: Boolean,
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  leadingIcon: (@Composable () -> Unit)? = null,
) {
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current
  val bg = if (selected) scheme.primary else scheme.surfaceContainerLowest
  val fg = if (selected) scheme.onPrimary else scheme.onSurfaceVariant
  val border = if (selected) scheme.primary else semantic.cardBorder

  Surface(
    onClick = onClick,
    modifier = modifier.defaultMinSize(minHeight = 34.dp),
    shape = RoundedCornerShape(6.dp),
    color = bg,
    contentColor = fg,
    border = BorderStroke(1.dp, border),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      if (leadingIcon != null) leadingIcon()
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        maxLines = 1,
      )
    }
  }
}

@Composable
fun ShadcnPrimaryButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
  content: @Composable RowScope.() -> Unit,
) {
  Button(
    onClick = onClick,
    enabled = enabled,
    modifier = modifier.defaultMinSize(minHeight = 44.dp),
    shape = RoundedCornerShape(8.dp),
    colors =
      ButtonDefaults.buttonColors(
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
      ),
    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
    contentPadding = contentPadding,
    content = content,
  )
}

@Composable
fun ShadcnOutlineButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  isDestructive: Boolean = false,
  contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
  content: @Composable RowScope.() -> Unit,
) {
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current
  OutlinedButton(
    onClick = onClick,
    enabled = enabled,
    modifier = modifier.defaultMinSize(minHeight = 44.dp),
    shape = RoundedCornerShape(8.dp),
    border = BorderStroke(1.dp, if (isDestructive) semantic.outOfStockBorder else semantic.cardBorder),
    colors =
      ButtonDefaults.outlinedButtonColors(
        containerColor = scheme.surfaceContainerLowest,
        contentColor = if (isDestructive) scheme.error else scheme.onSurface,
      ),
    contentPadding = contentPadding,
    content = content,
  )
}

@Composable
fun ShadcnSecondaryButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
  content: @Composable RowScope.() -> Unit,
) {
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current
  Button(
    onClick = onClick,
    enabled = enabled,
    modifier = modifier.defaultMinSize(minHeight = 44.dp),
    shape = RoundedCornerShape(8.dp),
    colors =
      ButtonDefaults.buttonColors(
        containerColor = semantic.mutedSurface,
        contentColor = scheme.onSurface,
      ),
    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
    contentPadding = contentPadding,
    content = content,
  )
}
