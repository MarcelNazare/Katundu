package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.BucketAllocationStatus
import com.example.domain.model.BudgetBucket
import com.example.domain.model.CategorySpendSlice
import com.example.domain.model.CurrencyOption
import com.example.domain.model.MoneyFormat
import com.example.domain.model.MonthlyCashFlowPoint
import com.example.ui.theme.LedgerNumberMedium
import com.example.ui.theme.LedgerNumberSmall
import com.example.ui.theme.LocalSemanticColors
import kotlin.math.max

@Composable
fun MonthNavigatorBar(
  monthLabel: String,
  onPreviousMonth: () -> Unit,
  onNextMonth: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(8.dp),
    color = scheme.surfaceContainerLowest,
    border = BorderStroke(1.dp, semantic.cardBorder),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = onPreviousMonth,
        modifier = Modifier.testTag("finance_prev_month_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
          contentDescription = "Previous month",
        )
      }
      Text(
        text = monthLabel,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = scheme.onSurface,
        modifier = Modifier.testTag("finance_current_month_label"),
      )
      IconButton(
        onClick = onNextMonth,
        modifier = Modifier.testTag("finance_next_month_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
          contentDescription = "Next month",
        )
      }
    }
  }
}

@Composable
fun BucketHealthProgressRow(
  status: BucketAllocationStatus,
  currency: CurrencyOption,
  modifier: Modifier = Modifier,
) {
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current
  val barColor =
    when {
      status.isOverBudget -> semantic.outOfStock
      status.bucket == BudgetBucket.NEEDS -> scheme.primary
      status.bucket == BudgetBucket.WANTS -> scheme.tertiary
      else -> semantic.profit
    }
  val fillFraction = status.utilizationRatio.coerceIn(0f, 1f)

  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "${status.bucket.label} (${status.targetPercent}%)",
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.SemiBold,
          color = scheme.onSurface,
        )
        if (status.isOverBudget) {
          ShadcnBadge(text = "Over", variant = ShadcnBadgeVariant.DESTRUCTIVE)
        }
      }
      Text(
        text =
          if (status.remainingCents >= 0L) {
            "${MoneyFormat.formatCents(status.remainingCents, currency)} left"
          } else {
            "${MoneyFormat.formatCents(-status.remainingCents, currency)} over"
          },
        style = LedgerNumberSmall,
        color = if (status.isOverBudget) semantic.outOfStock else semantic.profit,
      )
    }

    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(8.dp)
          .clip(RoundedCornerShape(4.dp))
          .background(semantic.mutedSurface)
          .border(0.5.dp, semantic.cardBorder, RoundedCornerShape(4.dp))
    ) {
      if (fillFraction > 0f) {
        Box(
          modifier =
            Modifier.fillMaxWidth(fillFraction)
              .height(8.dp)
              .clip(RoundedCornerShape(4.dp))
              .background(barColor)
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = "Used ${MoneyFormat.formatCents(status.spentCents, currency)}",
        style = LedgerNumberSmall,
        color = scheme.onSurfaceVariant,
      )
      Text(
        text = "Target ${MoneyFormat.formatCents(status.allocatedCents, currency)}",
        style = LedgerNumberSmall,
        color = scheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
fun CategoryDonutChart(
  slices: List<CategorySpendSlice>,
  currency: CurrencyOption,
  emptyLabel: String,
  modifier: Modifier = Modifier,
) {
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current
  val palette =
    remember(scheme, semantic) {
      listOf(
        scheme.primary,
        semantic.profit,
        scheme.tertiary,
        semantic.outOfStock,
        scheme.onSurfaceVariant,
        scheme.secondary,
        semantic.lowStock,
        scheme.outline,
      )
    }

  var selectedIndex by remember(slices) { mutableIntStateOf(-1) }
  val totalCents = slices.sumOf { it.amountCents }

  if (slices.isEmpty() || totalCents <= 0L) {
    Box(
      modifier =
        modifier
          .fillMaxWidth()
          .height(140.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(semantic.mutedSurface)
          .border(1.dp, semantic.cardBorder, RoundedCornerShape(8.dp)),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = emptyLabel,
        style = MaterialTheme.typography.bodyMedium,
        color = scheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(16.dp),
      )
    }
    return
  }

  val activeSlice = slices.getOrNull(selectedIndex)
  val chartBorderColor = scheme.surfaceContainerLowest

  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier.size(136.dp),
        contentAlignment = Alignment.Center,
      ) {
        Canvas(modifier = Modifier.size(136.dp)) {
          val strokeWidth = 24.dp.toPx()
          val diameter = size.minDimension - strokeWidth
          val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
          val arcSize = Size(diameter, diameter)
          var startAngle = -90f
          val gapDeg = if (slices.size > 1) 2.5f else 0f

          slices.forEachIndexed { index, slice ->
            val rawSweep = (slice.amountCents.toFloat() / totalCents.toFloat()) * 360f
            val sweep = (rawSweep - gapDeg).coerceAtLeast(1.5f)
            val sliceColor = sliceColorFor(slice, index, palette, scheme.primary, scheme.tertiary, semantic.profit)
            val isHighlighted = selectedIndex == -1 || selectedIndex == index
            drawArc(
              color = if (isHighlighted) sliceColor else sliceColor.copy(alpha = 0.28f),
              startAngle = startAngle,
              sweepAngle = sweep,
              useCenter = false,
              topLeft = topLeft,
              size = arcSize,
              style = Stroke(width = if (selectedIndex == index) strokeWidth + 4.dp.toPx() else strokeWidth, cap = StrokeCap.Butt),
            )
            startAngle += rawSweep
          }

          drawCircle(
            color = chartBorderColor,
            radius = (diameter - strokeWidth) / 2f,
          )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text(
            text = activeSlice?.label ?: "Total",
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp),
          )
          Text(
            text = MoneyFormat.formatCents(activeSlice?.amountCents ?: totalCents, currency),
            style = LedgerNumberSmall,
            fontWeight = FontWeight.Bold,
            color = scheme.onSurface,
            maxLines = 1,
          )
        }
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        slices.take(6).forEachIndexed { index, slice ->
          val dotColor = sliceColorFor(slice, index, palette, scheme.primary, scheme.tertiary, semantic.profit)
          val isSelected = selectedIndex == index
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(if (isSelected) semantic.mutedSurface else Color.Transparent)
                .clickable { selectedIndex = if (isSelected) -1 else index }
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              modifier = Modifier.weight(1f),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(dotColor))
              Text(
                text = slice.label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Spacer(Modifier.width(6.dp))
            Text(
              text = MoneyFormat.formatPercent(slice.sharePercent),
              style = LedgerNumberSmall,
              color = scheme.onSurface,
            )
          }
        }
      }
    }
  }
}

