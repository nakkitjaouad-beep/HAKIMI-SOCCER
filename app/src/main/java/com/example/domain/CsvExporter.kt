package com.example.domain

import com.example.data.FinanceEntryEntity
import com.example.data.MemberEntity
import com.example.data.PaymentEntity
import com.example.data.SeasonEntity
import com.example.model.FeeKey
import com.example.model.FinanceDirection
import com.example.model.SecurityUtils

object CsvExporter {

    /**
     * Generates an Excel-compatible French CSV (UTF-8 BOM + semicolon separator)
     * with formula injection protection.
     */
    fun exportSeasonToCsv(
        season: SeasonEntity,
        members: List<MemberEntity>,
        payments: List<PaymentEntity>,
        finances: List<FinanceEntryEntity>
    ): String {
        val sb = StringBuilder()
        // UTF-8 BOM for Microsoft Excel compatibility with French accents
        sb.append('\uFEFF')

        fun row(vararg cells: String) {
            sb.append(cells.joinToString(";") { SecurityUtils.escapeCsvCell(it) })
            sb.append("\r\n")
        }

        row("HAKIMI SOCCER - جمعية حكيمي سوكر لكرة القدم")
        row("Saison", season.label)
        row()

        // Members summary table
        row(
            "Matricule",
            "Nom complet",
            "Date de naissance",
            "Catégorie",
            "Parent / Tuteur",
            "Téléphone",
            "Assuré",
            "Certificat scolaire",
            "Exonéré",
            *FeeKey.entries.sortedBy { it.seasonOrder }.map { "${it.label} (payé DH)" }.toTypedArray(),
            "Total payé (DH)",
            "Impayés échus (DH)"
        )

        members.sortedBy { it.matricule }.forEach { member ->
            val summary = BillingCalculator.computeMemberSummary(member, payments, season)
            val paidCells = summary.feeBreakdowns.map { formatNumberForCsv(it.paid) }.toTypedArray()
            row(
                member.matricule,
                member.fullName,
                SecurityUtils.isoToDisplayDate(member.birthDate),
                member.category,
                member.parentName,
                member.phone,
                if (member.insured) "Oui" else "Non",
                if (member.schoolCertificate) "Oui" else "Non",
                if (member.exempt) "Oui" else "Non",
                *paidCells,
                formatNumberForCsv(summary.totalPaid),
                formatNumberForCsv(summary.overdueTotal)
            )
        }

        row()
        row("FINANCES MANUELLES")
        row("Date", "Direction", "Type", "Montant (DH)", "Détail")
        finances.sortedByDescending { it.date }.forEach { f ->
            row(
                SecurityUtils.isoToDisplayDate(f.date),
                FinanceDirection.fromCode(f.direction).label,
                f.category,
                formatNumberForCsv(f.amount),
                f.detail
            )
        }

        row()
        val autoIncome = payments.sumOf { it.amount }
        val manualIncome = finances.filter { it.direction == FinanceDirection.INCOME.code }.sumOf { it.amount }
        val expenses = finances.filter { it.direction == FinanceDirection.EXPENSE.code }.sumOf { it.amount }
        val balance = autoIncome + manualIncome - expenses
        row("SYNTHÈSE FINANCIÈRE")
        row("Cotisations et frais (auto)", formatNumberForCsv(autoIncome))
        row("Autres recettes", formatNumberForCsv(manualIncome))
        row("Total dépenses", formatNumberForCsv(expenses))
        row("Solde actuel (DH)", formatNumberForCsv(balance))

        return sb.toString()
    }

    private fun formatNumberForCsv(value: Double): String {
        val rounded = Math.round(value * 100.0) / 100.0
        val whole = Math.round(rounded)
        return if (Math.abs(rounded - whole.toDouble()) < 0.001) {
            whole.toString()
        } else {
            rounded.toString().replace('.', ',')
        }
    }
}
