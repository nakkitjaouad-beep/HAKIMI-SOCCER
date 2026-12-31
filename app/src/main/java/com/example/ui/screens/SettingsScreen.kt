package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MergeType
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.BillingCalculator
import com.example.model.MergeReport
import com.example.model.SecurityUtils
import com.example.ui.components.ClubLogoImage
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.formatBackupLabel
import com.example.ui.state.HakimiUiState
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.StatusUnpaid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

@Composable
fun SettingsScreen(
    uiState: HakimiUiState,
    onSelectSeason: (String) -> Unit,
    onCreateSeason: (String, Double, Double, Double, Double, (Boolean) -> Unit) -> Unit,
    onUpdateSeasonSettings: (String, Double, Double, Double, Double) -> Unit,
    onSetCustomLogoPath: (String?) -> Unit,
    onGenerateJsonBackup: suspend () -> String,
    onBackupSaved: () -> Unit,
    onRestoreJson: (String) -> Unit,
    onMergeJson: (String) -> Unit,
    onDismissMergeReport: () -> Unit,
    onGenerateSeasonCsv: suspend () -> String,
    onCsvSaved: () -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val season = uiState.activeSeason

    var seasonLabel by remember(season?.id, season?.label) { mutableStateOf(season?.label ?: "") }
    var inscText by remember(season?.id, season?.inscriptionFee) {
        mutableStateOf(formatPlainAmount(season?.inscriptionFee ?: 300.0))
    }
    var assurText by remember(season?.id, season?.assuranceFee) {
        mutableStateOf(formatPlainAmount(season?.assuranceFee ?: 100.0))
    }
    var tenueText by remember(season?.id, season?.tenueFee) {
        mutableStateOf(formatPlainAmount(season?.tenueFee ?: 100.0))
    }
    var monthText by remember(season?.id, season?.monthlyFee) {
        mutableStateOf(formatPlainAmount(season?.monthlyFee ?: 100.0))
    }

    var showNewSeasonDialog by remember { mutableStateOf(false) }
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }

    // Zero-permission Android Photo Picker for custom association logo
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val savedPath = withContext(Dispatchers.IO) {
                    runCatching {
                        val destFile = File(context.filesDir, "custom_club_logo.jpg")
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            FileOutputStream(destFile).use { output ->
                                input.copyTo(output)
                            }
                        }
                        destFile.absolutePath
                    }.getOrNull()
                }
                if (savedPath != null) {
                    onSetCustomLogoPath(savedPath)
                } else {
                    onError("Impossible de charger l'image sélectionnée.")
                }
            }
        }
    }

    // SAF JSON Backup saver
    val saveJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = onGenerateJsonBackup()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        }
                    }
                    onBackupSaved()
                }.onFailure {
                    onError("Échec de l'enregistrement JSON : ${it.message}")
                }
            }
        }
    }

    // SAF JSON Restore picker
    val restoreJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val text = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                            ?: throw IllegalArgumentException("Fichier illisible")
                    }
                    pendingRestoreJson = text
                }.onFailure {
                    onError("Impossible de lire le fichier JSON.")
                }
            }
        }
    }

    // SAF JSON Merge picker
    val mergeJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val text = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                            ?: throw IllegalArgumentException("Fichier illisible")
                    }
                    onMergeJson(text)
                }.onFailure {
                    onError("Impossible de lire le fichier JSON à fusionner.")
                }
            }
        }
    }

    // SAF CSV Excel export saver
    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val csv = onGenerateSeasonCsv()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(csv.toByteArray(Charsets.UTF_8))
                        }
                    }
                    onCsvSaved()
                }.onFailure {
                    onError("Échec de l'export CSV : ${it.message}")
                }
            }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Club Logo Card
            item {
                SettingsSectionCard(title = "Image de l'association") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            border = BorderStroke(2.dp, GoldPrimary),
                            color = NavyDeep
                        ) {
                            ClubLogoImage(
                                customLogoPath = uiState.customLogoPath,
                                size = 68.dp
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pick_logo_button")
                            ) {
                                Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Choisir une image")
                            }
                            if (!uiState.customLogoPath.isNullOrBlank()) {
                                OutlinedButton(
                                    onClick = { onSetCustomLogoPath(null) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Blason par défaut")
                                }
                            }
                        }
                    }
                }
            }

            // 2. Season Selector & Tariffs
            item {
                SettingsSectionCard(title = "Saisons & tarifs (DH)") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Saison active : ${season?.label ?: "—"}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        TextButton(
                            onClick = { showNewSeasonDialog = true },
                            modifier = Modifier.testTag("new_season_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Nouvelle saison")
                        }
                    }

                    if (uiState.seasons.size > 1) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            uiState.seasons.forEach { s ->
                                val isActive = s.id == season?.id
                                Surface(
                                    onClick = { onSelectSeason(s.id) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isActive) NavyDeep else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    border = BorderStroke(1.dp, if (isActive) GoldPrimary else MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Saison ${s.label}",
                                            color = if (isActive) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (isActive) {
                                            Text(
                                                text = "Active",
                                                color = GoldPrimary,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = seasonLabel,
                        onValueChange = { seasonLabel = it },
                        label = { Text("Nom de la saison (ex : 2026/2027)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = inscText,
                            onValueChange = { inscText = it },
                            label = { Text("Inscription (DH)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = assurText,
                            onValueChange = { assurText = it },
                            label = { Text("Assurance (DH)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = tenueText,
                            onValueChange = { tenueText = it },
                            label = { Text("Tenue (DH)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = monthText,
                            onValueChange = { monthText = it },
                            label = { Text("Cotisation / mois") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            onUpdateSeasonSettings(
                                seasonLabel,
                                SecurityUtils.parseAmount(inscText) ?: 300.0,
                                SecurityUtils.parseAmount(assurText) ?: 100.0,
                                SecurityUtils.parseAmount(tenueText) ?: 100.0,
                                SecurityUtils.parseAmount(monthText) ?: 100.0
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_season_settings_button")
                    ) {
                        Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Enregistrer les tarifs")
                    }
                }
            }

            // 3. Backup, Restore, Merge JSON & CSV Export
            item {
                SettingsSectionCard(title = "Sauvegarde & transfert hors ligne") {
                    Text(
                        text = formatBackupLabel(uiState.lastBackupMillis),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = {
                            val fileName = "hakimi_soccer_sauvegarde_${SecurityUtils.todayIso()}.json"
                            saveJsonLauncher.launch(fileName)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("backup_json_button")
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sauvegarder en JSON")
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = {
                            mergeJsonLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("merge_json_button")
                    ) {
                        Icon(Icons.Outlined.MergeType, contentDescription = null, modifier = Modifier.size(18.dp), tint = GoldDeep)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Fusionner avec un JSON (autre téléphone)")
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = {
                            restoreJsonLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusUnpaid),
                        border = BorderStroke(1.dp, StatusUnpaid.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("restore_json_button")
                    ) {
                        Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Restaurer JSON (remplace tout)")
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = {
                            val slug = (season?.label ?: "saison").replace('/', '-')
                            saveCsvLauncher.launch("hakimi_soccer_${slug}_${SecurityUtils.todayIso()}.csv")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_csv_button")
                    ) {
                        Icon(Icons.Outlined.TableChart, contentDescription = null, modifier = Modifier.size(18.dp), tint = NavyDeep)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Export CSV compatible Excel")
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "La fusion évite les doublons, respecte les suppressions, renumérote les matricules identiques et signale les doubles paiements.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 4. App offline info footer
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                ) {
                    Text(
                        text = "Application 100 % hors ligne, gratuite et sans serveur. Toutes vos données restent exclusivement sur ce téléphone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showNewSeasonDialog) {
        NewSeasonDialog(
            suggestedLabel = nextSeasonSuggestion(season?.startYear),
            onCreate = { label, insc, assur, tenue, month ->
                onCreateSeason(label, insc, assur, tenue, month) { ok ->
                    if (ok) showNewSeasonDialog = false
                }
            },
            onDismiss = { showNewSeasonDialog = false }
        )
    }

    pendingRestoreJson?.let { json ->
        ConfirmActionDialog(
            title = "Remplacer toutes les données ?",
            message = "La restauration va remplacer toutes les saisons, fiches adhérents, paiements et finances actuellement enregistrés sur ce téléphone.",
            confirmLabel = "Remplacer tout",
            isDestructive = true,
            onConfirm = {
                onRestoreJson(json)
                pendingRestoreJson = null
            },
            onDismiss = { pendingRestoreJson = null }
        )
    }

    uiState.mergeReportDialog?.let { report ->
        MergeReportDialog(
            report = report,
            onDismiss = onDismissMergeReport
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun NewSeasonDialog(
    suggestedLabel: String,
    onCreate: (String, Double, Double, Double, Double) -> Unit,
    onDismiss: () -> Unit
) {
    var label by remember { mutableStateOf(suggestedLabel) }
    var insc by remember { mutableStateOf("300") }
    var assur by remember { mutableStateOf("100") }
    var tenue by remember { mutableStateOf("100") }
    var month by remember { mutableStateOf("100") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Créer une nouvelle saison") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Chaque saison possède ses propres adhérents, paiements et finances.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Saison (ex : 2027/2028)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = insc,
                        onValueChange = { insc = it },
                        label = { Text("Inscription") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = assur,
                        onValueChange = { assur = it },
                        label = { Text("Assurance") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = tenue,
                        onValueChange = { tenue = it },
                        label = { Text("Tenue") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = month,
                        onValueChange = { month = it },
                        label = { Text("Mois") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreate(
                        label,
                        SecurityUtils.parseAmount(insc) ?: 300.0,
                        SecurityUtils.parseAmount(assur) ?: 100.0,
                        SecurityUtils.parseAmount(tenue) ?: 100.0,
                        SecurityUtils.parseAmount(month) ?: 100.0
                    )
                }
            ) { Text("Créer") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}

@Composable
private fun MergeReportDialog(
    report: MergeReport,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rapport de fusion JSON") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Saisons ajoutées : ${report.addedSeasons} · fusionnées : ${report.mergedSeasons}")
                Text("Adhérents ajoutés : ${report.addedMembers} · mis à jour : ${report.updatedMembers}")
                Text("Doublons évités : ${report.deduplicatedMembers} · suppressions respectées : ${report.skippedDeletedMembers}")
                Text("Paiements ajoutés : ${report.addedPayments} · mis à jour : ${report.updatedPayments} · ignorés (supprimés) : ${report.skippedDeletedPayments}")
                Text("Finances ajoutées : ${report.addedFinances} · mises à jour : ${report.updatedFinances}")

                if (report.renumberedMatricules.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Matricules renumérotés (${report.renumberedMatricules.size}) :",
                        fontWeight = FontWeight.Bold,
                        color = GoldDeep
                    )
                    report.renumberedMatricules.forEach { line ->
                        Text("• $line", style = MaterialTheme.typography.bodySmall)
                    }
                }

                if (report.duplicatePaymentWarnings.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = StatusUnpaid.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, StatusUnpaid.copy(alpha = 0.4f))
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Outlined.WarningAmber,
                                    contentDescription = null,
                                    tint = StatusUnpaid,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Doubles paiements détectés (${report.duplicatePaymentWarnings.size})",
                                    fontWeight = FontWeight.Bold,
                                    color = StatusUnpaid,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            report.duplicatePaymentWarnings.forEach { warn ->
                                Text("• $warn", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("OK") }
        }
    )
}

private fun formatPlainAmount(value: Double): String {
    val rounded = Math.round(value * 100.0) / 100.0
    return if (Math.abs(rounded - Math.round(rounded)) < 0.001) {
        Math.round(rounded).toString()
    } else {
        rounded.toString()
    }
}

private fun nextSeasonSuggestion(currentStartYear: Int?): String {
    val start = (currentStartYear ?: BillingCalculator.currentSeasonStartYear()) + 1
    return "$start/${start + 1}"
}
