package com.example.domain

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import com.example.R
import com.example.data.MemberEntity
import com.example.data.PaymentEntity
import com.example.data.SeasonEntity
import com.example.model.FeeKey
import com.example.model.MemberBillingSummary
import com.example.model.PaymentStatus
import com.example.model.SecurityUtils
import java.io.File
import java.io.FileOutputStream

/**
 * Native Android PdfDocument printer for a member's official Hakimi Soccer card & payment ledger.
 * Zero WebView / HTML rendering -> immune to HTML/XSS injection.
 */
object MemberPdfPrinter {

    fun printMemberSheet(
        context: Context,
        member: MemberEntity,
        season: SeasonEntity,
        summary: MemberBillingSummary,
        payments: List<PaymentEntity>,
        customLogoPath: String?
    ) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val jobName = "HakimiSoccer_${member.matricule}_${season.label.replace('/', '-')}"

        val logoBitmap = loadLogoBitmap(context, customLogoPath)
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder("$jobName.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(1)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                val doc = PdfDocument()
                try {
                    val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 portrait
                    val page = doc.startPage(pageInfo)
                    drawSheet(page.canvas, member, season, summary, payments, logoBitmap)
                    doc.finishPage(page)

                    FileOutputStream(destination.fileDescriptor).use { out ->
                        doc.writeTo(out)
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                } finally {
                    doc.close()
                }
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build())
    }

    private fun loadLogoBitmap(context: Context, customLogoPath: String?): Bitmap? {
        return try {
            if (!customLogoPath.isNullOrBlank()) {
                val f = File(customLogoPath)
                if (f.exists()) {
                    return BitmapFactory.decodeFile(f.absolutePath)
                }
            }
            BitmapFactory.decodeResource(context.resources, R.drawable.img_hakimi_crest)
        } catch (_: Exception) {
            null
        }
    }

