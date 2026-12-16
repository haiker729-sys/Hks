package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.constants.DefaultCategories
import com.example.core.l10n.AppStrings
import com.example.core.utils.CurrencyFormatter
import com.example.data.model.PeriodBucket
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalPaisaColors
import kotlin.math.max

@Composable
fun ExpenseDonutChart(
    slices: List<Pair<String, Double>>,
    totalExpense: Double,
    currencyCode: String,
    strings: AppStrings,
    modifier: Modifier = Modifier
) {
    val extended = LocalPaisaColors.current
    val topSlices = slices.take(6)

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(136.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(124.dp)) {
                val strokeWidth = 22.dp.toPx()
                val diameter = size.minDimension - strokeWidth
                val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                val arcSize = Size(diameter, diameter)

                if (totalExpense <= 0.0 || topSlices.isEmpty()) {
                    drawArc(
                        color = extended.cardBorder,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth)
                    )
                } else {
                    var startAngle = -90f
                    topSlices.forEachIndexed { index, (_, amount) ->
                        val sweep = ((amount / totalExpense) * 360.0).toFloat()
                        val gap = if (topSlices.size > 1) 3f else 0f
                        val color = DefaultCategories.chartPalette[index % DefaultCategories.chartPalette.size]
                        drawArc(
                            color = color,
                            startAngle = startAngle,
                            sweepAngle = max(1f, sweep - gap),
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                        )
                        startAngle += sweep
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = strings.t("expense"),
                    style = MaterialTheme.typography.labelSmall,
                    color = extended.textSecondary
                )
                Text(
                    text = CurrencyFormatter.formatCompact(totalExpense, currencyCode),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            topSlices.forEachIndexed { index, (cat, amount) ->
                val color = DefaultCategories.chartPalette[index % DefaultCategories.chartPalette.size]
                val pct = if (totalExpense > 0.0) (amount / totalExpense) * 100.0 else 0.0
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .background(color, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.categoryLabel(cat),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${pct.toInt()}% • ${CurrencyFormatter.formatCompact(amount, currencyCode)}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun IncomeExpenseBarChart(
    buckets: List<PeriodBucket>,
    incomeColor: Color,
    expenseColor: Color,
    modifier: Modifier = Modifier
) {
    val extended = LocalPaisaColors.current
    val maxVal = buckets.maxOfOrNull { max(it.income, it.expense) }?.coerceAtLeast(1.0) ?: 1.0

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
        ) {
            if (buckets.isEmpty()) return@Canvas
            val groupWidth = size.width / buckets.size
            val barWidth = (groupWidth * 0.26f).coerceIn(8.dp.toPx(), 18.dp.toPx())
            val gap = 4.dp.toPx()
            val maxHeight = size.height - 8.dp.toPx()
            val radius = CornerRadius(4.dp.toPx(), 4.dp.toPx())

            // Subtle baseline
            drawLine(
                color = extended.cardBorder,
                start = Offset(0f, size.height),
                end = Offset(size.width, size.height),
                strokeWidth = 1.dp.toPx()
            )

            buckets.forEachIndexed { index, bucket ->
                val centerX = groupWidth * index + groupWidth / 2f
                val incHeight = ((bucket.income / maxVal) * maxHeight).toFloat().coerceAtLeast(
                    if (bucket.income > 0.0) 4.dp.toPx() else 0f
                )
                val expHeight = ((bucket.expense / maxVal) * maxHeight).toFloat().coerceAtLeast(
                    if (bucket.expense > 0.0) 4.dp.toPx() else 0f
                )

                if (incHeight > 0f) {
                    drawRoundRect(
                        color = incomeColor,
                        topLeft = Offset(centerX - barWidth - gap / 2f, size.height - incHeight),
                        size = Size(barWidth, incHeight),
                        cornerRadius = radius
                    )
                }
                if (expHeight > 0f) {
                    drawRoundRect(
                        color = expenseColor,
                        topLeft = Offset(centerX + gap / 2f, size.height - expHeight),
                        size = Size(barWidth, expHeight),
                        cornerRadius = radius
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            buckets.forEach { bucket ->
                Text(
                    text = bucket.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = extended.textSecondary,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            }
        }
    }
}