private fun sliceColorFor(
  slice: CategorySpendSlice,
  index: Int,
  palette: List<Color>,
  needsColor: Color,
  wantsColor: Color,
  savingsColor: Color,
): Color {
  if (slice.label == BudgetBucket.NEEDS.shortLabel || slice.label == BudgetBucket.NEEDS.label) return needsColor
  if (slice.label == BudgetBucket.WANTS.shortLabel || slice.label == BudgetBucket.WANTS.label) return wantsColor
  if (slice.label == BudgetBucket.SAVINGS.shortLabel || slice.label == BudgetBucket.SAVINGS.label) return savingsColor
  return palette[index % palette.size]
}

@Composable
fun MonthlyCashFlowChart(
  points: List<MonthlyCashFlowPoint>,
  currency: CurrencyOption,
  modifier: Modifier = Modifier,
) {
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current
  val maxVal = max(1L, points.maxOfOrNull { max(it.incomeCents, it.expenseCents) } ?: 1L)
  val hasAny = points.any { it.incomeCents > 0L || it.expenseCents > 0L }

  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        CashFlowLegendDot(color = semantic.profit, label = "Income")
        CashFlowLegendDot(color = semantic.outOfStock, label = "Expense")
        CashFlowLegendDot(color = scheme.primary, label = "Net")
      }
      Text(
        text = "Peak ${MoneyFormat.formatCents(if (hasAny) maxVal else 0L, currency)}",
        style = LedgerNumberSmall,
        color = scheme.onSurfaceVariant,
      )
    }

    Spacer(Modifier.height(12.dp))

    if (!hasAny) {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(140.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(semantic.mutedSurface)
            .border(1.dp, semantic.cardBorder, RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "Log income or expenses to view 6-month cash flow",
          style = MaterialTheme.typography.bodyMedium,
          color = scheme.onSurfaceVariant,
        )
      }
    } else {
      val gridColor = semantic.cardBorder
      val incomeColor = semantic.profit
      val expenseColor = semantic.outOfStock
      val netColor = scheme.primary

      Canvas(modifier = Modifier.fillMaxWidth().height(148.dp)) {
        val count = points.size.coerceAtLeast(1)
        val groupWidth = size.width / count
        val barWidth = (groupWidth * 0.25f).coerceIn(7.dp.toPx(), 16.dp.toPx())
        val gap = 3.dp.toPx()
        val chartHeight = size.height - 8.dp.toPx()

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

        val netPath = Path()
        val netOffsets = mutableListOf<Offset>()

        points.forEachIndexed { idx, point ->
          val centerX = idx * groupWidth + groupWidth / 2f
          val incRatio = (point.incomeCents.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
          val expRatio = (point.expenseCents.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
          val incH = if (point.incomeCents > 0L) max(incRatio * chartHeight, 4.dp.toPx()) else 0f
          val expH = if (point.expenseCents > 0L) max(expRatio * chartHeight, 4.dp.toPx()) else 0f

          if (incH > 0f) {
            drawRoundRect(
              color = incomeColor,
              topLeft = Offset(centerX - barWidth - gap / 2f, chartHeight - incH),
              size = Size(barWidth, incH),
              cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
            )
          }
          if (expH > 0f) {
            drawRoundRect(
              color = expenseColor,
              topLeft = Offset(centerX + gap / 2f, chartHeight - expH),
              size = Size(barWidth, expH),
              cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
            )
          }

          val netClamped = point.netCashFlowCents.coerceIn(0L, maxVal)
          val netY = chartHeight - ((netClamped.toFloat() / maxVal.toFloat()) * chartHeight)
          val netPt = Offset(centerX, netY)
          netOffsets.add(netPt)
          if (idx == 0) netPath.moveTo(netPt.x, netPt.y) else netPath.lineTo(netPt.x, netPt.y)
        }

        if (netOffsets.size >= 2) {
          drawPath(
            path = netPath,
            color = netColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
          )
        }
        netOffsets.forEach { pt ->
          drawCircle(color = netColor, radius = 3.5.dp.toPx(), center = pt)
        }
      }

      Spacer(Modifier.height(6.dp))
      Row(modifier = Modifier.fillMaxWidth()) {
        points.forEach { pt ->
          Text(
            text = pt.label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
          )
        }
      }
    }
  }
}

@Composable
private fun CashFlowLegendDot(color: Color, label: String) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
    Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}
