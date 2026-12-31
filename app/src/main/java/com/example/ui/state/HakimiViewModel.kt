package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.FinanceEntryEntity
import com.example.data.HakimiRepository
import com.example.data.MemberEntity
import com.example.data.PaymentEntity
import com.example.data.SeasonEntity
import com.example.domain.BillingCalculator
import com.example.model.AgeCategory
import com.example.model.FeeKey
import com.example.model.FinanceDirection
import com.example.model.MemberBillingSummary
import com.example.model.MergeReport
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardMetrics(
    val totalMembers: Int = 0,
    val insuredCount: Int = 0,
    val uninsuredCount: Int = 0,
    val autoIncome: Double = 0.0,
    val manualIncome: Double = 0.0,
    val totalIncome: Double = 0.0,
    val totalExpenses: Double = 0.0,
    val balance: Double = 0.0,
    val totalOverdue: Double = 0.0,
    val currentMonthFeeKey: FeeKey = FeeKey.DEC,
    val currentMonthUnpaidCount: Int = 0,
    val countByCategory: Map<String, Int> = emptyMap()
)

data class HakimiUiState(
    val isReady: Boolean = false,
    val seasons: List<SeasonEntity> = emptyList(),
    val activeSeason: SeasonEntity? = null,
    val members: List<MemberEntity> = emptyList(),
    val payments: List<PaymentEntity> = emptyList(),
    val finances: List<FinanceEntryEntity> = emptyList(),
    val summaries: Map<String, MemberBillingSummary> = emptyMap(),
    val metrics: DashboardMetrics = DashboardMetrics(),
    val lastBackupMillis: Long? = null,
    val customLogoPath: String? = null,
    val mergeReportDialog: MergeReport? = null
)

sealed interface UiEvent {
    data class ShowMessage(val message: String, val isError: Boolean = false) : UiEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class HakimiViewModel(
    private val repository: HakimiRepository
) : ViewModel() {

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private val _mergeReport = MutableStateFlow<MergeReport?>(null)

    private val activeSeasonFlow = combine(
        repository.seasons,
        repository.activeSeasonId
    ) { seasons, activeId ->
        seasons.firstOrNull { it.id == activeId } ?: seasons.firstOrNull()
    }

    private val seasonDataFlow = activeSeasonFlow.flatMapLatest { season ->
        if (season == null) {
            flowOf(Triple(emptyList<MemberEntity>(), emptyList<PaymentEntity>(), emptyList<FinanceEntryEntity>()))
        } else {
            combine(
                repository.observeMembersBySeason(season.id),
                repository.observePaymentsBySeason(season.id),
                repository.observeFinancesBySeason(season.id)
            ) { members, payments, finances ->
                Triple(members, payments, finances)
            }
        }
    }

    private val metaFlow = combine(
        repository.lastBackupMillis,
        repository.customLogoPath,
        _mergeReport
    ) { backup, logo, report ->
        Triple(backup, logo, report)
    }

    val uiState: StateFlow<HakimiUiState> = combine(
        repository.seasons,
        activeSeasonFlow,
        seasonDataFlow,
        metaFlow
    ) { seasons, activeSeason, data, meta ->
        val (members, payments, finances) = data
        val (lastBackup, customLogo, mergeReport) = meta

        val summaries = if (activeSeason != null) {
            members.associate { m ->
                m.id to BillingCalculator.computeMemberSummary(m, payments, activeSeason)
            }
        } else {
            emptyMap()
        }

        val metrics = if (activeSeason != null) {
            computeMetrics(activeSeason, members, payments, finances, summaries)
        } else {
            DashboardMetrics()
        }

        HakimiUiState(
            isReady = activeSeason != null,
            seasons = seasons,
            activeSeason = activeSeason,
            members = members,
            payments = payments,
            finances = finances,
            summaries = summaries,
            metrics = metrics,
            lastBackupMillis = lastBackup,
            customLogoPath = customLogo,
            mergeReportDialog = mergeReport
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HakimiUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureInitialSeason()
        }
    }

    private fun computeMetrics(
        season: SeasonEntity,
        members: List<MemberEntity>,
        payments: List<PaymentEntity>,
        finances: List<FinanceEntryEntity>,
        summaries: Map<String, MemberBillingSummary>
    ): DashboardMetrics {
        val autoIncome = payments.sumOf { it.amount }
        val manualIncome = finances.filter { it.direction == FinanceDirection.INCOME.code }.sumOf { it.amount }
        val expenses = finances.filter { it.direction == FinanceDirection.EXPENSE.code }.sumOf { it.amount }
        val totalIncome = autoIncome + manualIncome
        val currentMonthKey = BillingCalculator.currentMonthFeeKey(season)
        val totalOverdue = summaries.values.sumOf { it.overdueTotal }
        val monthUnpaidCount = members.count { m ->
            !m.exempt && (summaries[m.id]?.currentMonthRemaining ?: 0.0) > 0.009
        }
        val catCounts = AgeCategory.entries.associate { cat ->
            cat.label to members.count { it.category.equals(cat.label, ignoreCase = true) }
        }
        return DashboardMetrics(
            totalMembers = members.size,
            insuredCount = members.count { it.insured },
            uninsuredCount = members.count { !it.insured },
            autoIncome = autoIncome,
            manualIncome = manualIncome,
            totalIncome = totalIncome,
            totalExpenses = expenses,
            balance = totalIncome - expenses,
            totalOverdue = totalOverdue,
            currentMonthFeeKey = currentMonthKey,
            currentMonthUnpaidCount = monthUnpaidCount,
            countByCategory = catCounts
        )
    }

    fun selectSeason(seasonId: String) {
        viewModelScope.launch {
            repository.setActiveSeason(seasonId)
        }
    }

    fun createSeason(
        label: String,
        inscriptionFee: Double,
        assuranceFee: Double,
        tenueFee: Double,
        monthlyFee: Double,
        onDone: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.createSeason(label, inscriptionFee, assuranceFee, tenueFee, monthlyFee)
                .onSuccess { s ->
                    _events.tryEmit(UiEvent.ShowMessage("Saison ${s.label} créée et activée."))
                    onDone(true)
                }
                .onFailure { e ->
                    _events.tryEmit(UiEvent.ShowMessage(e.message ?: "Erreur", isError = true))
                    onDone(false)
                }
        }
    }

