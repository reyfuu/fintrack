package com.fintrack.app.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fintrack.app.domain.Formatters
import com.fintrack.app.domain.MonthlySummary
import com.fintrack.app.ui.theme.LocalFintrackColors
import kotlin.math.max

internal fun shouldShowMonthLabel(index: Int, totalCount: Int): Boolean {
    if (totalCount <= 6) return true
    val lastIndex = totalCount - 1
    if (index == lastIndex) return true
    val step = 2
    return index % step == 0 && (lastIndex - index) >= step
}

@Composable
fun MonthlyBarChart(
    data: List<MonthlySummary>,
    modifier: Modifier = Modifier
) {
    val colors = LocalFintrackColors.current
    val sortedNewestFirst = remember(data) {
        data.sortedByDescending { it.month }
    }
    val maxAmount = remember(data) {
        max(1L, data.maxOfOrNull { max(it.income, it.expense) } ?: 1L)
    }
    val totalIncome = remember(data) { data.sumOf { it.income } }
    val totalExpense = remember(data) { data.sumOf { it.expense } }
    val totalFlow = max(1L, totalIncome + totalExpense)
    val incomeShare = (totalIncome.toFloat() / totalFlow.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Overall Cashflow Ratio Graphic Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.elevated, RoundedCornerShape(8.dp))
                .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChartLegendValue(
                    color = colors.income,
                    label = "Pemasukan",
                    amount = "+${Formatters.formatIdr(totalIncome)}"
                )
                ChartLegendValue(
                    color = colors.expense,
                    label = "Pengeluaran",
                    amount = "-${Formatters.formatIdr(totalExpense)}",
                    alignEnd = true
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(colors.border)
            ) {
                if (totalIncome > 0L && totalExpense > 0L) {
                    val clampedIncome = incomeShare.coerceIn(0.06f, 0.94f)
                    Box(
                        modifier = Modifier
                            .weight(clampedIncome)
                            .fillMaxHeight()
                            .background(colors.income)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Box(
                        modifier = Modifier
                            .weight(1f - clampedIncome)
                            .fillMaxHeight()
                            .background(colors.expense)
                    )
                } else if (totalIncome > 0L) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                            .background(colors.income)
                    )
                } else if (totalExpense > 0L) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                            .background(colors.expense)
                    )
                }
            }
        }

        // Per-Month Horizontal Dual-Bar Comparison Cards (Newest Month First)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            sortedNewestFirst.forEach { item ->
                val netColor = if (item.balance >= 0L) colors.income else colors.expense
                val netPrefix = if (item.balance > 0L) "+" else ""

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.elevated, RoundedCornerShape(8.dp))
                        .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = Formatters.formatFullMonthYear(item.month),
                            color = colors.fg,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "$netPrefix${Formatters.formatIdr(item.balance)}",
                            color = netColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            modifier = Modifier
                                .background(netColor.copy(alpha = 0.1f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }

                    HorizontalMetricBar(
                        label = "Masuk",
                        formattedAmount = "+${Formatters.formatIdr(item.income)}",
                        amount = item.income,
                        maxAmount = maxAmount,
                        barColor = colors.income,
                        trackColor = colors.border
                    )

                    HorizontalMetricBar(
                        label = "Keluar",
                        formattedAmount = "-${Formatters.formatIdr(item.expense)}",
                        amount = item.expense,
                        maxAmount = maxAmount,
                        barColor = colors.expense,
                        trackColor = colors.border
                    )
                }
            }
        }
    }
}

@Composable
private fun HorizontalMetricBar(
    label: String,
    formattedAmount: String,
    amount: Long,
    maxAmount: Long,
    barColor: Color,
    trackColor: Color
) {
    val colors = LocalFintrackColors.current
    val fraction = if (amount <= 0L) {
        0f
    } else {
        (amount.toFloat() / maxAmount.toFloat()).coerceIn(0.04f, 1f)
    }

    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = colors.muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = formattedAmount,
                color = if (amount > 0L) barColor else colors.muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(trackColor.copy(alpha = 0.55f))
        ) {
            if (fraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(barColor)
                )
            }
        }
    }
}

@Composable
private fun ChartLegendValue(
    color: Color,
    label: String,
    amount: String,
    alignEnd: Boolean = false
) {
    val colors = LocalFintrackColors.current
    Column(
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(color, CircleShape)
            )
            Text(
                text = label,
                color = colors.muted,
                fontSize = 11.sp
            )
        }
        Text(
            text = amount,
            color = color,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}
