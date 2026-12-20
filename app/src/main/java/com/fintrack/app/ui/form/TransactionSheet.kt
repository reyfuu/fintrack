package com.fintrack.app.ui.form

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fintrack.app.domain.Categories
import com.fintrack.app.domain.Formatters
import com.fintrack.app.domain.ReceiptParser
import com.fintrack.app.domain.Transaction
import com.fintrack.app.domain.TransactionType
import com.fintrack.app.domain.TransactionValidator
import com.fintrack.app.domain.ValidationResult
import com.fintrack.app.domain.Wallet
import com.fintrack.app.ui.theme.LocalFintrackColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionSheet(
    editData: Transaction?,
    isSaving: Boolean,
    externalError: String?,
    onDismiss: () -> Unit,
    onSave: (Transaction) -> Unit
) {
    val colors = LocalFintrackColors.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var type by remember(editData) { mutableStateOf(editData?.type ?: TransactionType.EXPENSE) }
    var wallet by remember(editData) { mutableStateOf(editData?.wallet ?: Wallet.CASH) }
    var amountText by remember(editData) { mutableStateOf(editData?.amount?.toString() ?: "") }
    var category by remember(editData) { mutableStateOf(editData?.category ?: "") }
    var date by remember(editData) { mutableStateOf(editData?.date ?: LocalDate.now().toString()) }
    var description by remember(editData) { mutableStateOf(editData?.description ?: "") }
    var errorMsg by remember(editData) { mutableStateOf<String?>(null) }
    var ocrSuccessMsg by remember(editData) { mutableStateOf<String?>(null) }
    var isScanningOcr by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var categoryMenuOpen by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    fun applyOcrText(rawText: String) {
        val parsed = ReceiptParser.parse(rawText)
        if (parsed.amount == null && parsed.description == null && parsed.date == null) {
            errorMsg = "Teks nota tidak terbaca jelas. Pastikan foto fokus & cukup cahaya."
            ocrSuccessMsg = null
            return
        }
        errorMsg = null
        val targetType = parsed.type ?: TransactionType.EXPENSE
        type = targetType
        val targetCategory = parsed.category ?: "Belanja"
        category = if (targetCategory in Categories.forType(targetType)) {
            targetCategory
        } else {
            Categories.forType(targetType).first()
        }
        parsed.amount?.let { amountText = it.toString() }
        parsed.date?.let { date = it }
        parsed.wallet?.let { wallet = it }
        parsed.description?.let { desc -> description = desc }

        val amountInfo = parsed.amount?.let { Formatters.formatIdr(it) } ?: "nominal belum terbaca"
        ocrSuccessMsg = "Nota terbaca ($amountInfo · $category). Periksa sebelum menyimpan."
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { saved ->
        val uri = pendingCameraUri
        if (!saved || uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            isScanningOcr = true
            errorMsg = null
            runCatching { ReceiptOcrExtractor.recognizeFromUri(context, uri) }
                .onSuccess { applyOcrText(it) }
                .onFailure { err -> errorMsg = "Gagal memindai foto nota: ${err.message ?: "Error OCR"}" }
            isScanningOcr = false
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            isScanningOcr = true
            errorMsg = null
            runCatching { ReceiptOcrExtractor.recognizeFromUri(context, uri) }
                .onSuccess { applyOcrText(it) }
                .onFailure { err -> errorMsg = "Gagal memindai gambar: ${err.message ?: "Error OCR"}" }
            isScanningOcr = false
        }
    }

    val availableCategories = Categories.forType(type)

    if (showDatePicker) {
        val initialMillis = remember(date) {
            runCatching { LocalDate.parse(date) }
                .getOrElse { LocalDate.now() }
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            date = picked.toString()
                        }
                        showDatePicker = false
                    }
                ) { Text("Pilih", color = colors.brand) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Batal", color = colors.muted)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.fg,
        shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (editData != null) "Edit Transaksi" else "Transaksi Baru",
                        color = colors.fg,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (editData != null) "Perbarui data transaksi yang dipilih" else "Catat manual atau scan struk belanja / QRIS",
                        color = colors.muted,
                        fontSize = 12.sp
                    )
                }
                TextButton(onClick = onDismiss) {
                    Text("Batal", color = colors.muted, fontSize = 13.sp)
                }
            }

            // OCR Action Row (Foto Struk Resolusi Penuh & Pilih Gambar)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FieldLabel("SCAN STRUK / NOTA (OCR OFFLINE)")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OcrActionButton(
                        label = if (isScanningOcr) "Memindai…" else "Foto Struk",
                        icon = Icons.Default.CameraAlt,
                        enabled = !isScanningOcr && !isSaving,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            runCatching {
                                val uri = ReceiptOcrExtractor.createTempCaptureUri(context)
                                pendingCameraUri = uri
                                cameraLauncher.launch(uri)
                            }.onFailure { err ->
                                errorMsg = "Gagal membuka kamera: ${err.message}"
                            }
                        }
                    )
                    OcrActionButton(
                        label = if (isScanningOcr) "Memindai…" else "Pilih Gambar",
                        icon = Icons.Default.Image,
                        enabled = !isScanningOcr && !isSaving,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    )
                }
                if (isScanningOcr) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = colors.brand
                        )
                        Text(
                            text = "Membaca teks nota resolusi penuh…",
                            color = colors.muted,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            if (ocrSuccessMsg != null && errorMsg == null && externalError == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.income.copy(alpha = 0.1f), RoundedCornerShape(6.dp))
                        .border(1.dp, colors.income.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Text(text = ocrSuccessMsg!!, color = colors.income, fontSize = 12.sp)
                }
            }

            val displayedError = errorMsg ?: externalError
            if (displayedError != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.expense.copy(alpha = 0.1f), RoundedCornerShape(6.dp))
                        .border(1.dp, colors.expense.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(text = displayedError, color = colors.expense, fontSize = 12.sp)
                }
            }

            // Type segmented toggle
            FieldLabel("TIPE TRANSAKSI")
            SegmentedRow {
                SegmentedOption(
                    label = "Pemasukan",
                    selected = type == TransactionType.INCOME,
                    activeColor = colors.income,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        type = TransactionType.INCOME
                        category = Categories.sanitizeForType(category, TransactionType.INCOME)
                    }
                )
                SegmentedOption(
                    label = "Pengeluaran",
                    selected = type == TransactionType.EXPENSE,
                    activeColor = colors.expense,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        type = TransactionType.EXPENSE
                        category = Categories.sanitizeForType(category, TransactionType.EXPENSE)
                    }
                )
                SegmentedOption(
                    label = "Transfer",
                    selected = type == TransactionType.TRANSFER,
                    activeColor = colors.brand,
                    modifier = Modifier.weight(1f),
                    onClick = { type = TransactionType.TRANSFER }
                )
            }

            // Wallet segmented toggle
            FieldLabel(if (type == TransactionType.TRANSFER) "ARAH TRANSFER" else "DOMPET")
            SegmentedRow {
                SegmentedOption(
                    label = if (type == TransactionType.TRANSFER) "Cash → Digital" else "Cash",
                    icon = Icons.Default.Payments,
                    selected = wallet == Wallet.CASH,
                    activeColor = colors.cash,
                    modifier = Modifier.weight(1f),
                    onClick = { wallet = Wallet.CASH }
                )
                SegmentedOption(
                    label = if (type == TransactionType.TRANSFER) "Digital → Cash" else "Digital",
                    icon = Icons.Default.CreditCard,
                    selected = wallet == Wallet.DIGITAL,
                    activeColor = colors.digital,
                    modifier = Modifier.weight(1f),
                    onClick = { wallet = Wallet.DIGITAL }
                )
            }

            // Amount
            FieldLabel("JUMLAH")
            OutlinedTextField(
                value = amountText,
                onValueChange = { raw -> amountText = raw.filter { it in '0'..'9' } },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                prefix = { Text("Rp ", color = colors.muted, fontWeight = FontWeight.Medium) },
                placeholder = { Text("0", color = colors.subtle) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(6.dp),
                textStyle = TextStyle(
                    color = colors.fg,
                    fontSize = 15.sp,
                    fontFeatureSettings = "tnum"
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.surface,
                    unfocusedContainerColor = colors.elevated,
                    focusedBorderColor = colors.brand,
                    unfocusedBorderColor = colors.border,
                    cursorColor = colors.brand
                )
            )

            if (type != TransactionType.TRANSFER) {
                // Category selector
                FieldLabel("KATEGORI")
                Box {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.elevated)
                            .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                            .clickable { categoryMenuOpen = true }
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = category.ifBlank { "Pilih kategori…" },
                            color = if (category.isNotBlank()) colors.fg else colors.subtle,
                            fontSize = 14.sp
                        )
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = colors.muted,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = categoryMenuOpen,
                        onDismissRequest = { categoryMenuOpen = false },
                        modifier = Modifier.background(colors.surface)
                    ) {
                        availableCategories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat, color = colors.fg, fontSize = 14.sp) },
                                onClick = {
                                    category = cat
                                    categoryMenuOpen = false
                                }
                            )
                        }
                    }
                }
            }

            // Date selector
            FieldLabel("TANGGAL")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.elevated)
                    .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                    .clickable { showDatePicker = true }
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${Formatters.formatFullDate(date)} ($date)",
                    color = colors.fg,
                    fontSize = 14.sp
                )
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = "Pilih tanggal",
                    tint = colors.muted,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Description
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FieldLabel("CATATAN")
                Text("Opsional", color = colors.subtle, fontSize = 11.sp)
            }
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Referensi catatan…", color = colors.subtle, fontSize = 13.sp) },
                shape = RoundedCornerShape(6.dp),
                textStyle = TextStyle(color = colors.fg, fontSize = 14.sp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.surface,
                    unfocusedContainerColor = colors.elevated,
                    focusedBorderColor = colors.brand,
                    unfocusedBorderColor = colors.border,
                    cursorColor = colors.brand
                )
            )

            Spacer(modifier = Modifier.height(4.dp))

            val submitColor = if (editData != null) {
                colors.brand
            } else if (type == TransactionType.INCOME) {
                colors.income
            } else {
                colors.brand
            }

            Button(
                enabled = !isSaving && !isScanningOcr,
                onClick = {
                    when (val result = TransactionValidator.validate(
                        amountText,
                        if (type == TransactionType.TRANSFER) type.label else category,
                        date,
                        description
                    )) {
                        is ValidationResult.Invalid -> errorMsg = result.message
                        is ValidationResult.Valid -> {
                            errorMsg = null
                            onSave(
                                Transaction(
                                    id = editData?.id ?: 0L,
                                    type = type,
                                    amount = result.amount,
                                    category = result.category,
                                    date = result.date,
                                    description = result.description,
                                    wallet = wallet,
                                    createdAt = editData?.createdAt ?: System.currentTimeMillis()
                                )
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(6.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = submitColor,
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = when {
                        isSaving -> "Menyimpan…"
                        editData != null -> "Simpan Perubahan"
                        type == TransactionType.INCOME -> "Simpan Pemasukan"
                        type == TransactionType.TRANSFER -> "Simpan Transfer"
                        else -> "Simpan Pengeluaran"
                    },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun OcrActionButton(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalFintrackColors.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(colors.brand.copy(alpha = 0.1f))
            .border(1.dp, colors.brand.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.brand,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = colors.brand,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun FieldLabel(text: String) {
    val colors = LocalFintrackColors.current
    Text(
        text = text,
        color = colors.muted,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp
    )
}

@Composable
private fun SegmentedRow(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    val colors = LocalFintrackColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.elevated, RoundedCornerShape(6.dp))
            .border(1.dp, colors.border, RoundedCornerShape(6.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        content = content
    )
}

@Composable
private fun SegmentedOption(
    label: String,
    selected: Boolean,
    activeColor: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    onClick: () -> Unit
) {
    val colors = LocalFintrackColors.current
    val bg = if (selected) activeColor.copy(alpha = 0.14f) else Color.Transparent
    val border = if (selected) activeColor.copy(alpha = 0.35f) else Color.Transparent
    val fg = if (selected) activeColor else colors.muted

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier
                    .padding(end = 6.dp)
                    .size(15.dp)
            )
        }
        Text(
            text = label,
            color = fg,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}
