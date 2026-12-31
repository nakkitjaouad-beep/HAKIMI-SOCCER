package com.example

import com.example.data.DeletedRecordEntity
import com.example.data.MemberEntity
import com.example.data.PaymentEntity
import com.example.data.SeasonEntity
import com.example.domain.BackupJsonEngine
import com.example.domain.BillingCalculator
import com.example.domain.CsvExporter
import com.example.model.FeeKey
import com.example.model.SecurityUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
class HakimiBusinessLogicTest {

    private fun calOf(year: Int, month1Based: Int, day: Int = 15): Calendar {
        return Calendar.getInstance().apply {
            set(year, month1Based - 1, day, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    @Test
    fun overdue_calculates_fixed_plus_sept_to_current_month_inclusive() {
        val season = SeasonEntity(
            id = "s1",
            label = "2026/2027",
            startYear = 2026,
            inscriptionFee = 300.0,
            assuranceFee = 100.0,
            tenueFee = 100.0,
            monthlyFee = 100.0
        )
        val member = MemberEntity(
            id = "m1",
            seasonId = "s1",
            matricule = "HS0001",
            fullName = "Ahmed Benali",
            category = "U9"
        )
        val payments = listOf(
            PaymentEntity(id = "p1", seasonId = "s1", memberId = "m1", feeKey = FeeKey.INSCRIPTION.code, amount = 150.0, date = "2026-09-10"),
            PaymentEntity(id = "p2", seasonId = "s1", memberId = "m1", feeKey = FeeKey.SEPT.code, amount = 100.0, date = "2026-09-12")
        )
        // Dec 2026 -> Fixed (300+100+100=500) + Sept, Oct, Nov, Dec (4*100=400) = 900 expected due; paid 250 -> 650 overdue
        val summary = BillingCalculator.computeMemberSummary(member, payments, season, calOf(2026, 12, 31))
        assertEquals(650.0, summary.overdueTotal, 0.001)
        assertEquals(100.0, summary.currentMonthRemaining, 0.001)
        assertEquals(250.0, summary.totalPaid, 0.001)

        // Exempt member always has 0 overdue
        val exemptSummary = BillingCalculator.computeMemberSummary(member.copy(exempt = true), emptyList(), season, calOf(2026, 12, 31))
        assertEquals(0.0, exemptSummary.overdueTotal, 0.001)
        assertEquals(0.0, exemptSummary.currentMonthRemaining, 0.001)
    }

    @Test
    fun search_ignores_accents_and_matches_short_matricule() {
        assertTrue(SecurityUtils.matchesMemberQuery("mehdi", "El Méhdi Chérif", "HS0001"))
        assertTrue(SecurityUtils.matchesMemberQuery("cherif", "El Méhdi Chérif", "HS0001"))
        assertTrue(SecurityUtils.matchesMemberQuery("1", "El Méhdi Chérif", "HS0001"))
        assertTrue(SecurityUtils.matchesMemberQuery("hs0001", "El Méhdi Chérif", "HS0001"))
        assertFalse(SecurityUtils.matchesMemberQuery("2", "El Méhdi Chérif", "HS0001"))
    }

    @Test
    fun sanitizeInput_strips_html_and_scripts_preserving_accents_and_arabic() {
        val raw = "<script>alert(1)</script><b>Éléve</b> حكيمي"
        val clean = SecurityUtils.sanitizeInput(raw)
        assertFalse(clean.contains("<"))
        assertFalse(clean.contains("script"))
        assertTrue(clean.contains("Éléve"))
        assertTrue(clean.contains("حكيمي"))
    }

    @Test
    fun json_merge_respects_tombstones_renumbers_matricules_and_flags_duplicate_payments() {
        val sLocal = SeasonEntity(id = "s-local", label = "2026/2027", startYear = 2026, updatedAt = 100L)
        val m1 = MemberEntity(id = "m1", seasonId = "s-local", matricule = "HS0001", fullName = "Youssef Idrissi", category = "U10", updatedAt = 100L)
        val p1 = PaymentEntity(id = "p1", seasonId = "s-local", memberId = "m1", feeKey = FeeKey.OCT.code, amount = 100.0, date = "2026-10-05", updatedAt = 100L)
        val deletedTombstone = DeletedRecordEntity(recordId = "m-del", entityType = "MEMBER", seasonId = "s-local", deletedAt = 500L)

        // Incoming backup from another phone
        val sInc = SeasonEntity(id = "s-other", label = "2026/2027", startYear = 2026, updatedAt = 100L)
        val mDeletedOnLocal = MemberEntity(id = "m-del", seasonId = "s-other", matricule = "HS0002", fullName = "Supprime Test", category = "U10", updatedAt = 200L)
        val mColliding = MemberEntity(id = "m-new", seasonId = "s-other", matricule = "HS0001", fullName = "Karim Tazi", category = "U10", updatedAt = 300L)
        val pDuplicate = PaymentEntity(id = "p2", seasonId = "s-other", memberId = "m1", feeKey = FeeKey.OCT.code, amount = 100.0, date = "2026-10-05", updatedAt = 300L)

        val incomingJson = BackupJsonEngine.exportToJson(
            seasons = listOf(sInc),
            members = listOf(m1, mDeletedOnLocal, mColliding),
            payments = listOf(pDuplicate),
            finances = emptyList(),
            tombstones = emptyList(),
            exportedAt = 400L
        )
        val payload = BackupJsonEngine.parseFromJson(incomingJson)
        val result = BackupJsonEngine.mergeBackups(
            localSeasons = listOf(sLocal),
            localMembers = listOf(m1),
            localPayments = listOf(p1),
            localFinances = emptyList(),
            localTombstones = listOf(deletedTombstone),
            incoming = payload
        )

        // Deleted member must stay deleted
        assertTrue(result.members.none { it.id == "m-del" })
        // Colliding member must be renumbered to HS0002
        val karim = result.members.first { it.id == "m-new" }
        assertEquals("HS0002", karim.matricule)
        assertEquals(1, result.report.renumberedMatricules.size)
        // Duplicate Oct payment must be flagged
        assertEquals(1, result.report.duplicatePaymentWarnings.size)
    }

    @Test
    fun csv_export_has_bom_and_neutralizes_formula_injection() {
        val season = SeasonEntity(id = "s1", label = "2026/2027", startYear = 2026)
        val member = MemberEntity(id = "m1", seasonId = "s1", matricule = "HS0001", fullName = "=CMD|'/C calc'!A0", category = "U9")
        val csv = CsvExporter.exportSeasonToCsv(season, listOf(member), emptyList(), emptyList())
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("'=CMD"))
        assertTrue(csv.contains(";"))
    }

    @Test
    fun category_auto_detection_matches_season_2026_2027() {
        val seasonStart = 2026
        assertEquals("U8", BillingCalculator.suggestCategoryFromBirthDate("2019", seasonStart))
        assertEquals("U9", BillingCalculator.suggestCategoryFromBirthDate("15/03/2018", seasonStart))
        assertEquals("U10", BillingCalculator.suggestCategoryFromBirthDate("2017-07-01", seasonStart))
        assertEquals("U11", BillingCalculator.suggestCategoryFromBirthDate("02/11/2016", seasonStart))
        assertEquals("U12", BillingCalculator.suggestCategoryFromBirthDate("2015", seasonStart))
        assertEquals("U13", BillingCalculator.suggestCategoryFromBirthDate("2014-01-20", seasonStart))
        assertEquals("U14", BillingCalculator.suggestCategoryFromBirthDate("10/10/2013", seasonStart))
        assertEquals("U15", BillingCalculator.suggestCategoryFromBirthDate("2012", seasonStart))
        assertEquals(null, BillingCalculator.suggestCategoryFromBirthDate("15/03/20", seasonStart))
    }
}
