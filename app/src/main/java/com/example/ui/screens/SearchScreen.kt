package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.example.model.FeeKey
import com.example.model.MemberBillingSummary
import com.example.model.PaymentStatus
import com.example.model.SecurityUtils
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.state.HakimiUiState
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.StatusExempt
import com.example.ui.theme.StatusExemptBg
import com.example.ui.theme.StatusExemptBgDark
import com.example.ui.theme.StatusPaid
import com.example.ui.theme.StatusPaidBg
import com.example.ui.theme.StatusPaidBgDark
import com.example.ui.theme.StatusPartial
import com.example.ui.theme.StatusPartialBg
import com.example.ui.theme.StatusPartialBgDark
import com.example.ui.theme.StatusUnpaid
import com.example.ui.theme.StatusUnpaidBg
import com.example.ui.theme.StatusUnpaidBgDark

@Composable
fun SearchScreen(
    uiState: HakimiUiState,
    onOpenMember: (MemberEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }

    val matches = remember(uiState.members, query) {
        if (query.isBlank()) uiState.members
        else uiState.members.filter { m ->
            SecurityUtils.matchesMemberQuery(query, m.fullName, m.matricule)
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Recherche rapide",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "Par nom (sans tenir compte des accents) ou matricule (HS0001 ou 1)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Ex : Ahmed, El Mehdi, HS0001, 1...") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Effacer")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dedicated_search_input")
                    )
                }
            }

            if (matches.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.PersonSearch,
                        title = if (uiState.members.isEmpty()) "Base vide" else "Aucun adhérent trouvé",
                        subtitle = if (uiState.members.isEmpty()) {
                            "Ajoutez des adhérents pour consulter instantanément leur état de cotisations."
                        } else {
                            "Aucun nom ni matricule ne correspond à « $query »."
                        }
                    )
                }
            } else {
                items(matches, key = { it.id }) { member ->
                    val summary = uiState.summaries[member.id]
                    SearchDetailCard(
                        member = member,
                        summary = summary,
                        onClick = { onOpenMember(member) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchDetailCard(
    member: MemberEntity,
    summary: MemberBillingSummary?,
    onClick: () -> Unit
) {
    val dark = isSystemInDarkTheme()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable { onClick() },
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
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
                        text = buildList {
                            add(member.category)
                            if (member.birthDate.isNotBlank()) add(SecurityUtils.isoToDisplayDate(member.birthDate))
                            if (member.phone.isNotBlank()) add(member.phone)
                        }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val overdue = summary?.overdueTotal ?: 0.0
                Text(
                    text = if (member.exempt) "Exonéré"
                    else if (overdue > 0.009) SecurityUtils.formatDh(overdue)
                    else "À jour",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (member.exempt) StatusExempt
                    else if (overdue > 0.009) StatusUnpaid
                    else StatusPaid
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill(
                    text = if (member.insured) "Assuré" else "Non assuré",
                    containerColor = if (member.insured) StatusPaidBg else StatusUnpaidBg,
                    contentColor = if (member.insured) StatusPaid else StatusUnpaid
                )
                StatusPill(
                    text = if (member.schoolCertificate) "Certificat OK" else "Sans certificat",
                    containerColor = if (member.schoolCertificate) GoldPrimary.copy(alpha = 0.16f) else StatusExemptBg,
                    contentColor = if (member.schoolCertificate) GoldDeep else StatusExempt
                )
                if (member.parentName.isNotBlank()) {
                    Text(
                        text = "Parent : ${member.parentName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
            }

            if (summary != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Frais fixes",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FeeKey.fixedFees.forEach { fk ->
                        val b = summary.feeBreakdowns.firstOrNull { it.feeKey == fk }
                        MiniFeeChip(
                            label = fk.shortLabel,
                            status = b?.status ?: PaymentStatus.UNPAID,
                            dark = dark,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Cotisations (Septembre → Juillet)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FeeKey.monthlyFees.chunked(6).forEach { rowFees ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            rowFees.forEach { fk ->
                                val b = summary.feeBreakdowns.firstOrNull { it.feeKey == fk }
                                MiniFeeChip(
                                    label = fk.shortLabel,
                                    status = b?.status ?: PaymentStatus.UNPAID,
                                    dark = dark,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(6 - rowFees.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniFeeChip(
    label: String,
    status: PaymentStatus,
    dark: Boolean,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (status) {
        PaymentStatus.PAID -> (if (dark) StatusPaidBgDark else StatusPaidBg) to (if (dark) Color(0xFF4ADE80) else StatusPaid)
        PaymentStatus.PARTIAL -> (if (dark) StatusPartialBgDark else StatusPartialBg) to (if (dark) Color(0xFFFBBF24) else StatusPartial)
        PaymentStatus.UNPAID -> (if (dark) StatusUnpaidBgDark else StatusUnpaidBg) to (if (dark) Color(0xFFF87171) else StatusUnpaid)
        PaymentStatus.EXEMPT -> (if (dark) StatusExemptBgDark else StatusExemptBg) to (if (dark) Color(0xFFCBD5E1) else StatusExempt)
    }
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(6.dp)
    ) {
        Box(
            modifier = Modifier.padding(vertical = 5.dp, horizontal = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = fg,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}
