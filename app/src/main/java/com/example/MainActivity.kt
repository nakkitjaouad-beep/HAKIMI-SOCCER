package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.MemberEntity
import com.example.domain.BillingCalculator
import com.example.ui.components.BrandHeader
import com.example.ui.components.HakimiTab
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FinancesScreen
import com.example.ui.screens.MemberDetailScreen
import com.example.ui.screens.MemberFormDialog
import com.example.ui.screens.MembersScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.state.HakimiViewModel
import com.example.ui.state.UiEvent
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.HakimiSoccerTheme
import com.example.ui.theme.NavyDeep

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.parseColor("#0A1F44"))
        )
        val app = application as HakimiApplication
        setContent {
            HakimiSoccerTheme {
                val vm: HakimiViewModel = viewModel(
                    factory = HakimiViewModel.Factory(app.repository)
                )
                HakimiSoccerApp(viewModel = vm)
            }
        }
    }
}

@Composable
private fun HakimiSoccerApp(viewModel: HakimiViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by rememberSaveable { mutableStateOf(HakimiTab.DASHBOARD) }
    var selectedMemberId by rememberSaveable { mutableStateOf<String?>(null) }
    var showMemberForm by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<MemberEntity?>(null) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.message)
                }
            }
        }
    }

    val selectedMember = remember(selectedMemberId, uiState.members) {
        selectedMemberId?.let { id -> uiState.members.firstOrNull { it.id == id } }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = NavyDeep,
                        contentColor = Color.White,
                        actionColor = GoldPrimary
                    )
                }
            },
            bottomBar = {
                if (!useRail && selectedMember == null) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 3.dp,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        HakimiTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = NavyDeep,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    indicatorColor = GoldPrimary.copy(alpha = 0.28f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                BrandHeader(
                    activeSeason = uiState.activeSeason,
                    seasons = uiState.seasons,
                    customLogoPath = uiState.customLogoPath,
                    onSelectSeason = { seasonId ->
                        selectedMemberId = null
                        viewModel.selectSeason(seasonId)
                    }
                )

                if (!uiState.isReady) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = GoldDeep)
                    }
                } else {
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (useRail && selectedMember == null) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                HakimiTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = { Text(tab.label, maxLines = 1) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = NavyDeep,
                                            indicatorColor = GoldPrimary.copy(alpha = 0.28f)
                                        )
                                    )
                                }
                            }
                        }

                        if (selectedMember != null && uiState.activeSeason != null) {
                            val summary = uiState.summaries[selectedMember.id]
                                ?: BillingCalculator.computeMemberSummary(
                                    selectedMember,
                                    uiState.payments,
                                    uiState.activeSeason!!
                                )
                            val memberPayments = uiState.payments.filter { it.memberId == selectedMember.id }
                            MemberDetailScreen(
                                member = selectedMember,
                                season = uiState.activeSeason!!,
                                summary = summary,
                                memberPayments = memberPayments,
                                customLogoPath = uiState.customLogoPath,
                                onBack = { selectedMemberId = null },
                                onEdit = {
                                    editingMember = selectedMember
                                    showMemberForm = true
                                },
                                onDeleteMember = {
                                    viewModel.deleteMember(selectedMember) {
                                        selectedMemberId = null
                                    }
                                },
                                onAddPayment = { feeKey, amount, dateIso, note, onOk, onErr ->
                                    viewModel.addPayment(
                                        member = selectedMember,
                                        feeKey = feeKey,
                                        amount = amount,
                                        dateIso = dateIso,
                                        note = note,
                                        onSuccess = onOk,
                                        onError = onErr
                                    )
                                },
                                onDeletePayment = { payment ->
                                    viewModel.deletePayment(payment)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .windowInsetsPadding(WindowInsets.navigationBars)
                            )
                        } else {
                            Crossfade(
                                targetState = currentTab,
                                label = "tab_transition",
                                modifier = Modifier.weight(1f)
                            ) { tab ->
                                when (tab) {
                                    HakimiTab.DASHBOARD -> DashboardScreen(
                                        uiState = uiState,
                                        onOpenMember = { selectedMemberId = it.id },
                                        onAddFirstMember = {
                                            editingMember = null
                                            showMemberForm = true
                                        },
                                        onGoToSettings = { currentTab = HakimiTab.SETTINGS }
                                    )
                                    HakimiTab.MEMBERS -> MembersScreen(
                                        uiState = uiState,
                                        onOpenMember = { selectedMemberId = it.id },
                                        onAddMemberClick = {
                                            editingMember = null
                                            showMemberForm = true
                                        },
                                        onEditMemberClick = {
                                            editingMember = it
                                            showMemberForm = true
                                        },
                                        onDeleteMember = { viewModel.deleteMember(it) }
                                    )
                                    HakimiTab.SEARCH -> SearchScreen(
                                        uiState = uiState,
                                        onOpenMember = { selectedMemberId = it.id }
                                    )
                                    HakimiTab.FINANCES -> FinancesScreen(
                                        uiState = uiState,
                                        onSaveFinanceEntry = { id, dir, cat, amt, date, detail, ok ->
                                            viewModel.saveFinanceEntry(id, dir, cat, amt, date, detail, ok)
                                        },
                                        onDeleteFinanceEntry = { viewModel.deleteFinanceEntry(it) }
                                    )
                                    HakimiTab.SETTINGS -> SettingsScreen(
                                        uiState = uiState,
                                        onSelectSeason = { viewModel.selectSeason(it) },
                                        onCreateSeason = { label, insc, assur, tenue, month, onDone ->
                                            viewModel.createSeason(label, insc, assur, tenue, month, onDone)
                                        },
                                        onUpdateSeasonSettings = { label, insc, assur, tenue, month ->
                                            viewModel.updateSeasonSettings(label, insc, assur, tenue, month)
                                        },
                                        onSetCustomLogoPath = { viewModel.setCustomLogoPath(it) },
                                        onGenerateJsonBackup = { viewModel.generateJsonBackup() },
                                        onBackupSaved = { viewModel.markBackupSaved() },
                                        onRestoreJson = { viewModel.restoreJson(it) },
                                        onMergeJson = { viewModel.mergeJson(it) },
                                        onDismissMergeReport = { viewModel.dismissMergeReport() },
                                        onGenerateSeasonCsv = { viewModel.generateSeasonCsv() },
                                        onCsvSaved = { viewModel.notifyCsvSaved() },
                                        onError = { viewModel.notifyError(it) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMemberForm) {
        val nextMat = remember(uiState.members) {
            BillingCalculator.nextMatricule(uiState.members)
        }
        MemberFormDialog(
            editingMember = editingMember,
            nextMatriculePreview = nextMat,
            seasonStartYear = uiState.activeSeason?.startYear ?: BillingCalculator.currentSeasonStartYear(),
            onSave = { name, birth, cat, parent, phone, insured, cert, exempt ->
                viewModel.saveMember(
                    existingId = editingMember?.id,
                    existingMatricule = editingMember?.matricule,
                    fullName = name,
                    birthDate = birth,
                    category = cat,
                    parentName = parent,
                    phone = phone,
                    insured = insured,
                    schoolCertificate = cert,
                    exempt = exempt,
                    onSuccess = {
                        showMemberForm = false
                        editingMember = null
                    }
                )
            },
            onDismiss = {
                showMemberForm = false
                editingMember = null
            }
        )
    }
}
