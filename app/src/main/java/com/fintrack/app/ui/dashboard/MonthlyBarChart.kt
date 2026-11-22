package com.fintrack.app.ui.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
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
    var selectedIndex by remember(data) { mutableIntStateOf(data.lastIndex) }

    Column(modifier = modifier.fillMaxWidth()) {
        // Legend
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChartLegendDot(color = colors.income, label = "Pemasukan")
            ChartLegendDot(color = colors.expense, label = "Pengeluaran")
        }

        // Selected month tooltip banner
        if (selectedIndex in data.indices) {
            val selected = data[selectedIndex]
            Spacer(modifier = Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.elevated, RoundedCornerShape(6.dp))
                    .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = Formatters.formatMonthLabel(selected.month),
                    color = colors.fg,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "+${Formatters.formatIdr(selected.income)}",
                        color = colors.income,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                    Text(
                        text = "-${Formatters.formatIdr(selected.expense)}",
                        color = colors.expense,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        val maxValue = remember(data) {
            max(1L, data.maxOfOrNull { max(it.income, it.expense) } ?: 1L)
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .pointerInput(data) {
                    detectTapGestures { tap ->
                        if (data.isEmpty()) return@detectTapGestures
                        val leftPad = 48.dp.toPx()
                        val chartW = (size.width - leftPad - 8.dp.toPx()).coerceAtLeast(1f)
                        val relX = (tap.x - leftPad).coerceIn(0f, chartW - 1f)
                        val idx = ((relX / chartW) * data.size).toInt().coerceIn(0, data.lastIndex)
                        selectedIndex = idx
                    }
                }
        ) {
            val leftPad = 48.dp.toPx()
            val rightPad = 8.dp.toPx()
            val topPad = 8.dp.toPx()
            val bottomPad = 26.dp.toPx()
            val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
            val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

            val labelPaint = android.graphics.Paint().apply {
                isAntiAlias = true
                color = colors.muted.toArgb()
                textSize = 10.sp.toPx()
            }

            // Horizontal gridlines & Y ticks (4 steps)
            val gridSteps = 4
            for (step in 0..gridSteps) {
                val fraction = step.toFloat() / gridSteps
                val y = topPad + chartH * (1f - fraction)
                drawLine(
                    color = colors.border,
                    start = Offset(leftPad, y),
                    end = Offset(size.width - rightPad, y),
                    strokeWidth = 1.dp.toPx()
                )
                val tickVal = (maxValue * fraction).toLong()
                val label = Formatters.formatCompactIdr(tickVal)
                labelPaint.textAlign = android.graphics.Paint.Align.RIGHT
                drawContext.canvas.nativeCanvas.drawText(
                    label,
                    leftPad - 6.dp.toPx(),
                    y + 3.5.dp.toPx(),
                    labelPaint
                )
            }

            val groupWidth = chartW / data.size
            val barGap = 2.dp.toPx()
            val barWidth = ((groupWidth * 0.68f) / 2f).coerceIn(4.dp.toPx(), 18.dp.toPx())
            val corner = CornerRadius(3.dp.toPx(), 3.dp.toPx())

            data.forEachIndexed { idx, item ->
                val centerX = leftPad + groupWidth * (idx + 0.5f)

                if (idx == selectedIndex) {
                    drawRect(
                        color = colors.brand.copy(alpha = 0.08f),
                        topLeft = Offset(leftPad + groupWidth * idx, topPad),
                        size = Size(groupWidth, chartH)
                    )
                }

                val incomeH = (item.income.toFloat() / maxValue.toFloat()) * chartH
                val expenseH = (item.expense.toFloat() / maxValue.toFloat()) * chartH

                if (incomeH > 0f) {
                    drawRoundRect(
                        color = colors.income,
                        topLeft = Offset(centerX - barWidth - barGap / 2f, topPad + chartH - incomeH),
                        size = Size(barWidth, incomeH),
                        cornerRadius = corner
                    )
                }
                if (expenseH > 0f) {
                    drawRoundRect(
                        color = colors.expense,
                        topLeft = Offset(centerX + barGap / 2f, topPad + chartH - expenseH),
                        size = Size(barWidth, expenseH),
                        cornerRadius = corner
                    )
                }

                if (shouldShowMonthLabel(idx, data.size)) {
                    labelPaint.textAlign = android.graphics.Paint.Align.CENTER
                    drawContext.canvas.nativeCanvas.drawText(
                        Formatters.formatMonthLabel(item.month).substringBefore(" "),
                        centerX,
                        size.height - 6.dp.toPx(),
                        labelPaint
                    )
                }
            }
        }
    }
}

@Composable
private fun ChartLegendDot(color: Color, label: String) {
    val colors = LocalFintrackColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape)
        )
        Text(
            text = label,
            color = colors.muted,
            fontSize = 12.sp
        )
    }
}
