package com.fintrack.app.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fintrack.app.domain.Transaction
import com.fintrack.app.ui.dashboard.DashboardScreen
import com.fintrack.app.ui.form.TransactionSheet
import com.fintrack.app.ui.history.HistoryScreen
import com.fintrack.app.ui.theme.LocalFintrackColors

private enum class FintrackTab(val label: String) {
    DASHBOARD("Dashboard"),
    HISTORY("Riwayat")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FintrackScreen(
    viewModel: FintrackViewModel,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit
) {
    val colors = LocalFintrackColors.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by remember { mutableStateOf(FintrackTab.DASHBOARD) }
    var sheetOpen by remember { mutableStateOf(false) }
    var editingTx by remember { mutableStateOf<Transaction?>(null) }
    var sheetError by remember { mutableStateOf<String?>(null) }
    var pendingDeleteTx by remember { mutableStateOf<Transaction?>(null) }

    LaunchedEffect(state.snackbarMessage) {
        val message = state.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearSnackbar()
    }

    if (sheetOpen) {
        TransactionSheet(
            editData = editingTx,
            isSaving = state.isSaving,
            externalError = sheetError,
            onDismiss = {
                sheetOpen = false
                editingTx = null
                sheetError = null
            },
            onSave = { tx ->
                sheetError = null
                viewModel.saveTransaction(
                    transaction = tx,
                    onSuccess = {
                        sheetOpen = false
                        editingTx = null
                        sheetError = null
                    },
                    onError = { message ->
                        sheetError = message
                    }
                )
            }
        )
    }

    pendingDeleteTx?.let { txToDelete ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTx = null },
            containerColor = colors.surface,
            titleContentColor = colors.fg,
            textContentColor = colors.muted,
            title = { Text("Hapus Transaksi", fontWeight = FontWeight.SemiBold) },
            text = { Text("Hapus permanen catatan transaksi ini?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteTransaction(txToDelete.id)
                        pendingDeleteTx = null
                    }
                ) {
                    Text("Hapus", color = colors.expense, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTx = null }) {
                    Text("Batal", color = colors.muted)
                }
            }
        )
    }

    Scaffold(
        containerColor = colors.bg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Fintrack · ${activeTab.label}",
                        color = colors.fg,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                actions = {
                    IconButton(onClick = onToggleTheme) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = if (isDarkTheme) "Ganti ke tema terang" else "Ganti ke tema gelap",
                            tint = colors.muted
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.surface,
                    titleContentColor = colors.fg
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingTx = null
                    sheetOpen = true
                },
                containerColor = colors.brand,
                contentColor = Color.White,
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Tambah transaksi"
                )
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = colors.surface,
                tonalElevation = 0.dp
            ) {
                NavigationBarItem(
                    selected = activeTab == FintrackTab.DASHBOARD,
                    onClick = { activeTab = FintrackTab.DASHBOARD },
                    icon = { Icon(Icons.Default.Dashboard, contentDescription = null) },
                    label = { Text(FintrackTab.DASHBOARD.label, fontSize = 12.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = colors.brand,
                        selectedTextColor = colors.brand,
                        indicatorColor = colors.brand.copy(alpha = 0.12f),
                        unselectedIconColor = colors.muted,
                        unselectedTextColor = colors.muted
                    )
                )
                NavigationBarItem(
                    selected = activeTab == FintrackTab.HISTORY,
                    onClick = { activeTab = FintrackTab.HISTORY },
                    icon = { Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null) },
                    label = { Text(FintrackTab.HISTORY.label, fontSize = 12.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = colors.brand,
                        selectedTextColor = colors.brand,
                        indicatorColor = colors.brand.copy(alpha = 0.12f),
                        unselectedIconColor = colors.muted,
                        unselectedTextColor = colors.muted
                    )
                )
            }
        }
    ) { innerPadding ->
        HorizontalDivider(color = colors.border, thickness = 1.dp)
        when (activeTab) {
            FintrackTab.DASHBOARD -> DashboardScreen(
                state = state,
                onAddClick = {
                    editingTx = null
                    sheetOpen = true
                },
                modifier = Modifier.padding(innerPadding)
            )
            FintrackTab.HISTORY -> HistoryScreen(
                state = state,
                onTypeFilterChange = viewModel::setTypeFilter,
                onWalletFilterChange = viewModel::setWalletFilter,
                onCategoryFilterChange = viewModel::setCategoryFilter,
                onSortOrderChange = viewModel::setSortOrder,
                onSearchQueryChange = viewModel::setSearchQuery,
                onEditClick = { tx ->
                    editingTx = tx
                    sheetOpen = true
                },
                onDeleteClick = { tx -> pendingDeleteTx = tx },
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}
