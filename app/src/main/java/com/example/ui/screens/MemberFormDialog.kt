package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.MemberEntity
import com.example.domain.BillingCalculator
import com.example.model.AgeCategory
import com.example.model.SecurityUtils
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyDeep
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberFormDialog(
    editingMember: MemberEntity?,
    nextMatriculePreview: String,
    seasonStartYear: Int = BillingCalculator.currentSeasonStartYear(),
    onSave: (
        fullName: String,
        birthDateIso: String,
        category: String,
        parentName: String,
        phone: String,
        insured: Boolean,
        schoolCertificate: Boolean,
        exempt: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var fullName by remember(editingMember) { mutableStateOf(editingMember?.fullName ?: "") }
    var birthDateText by remember(editingMember) {
        mutableStateOf(
            editingMember?.birthDate?.takeIf { it.isNotBlank() }?.let {
                SecurityUtils.isoToDisplayDate(it)
            } ?: ""
        )
    }
    var category by remember(editingMember) { mutableStateOf(editingMember?.category ?: AgeCategory.U10.label) }
    var parentName by remember(editingMember) { mutableStateOf(editingMember?.parentName ?: "") }
    var phone by remember(editingMember) { mutableStateOf(editingMember?.phone ?: "") }
    var insured by remember(editingMember) { mutableStateOf(editingMember?.insured ?: false) }
    var schoolCert by remember(editingMember) { mutableStateOf(editingMember?.schoolCertificate ?: false) }
    var exempt by remember(editingMember) { mutableStateOf(editingMember?.exempt ?: false) }
    var nameError by remember { mutableStateOf<String?>(null) }

    var catExpanded by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(if (editingMember == null) "Nouvel adhérent" else "Modifier l'adhérent")
                Surface(
                    color = NavyDeep,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = editingMember?.matricule ?: nextMatriculePreview,
                        color = GoldPrimary,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = {
                        fullName = it
                        nameError = null
                    },
                    label = { Text("Nom complet *") },
                    isError = nameError != null,
                    supportingText = nameError?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_member_name")
                )

                OutlinedTextField(
                    value = birthDateText,
                    onValueChange = { input ->
                        birthDateText = input
                        BillingCalculator.suggestCategoryFromBirthDate(input, seasonStartYear)?.let { suggested ->
                            category = suggested
                        }
                    },
                    label = { Text("Date de naissance (JJ/MM/AAAA ou AAAA)") },
                    placeholder = { Text("Ex : 15/03/2017 ou 2017") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    trailingIcon = {
                        IconButton(onClick = { showDatePicker = true }) {
                            Icon(Icons.Outlined.CalendarMonth, contentDescription = "Choisir une date")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_member_birthdate")
                )

                ExposedDropdownMenuBox(
                    expanded = catExpanded,
                    onExpandedChange = { catExpanded = !catExpanded }
                ) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Catégorie d'âge (auto)") },
                        supportingText = { Text("Calculée automatiquement depuis l'année de naissance") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = catExpanded,
                        onDismissRequest = { catExpanded = false }
                    ) {
                        AgeCategory.entries.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat.label) },
                                onClick = {
                                    category = cat.label
                                    catExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = parentName,
                    onValueChange = { parentName = it },
                    label = { Text("Nom du parent / tuteur") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_member_parent")
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Téléphone") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_member_phone")
                )

                Spacer(modifier = Modifier.height(2.dp))
                FormSwitchRow("Assuré", insured) { insured = it }
                FormSwitchRow("Certificat scolaire reçu", schoolCert) { schoolCert = it }
                FormSwitchRow("Exonéré (impayés = 0 DH)", exempt) { exempt = it }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = SecurityUtils.sanitizeInput(fullName)
                    if (clean.isBlank()) {
                        nameError = "Veuillez saisir le nom complet."
                    } else {
                        onSave(
                            clean,
                            BillingCalculator.normalizeBirthDateForStorage(birthDateText),
                            category,
                            SecurityUtils.sanitizeInput(parentName),
                            SecurityUtils.sanitizeInput(phone, 40),
                            insured,
                            schoolCert,
                            exempt
                        )
                    }
                },
                modifier = Modifier.testTag("save_member_button")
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
        val pickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            val iso = sdf.format(Date(millis))
                            birthDateText = SecurityUtils.isoToDisplayDate(iso)
                            BillingCalculator.suggestCategoryFromBirthDate(iso, seasonStartYear)?.let { suggested ->
                                category = suggested
                            }
                        }
                        showDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Annuler") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun FormSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