    fun updateSeasonSettings(
        label: String,
        inscriptionFee: Double,
        assuranceFee: Double,
        tenueFee: Double,
        monthlyFee: Double,
        onDone: (Boolean) -> Unit = {}
    ) {
        val season = uiState.value.activeSeason ?: return
        viewModelScope.launch {
            repository.updateSeasonSettings(season, label, inscriptionFee, assuranceFee, tenueFee, monthlyFee)
                .onSuccess {
                    _events.tryEmit(UiEvent.ShowMessage("Paramètres de la saison enregistrés."))
                    onDone(true)
                }
                .onFailure { e ->
                    _events.tryEmit(UiEvent.ShowMessage(e.message ?: "Erreur", isError = true))
                    onDone(false)
                }
        }
    }

    fun saveMember(
        existingId: String?,
        existingMatricule: String?,
        fullName: String,
        birthDate: String,
        category: String,
        parentName: String,
        phone: String,
        insured: Boolean,
        schoolCertificate: Boolean,
        exempt: Boolean,
        onSuccess: (MemberEntity) -> Unit = {}
    ) {
        val seasonId = uiState.value.activeSeason?.id ?: return
        viewModelScope.launch {
            repository.addOrUpdateMember(
                seasonId = seasonId,
                existingId = existingId,
                existingMatricule = existingMatricule,
                fullName = fullName,
                birthDate = birthDate,
                category = category,
                parentName = parentName,
                phone = phone,
                insured = insured,
                schoolCertificate = schoolCertificate,
                exempt = exempt
            ).onSuccess { saved ->
                val verb = if (existingId == null) "ajouté" else "modifié"
                _events.tryEmit(UiEvent.ShowMessage("${saved.fullName} (${saved.matricule}) $verb."))
                onSuccess(saved)
            }.onFailure { e ->
                _events.tryEmit(UiEvent.ShowMessage(e.message ?: "Erreur", isError = true))
            }
        }
    }

