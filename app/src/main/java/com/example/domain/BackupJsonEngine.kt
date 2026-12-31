package com.example.domain

import com.example.data.DeletedRecordEntity
import com.example.data.FinanceEntryEntity
import com.example.data.MemberEntity
import com.example.data.PaymentEntity
import com.example.data.SeasonEntity
import com.example.model.FeeKey
import com.example.model.FinanceDirection
import com.example.model.MergeReport
import com.example.model.SecurityUtils
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class BackupPayload(
    val version: Int,
    val exportedAt: Long,
    val seasons: List<SeasonEntity>,
    val members: List<MemberEntity>,
    val payments: List<PaymentEntity>,
    val finances: List<FinanceEntryEntity>,
    val tombstones: List<DeletedRecordEntity>
)

data class MergeResult(
    val seasons: List<SeasonEntity>,
    val members: List<MemberEntity>,
    val payments: List<PaymentEntity>,
    val finances: List<FinanceEntryEntity>,
    val tombstones: List<DeletedRecordEntity>,
    val report: MergeReport
)

object BackupJsonEngine {

    private const val FORMAT_NAME = "HAKIMI_SOCCER_BACKUP"
    private const val FORMAT_VERSION = 2

    fun exportToJson(
        seasons: List<SeasonEntity>,
        members: List<MemberEntity>,
        payments: List<PaymentEntity>,
        finances: List<FinanceEntryEntity>,
        tombstones: List<DeletedRecordEntity>,
        exportedAt: Long = System.currentTimeMillis()
    ): String {
        val root = JSONObject().apply {
            put("app", FORMAT_NAME)
            put("version", FORMAT_VERSION)
            put("exportedAt", exportedAt)

            put("seasons", JSONArray().apply {
                seasons.forEach { s ->
                    put(JSONObject().apply {
                        put("id", s.id)
                        put("label", s.label)
                        put("startYear", s.startYear)
                        put("inscriptionFee", s.inscriptionFee)
                        put("assuranceFee", s.assuranceFee)
                        put("tenueFee", s.tenueFee)
                        put("monthlyFee", s.monthlyFee)
                        put("updatedAt", s.updatedAt)
                    })
                }
            })

            put("members", JSONArray().apply {
                members.forEach { m ->
                    put(JSONObject().apply {
                        put("id", m.id)
                        put("seasonId", m.seasonId)
                        put("matricule", m.matricule)
                        put("fullName", m.fullName)
                        put("birthDate", m.birthDate)
                        put("category", m.category)
                        put("parentName", m.parentName)
                        put("phone", m.phone)
                        put("insured", m.insured)
                        put("schoolCertificate", m.schoolCertificate)
                        put("exempt", m.exempt)
                        put("updatedAt", m.updatedAt)
                    })
                }
            })

            put("payments", JSONArray().apply {
                payments.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id)
                        put("seasonId", p.seasonId)
                        put("memberId", p.memberId)
                        put("feeKey", p.feeKey)
                        put("amount", p.amount)
                        put("date", p.date)
                        put("note", p.note)
                        put("updatedAt", p.updatedAt)
                    })
                }
            })

            put("finances", JSONArray().apply {
                finances.forEach { f ->
                    put(JSONObject().apply {
                        put("id", f.id)
                        put("seasonId", f.seasonId)
                        put("direction", f.direction)
                        put("category", f.category)
                        put("amount", f.amount)
                        put("date", f.date)
                        put("detail", f.detail)
                        put("updatedAt", f.updatedAt)
                    })
                }
            })

            put("tombstones", JSONArray().apply {
                tombstones.forEach { t ->
                    put(JSONObject().apply {
                        put("recordId", t.recordId)
                        put("entityType", t.entityType)
                        put("seasonId", t.seasonId)
                        put("deletedAt", t.deletedAt)
                    })
                }
            })
        }
        return root.toString(2)
    }

    fun parseFromJson(jsonString: String): BackupPayload {
        val root = JSONObject(jsonString)
        val version = root.optInt("version", 1)
        val exportedAt = root.optLong("exportedAt", System.currentTimeMillis())

        val seasons = mutableListOf<SeasonEntity>()
        val seasonsArr = root.optJSONArray("seasons") ?: JSONArray()
        for (i in 0 until seasonsArr.length()) {
            val o = seasonsArr.getJSONObject(i)
            val label = SecurityUtils.sanitizeInput(o.optString("label", "2026/2027"), 30)
                .ifBlank { "2026/2027" }
            val startYear = o.optInt("startYear", BillingCalculator.parseStartYear(label))
            seasons.add(
                SeasonEntity(
                    id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                    label = label,
                    startYear = startYear,
                    inscriptionFee = o.optDouble("inscriptionFee", 300.0).coerceAtLeast(0.0),
                    assuranceFee = o.optDouble("assuranceFee", 100.0).coerceAtLeast(0.0),
                    tenueFee = o.optDouble("tenueFee", 100.0).coerceAtLeast(0.0),
                    monthlyFee = o.optDouble("monthlyFee", 100.0).coerceAtLeast(0.0),
                    updatedAt = o.optLong("updatedAt", exportedAt)
                )
            )
        }

        val members = mutableListOf<MemberEntity>()
        val membersArr = root.optJSONArray("members") ?: JSONArray()
        for (i in 0 until membersArr.length()) {
            val o = membersArr.getJSONObject(i)
            val fullName = SecurityUtils.sanitizeInput(o.optString("fullName", ""), 120)
            if (fullName.isBlank()) continue
            members.add(
                MemberEntity(
                    id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                    seasonId = o.optString("seasonId", seasons.firstOrNull()?.id ?: ""),
                    matricule = SecurityUtils.sanitizeInput(o.optString("matricule", "HS0001"), 20)
                        .ifBlank { "HS0001" },
                    fullName = fullName,
                    birthDate = SecurityUtils.sanitizeInput(o.optString("birthDate", ""), 20),
                    category = SecurityUtils.sanitizeInput(o.optString("category", "U9"), 20)
                        .ifBlank { "U9" },
                    parentName = SecurityUtils.sanitizeInput(o.optString("parentName", ""), 120),
                    phone = SecurityUtils.sanitizeInput(o.optString("phone", ""), 40),
                    insured = o.optBoolean("insured", false),
                    schoolCertificate = o.optBoolean("schoolCertificate", false),
                    exempt = o.optBoolean("exempt", false),
                    updatedAt = o.optLong("updatedAt", exportedAt)
                )
            )
        }

        val payments = mutableListOf<PaymentEntity>()
        val paymentsArr = root.optJSONArray("payments") ?: JSONArray()
        for (i in 0 until paymentsArr.length()) {
            val o = paymentsArr.getJSONObject(i)
            val feeCode = o.optString("feeKey", "")
            val validFee = FeeKey.fromCode(feeCode)?.code ?: continue
            val amount = o.optDouble("amount", 0.0)
            if (amount <= 0.0 || amount.isNaN() || amount.isInfinite()) continue
            payments.add(
                PaymentEntity(
                    id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                    seasonId = o.optString("seasonId", seasons.firstOrNull()?.id ?: ""),
                    memberId = o.optString("memberId", ""),
                    feeKey = validFee,
                    amount = Math.round(amount * 100.0) / 100.0,
                    date = SecurityUtils.sanitizeInput(o.optString("date", SecurityUtils.todayIso()), 20)
                        .ifBlank { SecurityUtils.todayIso() },
                    note = SecurityUtils.sanitizeInput(o.optString("note", ""), 200),
                    updatedAt = o.optLong("updatedAt", exportedAt)
                )
            )
        }

        val finances = mutableListOf<FinanceEntryEntity>()
        val financesArr = root.optJSONArray("finances") ?: JSONArray()
        for (i in 0 until financesArr.length()) {
            val o = financesArr.getJSONObject(i)
            val amount = o.optDouble("amount", 0.0)
            if (amount <= 0.0 || amount.isNaN() || amount.isInfinite()) continue
            val direction = FinanceDirection.fromCode(o.optString("direction", "DEPENSE")).code
            finances.add(
                FinanceEntryEntity(
                    id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                    seasonId = o.optString("seasonId", seasons.firstOrNull()?.id ?: ""),
                    direction = direction,
                    category = SecurityUtils.sanitizeInput(o.optString("category", "Autre"), 80)
                        .ifBlank { "Autre" },
                    amount = Math.round(amount * 100.0) / 100.0,
                    date = SecurityUtils.sanitizeInput(o.optString("date", SecurityUtils.todayIso()), 20)
                        .ifBlank { SecurityUtils.todayIso() },
                    detail = SecurityUtils.sanitizeInput(o.optString("detail", ""), 240),
                    updatedAt = o.optLong("updatedAt", exportedAt)
                )
            )
        }

        val tombstones = mutableListOf<DeletedRecordEntity>()
        val tombstonesArr = root.optJSONArray("tombstones") ?: JSONArray()
        for (i in 0 until tombstonesArr.length()) {
            val o = tombstonesArr.getJSONObject(i)
            val recordId = o.optString("recordId", "")
            if (recordId.isBlank()) continue
            tombstones.add(
                DeletedRecordEntity(
                    recordId = recordId,
                    entityType = SecurityUtils.sanitizeInput(o.optString("entityType", "MEMBER"), 20),
                    seasonId = o.optString("seasonId", ""),
                    deletedAt = o.optLong("deletedAt", exportedAt)
                )
            )
        }

        if (seasons.isEmpty()) {
            throw IllegalArgumentException("Aucune saison trouvée dans ce fichier JSON.")
        }

        return BackupPayload(
            version = version,
            exportedAt = exportedAt,
            seasons = seasons,
            members = members,
            payments = payments,
            finances = finances,
            tombstones = tombstones
        )
    }

    /**
     * Merges an imported backup from another phone without losing data or creating duplicates:
     * - Respects deletions via tombstones (latest deletedAt >= updatedAt wins).
     * - Deduplicates seasons by label and members by ID or (season + normalized name + birthDate).
     * - Renumbers colliding matricules across distinct members in the same season.
     * - Flags potential duplicate payments (same amount/date/rubrique or total exceeding tariff).
     */
    fun mergeBackups(
        localSeasons: List<SeasonEntity>,
        localMembers: List<MemberEntity>,
        localPayments: List<PaymentEntity>,
        localFinances: List<FinanceEntryEntity>,
        localTombstones: List<DeletedRecordEntity>,
        incoming: BackupPayload
    ): MergeResult {
        // 1. Merge tombstones (keep latest deletedAt per recordId)
        val mergedTombstones = mutableMapOf<String, DeletedRecordEntity>()
        (localTombstones + incoming.tombstones).forEach { t ->
            val existing = mergedTombstones[t.recordId]
            if (existing == null || t.deletedAt > existing.deletedAt) {
                mergedTombstones[t.recordId] = t
            }
        }

        fun isDeleted(id: String, updatedAt: Long): Boolean {
            val tomb = mergedTombstones[id] ?: return false
            return tomb.deletedAt >= updatedAt
        }

        // 2. Merge seasons (map incoming seasonId -> canonical seasonId by ID or normalized label)
        val mergedSeasons = mutableMapOf<String, SeasonEntity>()
        val seasonLabelToId = mutableMapOf<String, String>()
        val seasonIdMap = mutableMapOf<String, String>()
        var addedSeasons = 0
        var mergedSeasonCount = 0

        localSeasons.forEach { s ->
            mergedSeasons[s.id] = s
            seasonLabelToId[SecurityUtils.normalizeForSearch(s.label)] = s.id
            seasonIdMap[s.id] = s.id
        }

        incoming.seasons.forEach { inc ->
            val normLabel = SecurityUtils.normalizeForSearch(inc.label)
            val existingById = mergedSeasons[inc.id]
            val existingByLabelId = seasonLabelToId[normLabel]

            when {
                existingById != null -> {
                    seasonIdMap[inc.id] = existingById.id
                    if (inc.updatedAt > existingById.updatedAt) {
                        mergedSeasons[existingById.id] = inc.copy(id = existingById.id)
                    }
                    mergedSeasonCount++
                }
                existingByLabelId != null -> {
                    seasonIdMap[inc.id] = existingByLabelId
                    val localS = mergedSeasons[existingByLabelId]!!
                    if (inc.updatedAt > localS.updatedAt) {
                        mergedSeasons[existingByLabelId] = inc.copy(id = existingByLabelId)
                    }
                    mergedSeasonCount++
                }
                else -> {
                    mergedSeasons[inc.id] = inc
                    seasonLabelToId[normLabel] = inc.id
                    seasonIdMap[inc.id] = inc.id
                    addedSeasons++
                }
            }
        }

        // 3. Merge members with tombstone filtering, deduplication & matricule renumbering
        val mergedMembers = mutableMapOf<String, MemberEntity>()
        val memberIdMap = mutableMapOf<String, String>()
        val nameBirthIndex = mutableMapOf<String, String>() // "seasonId|normName|birthDate" -> memberId
        val usedMatriculesBySeason = mutableMapOf<String, MutableSet<String>>()
        val renumbered = mutableListOf<String>()

        var addedMembers = 0
        var updatedMembers = 0
        var skippedDeletedMembers = 0
        var deduplicatedMembers = 0

        fun memberKey(seasonId: String, name: String, birthDate: String): String? {
            if (birthDate.isBlank()) return null
            return "$seasonId|${SecurityUtils.normalizeForSearch(name)}|${birthDate.trim()}"
        }

        fun registerMatricule(seasonId: String, matricule: String) {
            usedMatriculesBySeason.getOrPut(seasonId) { mutableSetOf() }
                .add(matricule.uppercase())
        }

        fun allocateUniqueMatricule(seasonId: String): String {
            val used = usedMatriculesBySeason.getOrPut(seasonId) { mutableSetOf() }
            val existingMax = used.mapNotNull { SecurityUtils.parseMatriculeNumber(it) }.maxOrNull() ?: 0
            var candidateNum = existingMax + 1
            var candidate = SecurityUtils.formatMatricule(candidateNum)
            while (candidate.uppercase() in used) {
                candidateNum++
                candidate = SecurityUtils.formatMatricule(candidateNum)
            }
            used.add(candidate.uppercase())
            return candidate
        }

        // Seed with surviving local members
        localMembers.forEach { m ->
            if (isDeleted(m.id, m.updatedAt)) {
                skippedDeletedMembers++
            } else {
                mergedMembers[m.id] = m
                memberIdMap[m.id] = m.id
                registerMatricule(m.seasonId, m.matricule)
                memberKey(m.seasonId, m.fullName, m.birthDate)?.let { k ->
                    nameBirthIndex[k] = m.id
                }
            }
        }

        // Merge incoming members
        incoming.members.forEach { rawInc ->
            if (isDeleted(rawInc.id, rawInc.updatedAt)) {
                skippedDeletedMembers++
                return@forEach
            }
            val canonicalSeasonId = seasonIdMap[rawInc.seasonId] ?: rawInc.seasonId
            val inc = rawInc.copy(seasonId = canonicalSeasonId)

            val existingById = mergedMembers[inc.id]
            val dedupKey = memberKey(inc.seasonId, inc.fullName, inc.birthDate)
            val existingByIdentityId = dedupKey?.let { nameBirthIndex[it] }

            when {
                existingById != null -> {
                    memberIdMap[inc.id] = existingById.id
                    if (inc.updatedAt > existingById.updatedAt) {
                        mergedMembers[existingById.id] = inc.copy(
                            id = existingById.id,
                            matricule = existingById.matricule // preserve established matricule
                        )
                        updatedMembers++
                    }
                }
                existingByIdentityId != null -> {
                    val localM = mergedMembers[existingByIdentityId]!!
                    memberIdMap[inc.id] = localM.id
                    deduplicatedMembers++
                    if (inc.updatedAt > localM.updatedAt) {
                        mergedMembers[localM.id] = inc.copy(
                            id = localM.id,
                            matricule = localM.matricule
                        )
                        updatedMembers++
                    }
                }
                else -> {
                    val used = usedMatriculesBySeason.getOrPut(inc.seasonId) { mutableSetOf() }
                    var finalMatricule = inc.matricule.uppercase()
                    if (finalMatricule in used) {
                        val newMat = allocateUniqueMatricule(inc.seasonId)
                        renumbered.add("${inc.fullName} : ${inc.matricule} → $newMat")
                        finalMatricule = newMat
                    } else {
                        used.add(finalMatricule)
                    }
                    val finalMember = inc.copy(matricule = finalMatricule)
                    mergedMembers[finalMember.id] = finalMember
                    memberIdMap[rawInc.id] = finalMember.id
                    dedupKey?.let { nameBirthIndex[it] = finalMember.id }
                    addedMembers++
                }
            }
        }

        // 4. Merge payments with tombstone checks & duplicate detection
        val mergedPayments = mutableMapOf<String, PaymentEntity>()
        var addedPayments = 0
        var updatedPayments = 0
        var skippedDeletedPayments = 0

        localPayments.forEach { p ->
            if (isDeleted(p.id, p.updatedAt) || p.memberId !in mergedMembers) {
                if (isDeleted(p.id, p.updatedAt)) skippedDeletedPayments++
            } else {
                mergedPayments[p.id] = p
            }
        }

        incoming.payments.forEach { rawInc ->
            if (isDeleted(rawInc.id, rawInc.updatedAt)) {
                skippedDeletedPayments++
                return@forEach
            }
            val canonicalMemberId = memberIdMap[rawInc.memberId]
            if (canonicalMemberId == null || canonicalMemberId !in mergedMembers) {
                skippedDeletedPayments++
                return@forEach
            }
            val canonicalSeasonId = seasonIdMap[rawInc.seasonId]
                ?: mergedMembers[canonicalMemberId]?.seasonId
                ?: rawInc.seasonId

            val inc = rawInc.copy(
                seasonId = canonicalSeasonId,
                memberId = canonicalMemberId
            )

            val existing = mergedPayments[inc.id]
            if (existing != null) {
                if (inc.updatedAt > existing.updatedAt) {
                    mergedPayments[inc.id] = inc
                    updatedPayments++
                }
            } else {
                mergedPayments[inc.id] = inc
                addedPayments++
            }
        }

        // Detect potential duplicate payments & overpayments
        val duplicateWarnings = mutableListOf<String>()
        val paymentsByMemberAndFee = mergedPayments.values.groupBy { it.memberId to it.feeKey }
        paymentsByMemberAndFee.forEach { (key, list) ->
            if (list.size < 2) return@forEach
            val (memberId, feeCode) = key
            val member = mergedMembers[memberId] ?: return@forEach
            val season = mergedSeasons[member.seasonId]
            val feeKey = FeeKey.fromCode(feeCode)
            val feeLabel = feeKey?.label ?: feeCode

            // Exact same (amount, date) duplicates
            val exactDupGroups = list.groupBy { "${it.date}|${Math.round(it.amount * 100)}" }
                .filter { it.value.size > 1 }
            exactDupGroups.forEach { (_, dups) ->
                val sample = dups.first()
                duplicateWarnings.add(
                    "${member.matricule} ${member.fullName} — $feeLabel : ${dups.size} paiements identiques de ${SecurityUtils.formatDh(sample.amount)} le ${SecurityUtils.isoToDisplayDate(sample.date)}"
                )
            }

            // Overpayment above tariff
            if (season != null && feeKey != null && !member.exempt) {
                val expected = BillingCalculator.expectedAmount(season, feeKey)
                val totalPaid = list.sumOf { it.amount }
                if (totalPaid > expected + 0.01 && exactDupGroups.isEmpty()) {
                    duplicateWarnings.add(
                        "${member.matricule} ${member.fullName} — $feeLabel : total payé ${SecurityUtils.formatDh(totalPaid)} supérieur au tarif (${SecurityUtils.formatDh(expected)})"
                    )
                }
            }
        }

        // 5. Merge finance entries
        val mergedFinances = mutableMapOf<String, FinanceEntryEntity>()
        val financeFingerprints = mutableSetOf<String>()
        var addedFinances = 0
        var updatedFinances = 0
        var skippedDeletedFinances = 0

        fun financeFingerprint(f: FinanceEntryEntity): String {
            return "${f.seasonId}|${f.direction}|${SecurityUtils.normalizeForSearch(f.category)}|${Math.round(f.amount * 100)}|${f.date}|${SecurityUtils.normalizeForSearch(f.detail)}"
        }

        localFinances.forEach { f ->
            if (isDeleted(f.id, f.updatedAt)) {
                skippedDeletedFinances++
            } else {
                mergedFinances[f.id] = f
                financeFingerprints.add(financeFingerprint(f))
            }
        }

        incoming.finances.forEach { rawInc ->
            if (isDeleted(rawInc.id, rawInc.updatedAt)) {
                skippedDeletedFinances++
                return@forEach
            }
            val canonicalSeasonId = seasonIdMap[rawInc.seasonId] ?: rawInc.seasonId
            val inc = rawInc.copy(seasonId = canonicalSeasonId)
            val existing = mergedFinances[inc.id]
            when {
                existing != null -> {
                    if (inc.updatedAt > existing.updatedAt) {
                        mergedFinances[inc.id] = inc
                        updatedFinances++
                    }
                }
                financeFingerprint(inc) in financeFingerprints -> {
                    // Already present with identical values -> skip duplicate
                }
                else -> {
                    mergedFinances[inc.id] = inc
                    financeFingerprints.add(financeFingerprint(inc))
                    addedFinances++
                }
            }
        }

        return MergeResult(
            seasons = mergedSeasons.values.sortedByDescending { it.startYear },
            members = mergedMembers.values.toList(),
            payments = mergedPayments.values.toList(),
            finances = mergedFinances.values.toList(),
            tombstones = mergedTombstones.values.toList(),
            report = MergeReport(
                addedSeasons = addedSeasons,
                mergedSeasons = mergedSeasonCount,
                addedMembers = addedMembers,
                updatedMembers = updatedMembers,
                skippedDeletedMembers = skippedDeletedMembers,
                deduplicatedMembers = deduplicatedMembers,
                addedPayments = addedPayments,
                updatedPayments = updatedPayments,
                skippedDeletedPayments = skippedDeletedPayments,
                addedFinances = addedFinances,
                updatedFinances = updatedFinances,
                skippedDeletedFinances = skippedDeletedFinances,
                renumberedMatricules = renumbered,
                duplicatePaymentWarnings = duplicateWarnings
            )
        )
    }
}
