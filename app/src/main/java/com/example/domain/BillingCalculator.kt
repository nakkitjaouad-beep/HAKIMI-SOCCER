package com.example.domain

import com.example.data.MemberEntity
import com.example.data.PaymentEntity
import com.example.data.SeasonEntity
import com.example.model.FeeItemBreakdown
import com.example.model.FeeKey
import com.example.model.MemberBillingSummary
import com.example.model.PaymentStatus
import java.util.Calendar

object BillingCalculator {

    fun parseStartYear(label: String): Int {
        val match = Regex("(\\d{4})").find(label)
        return match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: currentSeasonStartYear()
    }

    fun currentSeasonStartYear(cal: Calendar = Calendar.getInstance()): Int {
        val year = cal.get(Calendar.YEAR)
        val month1Based = cal.get(Calendar.MONTH) + 1
        // Season runs Sept -> July. In Aug..Dec start year is current year; in Jan..July it is year - 1.
        return if (month1Based >= 8) year else year - 1
    }

    fun defaultSeasonLabel(cal: Calendar = Calendar.getInstance()): String {
        val start = currentSeasonStartYear(cal)
        return "$start/${start + 1}"
    }

    /**
     * Returns the list of monthly FeeKeys that are already due up to and including [now].
     * For example, in December 2026 for season 2026/2027: SEPT, OCT, NOV, DEC.
     */
    fun dueMonthlyFees(season: SeasonEntity, now: Calendar = Calendar.getInstance()): List<FeeKey> {
        val currentYear = now.get(Calendar.YEAR)
        val currentMonth = now.get(Calendar.MONTH) + 1 // 1..12
        val ym = currentYear * 100 + currentMonth
        val seasonStartYm = season.startYear * 100 + 9 // September of startYear
        val seasonEndYm = (season.startYear + 1) * 100 + 7 // July of startYear + 1

        return when {
            ym < seasonStartYm -> emptyList()
            ym >= seasonEndYm -> FeeKey.monthlyFees
            currentMonth >= 9 -> FeeKey.monthlyFees.filter { (it.monthNumber ?: 0) in 9..currentMonth }
            else -> {
                // Jan..June of startYear + 1
                FeeKey.monthlyFees.filter {
                    val m = it.monthNumber ?: 0
                    m >= 9 || m <= currentMonth
                }
            }
        }
    }

    /**
     * Returns the FeeKey representing the current active month for this season,
     * falling back to SEPT (if before season) or JUIL (if after season) for dashboard display.
     */
    fun currentMonthFeeKey(season: SeasonEntity, now: Calendar = Calendar.getInstance()): FeeKey {
        val currentMonth = now.get(Calendar.MONTH) + 1
        return FeeKey.monthlyFees.firstOrNull { it.monthNumber == currentMonth }
            ?: if (currentMonth == 8) FeeKey.SEPT else FeeKey.JUIL
    }

    fun isCurrentMonthInSeason(season: SeasonEntity, now: Calendar = Calendar.getInstance()): Boolean {
        val currentYear = now.get(Calendar.YEAR)
        val currentMonth = now.get(Calendar.MONTH) + 1
        val ym = currentYear * 100 + currentMonth
        val startYm = season.startYear * 100 + 9
        val endYm = (season.startYear + 1) * 100 + 7
        return ym in startYm..endYm
    }

    fun expectedAmount(season: SeasonEntity, feeKey: FeeKey): Double {
        return when (feeKey) {
            FeeKey.INSCRIPTION -> season.inscriptionFee
            FeeKey.ASSURANCE -> season.assuranceFee
            FeeKey.TENUE -> season.tenueFee
            else -> season.monthlyFee
        }.coerceAtLeast(0.0)
    }

