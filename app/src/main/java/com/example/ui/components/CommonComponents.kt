package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.CurrencyOption
import com.example.domain.model.MoneyFormat
import com.example.domain.model.MovementReason
import com.example.domain.model.PaymentMethod
import com.example.domain.model.StockStatus
import com.example.domain.model.TrendBucket
import com.example.ui.theme.LedgerNumberSmall
import com.example.ui.theme.LocalSemanticColors
import kotlin.math.max

@Composable
fun StockStatusBadge(
  status: StockStatus,
  modifier: Modifier = Modifier,
) {
  val (variant, icon) =
    when (status) {
      StockStatus.IN_STOCK -> ShadcnBadgeVariant.SUCCESS to Icons.Rounded.CheckCircle
      StockStatus.LOW_STOCK -> ShadcnBadgeVariant.WARNING to Icons.Rounded.WarningAmber
      StockStatus.OUT_OF_STOCK -> ShadcnBadgeVariant.DESTRUCTIVE to Icons.Rounded.Inventory2
    }
  ShadcnBadge(
    text = status.label,
    variant = variant,
    modifier = modifier,
    leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(12.dp)) },
  )
}

@Composable
fun MovementReasonBadge(
  reason: MovementReason,
  modifier: Modifier = Modifier,
) {
  val (variant, icon) =
    when (reason) {
      MovementReason.PURCHASE -> ShadcnBadgeVariant.SUCCESS to Icons.Rounded.ShoppingBag
      MovementReason.SALE -> ShadcnBadgeVariant.DEFAULT to Icons.AutoMirrored.Rounded.ReceiptLong
      MovementReason.ADJUSTMENT -> ShadcnBadgeVariant.SECONDARY to Icons.Rounded.Tune
      MovementReason.RETURN -> ShadcnBadgeVariant.WARNING to Icons.Rounded.Replay
      MovementReason.DAMAGE -> ShadcnBadgeVariant.DESTRUCTIVE to Icons.Rounded.BrokenImage
    }
  ShadcnBadge(
    text = reason.label,
    variant = variant,
    modifier = modifier,
    leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(12.dp)) },
  )
}

fun PaymentMethod.icon(): ImageVector =
  when (this) {
    PaymentMethod.CASH -> Icons.Rounded.Payments
    PaymentMethod.MOBILE_MONEY -> Icons.Rounded.PhoneAndroid
    PaymentMethod.CARD -> Icons.Rounded.CreditCard
    PaymentMethod.BANK_TRANSFER -> Icons.Rounded.AccountBalance
  }

@Composable
fun EmptyStateCard(
  icon: ImageVector,
  title: String,
  subtitle: String,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
  actionTestTag: String = "empty_state_action_button",
  modifier: Modifier = Modifier,
) {
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current
  ShadcnCard(
    modifier = modifier,
    containerColor = scheme.surfaceContainerLowest,
    contentPadding = 24.dp,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Surface(
        modifier = Modifier.size(48.dp),
        shape = RoundedCornerShape(10.dp),
        color = semantic.mutedSurface,
        border = BorderStroke(1.dp, semantic.cardBorder),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = scheme.onSurface,
            modifier = Modifier.size(22.dp),
          )
        }
      }
      Spacer(Modifier.height(14.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = scheme.onSurface,
        textAlign = TextAlign.Center,
      )
      Spacer(Modifier.height(6.dp))
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = scheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      if (actionLabel != null && onAction != null) {
        Spacer(Modifier.height(18.dp))
        ShadcnPrimaryButton(
          onClick = onAction,
          modifier = Modifier.testTag(actionTestTag),
        ) {
          Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text(actionLabel)
        }
      }
    }
  }
}

@Composable
fun SalesProfitTrendChart(
  buckets: List<TrendBucket>,
  currency: CurrencyOption,
  modifier: Modifier = Modifier,
) {
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current
  val maxVal = max(1L, buckets.maxOfOrNull { max(it.revenueCents, max(it.profitCents, 0L)) } ?: 1L)
  val totalRev = buckets.sumOf { it.revenueCents }
  val totalProf = buckets.sumOf { it.profitCents }

  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        LegendDot(color = scheme.primary, label = "Revenue")
        LegendDot(color = semantic.profit, label = "Profit")
      }
      Text(
        text = "Peak ${MoneyFormat.formatCents(if (buckets.all { it.revenueCents == 0L }) 0L else maxVal, currency)}",
        style = LedgerNumberSmall,
        color = scheme.onSurfaceVariant,
      )
    }

    Spacer(Modifier.height(14.dp))

    if (totalRev == 0L && totalProf == 0L) {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(130.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(semantic.mutedSurface)
            .border(1.dp, semantic.cardBorder, RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "No sales recorded in this period yet",
          style = MaterialTheme.typography.bodyMedium,
          color = scheme.onSurfaceVariant,
        )
      }
    } else {
      val gridColor = semantic.cardBorder
      val revColor = scheme.primary
      val profColor = semantic.profit
      val negColor = semantic.outOfStock

      Canvas(modifier = Modifier.fillMaxWidth().height(132.dp)) {
        val count = buckets.size.coerceAtLeast(1)
        val groupWidth = size.width / count
        val barWidth = (groupWidth * 0.26f).coerceIn(8.dp.toPx(), 18.dp.toPx())
        val gap = 4.dp.toPx()
        val chartHeight = size.height - 6.dp.toPx()

        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
        for (i in 0..2) {
          val y = chartHeight * (i / 2f)
          drawLine(
            color = gridColor,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 1.dp.toPx(),
            pathEffect = if (i < 2) dashEffect else null,
          )
        }

        buckets.forEachIndexed { index, bucket ->
          val centerX = index * groupWidth + groupWidth / 2f
          val revRatio = (bucket.revenueCents.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
          val profRatio = (bucket.profitCents.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)

          val revH = if (bucket.revenueCents > 0L) max(revRatio * chartHeight, 4.dp.toPx()) else 0f
          val profH = if (bucket.profitCents != 0L) max(profRatio * chartHeight, 4.dp.toPx()) else 0f

          if (revH > 0f) {
            drawRoundRect(
              color = revColor,
              topLeft = Offset(centerX - barWidth - gap / 2f, chartHeight - revH),
              size = Size(barWidth, revH),
              cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
            )
          }
          if (profH > 0f) {
            drawRoundRect(
              color = if (bucket.profitCents < 0L) negColor else profColor,
              topLeft = Offset(centerX + gap / 2f, chartHeight - profH),
              size = Size(barWidth, profH),
              cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
            )
          }
        }
      }

      Spacer(Modifier.height(6.dp))

      Row(modifier = Modifier.fillMaxWidth()) {
        buckets.forEach { bucket ->
          Text(
            text = bucket.label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Clip,
          )
        }
      }
    }
  }
}

@Composable
private fun LegendDot(color: Color, label: String) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
    Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}
