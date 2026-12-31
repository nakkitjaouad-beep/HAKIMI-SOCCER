package com.example.model

/**
 * Age categories supported by Hakimi Soccer.
 */
enum class AgeCategory(val label: String) {
    U8("U8"),
    U9("U9"),
    U10("U10"),
    U11("U11"),
    U12("U12"),
    U13("U13"),
    U14("U14"),
    U15("U15");

    companion object {
        fun fromLabel(value: String): AgeCategory =
            entries.firstOrNull { it.label.equals(value.trim(), ignoreCase = true) } ?: U10
    }
}

/**
 * All billable fee items for a season: 3 fixed fees + 11 monthly fees (Sept -> July).
 */
enum class FeeKey(
    val code: String,
    val label: String,
    val shortLabel: String,
    val isMonthly: Boolean,
    val monthNumber: Int? = null, // Calendar month 1..12
    val seasonOrder: Int // 0..2 fixed, 3..13 monthly (Sept..July)
) {
    INSCRIPTION("INSCRIPTION", "Inscription", "Inscr.", false, null, 0),
    ASSURANCE("ASSURANCE", "Assurance", "Assur.", false, null, 1),
    TENUE("TENUE", "Tenue", "Tenue", false, null, 2),
    SEPT("SEPT", "Septembre", "Sept", true, 9, 3),
    OCT("OCT", "Octobre", "Oct", true, 10, 4),
    NOV("NOV", "Novembre", "Nov", true, 11, 5),
    DEC("DEC", "Décembre", "Déc", true, 12, 6),
    JAN("JAN", "Janvier", "Jan", true, 1, 7),
    FEV("FEV", "Février", "Fév", true, 2, 8),
    MAR("MAR", "Mars", "Mar", true, 3, 9),
    AVR("AVR", "Avril", "Avr", true, 4, 10),
    MAI("MAI", "Mai", "Mai", true, 5, 11),
    JUIN("JUIN", "Juin", "Juin", true, 6, 12),
    JUIL("JUIL", "Juillet", "Juil", true, 7, 13);

    companion object {
        val fixedFees: List<FeeKey> = listOf(INSCRIPTION, ASSURANCE, TENUE)
        val monthlyFees: List<FeeKey> = listOf(SEPT, OCT, NOV, DEC, JAN, FEV, MAR, AVR, MAI, JUIN, JUIL)

        fun fromCode(code: String): FeeKey? =
            entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) }
    }
}

enum class PaymentStatus(val label: String) {
    PAID("Payé"),
    PARTIAL("Partiel"),
    UNPAID("Impayé"),
    EXEMPT("Exonéré")
}

enum class FinanceDirection(val code: String, val label: String) {
    INCOME("RECETTE", "Recette"),
    EXPENSE("DEPENSE", "Dépense");

    companion object {
        fun fromCode(code: String): FinanceDirection =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: EXPENSE
    }
}

object FinanceCategories {
    val expenseTypes = listOf(
        "Terrain / Location",
        "Matériel sportif",
        "Tenues & Équipements",
        "Arbitrage",
        "Transport",
        "Compétition / Tournoi",
        "Assurance club",
        "Administration",
        "Autre dépense"
    )

    val incomeTypes = listOf(
        "Subvention",
        "Don / Sponsoring",
        "Tournoi / Événement",
        "Vente équipement",
        "Autre recette"
    )
}

data class FeeItemBreakdown(
    val feeKey: FeeKey,
    val expected: Double,
    val paid: Double,
    val remaining: Double,
    val status: PaymentStatus,
    val isDueNow: Boolean
)

data class MemberBillingSummary(
    val memberId: String,
    val feeBreakdowns: List<FeeItemBreakdown>,
    val overdueTotal: Double,
    val annualExpectedTotal: Double,
    val totalPaid: Double,
    val annualRemainingTotal: Double,
    val currentMonthRemaining: Double,
    val currentMonthStatus: PaymentStatus
)

data class MergeReport(
    val addedSeasons: Int = 0,
    val mergedSeasons: Int = 0,
    val addedMembers: Int = 0,
    val updatedMembers: Int = 0,
    val skippedDeletedMembers: Int = 0,
    val deduplicatedMembers: Int = 0,
    val addedPayments: Int = 0,
    val updatedPayments: Int = 0,
    val skippedDeletedPayments: Int = 0,
    val addedFinances: Int = 0,
    val updatedFinances: Int = 0,
    val skippedDeletedFinances: Int = 0,
    val renumberedMatricules: List<String> = emptyList(),
    val duplicatePaymentWarnings: List<String> = emptyList()
)

enum class InsuranceFilter(val label: String) {
    ALL("Tous"),
    INSURED("Assurés"),
    UNINSURED("Non assurés")
}