    fun deleteMember(member: MemberEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteMember(member)
            _events.tryEmit(UiEvent.ShowMessage("${member.fullName} et ses paiements ont été supprimés."))
            onDone()
        }
    }

    fun addPayment(
        member: MemberEntity,
        feeKey: FeeKey,
        amount: Double,
        dateIso: String,
        note: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val season = uiState.value.activeSeason ?: return
        viewModelScope.launch {
            repository.addPayment(season, member, feeKey, amount, dateIso, note)
                .onSuccess {
                    _events.tryEmit(UiEvent.ShowMessage("Paiement enregistré (${feeKey.label})."))
                    onSuccess()
                }
                .onFailure { e ->
                    val msg = e.message ?: "Paiement refusé."
                    onError(msg)
                    _events.tryEmit(UiEvent.ShowMessage(msg, isError = true))
                }
        }
    }

    fun deletePayment(payment: PaymentEntity) {
        viewModelScope.launch {
            repository.deletePayment(payment)
            _events.tryEmit(UiEvent.ShowMessage("Paiement supprimé."))
        }
    }

    fun saveFinanceEntry(
        existingId: String?,
        direction: FinanceDirection,
        category: String,
        amount: Double,
        dateIso: String,
        detail: String,
        onSuccess: () -> Unit = {}
    ) {
        val seasonId = uiState.value.activeSeason?.id ?: return
        viewModelScope.launch {
            repository.addOrUpdateFinanceEntry(
                seasonId = seasonId,
                existingId = existingId,
                direction = direction,
                category = category,
                amount = amount,
                dateIso = dateIso,
                detail = detail
            ).onSuccess {
                _events.tryEmit(UiEvent.ShowMessage("${direction.label} enregistrée."))
                onSuccess()
            }.onFailure { e ->
                _events.tryEmit(UiEvent.ShowMessage(e.message ?: "Erreur", isError = true))
            }
        }
    }

    fun deleteFinanceEntry(entry: FinanceEntryEntity) {
        viewModelScope.launch {
            repository.deleteFinanceEntry(entry)
            _events.tryEmit(UiEvent.ShowMessage("Opération supprimée."))
        }
    }

    fun setCustomLogoPath(path: String?) {
        viewModelScope.launch {
            repository.setCustomLogoPath(path)
            _events.tryEmit(
                UiEvent.ShowMessage(
                    if (path == null) "Blason officiel rétabli." else "Logo de l'association mis à jour."
                )
            )
        }
    }

    suspend fun generateJsonBackup(): String = repository.exportJsonBackup()

    fun markBackupSaved() {
        viewModelScope.launch {
            repository.markBackupCompleted()
            _events.tryEmit(UiEvent.ShowMessage("Sauvegarde JSON enregistrée sur le téléphone."))
        }
    }

    fun restoreJson(jsonContent: String) {
        viewModelScope.launch {
            repository.restoreFromJson(jsonContent)
                .onSuccess { count ->
                    _events.tryEmit(UiEvent.ShowMessage("Restauration réussie ($count adhérents chargés)."))
                }
                .onFailure { e ->
                    _events.tryEmit(UiEvent.ShowMessage(e.message ?: "Échec de la restauration.", isError = true))
                }
        }
    }

    fun mergeJson(jsonContent: String) {
        viewModelScope.launch {
            repository.mergeFromJson(jsonContent)
                .onSuccess { report ->
                    _mergeReport.value = report
                }
                .onFailure { e ->
                    _events.tryEmit(UiEvent.ShowMessage(e.message ?: "Échec de la fusion.", isError = true))
                }
        }
    }

    fun dismissMergeReport() {
        _mergeReport.value = null
    }

    suspend fun generateSeasonCsv(): String {
        val seasonId = uiState.value.activeSeason?.id ?: repository.ensureInitialSeason().id
        return repository.exportActiveSeasonCsv(seasonId)
    }

    fun notifyCsvSaved() {
        _events.tryEmit(UiEvent.ShowMessage("Export CSV (compatible Excel) enregistré."))
    }

    fun notifyError(msg: String) {
        _events.tryEmit(UiEvent.ShowMessage(msg, isError = true))
    }

    class Factory(private val repository: HakimiRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HakimiViewModel(repository) as T
        }
    }
}
