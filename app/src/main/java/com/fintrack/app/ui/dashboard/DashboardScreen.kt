package com.fintrack.app.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.fintrack.app.domain.FintrackAggregator
import com.fintrack.app.domain.Formatters
import com.fintrack.app.domain.Summary
import com.fintrack.app.domain.Transaction
import com.fintrack.app.domain.TransactionType
import com.fintrack.app.domain.Wallet
import com.fintrack.app.domain.WeeklySummary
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
    var selectedYear by rememberSaveable { mutableStateOf<Int?>(null) }
    var selectedMonth by rememberSaveable { mutableStateOf<Int?>(null) }
    var reportMode by rememberSaveable { mutableIntStateOf(0) } // 0 = Bulanan, 1 = Mingguan

    val availableYears = remember(state.transactions) {
        FintrackAggregator.availableYears(state.transactions)
    }
    val filteredTransactions = remember(state.transactions, selectedYear, selectedMonth) {
        FintrackAggregator.filterByPeriod(state.transactions, selectedYear, selectedMonth)
    }
    val periodSummary = remember(filteredTransactions, selectedYear, selectedMonth, state.summary) {
        if (selectedYear == null && selectedMonth == null) state.summary
        else FintrackAggregator.computeSummary(filteredTransactions)
    }
    val periodMonthlySummary = remember(filteredTransactions, selectedYear, selectedMonth, state.monthlySummary) {
        if (selectedYear == null && selectedMonth == null) state.monthlySummary
        else FintrackAggregator.computeMonthlySummary(filteredTransactions, maxMonths = 12)
    }
    val periodWeeklySummary = remember(filteredTransactions) {
        FintrackAggregator.computeWeeklySummary(filteredTransactions)
    }
    val periodCategoryBreakdown = remember(filteredTransactions, selectedYear, selectedMonth, state.categoryBreakdown) {
        if (selectedYear == null && selectedMonth == null) state.categoryBreakdown
        else FintrackAggregator.computeCategoryBreakdown(filteredTransactions)
    }
    val recentTx = remember(filteredTransactions) {
        filteredTransactions
            .sortedWith(compareByDescending<Transaction> { it.createdAt }.thenByDescending { it.id })
            .take(7)
    }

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

        // Period Filter (Tahun & Bulan)
        item {
            PeriodFilterCard(
                availableYears = availableYears,
                selectedYear = selectedYear,
                selectedMonth = selectedMonth,
                onSelectYear = { selectedYear = it },
                onSelectMonth = { selectedMonth = it }
            )
        }

        // KPI Cards
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard(
                    label = "TOTAL SALDO",
                    value = periodSummary.balance,
                    valueColor = if (periodSummary.balance >= 0L) colors.income else colors.expense,
                    icon = Icons.Default.AccountBalanceWallet,
                    iconTint = if (periodSummary.balance >= 0L) colors.income else colors.expense
                )
                KpiCard(
                    label = "TOTAL PEMASUKAN",
                    value = periodSummary.totalIncome,
                    valueColor = colors.income,
                    icon = Icons.Default.ArrowUpward,
                    iconTint = colors.income
                )
                KpiCard(
                    label = "TOTAL PENGELUARAN",
                    value = periodSummary.totalExpense,
                    valueColor = colors.expense,
                    icon = Icons.Default.ArrowDownward,
                    iconTint = colors.expense
                )
            }
        }

        // Monthly / Weekly Report Card
        item {
            FintrackCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(
                        title = if (reportMode == 0) "Laporan Bulanan" else "Wrap Mingguan",
                        subtitle = if (reportMode == 0) "Pemasukan vs Pengeluaran" else "Total keluar & masuk tiap minggu"
                    )
                    Row(
                        modifier = Modifier
                            .background(colors.elevated, RoundedCornerShape(6.dp))
                            .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                            .padding(2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        ReportModeTab(
                            label = "Bulan",
                            selected = reportMode == 0,
                            onClick = { reportMode = 0 }
                        )
                        ReportModeTab(
                            label = "Minggu",
                            selected = reportMode == 1,
                            onClick = { reportMode = 1 }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                if (reportMode == 0) {
                    if (periodMonthlySummary.isEmpty()) {
                        EmptyChartMessage("Belum ada data bulanan.")
                    } else {
                        MonthlyBarChart(data = periodMonthlySummary)
                    }
                } else {
                    if (periodWeeklySummary.isEmpty()) {
                        EmptyChartMessage("Belum ada data mingguan.")
                    } else {
                        WeeklyWrapList(weeks = periodWeeklySummary)
                    }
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
                if (periodCategoryBreakdown.isEmpty()) {
                    EmptyChartMessage("Belum ada data pengeluaran.")
                } else {
                    CategoryDoughnutChart(breakdown = periodCategoryBreakdown)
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
                if (periodCategoryBreakdown.isEmpty()) {
                    EmptyChartMessage("Belum ada data pengeluaran.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        periodCategoryBreakdown.forEach { cat ->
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

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                horizontalArrangement = Arrangement.spacedBy(6.dp)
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
    val isTransfer = tx.type == TransactionType.TRANSFER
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
                    .background(
                        when {
                            isTransfer -> colors.brand
                            isIncome -> colors.income
                            else -> colors.expense
                        },
                        CircleShape
                    )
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
                    text = "${if (isTransfer) "${tx.wallet.label} → ${tx.wallet.other.label}" else tx.category} · ${Formatters.formatShortDate(tx.date)}",
                    color = colors.muted,
                    fontSize = 11.sp
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "${if (isTransfer) "" else if (isIncome) "+" else "-"}${Formatters.formatIdr(tx.amount)}",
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

@Composable
private fun PeriodFilterCard(
    availableYears: List<Int>,
    selectedYear: Int?,
    selectedMonth: Int?,
    onSelectYear: (Int?) -> Unit,
    onSelectMonth: (Int?) -> Unit
) {
    val colors = LocalFintrackColors.current
    var showPicker by remember { mutableStateOf(false) }

    val monthNames = listOf(
        1 to "Januari", 2 to "Februari", 3 to "Maret", 4 to "April",
        5 to "Mei", 6 to "Juni", 7 to "Juli", 8 to "Agustus",
        9 to "September", 10 to "Oktober", 11 to "November", 12 to "Desember"
    )
    val shortMonths = listOf(
        1 to "Jan", 2 to "Feb", 3 to "Mar", 4 to "Apr",
        5 to "Mei", 6 to "Jun", 7 to "Jul", 8 to "Agu",
        9 to "Sep", 10 to "Okt", 11 to "Nov", 12 to "Des"
    )

    val activeLabel = buildString {
        if (selectedMonth != null) {
            append(monthNames.firstOrNull { it.first == selectedMonth }?.second ?: "")
        }
        if (selectedYear != null) {
            if (isNotEmpty()) append(" ")
            append(selectedYear)
        }
        if (isEmpty()) append("Semua Periode")
    }

    FintrackCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showPicker = true },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "FILTER PERIODE",
                    color = colors.muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp
                )
                Text(
                    text = activeLabel,
                    color = colors.fg,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.elevated)
                    .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = colors.brand,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Pilih",
                    color = colors.fg,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }

    if (showPicker) {
        var tempYear by remember(selectedYear) { mutableStateOf(selectedYear) }
        var tempMonth by remember(selectedMonth) { mutableStateOf(selectedMonth) }
        val allYears = remember(availableYears) {
            ((2020..2030).toList() + availableYears).distinct().sortedDescending()
        }

        AlertDialog(
            onDismissRequest = { showPicker = false },
            containerColor = colors.surface,
            titleContentColor = colors.fg,
            textContentColor = colors.fg,
            title = {
                Text(
                    text = "Pilih Periode",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "TAHUN",
                        color = colors.muted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PeriodChip(
                            label = "Semua",
                            selected = tempYear == null,
                            onClick = { tempYear = null }
                        )
                        allYears.forEach { year ->
                            PeriodChip(
                                label = year.toString(),
                                selected = tempYear == year,
                                onClick = { tempYear = if (tempYear == year) null else year }
                            )
                        }
                    }

                    Text(
                        text = "BULAN",
                        color = colors.muted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    PeriodChip(
                        label = "Semua Bulan",
                        selected = tempMonth == null,
                        onClick = { tempMonth = null }
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        shortMonths.chunked(4).forEach { rowMonths ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowMonths.forEach { (num, label) ->
                                    Box(modifier = Modifier.weight(1f)) {
                                        PeriodChip(
                                            label = label,
                                            selected = tempMonth == num,
                                            onClick = { tempMonth = if (tempMonth == num) null else num }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSelectYear(tempYear)
                        onSelectMonth(tempMonth)
                        showPicker = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.brand,
                        contentColor = Color.White
                    )
                ) {
                    Text("Terapkan")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        onSelectYear(null)
                        onSelectMonth(null)
                        showPicker = false
                    }
                ) {
                    Text("Reset", color = colors.muted)
                }
            }
        )
    }
}

@Composable
private fun PeriodChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalFintrackColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) colors.brand else colors.elevated)
            .border(
                1.dp,
                if (selected) colors.brand else colors.border,
                RoundedCornerShape(6.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else colors.fg,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

@Composable
private fun ReportModeTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalFintrackColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(if (selected) colors.brand else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else colors.muted,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun WeeklyWrapList(weeks: List<WeeklySummary>) {
    val colors = LocalFintrackColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        weeks.forEach { week ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.elevated, RoundedCornerShape(6.dp))
                    .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = week.weekLabel,
                        color = colors.fg,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = Formatters.formatIdr(week.balance),
                        color = if (week.balance >= 0L) colors.income else colors.expense,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Masuk: +${Formatters.formatIdr(week.income)}",
                        color = colors.income,
                        fontSize = 11.sp,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                    Text(
                        text = "Keluar: -${Formatters.formatIdr(week.expense)}",
                        color = colors.expense,
                        fontSize = 11.sp,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }
            }
        }
    }
}