    private fun drawSheet(
        canvas: android.graphics.Canvas,
        member: MemberEntity,
        season: SeasonEntity,
        summary: MemberBillingSummary,
        payments: List<PaymentEntity>,
        logo: Bitmap?
    ) {
        val navy = Color.parseColor("#0A1F44")
        val gold = Color.parseColor("#D4A755")
        val lightBg = Color.parseColor("#F4F6FA")
        val textDark = Color.parseColor("#0A1F44")
        val textMuted = Color.parseColor("#475569")
        val green = Color.parseColor("#15803D")
        val red = Color.parseColor("#B91C1C")
        val amber = Color.parseColor("#B45309")

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Header banner
        fillPaint.color = navy
        canvas.drawRect(0f, 0f, 595f, 108f, fillPaint)
        fillPaint.color = gold
        canvas.drawRect(0f, 104f, 595f, 108f, fillPaint)

        logo?.let {
            val dest = RectF(28f, 20f, 92f, 84f)
            canvas.drawBitmap(it, null, dest, null)
        }

        textPaint.color = Color.WHITE
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textSize = 20f
        canvas.drawText("HAKIMI SOCCER", 108f, 48f, textPaint)

        textPaint.color = gold
        textPaint.textSize = 14f
        canvas.drawText("جمعية حكيمي سوكر لكرة القدم", 108f, 68f, textPaint)

        textPaint.color = Color.parseColor("#DCE6F5")
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        textPaint.textSize = 11f
        canvas.drawText("Fiche Adhérent — Saison ${season.label}", 108f, 86f, textPaint)

        // Matricule badge on right
        fillPaint.color = gold
        canvas.drawRoundRect(RectF(458f, 34f, 567f, 70f), 8f, 8f, fillPaint)
        textPaint.color = navy
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textSize = 16f
        val matBounds = Rect()
        textPaint.getTextBounds(member.matricule, 0, member.matricule.length, matBounds)
        canvas.drawText(member.matricule, 512.5f - matBounds.width() / 2f, 58f, textPaint)

        // Member info card
        var y = 128f
        fillPaint.color = lightBg
        canvas.drawRoundRect(RectF(28f, y, 567f, y + 96f), 8f, 8f, fillPaint)
        strokePaint.color = Color.parseColor("#D3DCE8")
        canvas.drawRoundRect(RectF(28f, y, 567f, y + 96f), 8f, 8f, strokePaint)

        textPaint.color = textDark
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textSize = 15f
        canvas.drawText(member.fullName, 44f, y + 26f, textPaint)

        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        textPaint.textSize = 11f
        textPaint.color = textMuted
        val birthDisplay = if (member.birthDate.isNotBlank()) SecurityUtils.isoToDisplayDate(member.birthDate) else "—"
        canvas.drawText("Catégorie : ${member.category}   |   Naissance : $birthDisplay", 44f, y + 48f, textPaint)
        canvas.drawText("Parent : ${member.parentName.ifBlank { "—" }}   |   Tél : ${member.phone.ifBlank { "—" }}", 44f, y + 66f, textPaint)

        val flags = "Assuré : ${if (member.insured) "Oui" else "Non"}   |   " +
            "Certificat scolaire : ${if (member.schoolCertificate) "Reçu" else "Manquant"}   |   " +
            "Exonéré : ${if (member.exempt) "Oui" else "Non"}"
        canvas.drawText(flags, 44f, y + 84f, textPaint)

        // Summary KPI strip
        y += 112f
        val kpiW = (539f - 24f) / 3f
        val kpis = listOf(
            Triple("Total payé", SecurityUtils.formatDh(summary.totalPaid), green),
            Triple("Impayés échus", SecurityUtils.formatDh(summary.overdueTotal), if (summary.overdueTotal > 0) red else green),
            Triple("Reste annuel", SecurityUtils.formatDh(summary.annualRemainingTotal), navy)
        )
        kpis.forEachIndexed { idx, (label, value, color) ->
            val x = 28f + idx * (kpiW + 12f)
            fillPaint.color = Color.WHITE
            canvas.drawRoundRect(RectF(x, y, x + kpiW, y + 52f), 6f, 6f, fillPaint)
            strokePaint.color = Color.parseColor("#D3DCE8")
            canvas.drawRoundRect(RectF(x, y, x + kpiW, y + 52f), 6f, 6f, strokePaint)
            textPaint.color = textMuted
            textPaint.textSize = 9.5f
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            canvas.drawText(label, x + 12f, y + 18f, textPaint)
            textPaint.color = color
            textPaint.textSize = 14f
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText(value, x + 12f, y + 39f, textPaint)
        }

        // Fee table
        y += 72f
        textPaint.color = navy
        textPaint.textSize = 12f
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("État des frais et cotisations (${season.label})", 28f, y, textPaint)
        y += 10f

        // Table header
        fillPaint.color = navy
        canvas.drawRect(28f, y, 567f, y + 22f, fillPaint)
        textPaint.color = Color.WHITE
        textPaint.textSize = 9.5f
        canvas.drawText("Rubrique", 38f, y + 14f, textPaint)
        canvas.drawText("Tarif", 220f, y + 14f, textPaint)
        canvas.drawText("Payé", 310f, y + 14f, textPaint)
        canvas.drawText("Reste", 400f, y + 14f, textPaint)
        canvas.drawText("État", 490f, y + 14f, textPaint)
        y += 22f

        summary.feeBreakdowns.forEachIndexed { idx, row ->
            fillPaint.color = if (idx % 2 == 0) Color.WHITE else lightBg
            canvas.drawRect(28f, y, 567f, y + 20f, fillPaint)
            strokePaint.color = Color.parseColor("#E3E8F0")
            canvas.drawLine(28f, y + 20f, 567f, y + 20f, strokePaint)

            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textPaint.color = textDark
            textPaint.textSize = 9.5f
            canvas.drawText(row.feeKey.label, 38f, y + 13.5f, textPaint)
            canvas.drawText(SecurityUtils.formatDh(row.expected), 220f, y + 13.5f, textPaint)
            canvas.drawText(SecurityUtils.formatDh(row.paid), 310f, y + 13.5f, textPaint)
            canvas.drawText(SecurityUtils.formatDh(row.remaining), 400f, y + 13.5f, textPaint)

            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textPaint.color = when (row.status) {
                PaymentStatus.PAID -> green
                PaymentStatus.PARTIAL -> amber
                PaymentStatus.UNPAID -> red
                PaymentStatus.EXEMPT -> textMuted
            }
            canvas.drawText(row.status.label, 490f, y + 13.5f, textPaint)
            y += 20f
        }

        // Payment history
        y += 22f
        textPaint.color = navy
        textPaint.textSize = 12f
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("Historique des paiements (${payments.size})", 28f, y, textPaint)
        y += 12f

        if (payments.isEmpty()) {
            textPaint.color = textMuted
            textPaint.textSize = 10f
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            canvas.drawText("Aucun paiement enregistré pour cette saison.", 38f, y + 12f, textPaint)
        } else {
            payments.sortedByDescending { it.date }.take(12).forEach { p ->
                val label = FeeKey.fromCode(p.feeKey)?.label ?: p.feeKey
                textPaint.color = textDark
                textPaint.textSize = 9.5f
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                val line = "${SecurityUtils.isoToDisplayDate(p.date)} — $label : ${SecurityUtils.formatDh(p.amount)}" +
                    if (p.note.isNotBlank()) " (${p.note})" else ""
                canvas.drawText(line.take(90), 38f, y + 10f, textPaint)
                y += 15f
            }
        }

        // Footer
        textPaint.color = textMuted
        textPaint.textSize = 8.5f
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText(
            "Document généré hors ligne le ${SecurityUtils.formatDateTimeFromMillis(System.currentTimeMillis())} — HAKIMI SOCCER",
            28f,
            815f,
            textPaint
        )
    }
}
