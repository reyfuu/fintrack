package com.fintrack.app.ui.history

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fintrack.app.domain.Formatters
import com.fintrack.app.domain.HistorySortOrder
import com.fintrack.app.domain.Transaction
import com.fintrack.app.domain.TransactionType
import com.fintrack.app.domain.Wallet
import com.fintrack.app.ui.FintrackUiState
import com.fintrack.app.ui.components.FintrackCard
import com.fintrack.app.ui.theme.LocalFintrackColors

@Composable
fun HistoryScreen(
    state: FintrackUiState,
    onTypeFilterChange: (TransactionType?) -> Unit,
    onWalletFilterChange: (Wallet?) -> Unit,
    onCategoryFilterChange: (String?) -> Unit,
    onSortOrderChange: (HistorySortOrder) -> Unit = {},
    onSearchQueryChange: (String) -> Unit,
    onEditClick: (Transaction) -> Unit,
    onDeleteClick: (Transaction) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalFintrackColors.current
    var categoryExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header + Filters Card
        item {
            FintrackCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column {
                        Text(
                            text = "Semua Transaksi",
                            color = colors.fg,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Kelola dan pantau semua catatan transaksi",
                            color = colors.muted,
                            fontSize = 12.sp
                        )
                    }
                    Text(
                        text = "${state.filteredTransactions.size} / ${state.transactions.size}",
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

                // Search
                OutlinedTextField(
                    value = state.filter.query,
                    onValueChange = onSearchQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = {
                        Text("Cari transaksi…", color = colors.subtle, fontSize = 13.sp)
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = colors.muted,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        if (state.filter.query.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Hapus pencarian",
                                    tint = colors.muted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    },
                    shape = RoundedCornerShape(6.dp),
                    textStyle = TextStyle(color = colors.fg, fontSize = 13.sp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.surface,
                        unfocusedContainerColor = colors.elevated,
                        focusedBorderColor = colors.brand,
                        unfocusedBorderColor = colors.border,
                        cursorColor = colors.brand
                    )
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Type filter chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChipButton(
                        label = "Semua",
                        selected = state.filter.type == null,
                        activeColor = colors.brand,
                        onClick = { onTypeFilterChange(null) }
                    )
                    FilterChipButton(
                        label = "Pemasukan",
                        selected = state.filter.type == TransactionType.INCOME,
                        activeColor = colors.income,
                        onClick = { onTypeFilterChange(TransactionType.INCOME) }
                    )
                    FilterChipButton(
                        label = "Pengeluaran",
                        selected = state.filter.type == TransactionType.EXPENSE,
                        activeColor = colors.expense,
                        onClick = { onTypeFilterChange(TransactionType.EXPENSE) }
                    )
                    FilterChipButton(
                        label = "Transfer",
                        selected = state.filter.type == TransactionType.TRANSFER,
                        activeColor = colors.brand,
                        onClick = { onTypeFilterChange(TransactionType.TRANSFER) }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Wallet + Category filter row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChipButton(
                        label = "Semua",
                        selected = state.filter.wallet == null,
                        activeColor = colors.brand,
                        onClick = { onWalletFilterChange(null) }
                    )
                    FilterChipButton(
                        label = "Cash",
                        selected = state.filter.wallet == Wallet.CASH,
                        activeColor = colors.cash,
                        onClick = { onWalletFilterChange(Wallet.CASH) }
                    )
                    FilterChipButton(
                        label = "Digital",
                        selected = state.filter.wallet == Wallet.DIGITAL,
                        activeColor = colors.digital,
                        onClick = { onWalletFilterChange(Wallet.DIGITAL) }
                    )

                    Spacer(modifier = Modifier.weight(1f))

                    // Category dropdown
                    Box {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.elevated)
                                .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                                .clickable { categoryExpanded = true }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = state.filter.category ?: "Kategori",
                                color = if (state.filter.category != null) colors.fg else colors.muted,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = colors.muted,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = categoryExpanded,
                            onDismissRequest = { categoryExpanded = false },
                            modifier = Modifier.background(colors.surface)
                        ) {
                            DropdownMenuItem(
                                text = { Text("Semua Kategori", color = colors.fg, fontSize = 13.sp) },
                                onClick = {
                                    onCategoryFilterChange(null)
                                    categoryExpanded = false
                                }
                            )
                            state.availableCategories.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat, color = colors.fg, fontSize = 13.sp) },
                                    onClick = {
                                        onCategoryFilterChange(cat)
                                        categoryExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Sort order row (Default: Tanggal Masuk / createdAt DESC)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Urutkan:",
                        color = colors.muted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    HistorySortOrder.entries.forEach { order ->
                        FilterChipButton(
                            label = order.label,
                            selected = state.filter.sortOrder == order,
                            activeColor = colors.brand,
                            onClick = { onSortOrderChange(order) }
                        )
                    }
                }
            }
        }

        // Empty State or Transactions List
        if (state.filteredTransactions.isEmpty()) {
            item {
                FintrackCard {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Tidak ada catatan yang ditemukan.",
                            color = colors.muted,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        } else {
            item {
                FintrackCard {
                    Column {
                        state.filteredTransactions.forEachIndexed { idx, tx ->
                            HistoryTransactionRow(
                                tx = tx,
                                onEdit = { onEditClick(tx) },
                                onDelete = { onDeleteClick(tx) }
                            )
                            if (idx < state.filteredTransactions.lastIndex) {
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
private fun FilterChipButton(
    label: String,
    selected: Boolean,
    activeColor: Color,
    onClick: () -> Unit
) {
    val colors = LocalFintrackColors.current
    val bg = if (selected) activeColor.copy(alpha = 0.12f) else colors.elevated
    val border = if (selected) activeColor.copy(alpha = 0.35f) else colors.border
    val fg = if (selected) activeColor else colors.muted

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

@Composable
private fun HistoryTransactionRow(
    tx: Transaction,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalFintrackColors.current
    val isIncome = tx.type == TransactionType.INCOME
    val isTransfer = tx.type == TransactionType.TRANSFER
    val walletColor = if (tx.wallet == Wallet.DIGITAL) colors.digital else colors.cash

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                Text(
                    text = tx.description.ifBlank { "—" },
                    color = colors.fg,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "${if (isTransfer) "" else if (isIncome) "+" else "-"}${Formatters.formatIdr(tx.amount)}",
                color = if (isIncome) colors.income else colors.fg,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = tx.category,
                    color = colors.muted,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .background(colors.elevated, RoundedCornerShape(4.dp))
                        .border(1.dp, colors.border, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .background(walletColor.copy(alpha = 0.1f), RoundedCornerShape(4.dp))
                        .border(1.dp, walletColor.copy(alpha = 0.25f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = if (tx.wallet == Wallet.DIGITAL) Icons.Default.CreditCard else Icons.Default.Payments,
                        contentDescription = null,
                        tint = walletColor,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = if (isTransfer) "${tx.wallet.label} → ${tx.wallet.other.label}" else tx.wallet.label,
                        color = walletColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = Formatters.formatFullDate(tx.date),
                    color = colors.muted,
                    fontSize = 11.sp
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit transaksi",
                        tint = colors.muted,
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Hapus transaksi",
                        tint = colors.expense,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}
