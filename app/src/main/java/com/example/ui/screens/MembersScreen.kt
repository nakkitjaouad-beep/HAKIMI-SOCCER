package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MemberEntity
import com.example.model.AgeCategory
import com.example.model.FeeKey
import com.example.model.InsuranceFilter
import com.example.model.MemberBillingSummary
import com.example.model.SecurityUtils
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.state.HakimiUiState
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

@Composable
fun MembersScreen(
    uiState: HakimiUiState,
    onOpenMember: (MemberEntity) -> Unit,
    onAddMemberClick: () -> Unit,
    onEditMemberClick: (MemberEntity) -> Unit,
    onDeleteMember: (MemberEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var insuranceFilter by remember { mutableStateOf(InsuranceFilter.ALL) }
    var unpaidFeeFilter by remember { mutableStateOf<FeeKey?>(null) }

    var catMenuExpanded by remember { mutableStateOf(false) }
    var insMenuExpanded by remember { mutableStateOf(false) }
    var feeMenuExpanded by remember { mutableStateOf(false) }
    var memberPendingDelete by remember { mutableStateOf<MemberEntity?>(null) }

    val filteredMembers = remember(
        uiState.members,
        uiState.summaries,
        searchQuery,
        selectedCategory,
        insuranceFilter,
        unpaidFeeFilter
    ) {
        uiState.members.filter { member ->
            val matchesQuery = SecurityUtils.matchesMemberQuery(
                searchQuery,
                member.fullName,
                member.matricule
            )
            val matchesCat = selectedCategory == null ||
                member.category.equals(selectedCategory, ignoreCase = true)
            val matchesIns = when (insuranceFilter) {
                InsuranceFilter.ALL -> true
                InsuranceFilter.INSURED -> member.insured
                InsuranceFilter.UNINSURED -> !member.insured
            }
            val matchesUnpaid = unpaidFeeFilter == null || run {
                if (member.exempt) false
                else {
                    val breakdown = uiState.summaries[member.id]?.feeBreakdowns
                        ?.firstOrNull { it.feeKey == unpaidFeeFilter }
                    (breakdown?.remaining ?: 0.0) > 0.009
                }
            }
            matchesQuery && matchesCat && matchesIns && matchesUnpaid
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddMemberClick,
                containerColor = GoldPrimary,
                contentColor = NavyDeep,
                modifier = Modifier.testTag("fab_add_member")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Ajouter un adhérent")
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
                // Search field
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Nom (sans accents) ou matricule (HS0001 / 1)") },
                        leadingIcon = {
                            Icon(Icons.Outlined.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Effacer la recherche")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("members_search_input")
                    )
                }

                // Filter chip row
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Unpaid fee / month filter
                        Box {
                            FilterChip(
                                selected = unpaidFeeFilter != null,
                                onClick = { feeMenuExpanded = true },
                                label = {
                                    Text(
                                        unpaidFeeFilter?.let { "Non payé : ${it.shortLabel}" }
                                            ?: "Mois / Frais non payé"
                                    )
                                },
                                trailingIcon = {
                                    Icon(
                                        Icons.Outlined.ExpandMore,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("filter_unpaid_fee")
                            )
                            DropdownMenu(
                                expanded = feeMenuExpanded,
                                onDismissRequest = { feeMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Tous (sans filtre)") },
                                    onClick = {
                                        unpaidFeeFilter = null
                                        feeMenuExpanded = false
                                    }
                                )
                                FeeKey.entries.sortedBy { it.seasonOrder }.forEach { fk ->
                                    DropdownMenuItem(
                                        text = { Text(fk.label) },
                                        onClick = {
                                            unpaidFeeFilter = fk
                                            feeMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        // Category filter
                        Box {
                            FilterChip(
                                selected = selectedCategory != null,
                                onClick = { catMenuExpanded = true },
                                label = { Text(selectedCategory ?: "Catégorie") },
                                trailingIcon = {
                                    Icon(
                                        Icons.Outlined.ExpandMore,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("filter_category")
                            )
                            DropdownMenu(
                                expanded = catMenuExpanded,
                                onDismissRequest = { catMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Toutes catégories") },
                                    onClick = {
                                        selectedCategory = null
                                        catMenuExpanded = false
                                    }
                                )
                                AgeCategory.entries.forEach { cat ->
                                    DropdownMenuItem(
                                        text = { Text(cat.label) },
                                        onClick = {
                                            selectedCategory = cat.label
                                            catMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        // Insurance filter
                        Box {
                            FilterChip(
                                selected = insuranceFilter != InsuranceFilter.ALL,
                                onClick = { insMenuExpanded = true },
                                label = { Text("Assurance : ${insuranceFilter.label}") },
                                trailingIcon = {
                                    Icon(
                                        Icons.Outlined.ExpandMore,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("filter_insurance")
                            )
                            DropdownMenu(
                                expanded = insMenuExpanded,
                                onDismissRequest = { insMenuExpanded = false }
                            ) {
                                InsuranceFilter.entries.forEach { opt ->
                                    DropdownMenuItem(
                                        text = { Text(opt.label) },
                                        onClick = {
                                            insuranceFilter = opt
                                            insMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Result summary strip
                item {
                    val feeFilterRemainingTotal = if (unpaidFeeFilter != null) {
                        filteredMembers.sumOf { m ->
                            uiState.summaries[m.id]?.feeBreakdowns
                                ?.firstOrNull { it.feeKey == unpaidFeeFilter }?.remaining ?: 0.0
                        }
                    } else null

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${filteredMembers.size} adhérent(s) affiché(s)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (feeFilterRemainingTotal != null) {
                            Text(
                                text = "Reste (${unpaidFeeFilter?.shortLabel}) : ${SecurityUtils.formatDh(feeFilterRemainingTotal)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = StatusUnpaid,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (filteredMembers.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.Groups,
                            title = if (uiState.members.isEmpty()) "Aucun adhérent" else "Aucun résultat",
                            subtitle = if (uiState.members.isEmpty()) {
                                "Appuyez sur le bouton + pour inscrire le premier joueur de la saison."
                            } else {
                                "Essayez de modifier vos filtres ou votre recherche."
                            },
                            actionLabel = if (uiState.members.isEmpty()) "Ajouter un adhérent" else null,
                            onAction = if (uiState.members.isEmpty()) onAddMemberClick else null
                        )
                    }
                } else {
                    items(filteredMembers, key = { it.id }) { member ->
                        val summary = uiState.summaries[member.id]
                        MemberListCard(
                            member = member,
                            summary = summary,
                            activeFeeFilter = unpaidFeeFilter,
                            onClick = { onOpenMember(member) },
                            onEdit = { onEditMemberClick(member) },
                            onDelete = { memberPendingDelete = member }
                        )
                    }
                }
            }
        }
    }

    memberPendingDelete?.let { target ->
        ConfirmActionDialog(
            title = "Supprimer ${target.fullName} ?",
            message = "Cette action supprimera définitivement la fiche ${target.matricule} ainsi que tous ses paiements enregistrés.",
            confirmLabel = "Supprimer",
            isDestructive = true,
            onConfirm = {
                onDeleteMember(target)
                memberPendingDelete = null
            },
            onDismiss = { memberPendingDelete = null }
        )
    }
}

@Composable
private fun MemberListCard(
    member: MemberEntity,
    summary: MemberBillingSummary?,
    activeFeeFilter: FeeKey?,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val feeRemaining = activeFeeFilter?.let { fk ->
        summary?.feeBreakdowns?.firstOrNull { it.feeKey == fk }?.remaining ?: 0.0
    }
    val overdue = summary?.overdueTotal ?: 0.0

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("member_card_${member.matricule.lowercase()}")
            .clip(MaterialTheme.shapes.large)
            .clickable { onClick() },
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = NavyDeep,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = member.matricule,
                        color = GoldPrimary,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = member.fullName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(member.category)
                            if (member.parentName.isNotBlank()) append(" · ${member.parentName}")
                            if (member.phone.isNotBlank()) append(" · ${member.phone}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Modifier ${member.fullName}",
                        tint = GoldDeep,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Supprimer ${member.fullName}",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        text = if (member.insured) "Assuré" else "Non assuré",
                        containerColor = if (member.insured) StatusPaidBg else StatusUnpaidBg,
                        contentColor = if (member.insured) StatusPaid else StatusUnpaid
                    )
                    if (member.schoolCertificate) {
                        StatusPill(
                            text = "Certif. OK",
                            containerColor = GoldPrimary.copy(alpha = 0.16f),
                            contentColor = GoldDeep
                        )
                    }
                    if (member.exempt) {
                        StatusPill(
                            text = "Exonéré",
                            containerColor = StatusExemptBg,
                            contentColor = StatusExempt
                        )
                    }
                }

                when {
                    activeFeeFilter != null && feeRemaining != null -> {
                        Text(
                            text = "Reste : ${SecurityUtils.formatDh(feeRemaining)}",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = StatusUnpaid,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    member.exempt -> {
                        Text(
                            text = "0 DH dû",
                            style = MaterialTheme.typography.labelMedium,
                            color = StatusExempt,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    overdue > 0.009 -> {
                        Text(
                            text = "Échu : ${SecurityUtils.formatDh(overdue)}",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = StatusUnpaid,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    else -> {
                        Text(
                            text = "À jour",
                            style = MaterialTheme.typography.labelMedium,
                            color = StatusPaid,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