    fun computeMemberSummary(
        member: MemberEntity,
        payments: List<PaymentEntity>,
        season: SeasonEntity,
        now: Calendar = Calendar.getInstance()
    ): MemberBillingSummary {
        val dueMonths = dueMonthlyFees(season, now).toSet()
        val currentMonth = currentMonthFeeKey(season, now)

        val paidByFee: Map<FeeKey, Double> = payments
            .filter { it.memberId == member.id && it.seasonId == season.id }
            .mapNotNull { p ->
                val fk = FeeKey.fromCode(p.feeKey) ?: return@mapNotNull null
                fk to p.amount
            }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, amounts) -> round2(amounts.sum()) }

        val breakdowns = FeeKey.entries.sortedBy { it.seasonOrder }.map { feeKey ->
            val expected = expectedAmount(season, feeKey)
            val paid = paidByFee[feeKey] ?: 0.0
            val isDue = !feeKey.isMonthly || feeKey in dueMonths

            if (member.exempt) {
                FeeItemBreakdown(
                    feeKey = feeKey,
                    expected = 0.0,
                    paid = paid,
                    remaining = 0.0,
                    status = PaymentStatus.EXEMPT,
                    isDueNow = isDue
                )
            } else {
                val remaining = round2((expected - paid).coerceAtLeast(0.0))
                val status = when {
                    expected <= 0.0 || remaining <= 0.009 -> PaymentStatus.PAID
                    paid > 0.009 -> PaymentStatus.PARTIAL
                    else -> PaymentStatus.UNPAID
                }
                FeeItemBreakdown(
                    feeKey = feeKey,
                    expected = expected,
                    paid = paid,
                    remaining = remaining,
                    status = status,
                    isDueNow = isDue
                )
            }
        }

        val overdue = if (member.exempt) {
            0.0
        } else {
            round2(breakdowns.filter { it.isDueNow }.sumOf { it.remaining })
        }

        val annualExpected = if (member.exempt) 0.0 else round2(breakdowns.sumOf { it.expected })
        val totalPaid = round2(breakdowns.sumOf { it.paid })
        val annualRemaining = if (member.exempt) 0.0 else round2(breakdowns.sumOf { it.remaining })
        val currentMonthBreakdown = breakdowns.firstOrNull { it.feeKey == currentMonth }

        return MemberBillingSummary(
            memberId = member.id,
            feeBreakdowns = breakdowns,
            overdueTotal = overdue,
            annualExpectedTotal = annualExpected,
            totalPaid = totalPaid,
            annualRemainingTotal = annualRemaining,
            currentMonthRemaining = currentMonthBreakdown?.remaining ?: 0.0,
            currentMonthStatus = currentMonthBreakdown?.status
                ?: if (member.exempt) PaymentStatus.EXEMPT else PaymentStatus.UNPAID
        )
    }

    fun nextMatricule(existingMembers: List<MemberEntity>): String {
        val maxNum = existingMembers.mapNotNull { member ->
            com.example.model.SecurityUtils.parseMatriculeNumber(member.matricule)
        }.maxOrNull() ?: 0
        return com.example.model.SecurityUtils.formatMatricule(maxNum + 1)
    }

    fun suggestCategoryFromBirthDate(
        rawBirthDate: String,
        seasonStartYear: Int = currentSeasonStartYear()
    ): String? {
        val text = rawBirthDate.trim()
        val yearMatch = Regex("(?<!\\d)((?:19|20)\\d{2})(?!\\d)").find(text) ?: return null
        val birthYear = yearMatch.groupValues[1].toIntOrNull() ?: return null
        val seasonRefYear = seasonStartYear + 1 // e.g., 2027 for season 2026/2027
        val ageGroup = seasonRefYear - birthYear
        return when {
            ageGroup <= 8 -> "U8"
            ageGroup == 9 -> "U9"
            ageGroup == 10 -> "U10"
            ageGroup == 11 -> "U11"
            ageGroup == 12 -> "U12"
            ageGroup == 13 -> "U13"
            ageGroup == 14 -> "U14"
            else -> "U15"
        }
    }

    /**
     * Converts typed DD/MM/YYYY or DD-MM-YYYY into ISO YYYY-MM-DD for consistent storage.
     * Leaves ISO dates or year-only values intact.
     */
    fun normalizeBirthDateForStorage(rawInput: String): String {
        val trimmed = rawInput.trim()
        val dmy = Regex("^(\\d{1,2})[/\\-.](\\d{1,2})[/\\-.](\\d{4})$").matchEntire(trimmed)
        if (dmy != null) {
            val d = dmy.groupValues[1].padStart(2, '0')
            val m = dmy.groupValues[2].padStart(2, '0')
            val y = dmy.groupValues[3]
            return "$y-$m-$d"
        }
        return com.example.model.SecurityUtils.sanitizeInput(trimmed, 20)
    }

    private fun round2(value: Double): Double = Math.round(value * 100.0) / 100.0
}
