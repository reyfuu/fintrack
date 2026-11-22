package com.fintrack.app.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fintrack.app.domain.CategoryBreakdown
import com.fintrack.app.domain.Formatters
import com.fintrack.app.domain.Summary
import com.fintrack.app.domain.Transaction
import com.fintrack.app.domain.TransactionType
import com.fintrack.app.domain.Wallet
import com.fintrack.app.ui.FintrackUiState
import com.fintrack.app.ui.components.FintrackCard
import com.fintrack.app.ui.theme.LocalFintrackColors
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    state: FintrackUiState,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalFintrackColors.current
    val recentTx = state.transactions.take(7)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Quick action
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Button(
                    onClick = onAddClick,
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.brand,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Tambah Transaksi",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Wallet Cards
        item {
            WalletCard(
                wallet = Wallet.CASH,
                stats = state.walletSummary.cash,
                accent = colors.cash,
                icon = Icons.Default.Payments
            )
        }
        item {
            WalletCard(
                wallet = Wallet.DIGITAL,
                stats = state.walletSummary.digital,
                accent = colors.digital,
                icon = Icons.Default.CreditCard
            )
        }

        // KPI Cards
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard(
                    label = "TOTAL SALDO",
                    value = state.summary.balance,
                    valueColor = if (state.summary.balance >= 0L) colors.income else colors.expense,
                    icon = Icons.Default.AccountBalanceWallet,
                    iconTint = if (state.summary.balance >= 0L) colors.income else colors.expense
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiCard(
                        label = "PEMASUKAN",
                        value = state.summary.totalIncome,
                        valueColor = colors.income,
                        icon = Icons.Default.ArrowUpward,
                        iconTint = colors.income,
                        modifier = Modifier.weight(1f),
                        compact = true
                    )
                    KpiCard(
                        label = "PENGELUARAN",
                        value = state.summary.totalExpense,
                        valueColor = colors.expense,
                        icon = Icons.Default.ArrowDownward,
                        iconTint = colors.expense,
                        modifier = Modifier.weight(1f),
                        compact = true
                    )
                }
            }
        }

        // Monthly Bar Chart
        item {
            FintrackCard {
                SectionHeader(
                    title = "Laporan Bulanan",
                    subtitle = "Pemasukan vs Pengeluaran (12 Bulan)"
                )
                Spacer(modifier = Modifier.height(14.dp))
                if (state.monthlySummary.isEmpty()) {
                    EmptyChartMessage("Belum ada data bulanan.")
                } else {
                    MonthlyBarChart(data = state.monthlySummary)
                }
            }
        }

        // Category Doughnut Chart
        item {
            FintrackCard {
                SectionHeader(
                    title = "Distribusi Kategori",
                    subtitle = "Persentase pengeluaran berdasarkan kategori"
                )
                Spacer(modifier = Modifier.height(14.dp))
                if (state.categoryBreakdown.isEmpty()) {
                    EmptyChartMessage("Belum ada data pengeluaran.")
                } else {
                    CategoryDoughnutChart(breakdown = state.categoryBreakdown)
                }
            }
        }

        // Expense Breakdown Progress Bars
        item {
            FintrackCard {
                SectionHeader(
                    title = "Rincian Pengeluaran",
                    subtitle = "Distribusi pengeluaran per kategori"
                )
                Spacer(modifier = Modifier.height(14.dp))
                if (state.categoryBreakdown.isEmpty()) {
                    EmptyChartMessage("Belum ada data pengeluaran.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        state.categoryBreakdown.forEach { cat ->
                            CategoryBreakdownRow(cat)
                        }
                    }
                }
            }
        }

        // Recent Activity
        item {
            FintrackCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    SectionHeader(
                        title = "Aktivitas Terkini",
                        subtitle = "Transaksi terbaru yang tercatat"
                    )
                    Text(
                        text = "${state.transactions.size} total",
                        color = colors.muted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .background(colors.elevated, RoundedCornerShape(4.dp))
                            .border(1.dp, colors.border, RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                if (recentTx.isEmpty()) {
                    EmptyChartMessage("Belum ada aktivitas tercatat.")
                } else {
                    Column {
                        recentTx.forEachIndexed { index, tx ->
                            RecentTransactionRow(tx)
                            if (index < recentTx.lastIndex) {
                                HorizontalDivider(
                                    color = colors.border.copy(alpha = 0.6f),
                                    thickness = 1.dp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WalletCard(
    wallet: Wallet,
    stats: Summary,
    accent: Color,
    icon: ImageVector
) {
    val colors = LocalFintrackColors.current
    FintrackCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(accent.copy(alpha = 0.1f), RoundedCornerShape(6.dp))
                        .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column {
                    Text(
                        text = wallet.title,
                        color = colors.fg,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = wallet.subtitle,
                        color = colors.muted,
                        fontSize = 11.sp
                    )
                }
            }
            Text(
                text = wallet.label.uppercase(),
                color = accent,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
                modifier = Modifier
                    .background(accent.copy(alpha = 0.1f), RoundedCornerShape(4.dp))
                    .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = Formatters.formatIdr(stats.balance),
            color = if (stats.balance >= 0L) accent else colors.expense,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            style = TextStyle(fontFeatureSettings = "tnum")
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(colors.income, CircleShape)
                )
                Text(text = "Masuk", color = colors.muted, fontSize = 12.sp)
                Text(
                    text = Formatters.formatIdr(stats.totalIncome),
                    color = colors.income,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(colors.expense, CircleShape)
                )
                Text(text = "Keluar", color = colors.muted, fontSize = 12.sp)
                Text(
                    text = Formatters.formatIdr(stats.totalExpense),
                    color = colors.expense,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }
        }
    }
}

@Composable
private fun KpiCard(
    label: String,
    value: Long,
    valueColor: Color,
    icon: ImageVector,
    iconTint: Color,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val colors = LocalFintrackColors.current
    FintrackCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = label,
                    color = colors.muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp
                )
                Text(
                    text = Formatters.formatIdr(value),
                    color = valueColor,
                    fontSize = if (compact) 16.sp else 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(iconTint.copy(alpha = 0.1f), RoundedCornerShape(6.dp))
                    .border(1.dp, iconTint.copy(alpha = 0.25f), RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun CategoryBreakdownRow(item: CategoryBreakdown) {
    val colors = LocalFintrackColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = item.name,
                color = colors.fg,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = Formatters.formatIdr(item.amount),
                    color = colors.fg,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
                Text(
                    text = "(${item.percentage.roundToInt()}%)",
                    color = colors.muted,
                    fontSize = 12.sp,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(colors.elevated)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((item.percentage / 100f).coerceIn(0f, 1f))
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(colors.brand)
            )
        }
    }
}

@Composable
private fun RecentTransactionRow(tx: Transaction) {
    val colors = LocalFintrackColors.current
    val isIncome = tx.type == TransactionType.INCOME
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(if (isIncome) colors.income else colors.expense, CircleShape)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.description.ifBlank { tx.category },
                    color = colors.fg,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${tx.category} · ${Formatters.formatShortDate(tx.date)}",
                    color = colors.muted,
                    fontSize = 11.sp
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "${if (isIncome) "+" else "-"}${Formatters.formatIdr(tx.amount)}",
            color = if (isIncome) colors.income else colors.fg,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String) {
    val colors = LocalFintrackColors.current
    Column {
        Text(
            text = title,
            color = colors.fg,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = subtitle,
            color = colors.muted,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun EmptyChartMessage(message: String) {
    val colors = LocalFintrackColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            color = colors.muted,
            fontSize = 13.sp
        )
    }
}
