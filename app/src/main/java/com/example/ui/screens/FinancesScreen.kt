package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FinanceEntryEntity
import com.example.model.FeeKey
import com.example.model.FinanceCategories
import com.example.model.FinanceDirection
import com.example.model.SecurityUtils
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.state.HakimiUiState
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.StatusPaid
import com.example.ui.theme.StatusPaidBg
import com.example.ui.theme.StatusUnpaid
import com.example.ui.theme.StatusUnpaidBg
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private enum class FinanceTabFilter(val label: String) {
    ALL("Tout"),
    AUTO_INCOME("Cotisations auto"),
    MANUAL_INCOME("Autres recettes"),
    EXPENSES("Dépenses")
}

private data class UnifiedFinanceRow(
    val id: String,
    val dateIso: String,
    val title: String,
    val subtitle: String,
    val amount: Double,
    val isIncome: Boolean,
    val isAuto: Boolean,
    val manualEntry: FinanceEntryEntity? = null
)

@Composable
fun FinancesScreen(
    uiState: HakimiUiState,
    onSaveFinanceEntry: (
        existingId: String?,
        direction: FinanceDirection,
        category: String,
        amount: Double,
        dateIso: String,
        detail: String,
        onDone: () -> Unit
    ) -> Unit,
    onDeleteFinanceEntry: (FinanceEntryEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val metrics = uiState.metrics
    var activeFilter by remember { mutableStateOf(FinanceTabFilter.ALL) }
    var showForm by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<FinanceEntryEntity?>(null) }
    var entryPendingDelete by remember { mutableStateOf<FinanceEntryEntity?>(null) }

    val memberMap = remember(uiState.members) {
        uiState.members.associateBy { it.id }
    }

    val rows = remember(uiState.payments, uiState.finances, memberMap, activeFilter) {
        val autoRows = uiState.payments.map { p ->
            val m = memberMap[p.memberId]
            val feeLabel = FeeKey.fromCode(p.feeKey)?.label ?: p.feeKey
            UnifiedFinanceRow(
                id = "auto_${p.id}",
                dateIso = p.date,
                title = "Cotisation · $feeLabel",
                subtitle = listOfNotNull(
                    m?.let { "${it.matricule} ${it.fullName}" } ?: "Adhérent",
                    p.note.takeIf { it.isNotBlank() }
                ).joinToString(" · "),
                amount = p.amount,
                isIncome = true,
                isAuto = true
            )
        }
        val manualRows = uiState.finances.map { f ->
            val isInc = f.direction == FinanceDirection.INCOME.code
            UnifiedFinanceRow(
                id = "man_${f.id}",
                dateIso = f.date,
                title = f.category,
                subtitle = f.detail.ifBlank { if (isInc) "Recette diverse" else "Dépense" },
                amount = f.amount,
                isIncome = isInc,
                isAuto = false,
                manualEntry = f
            )
        }

        val combined = when (activeFilter) {
            FinanceTabFilter.ALL -> autoRows + manualRows
            FinanceTabFilter.AUTO_INCOME -> autoRows
            FinanceTabFilter.MANUAL_INCOME -> manualRows.filter { it.isIncome }
            FinanceTabFilter.EXPENSES -> manualRows.filter { !it.isIncome }
        }
        combined.sortedByDescending { it.dateIso }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingEntry = null
                    showForm = true
                },
                containerColor = GoldPrimary,
                contentColor = NavyDeep,
                modifier = Modifier.testTag("fab_add_finance")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Ajouter une dépense ou recette")
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Summary Balance Card
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.extraLarge,
                        color = NavyDeep
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp)
                        ) {
                            Text(
                                text = "SOLDE (RECETTES − DÉPENSES)",
                                color = GoldPrimary,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.9.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = SecurityUtils.formatDh(metrics.balance),
                                color = if (metrics.balance < 0) Color(0xFFFCA5A5) else Color.White,
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 32.sp
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FinanceMiniPill(
                                    label = "Cotisations auto",
                                    value = SecurityUtils.formatDh(metrics.autoIncome),
                                    color = Color(0xFF4ADE80),
                                    modifier = Modifier.weight(1f)
                                )
                                FinanceMiniPill(
                                    label = "Autres recettes",
                                    value = SecurityUtils.formatDh(metrics.manualIncome),
                                    color = GoldPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                FinanceMiniPill(
                                    label = "Dépenses",
                                    value = SecurityUtils.formatDh(metrics.totalExpenses),
                                    color = Color(0xFFF87171),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Filters
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FinanceTabFilter.entries.forEach { tab ->
                            FilterChip(
                                selected = activeFilter == tab,
                                onClick = { activeFilter = tab },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                if (rows.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.AccountBalanceWallet,
                            title = "Aucune opération",
                            subtitle = "Les paiements des adhérents s'ajoutent automatiquement aux recettes. Utilisez + pour enregistrer une dépense ou une autre recette.",
                            actionLabel = "Ajouter une opération",
                            onAction = {
                                editingEntry = null
                                showForm = true
                            }
                        )
                    }
                } else {
                    items(rows, key = { it.id }) { row ->
                        FinanceRowCard(
                            row = row,
                            onEdit = row.manualEntry?.let { entry ->
                                {
                                    editingEntry = entry
                                    showForm = true
                                }
                            },
                            onDelete = row.manualEntry?.let { entry ->
                                { entryPendingDelete = entry }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showForm) {
        FinanceFormDialog(
            editingEntry = editingEntry,
            onSave = { direction, category, amount, dateIso, detail ->
                onSaveFinanceEntry(
                    editingEntry?.id,
                    direction,
                    category,
                    amount,
                    dateIso,
                    detail
                ) {
                    showForm = false
                    editingEntry = null
                }
            },
            onDismiss = {
                showForm = false
                editingEntry = null
            }
        )
    }

    entryPendingDelete?.let { entry ->
        ConfirmActionDialog(
            title = "Supprimer cette opération ?",
            message = "${entry.category} (${SecurityUtils.formatDh(entry.amount)}) du ${SecurityUtils.isoToDisplayDate(entry.date)}.",
            confirmLabel = "Supprimer",
            isDestructive = true,
            onConfirm = {
                onDeleteFinanceEntry(entry)
                entryPendingDelete = null
            },
            onDismiss = { entryPendingDelete = null }
        )
    }
}

@Composable
private fun FinanceMiniPill(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = Color.White.copy(alpha = 0.1f),
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
            Text(
                text = label,
                color = Color.White.copy(alpha = 0.72f),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                color = color,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FinanceRowCard(
    row: UnifiedFinanceRow,
    onEdit: (() -> Unit)?,
    onDelete: (() -> Unit)?
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = if (onEdit != null) 4.dp else 14.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = if (row.isIncome) StatusPaidBg else StatusUnpaidBg,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = if (row.isIncome) Icons.Outlined.ArrowDownward else Icons.Outlined.ArrowUpward,
                    contentDescription = null,
                    tint = if (row.isIncome) StatusPaid else StatusUnpaid,
                    modifier = Modifier.padding(9.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = row.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (row.isAuto) {
                        StatusPill(
                            text = "Auto",
                            containerColor = GoldPrimary.copy(alpha = 0.18f),
                            contentColor = GoldDeep
                        )
                    }
                }
                Text(
                    text = "${SecurityUtils.isoToDisplayDate(row.dateIso)} · ${row.subtitle}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = (if (row.isIncome) "+" else "−") + SecurityUtils.formatDh(row.amount),
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                color = if (row.isIncome) StatusPaid else StatusUnpaid,
                fontSize = 14.sp
            )
            if (onEdit != null && onDelete != null) {
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Modifier",
                        tint = GoldDeep,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Supprimer",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FinanceFormDialog(
    editingEntry: FinanceEntryEntity?,
    onSave: (FinanceDirection, String, Double, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var direction by remember(editingEntry) {
        mutableStateOf(
            editingEntry?.let { FinanceDirection.fromCode(it.direction) } ?: FinanceDirection.EXPENSE
        )
    }
    val typeOptions = if (direction == FinanceDirection.INCOME) {
        FinanceCategories.incomeTypes
    } else {
        FinanceCategories.expenseTypes
    }
    var category by remember(editingEntry, direction) {
        mutableStateOf(
            editingEntry?.takeIf { FinanceDirection.fromCode(it.direction) == direction }?.category
                ?: typeOptions.first()
        )
    }
    var amountText by remember(editingEntry) {
        mutableStateOf(editingEntry?.let {
            if (Math.abs(it.amount - Math.round(it.amount)) < 0.01) Math.round(it.amount).toString()
            else it.amount.toString()
        } ?: "")
    }
    var dateIso by remember(editingEntry) { mutableStateOf(editingEntry?.date ?: SecurityUtils.todayIso()) }
    var detail by remember(editingEntry) { mutableStateOf(editingEntry?.detail ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var catMenuExpanded by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editingEntry == null) "Nouvelle opération" else "Modifier l'opération") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    FinanceDirection.entries.forEachIndexed { idx, dir ->
                        SegmentedButton(
                            selected = direction == dir,
                            onClick = { direction = dir },
                            shape = SegmentedButtonDefaults.itemShape(idx, FinanceDirection.entries.size)
                        ) {
                            Text(dir.label)
                        }
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = catMenuExpanded,
                    onExpandedChange = { catMenuExpanded = !catMenuExpanded }
                ) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("Type") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catMenuExpanded) },
                        singleLine = true,
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = catMenuExpanded,
                        onDismissRequest = { catMenuExpanded = false }
                    ) {
                        typeOptions.forEach { opt ->
                            DropdownMenuItem(
                                text = { Text(opt) },
                                onClick = {
                                    category = opt
                                    catMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        errorMsg = null
                    },
                    label = { Text("Montant (DH) *") },
                    isError = errorMsg != null,
                    supportingText = errorMsg?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_finance_amount")
                )

                OutlinedTextField(
                    value = SecurityUtils.isoToDisplayDate(dateIso),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Date") },
                    trailingIcon = {
                        IconButton(onClick = { showDatePicker = true }) {
                            Icon(Icons.Outlined.CalendarMonth, contentDescription = "Choisir une date")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = detail,
                    onValueChange = { detail = it },
                    label = { Text("Détail / Description") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = SecurityUtils.parseAmount(amountText)
                    if (parsed == null || parsed <= 0.0) {
                        errorMsg = "Veuillez saisir un montant valide (> 0 DH)."
                    } else {
                        onSave(
                            direction,
                            SecurityUtils.sanitizeInput(category, 80),
                            parsed,
                            dateIso,
                            SecurityUtils.sanitizeInput(detail, 240)
                        )
                    }
                },
                modifier = Modifier.testTag("save_finance_button")
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )

    if (showDatePicker) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            dateIso = sdf.format(Date(millis))
                        }
                        showDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Annuler") }
            }
        ) {
            DatePicker(state = state)
        }
    }
}
