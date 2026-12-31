package com.example.data

import com.example.domain.BackupJsonEngine
import com.example.domain.BillingCalculator
import com.example.domain.CsvExporter
import com.example.model.FeeKey
import com.example.model.FinanceDirection
import com.example.model.MergeReport
import com.example.model.SecurityUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.util.UUID

class HakimiRepository(
    private val dao: HakimiDao,
    private val prefs: PreferencesStore
) {
    val seasons: Flow<List<SeasonEntity>> = dao.observeSeasons()
    val activeSeasonId: Flow<String?> = prefs.activeSeasonId
    val lastBackupMillis: Flow<Long?> = prefs.lastBackupMillis
    val customLogoPath: Flow<String?> = prefs.customLogoPath

    fun observeMembersBySeason(seasonId: String): Flow<List<MemberEntity>> =
        dao.observeMembersBySeason(seasonId)

    fun observePaymentsBySeason(seasonId: String): Flow<List<PaymentEntity>> =
        dao.observePaymentsBySeason(seasonId)

    fun observeFinancesBySeason(seasonId: String): Flow<List<FinanceEntryEntity>> =
        dao.observeFinancesBySeason(seasonId)

    suspend fun ensureInitialSeason(): SeasonEntity {
        val existing = dao.getAllSeasons()
        val storedActiveId = prefs.activeSeasonId.first()
        if (existing.isNotEmpty()) {
            val active = existing.firstOrNull { it.id == storedActiveId } ?: existing.first()
            if (storedActiveId != active.id) {
                prefs.setActiveSeasonId(active.id)
            }
            return active
        }
        val label = BillingCalculator.defaultSeasonLabel()
        val startYear = BillingCalculator.currentSeasonStartYear()
        val season = SeasonEntity(
            id = UUID.randomUUID().toString(),
            label = label,
            startYear = startYear,
            inscriptionFee = 300.0,
            assuranceFee = 100.0,
            tenueFee = 100.0,
            monthlyFee = 100.0,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertSeason(season)
        prefs.setActiveSeasonId(season.id)
        return season
    }

    suspend fun setActiveSeason(seasonId: String) {
        prefs.setActiveSeasonId(seasonId)
    }

    suspend fun createSeason(
        label: String,
        inscriptionFee: Double,
        assuranceFee: Double,
        tenueFee: Double,
        monthlyFee: Double
    ): Result<SeasonEntity> {
        val cleanLabel = SecurityUtils.sanitizeInput(label, 30)
        if (cleanLabel.isBlank()) {
            return Result.failure(IllegalArgumentException("Veuillez saisir un nom de saison (ex : 2026/2027)."))
        }
        val existing = dao.getAllSeasons()
        val duplicate = existing.firstOrNull {
            SecurityUtils.normalizeForSearch(it.label) == SecurityUtils.normalizeForSearch(cleanLabel)
        }
        if (duplicate != null) {
            prefs.setActiveSeasonId(duplicate.id)
            return Result.failure(IllegalArgumentException("Cette saison existe déjà."))
        }
        val season = SeasonEntity(
            id = UUID.randomUUID().toString(),
            label = cleanLabel,
            startYear = BillingCalculator.parseStartYear(cleanLabel),
            inscriptionFee = inscriptionFee.coerceAtLeast(0.0),
            assuranceFee = assuranceFee.coerceAtLeast(0.0),
            tenueFee = tenueFee.coerceAtLeast(0.0),
            monthlyFee = monthlyFee.coerceAtLeast(0.0),
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertSeason(season)
        prefs.setActiveSeasonId(season.id)
        return Result.success(season)
    }

    suspend fun updateSeasonSettings(
        season: SeasonEntity,
        label: String,
        inscriptionFee: Double,
        assuranceFee: Double,
        tenueFee: Double,
        monthlyFee: Double
    ): Result<SeasonEntity> {
        val cleanLabel = SecurityUtils.sanitizeInput(label, 30)
        if (cleanLabel.isBlank()) {
            return Result.failure(IllegalArgumentException("Le nom de la saison est obligatoire."))
        }
        val updated = season.copy(
            label = cleanLabel,
            startYear = BillingCalculator.parseStartYear(cleanLabel),
            inscriptionFee = inscriptionFee.coerceAtLeast(0.0),
            assuranceFee = assuranceFee.coerceAtLeast(0.0),
            tenueFee = tenueFee.coerceAtLeast(0.0),
            monthlyFee = monthlyFee.coerceAtLeast(0.0),
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertSeason(updated)
        return Result.success(updated)
    }

    suspend fun addOrUpdateMember(
        seasonId: String,
        existingId: String?,
        existingMatricule: String?,
        fullName: String,
        birthDate: String,
        category: String,
        parentName: String,
        phone: String,
        insured: Boolean,
        schoolCertificate: Boolean,
        exempt: Boolean
    ): Result<MemberEntity> {
        val cleanName = SecurityUtils.sanitizeInput(fullName, 120)
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Le nom complet est obligatoire."))
        }
        val existingMembers = dao.getMembersBySeason(seasonId)
        val matricule = if (!existingMatricule.isNullOrBlank()) {
            SecurityUtils.sanitizeInput(existingMatricule, 20)
        } else {
            BillingCalculator.nextMatricule(existingMembers)
        }
        val member = MemberEntity(
            id = existingId ?: UUID.randomUUID().toString(),
            seasonId = seasonId,
            matricule = matricule,
            fullName = cleanName,
            birthDate = SecurityUtils.sanitizeInput(birthDate, 20),
            category = SecurityUtils.sanitizeInput(category, 20).ifBlank { "U9" },
            parentName = SecurityUtils.sanitizeInput(parentName, 120),
            phone = SecurityUtils.sanitizeInput(phone, 40),
            insured = insured,
            schoolCertificate = schoolCertificate,
            exempt = exempt,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertMember(member)
        return Result.success(member)
    }

    suspend fun deleteMember(member: MemberEntity) {
        dao.deleteMemberWithPayments(member.id, member.seasonId, System.currentTimeMillis())
    }

    suspend fun addPayment(
        season: SeasonEntity,
        member: MemberEntity,
        feeKey: FeeKey,
        amount: Double,
        dateIso: String,
        note: String
    ): Result<PaymentEntity> {
        if (member.exempt) {
            return Result.failure(IllegalArgumentException("Cet adhérent est exonéré."))
        }
        if (amount <= 0.0 || amount.isNaN() || amount.isInfinite()) {
            return Result.failure(IllegalArgumentException("Le montant doit être supérieur à 0 DH."))
        }
        val memberPayments = dao.getPaymentsByMember(member.id)
            .filter { it.seasonId == season.id }
        val summary = BillingCalculator.computeMemberSummary(member, memberPayments, season)
        val breakdown = summary.feeBreakdowns.firstOrNull { it.feeKey == feeKey }
        val remaining = breakdown?.remaining ?: 0.0
        val roundedAmount = Math.round(amount * 100.0) / 100.0

        if (roundedAmount > remaining + 0.009) {
            return Result.failure(
                IllegalArgumentException(
                    "Montant refusé : il dépasse le reste à payer (${SecurityUtils.formatDh(remaining)}) pour ${feeKey.label}."
                )
            )
        }

        val payment = PaymentEntity(
            id = UUID.randomUUID().toString(),
            seasonId = season.id,
            memberId = member.id,
            feeKey = feeKey.code,
            amount = roundedAmount,
            date = SecurityUtils.sanitizeInput(dateIso, 20).ifBlank { SecurityUtils.todayIso() },
            note = SecurityUtils.sanitizeInput(note, 200),
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertPayment(payment)
        return Result.success(payment)
    }

    suspend fun deletePayment(payment: PaymentEntity) {
        val now = System.currentTimeMillis()
        dao.upsertTombstone(
            DeletedRecordEntity(
                recordId = payment.id,
                entityType = "PAYMENT",
                seasonId = payment.seasonId,
                deletedAt = now
            )
        )
        dao.deletePaymentById(payment.id)
    }

    suspend fun addOrUpdateFinanceEntry(
        seasonId: String,
        existingId: String?,
        direction: FinanceDirection,
        category: String,
        amount: Double,
        dateIso: String,
        detail: String
    ): Result<FinanceEntryEntity> {
        val cleanCategory = SecurityUtils.sanitizeInput(category, 80)
        if (cleanCategory.isBlank()) {
            return Result.failure(IllegalArgumentException("Veuillez choisir ou saisir un type."))
        }
        if (amount <= 0.0 || amount.isNaN() || amount.isInfinite()) {
            return Result.failure(IllegalArgumentException("Le montant doit être supérieur à 0 DH."))
        }
        val entry = FinanceEntryEntity(
            id = existingId ?: UUID.randomUUID().toString(),
            seasonId = seasonId,
            direction = direction.code,
            category = cleanCategory,
            amount = Math.round(amount * 100.0) / 100.0,
            date = SecurityUtils.sanitizeInput(dateIso, 20).ifBlank { SecurityUtils.todayIso() },
            detail = SecurityUtils.sanitizeInput(detail, 240),
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertFinance(entry)
        return Result.success(entry)
    }

    suspend fun deleteFinanceEntry(entry: FinanceEntryEntity) {
        val now = System.currentTimeMillis()
        dao.upsertTombstone(
            DeletedRecordEntity(
                recordId = entry.id,
                entityType = "FINANCE",
                seasonId = entry.seasonId,
                deletedAt = now
            )
        )
        dao.deleteFinanceById(entry.id)
    }

    suspend fun setCustomLogoPath(path: String?) {
        prefs.setCustomLogoPath(path)
    }

    suspend fun exportJsonBackup(): String {
        val now = System.currentTimeMillis()
        val json = BackupJsonEngine.exportToJson(
            seasons = dao.getAllSeasons(),
            members = dao.getAllMembers(),
            payments = dao.getAllPayments(),
            finances = dao.getAllFinances(),
            tombstones = dao.getAllTombstones(),
            exportedAt = now
        )
        return json
    }

    suspend fun markBackupCompleted() {
        prefs.setLastBackupMillis(System.currentTimeMillis())
    }

    suspend fun restoreFromJson(jsonString: String): Result<Int> {
        return try {
            val payload = BackupJsonEngine.parseFromJson(jsonString)
            dao.replaceAllData(
                seasons = payload.seasons,
                members = payload.members,
                payments = payload.payments,
                finances = payload.finances,
                tombstones = payload.tombstones
            )
            val newActiveId = payload.seasons.maxByOrNull { it.startYear }?.id
                ?: payload.seasons.first().id
            prefs.setActiveSeasonId(newActiveId)
            Result.success(payload.members.size)
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException(e.message ?: "Fichier JSON invalide."))
        }
    }

    suspend fun mergeFromJson(jsonString: String): Result<MergeReport> {
        return try {
            val payload = BackupJsonEngine.parseFromJson(jsonString)
            val mergeResult = BackupJsonEngine.mergeBackups(
                localSeasons = dao.getAllSeasons(),
                localMembers = dao.getAllMembers(),
                localPayments = dao.getAllPayments(),
                localFinances = dao.getAllFinances(),
                localTombstones = dao.getAllTombstones(),
                incoming = payload
            )
            dao.replaceAllData(
                seasons = mergeResult.seasons,
                members = mergeResult.members,
                payments = mergeResult.payments,
                finances = mergeResult.finances,
                tombstones = mergeResult.tombstones
            )
            val storedId = prefs.activeSeasonId.first()
            if (mergeResult.seasons.none { it.id == storedId }) {
                mergeResult.seasons.firstOrNull()?.let { prefs.setActiveSeasonId(it.id) }
            }
            Result.success(mergeResult.report)
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException(e.message ?: "Fichier JSON invalide pour la fusion."))
        }
    }

    suspend fun exportActiveSeasonCsv(seasonId: String): String {
        val season = dao.getAllSeasons().firstOrNull { it.id == seasonId }
            ?: ensureInitialSeason()
        val members = dao.getAllMembers().filter { it.seasonId == season.id }
        val payments = dao.getAllPayments().filter { it.seasonId == season.id }
        val finances = dao.getAllFinances().filter { it.seasonId == season.id }
        return CsvExporter.exportSeasonToCsv(season, members, payments, finances)
    }
}
