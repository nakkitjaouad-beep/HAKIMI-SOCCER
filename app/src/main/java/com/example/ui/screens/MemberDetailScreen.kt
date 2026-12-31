package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MemberEntity
import com.example.data.PaymentEntity
import com.example.data.SeasonEntity
import com.example.domain.MemberPdfPrinter
import com.example.model.FeeItemBreakdown
import com.example.model.FeeKey
import com.example.model.MemberBillingSummary
import com.example.model.PaymentStatus
import com.example.model.SecurityUtils
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.PaymentStatusBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.StatusExempt
import com.example.ui.theme.StatusExemptBg
import com.example.ui.theme.StatusPaid
import com.example.ui.theme.StatusPaidBg
import com.example.ui.theme.StatusUnpaid
import com.example.ui.theme.StatusUnpaidBg
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun MemberDetailScreen(
    member: MemberEntity,
    season: SeasonEntity,
    summary: MemberBillingSummary,
    memberPayments: List<PaymentEntity>,
    customLogoPath: String?,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDeleteMember: () -> Unit,
    onAddPayment: (FeeKey, Double, String, String, () -> Unit, (String) -> Unit) -> Unit,
    onDeletePayment: (PaymentEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var showPaymentDialogForFee by remember { mutableStateOf<FeeKey?>(null) }
    var showDeleteMemberDialog by remember { mutableStateOf(false) }
    var paymentPendingDelete by remember { mutableStateOf<PaymentEntity?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top inline action bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                    Text(
                        text = "Fiche adhérent",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            MemberPdfPrinter.printMemberSheet(
                                context = context,
                                member = member,
                                season = season,
                                summary = summary,
                                payments = memberPayments,
                                customLogoPath = customLogoPath
                            )
                        },
                        modifier = Modifier.testTag("detail_print_button")
                    ) {
                        Icon(Icons.Outlined.Print, contentDescription = "Imprimer la fiche", tint = NavyDeep)
                    }
                    IconButton(onClick = onEdit, modifier = Modifier.testTag("detail_edit_button")) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Modifier", tint = GoldDeep)
                    }
                    IconButton(
                        onClick = { showDeleteMemberDialog = true },
                        modifier = Modifier.testTag("detail_delete_button")
                    ) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = "Supprimer",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // Member header card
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = GoldPrimary,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = member.matricule,
                                    color = NavyDeep,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = member.category,
                                color = GoldPrimary,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = member.fullName,
                            color = androidx.compose.ui.graphics.Color.White,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        val infoLine = buildList {
                            if (member.birthDate.isNotBlank()) add("Né(e) le ${SecurityUtils.isoToDisplayDate(member.birthDate)}")
                            if (member.parentName.isNotBlank()) add("Parent : ${member.parentName}")
                        }.joinToString(" · ")
                        if (infoLine.isNotBlank()) {
                            Text(
                                text = infoLine,
                                color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.8f),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        if (member.phone.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable {
                                        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${member.phone}"))
                                        runCatching { context.startActivity(intent) }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Call,
                                        contentDescription = "Appeler",
                                        tint = GoldPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = member.phone,
                                        color = androidx.compose.ui.graphics.Color.White,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill(
                                text = if (member.insured) "Assuré" else "Non assuré",
                                containerColor = if (member.insured) StatusPaidBg else StatusUnpaidBg,
                                contentColor = if (member.insured) StatusPaid else StatusUnpaid
                            )
                            StatusPill(
                                text = if (member.schoolCertificate) "Certificat reçu" else "Sans certificat",
                                containerColor = if (member.schoolCertificate) GoldPrimary.copy(alpha = 0.25f) else StatusExemptBg,
                                contentColor = if (member.schoolCertificate) GoldPrimary else StatusExempt
                            )
                            if (member.exempt) {
                                StatusPill(
                                    text = "Exonéré",
                                    containerColor = StatusExemptBg,
                                    contentColor = StatusExempt
                                )
                            }
                        }
                    }
                }
            }

            // KPI Strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DetailKpiBox(
                        label = "Total payé",
                        value = SecurityUtils.formatDh(summary.totalPaid),
                        valueColor = StatusPaid,
                        modifier = Modifier.weight(1f)
                    )
                    DetailKpiBox(
                        label = "Impayés échus",
                        value = SecurityUtils.formatDh(summary.overdueTotal),
                        valueColor = if (summary.overdueTotal > 0.009) StatusUnpaid else StatusPaid,
                        modifier = Modifier.weight(1f)
                    )
                    DetailKpiBox(
                        label = "Reste annuel",
                        value = SecurityUtils.formatDh(summary.annualRemainingTotal),
                        valueColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Primary add payment CTA
            if (!member.exempt) {
                item {
                    val firstUnpaid = summary.feeBreakdowns.firstOrNull { it.remaining > 0.009 }?.feeKey
                        ?: FeeKey.SEPT
                    Button(
                        onClick = { showPaymentDialogForFee = firstUnpaid },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("add_payment_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Enregistrer un paiement")
                    }
                }
            }

            // Fee breakdowns
            item {
                Text(
                    text = "État par rubrique (Saison ${season.label})",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            items(summary.feeBreakdowns, key = { it.feeKey.code }) { breakdown ->
                FeeBreakdownRowCard(
                    breakdown = breakdown,
                    canPay = !member.exempt && breakdown.remaining > 0.009,
                    onQuickPay = { showPaymentDialogForFee = breakdown.feeKey }
                )
            }

            // Payment history
            item {
                Text(
                    text = "Historique des paiements (${memberPayments.size})",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            if (memberPayments.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = "Aucun paiement enregistré pour cette saison.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                items(memberPayments.sortedByDescending { it.date }, key = { it.id }) { payment ->
                    val feeLabel = FeeKey.fromCode(payment.feeKey)?.label ?: payment.feeKey
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "$feeLabel · ${SecurityUtils.formatDh(payment.amount)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = StatusPaid
                                )
                                Text(
                                    text = buildString {
                                        append(SecurityUtils.isoToDisplayDate(payment.date))
                                        if (payment.note.isNotBlank()) append(" · ${payment.note}")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { paymentPendingDelete = payment }) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Supprimer ce paiement",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    showPaymentDialogForFee?.let { initialFee ->
        AddPaymentDialog(
            initialFeeKey = initialFee,
            summary = summary,
            onSubmit = { feeKey, amount, dateIso, note, onError ->
                onAddPayment(
                    feeKey,
                    amount,
                    dateIso,
                    note,
                    { showPaymentDialogForFee = null },
                    onError
                )
            },
            onDismiss = { showPaymentDialogForFee = null }
        )
    }

    if (showDeleteMemberDialog) {
        ConfirmActionDialog(
            title = "Supprimer ${member.fullName} ?",
            message = "Cette action supprimera la fiche ${member.matricule} ainsi que tous ses paiements enregistrés.",
            confirmLabel = "Supprimer",
            isDestructive = true,
            onConfirm = {
                showDeleteMemberDialog = false
                onDeleteMember()
            },
            onDismiss = { showDeleteMemberDialog = false }
        )
    }

    paymentPendingDelete?.let { p ->
        val label = FeeKey.fromCode(p.feeKey)?.label ?: p.feeKey
        ConfirmActionDialog(
            title = "Supprimer ce paiement ?",
            message = "Paiement $label de ${SecurityUtils.formatDh(p.amount)} du ${SecurityUtils.isoToDisplayDate(p.date)}.",
            confirmLabel = "Supprimer",
            isDestructive = true,
            onConfirm = {
                onDeletePayment(p)
                paymentPendingDelete = null
            },
            onDismiss = { paymentPendingDelete = null }
        )
    }
}

@Composable
private fun DetailKpiBox(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FeeBreakdownRowCard(
    breakdown: FeeItemBreakdown,
    canPay: Boolean,
    onQuickPay: () -> Unit
) {
    val progress = if (breakdown.expected > 0.0) {
        (breakdown.paid / breakdown.expected).toFloat().coerceIn(0f, 1f)
    } else 1f

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (canPay) Modifier.clip(MaterialTheme.shapes.medium).clickable { onQuickPay() }
                else Modifier
            ),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = breakdown.feeKey.label,
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (breakdown.isDueNow && breakdown.status != PaymentStatus.PAID && breakdown.status != PaymentStatus.EXEMPT) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "· Échu",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusUnpaid,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = if (breakdown.status == PaymentStatus.EXEMPT) {
                            "Exonéré"
                        } else {
                            "Payé : ${SecurityUtils.formatDh(breakdown.paid)} / ${SecurityUtils.formatDh(breakdown.expected)}" +
                                if (breakdown.remaining > 0.009) " · Reste : ${SecurityUtils.formatDh(breakdown.remaining)}" else ""
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                PaymentStatusBadge(status = breakdown.status)
            }
            if (breakdown.status != PaymentStatus.EXEMPT) {
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = when (breakdown.status) {
                        PaymentStatus.PAID -> StatusPaid
                        PaymentStatus.PARTIAL -> GoldPrimary
                        else -> MaterialTheme.colorScheme.outlineVariant
                    },
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddPaymentDialog(
    initialFeeKey: FeeKey,
    summary: MemberBillingSummary,
    onSubmit: (FeeKey, Double, String, String, (String) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val payableItems = summary.feeBreakdowns.filter { it.remaining > 0.009 }
    var selectedFeeKey by remember {
        mutableStateOf(
            if (payableItems.any { it.feeKey == initialFeeKey }) initialFeeKey
            else payableItems.firstOrNull()?.feeKey ?: initialFeeKey
        )
    }
    val currentBreakdown = summary.feeBreakdowns.firstOrNull { it.feeKey == selectedFeeKey }
    val remaining = currentBreakdown?.remaining ?: 0.0

    var amountText by remember(selectedFeeKey) {
        mutableStateOf(
            if (remaining > 0.0) {
                if (Math.abs(remaining - Math.round(remaining)) < 0.01) Math.round(remaining).toString()
                else remaining.toString()
            } else ""
        )
    }
    var dateIso by remember { mutableStateOf(SecurityUtils.todayIso()) }
    var note by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var menuExpanded by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nouveau paiement") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExposedDropdownMenuBox(
                    expanded = menuExpanded,
                    onExpandedChange = { menuExpanded = !menuExpanded }
                ) {
                    OutlinedTextField(
                        value = "${selectedFeeKey.label} (reste ${SecurityUtils.formatDh(remaining)})",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Rubrique") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = menuExpanded) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        payableItems.forEach { item ->
                            DropdownMenuItem(
                                text = {
                                    Text("${item.feeKey.label} — Reste ${SecurityUtils.formatDh(item.remaining)}")
                                },
                                onClick = {
                                    selectedFeeKey = item.feeKey
                                    errorMsg = null
                                    menuExpanded = false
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
                    label = { Text("Montant (DH) — max ${SecurityUtils.formatDh(remaining)}") },
                    isError = errorMsg != null,
                    supportingText = errorMsg?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_payment_amount")
                )

                OutlinedTextField(
                    value = SecurityUtils.isoToDisplayDate(dateIso),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Date du paiement") },
                    trailingIcon = {
                        IconButton(onClick = { showDatePicker = true }) {
                            Icon(Icons.Outlined.CalendarMonth, contentDescription = "Choisir une date")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note / Référence (optionnel)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = SecurityUtils.parseAmount(amountText)
                    when {
                        payableItems.isEmpty() -> errorMsg = "Tous les frais sont déjà réglés."
                        parsed == null || parsed <= 0.0 -> errorMsg = "Veuillez saisir un montant valide (> 0 DH)."
                        parsed > remaining + 0.009 -> {
                            errorMsg = "Refusé : ${SecurityUtils.formatDh(parsed)} dépasse le reste dû (${SecurityUtils.formatDh(remaining)})."
                        }
                        else -> onSubmit(
                            selectedFeeKey,
                            parsed,
                            dateIso,
                            SecurityUtils.sanitizeInput(note),
                            { err -> errorMsg = err }
                        )
                    }
                },
                modifier = Modifier.testTag("confirm_payment_button")
            ) {
                Text("Valider")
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
