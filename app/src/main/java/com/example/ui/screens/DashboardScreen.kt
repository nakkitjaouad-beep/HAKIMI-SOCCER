package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.MemberEntity
import com.example.model.AgeCategory
import com.example.model.SecurityUtils
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.QuickMemberListSheet
import com.example.ui.components.QuickMemberRowItem
import com.example.ui.components.formatBackupLabel
import com.example.ui.state.HakimiUiState
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyDarker
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.StatusPaid
import com.example.ui.theme.StatusUnpaid

private data class SheetSelection(
    val title: String,
    val subtitle: String?,
    val items: List<QuickMemberRowItem>
)

@Composable
fun DashboardScreen(
    uiState: HakimiUiState,
    onOpenMember: (MemberEntity) -> Unit,
    onAddFirstMember: () -> Unit,
    onGoToSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val metrics = uiState.metrics
    val season = uiState.activeSeason
    var activeSheet by remember { mutableStateOf<SheetSelection?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Cinematic Budget / Balance Hero Card
            item {
                HeroBudgetCard(
                    seasonLabel = season?.label ?: "—",
                    balance = metrics.balance,
                    totalIncome = metrics.totalIncome,
                    totalExpenses = metrics.totalExpenses,
                    totalMembers = metrics.totalMembers
                )
            }

            // Empty onboarding tip when no members exist yet
            if (uiState.members.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.Groups,
                        title = "Bienvenue à Hakimi Soccer",
                        subtitle = "Aucune fiche adhérent pour la saison ${season?.label ?: ""}. Ajoutez votre premier joueur ou restaurez une sauvegarde JSON depuis les Réglages.",
                        actionLabel = "Ajouter un adhérent",
                        onAction = onAddFirstMember
                    )
                }
            }

            // 2. Primary clickable status cards (Assurés / Non assurés)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricActionCard(
                        title = "Assurés",
                        value = metrics.insuredCount.toString(),
                        subtitle = "Voir la liste",
                        icon = Icons.Outlined.HealthAndSafety,
                        accent = StatusPaid,
                        testTag = "card_insured",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val list = uiState.members
                                .filter { it.insured }
                                .map { QuickMemberRowItem(it, "Assuré", false) }
                            activeSheet = SheetSelection(
                                title = "Adhérents assurés",
                                subtitle = "${list.size} adhérent(s) — Saison ${season?.label ?: ""}",
                                items = list
                            )
                        }
                    )
                    MetricActionCard(
                        title = "Non assurés",
                        value = metrics.uninsuredCount.toString(),
                        subtitle = "Voir la liste",
                        icon = Icons.Outlined.Shield,
                        accent = StatusUnpaid,
                        testTag = "card_uninsured",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val list = uiState.members
                                .filter { !it.insured }
                                .map { QuickMemberRowItem(it, "Non assuré", true) }
                            activeSheet = SheetSelection(
                                title = "Adhérents non assurés",
                                subtitle = "${list.size} adhérent(s) — Saison ${season?.label ?: ""}",
                                items = list
                            )
                        }
                    )
                }
            }

            // 3. Current month unpaid & Total overdue
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricActionCard(
                        title = "${metrics.currentMonthFeeKey.label} non payés",
                        value = metrics.currentMonthUnpaidCount.toString(),
                        subtitle = "Mois en cours · Liste",
                        icon = Icons.Outlined.CalendarMonth,
                        accent = GoldDeep,
                        testTag = "card_current_month_unpaid",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val list = uiState.members
                                .mapNotNull { m ->
                                    val sum = uiState.summaries[m.id] ?: return@mapNotNull null
                                    if (m.exempt || sum.currentMonthRemaining <= 0.009) null
                                    else QuickMemberRowItem(
                                        member = m,
                                        trailingText = SecurityUtils.formatDh(sum.currentMonthRemaining),
                                        isWarning = true
                                    )
                                }
                            activeSheet = SheetSelection(
                                title = "Impayés — ${metrics.currentMonthFeeKey.label}",
                                subtitle = "${list.size} adhérent(s) avec reste dû sur le mois en cours",
                                items = list
                            )
                        }
                    )
                    MetricActionCard(
                        title = "Impayés échus",
                        value = SecurityUtils.formatDh(metrics.totalOverdue),
                        subtitle = "Frais + mois échus",
                        icon = Icons.Outlined.ReportProblem,
                        accent = StatusUnpaid,
                        testTag = "card_total_overdue",
                        modifier = Modifier.weight(1f),
                        valueFontSize = 18,
                        onClick = {
                            val list = uiState.members
                                .mapNotNull { m ->
                                    val overdue = uiState.summaries[m.id]?.overdueTotal ?: 0.0
                                    if (m.exempt || overdue <= 0.009) null
                                    else QuickMemberRowItem(
                                        member = m,
                                        trailingText = SecurityUtils.formatDh(overdue),
                                        isWarning = true
                                    )
                                }
                                .sortedByDescending { uiState.summaries[it.member.id]?.overdueTotal ?: 0.0 }
                            activeSheet = SheetSelection(
                                title = "Total des impayés échus",
                                subtitle = "${list.size} adhérent(s) — ${SecurityUtils.formatDh(metrics.totalOverdue)}",
                                items = list
                            )
                        }
                    )
                }
            }

            // 4. Category Breakdown Grid (clickable chips)
            item {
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Adhérents par catégorie",
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${metrics.totalMembers} total",
                                style = MaterialTheme.typography.labelMedium,
                                color = GoldDeep,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Appuyez sur une catégorie pour afficher la liste des noms.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        val categories = AgeCategory.entries
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            categories.chunked(4).forEach { rowCats ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowCats.forEach { cat ->
                                        val count = metrics.countByCategory[cat.label] ?: 0
                                        CategoryCountTile(
                                            label = cat.label,
                                            count = count,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                val list = uiState.members
                                                    .filter { it.category.equals(cat.label, ignoreCase = true) }
                                                    .map { m ->
                                                        val overdue = uiState.summaries[m.id]?.overdueTotal ?: 0.0
                                                        QuickMemberRowItem(
                                                            member = m,
                                                            trailingText = if (m.exempt) "Exonéré"
                                                            else if (overdue > 0.009) SecurityUtils.formatDh(overdue)
                                                            else "À jour",
                                                            isWarning = !m.exempt && overdue > 0.009
                                                        )
                                                    }
                                                activeSheet = SheetSelection(
                                                    title = "Catégorie ${cat.label}",
                                                    subtitle = "${list.size} adhérent(s) — Saison ${season?.label ?: ""}",
                                                    items = list
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Last JSON backup status bar
            item {
                val hasBackup = uiState.lastBackupMillis != null
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_last_backup")
                        .clip(MaterialTheme.shapes.large)
                        .clickable { onGoToSettings() },
                    shape = MaterialTheme.shapes.large,
                    color = if (hasBackup) MaterialTheme.colorScheme.surface else GoldPrimary.copy(alpha = 0.14f),
                    border = BorderStroke(
                        1.dp,
                        if (hasBackup) MaterialTheme.colorScheme.outlineVariant else GoldPrimary.copy(alpha = 0.6f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (hasBackup) Icons.Outlined.Save else Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = if (hasBackup) GoldDeep else StatusUnpaid,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Sauvegarde locale JSON",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = formatBackupLabel(uiState.lastBackupMillis),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = onGoToSettings,
                            colors = ButtonDefaults.textButtonColors(contentColor = GoldDeep)
                        ) {
                            Text("Gérer")
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    activeSheet?.let { sheet ->
        QuickMemberListSheet(
            title = sheet.title,
            subtitle = sheet.subtitle,
            items = sheet.items,
            onMemberClick = { member ->
                activeSheet = null
                onOpenMember(member)
            },
            onDismiss = { activeSheet = null }
        )
    }
}

@Composable
private fun HeroBudgetCard(
    seasonLabel: String,
    balance: Double,
    totalIncome: Double,
    totalExpenses: Double,
    totalMembers: Int
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hero_stadium)
    } else {
        null
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = NavyDeep,
        shadowElevation = 4.dp
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            AsyncImage(
                model = R.drawable.img_hero_stadium,
                contentDescription = null,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
            )
            // Deep navy gradient overlay for crisp legibility
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                NavyDeep.copy(alpha = 0.65f),
                                NavyDeep.copy(alpha = 0.88f),
                                NavyDarker.copy(alpha = 0.96f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "BUDGET ACTUEL · SAISON $seasonLabel",
                        color = GoldBright,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White.copy(alpha = 0.14f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Groups,
                                contentDescription = null,
                                tint = GoldBright,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "$totalMembers adhérents",
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = SecurityUtils.formatDh(balance),
                    color = if (balance < 0) Color(0xFFFCA5A5) else Color.White,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 36.sp,
                    lineHeight = 40.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Solde (Recettes − Dépenses)",
                    color = Color.White.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.bodySmall
                )

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HeroSubStat(
                        icon = Icons.Outlined.ArrowDownward,
                        label = "Recettes",
                        value = SecurityUtils.formatDh(totalIncome),
                        tint = Color(0xFF4ADE80),
                        modifier = Modifier.weight(1f)
                    )
                    HeroSubStat(
                        icon = Icons.Outlined.ArrowUpward,
                        label = "Dépenses",
                        value = SecurityUtils.formatDh(totalExpenses),
                        tint = Color(0xFFF87171),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroSubStat(
    icon: ImageVector,
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.1f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = label,
                    color = Color.White.copy(alpha = 0.75f),
                    style = MaterialTheme.typography.labelSmall
                )
                Text(
                    text = value,
                    color = Color.White,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MetricActionCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    valueFontSize: Int = 26
) {
    Card(
        modifier = modifier
            .testTag(testTag)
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Surface(
                    color = accent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier
                            .padding(6.dp)
                            .size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = valueFontSize.sp,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CategoryCountTile(
    label: String,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .testTag("category_tile_${label.lowercase()}")
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        color = if (count > 0) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = BorderStroke(
            1.dp,
            if (count > 0) GoldPrimary.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (count > 0) GoldBright else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = count.toString(),
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp,
                color = if (count > 0) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
