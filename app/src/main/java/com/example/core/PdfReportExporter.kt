package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.ConcernLevel
import com.example.data.PurchaseRecord
import com.example.data.SignRecommendation
import com.example.data.SubscriptionRecord
import com.example.data.UserProfile
import com.example.data.VaultDocument
import com.example.data.WarrantyRecord
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

object PdfReportExporter {

    fun exportAgreementPdfAndShare(context: Context, document: VaultDocument): Result<Unit> = runCatching {
        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 42f
        val contentWidth = pageWidth - margin * 2

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2B2F77")
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#131633")
            textSize = 13f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#333852")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B7280")
            textSize = 9f
        }
        val dividerPaint = Paint().apply {
            color = Color.parseColor("#D3D7EC")
            strokeWidth = 1f
        }

        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
        var page = pdf.startPage(pageInfo)
        var canvas = page.canvas
        var y = 52f

        fun ensureSpace(needed: Float) {
            if (y + needed > pageHeight - 54f) {
                canvas.drawText("Augur Preliminary Assessment Report — Page $pageNumber", margin, pageHeight - 24f, mutedPaint)
                pdf.finishPage(page)
                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                page = pdf.startPage(pageInfo)
                canvas = page.canvas
                y = 52f
            }
        }

        fun drawWrapped(text: String, paint: Paint, lineHeight: Float = 15f) {
            if (text.isBlank()) return
            val words = text.split(Regex("\\s+"))
            var line = StringBuilder()
            for (word in words) {
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (paint.measureText(candidate) > contentWidth) {
                    ensureSpace(lineHeight)
                    canvas.drawText(line.toString(), margin, y, paint)
                    y += lineHeight
                    line = StringBuilder(word)
                } else {
                    line = StringBuilder(candidate)
                }
            }
            if (line.isNotEmpty()) {
                ensureSpace(lineHeight)
                canvas.drawText(line.toString(), margin, y, paint)
                y += lineHeight
            }
        }

        // Header
        canvas.drawText("AUGUR — AGREEMENT RISK REPORT", margin, y, titlePaint)
        y += 22f
        canvas.drawText("See what's coming. Know before you sign.", margin, y, mutedPaint)
        y += 18f
        canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
        y += 20f

        drawWrapped("Document: ${document.title}", headingPaint, 18f)
        val concern = ConcernLevel.fromRaw(document.overallConcernLevel)
        val recommendation = SignRecommendation.fromRaw(document.signRecommendation)
        drawWrapped("Overall Concern Level: ${concern.label}", bodyPaint)
        drawWrapped("Preliminary Recommendation: ${recommendation.headline}", headingPaint, 17f)
        drawWrapped(recommendation.guidance, bodyPaint)
        y += 8f

        if (document.summary.isNotBlank()) {
            drawWrapped("Executive Summary", headingPaint, 18f)
            drawWrapped(document.summary, bodyPaint)
            y += 10f
        }

        if (document.clauses.isNotEmpty()) {
            drawWrapped("Clause-by-Clause Findings (${document.clauses.size})", headingPaint, 18f)
            y += 4f
            document.clauses.forEach { clause ->
                ensureSpace(88f)
                val level = ConcernLevel.fromRaw(clause.concernLevel)
                drawWrapped("${clause.clauseNumber} (Page ${clause.page}) — ${level.label}", headingPaint, 16f)
                if (clause.originalText.isNotBlank()) {
                    drawWrapped("Excerpt: \"${clause.originalText}\"", mutedPaint, 13f)
                }
                drawWrapped("Plain meaning: ${clause.plainExplanation}", bodyPaint)
                if (clause.whyConcerning.isNotBlank()) {
                    drawWrapped("Why it matters: ${clause.whyConcerning}", bodyPaint)
                }
                if (clause.consequences.isNotBlank()) {
                    drawWrapped("Potential impact: ${clause.consequences}", bodyPaint)
                }
                if (clause.suggestedQuestion.isNotBlank()) {
                    drawWrapped("Question to ask: ${clause.suggestedQuestion}", bodyPaint)
                }
                y += 8f
                canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
                y += 12f
            }
        }

        if (document.suspiciousIndicators.isNotEmpty()) {
            ensureSpace(40f)
            drawWrapped("Suspicious-Document Indicators (${document.suspiciousIndicators.size})", headingPaint, 18f)
            document.suspiciousIndicators.forEach { ind ->
                ensureSpace(64f)
                drawWrapped("${ind.indicator} [${ind.severity}]", headingPaint, 16f)
                drawWrapped("Observed text: ${ind.exactText}", mutedPaint, 13f)
                drawWrapped("Reason: ${ind.reason}", bodyPaint)
                drawWrapped("How to verify: ${ind.verificationStep}", bodyPaint)
                y += 8f
            }
        }

        ensureSpace(48f)
        y += 8f
        drawWrapped(
            "IMPORTANT DISCLAIMER: This report is a preliminary AI assessment generated by Augur and is NOT formal legal advice. " +
                "Indicators do not constitute allegations of fraud. Consult a qualified legal advocate for binding legal guidance.",
            mutedPaint,
            13f
        )
        canvas.drawText("Augur Preliminary Assessment Report — Page $pageNumber", margin, pageHeight - 24f, mutedPaint)
        pdf.finishPage(page)

        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val safeName = document.title.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(40).ifBlank { "agreement" }
        val file = File(dir, "augur_report_${safeName}.pdf")
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Augur Report: ${document.title}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share Agreement Report PDF"))
    }

    fun exportUserDataJsonAndShare(
        context: Context,
        profile: UserProfile?,
        documents: List<VaultDocument>,
        warranties: List<WarrantyRecord>,
        subscriptions: List<SubscriptionRecord>,
        purchases: List<PurchaseRecord>
    ): Result<Unit> = runCatching {
        val root = JSONObject().apply {
            put("exportedAt", DateUtils.todayIso())
            put("platform", "Augur Personal Protection Platform")
            put("profile", JSONObject().apply {
                put("displayName", profile?.displayName.orEmpty())
                put("currency", profile?.currency ?: "INR")
                put("aiConsentAccepted", profile?.aiConsentAccepted ?: false)
            })
            put("documents", JSONArray().apply {
                documents.forEach { d ->
                    put(JSONObject().apply {
                        put("title", d.title)
                        put("category", d.category)
                        put("summary", d.summary)
                        put("extractionStatus", d.extractionStatus)
                        put("overallConcernLevel", d.overallConcernLevel)
                        put("signRecommendation", d.signRecommendation)
                    })
                }
            })
            put("warranties", JSONArray().apply {
                warranties.forEach { w ->
                    put(JSONObject().apply {
                        put("productName", w.productName)
                        put("seller", w.seller)
                        put("purchaseDate", w.purchaseDate)
                        put("durationMonths", w.durationMonths)
                        put("expiryDate", w.expiryDate)
                        put("verified", w.verified)
                    })
                }
            })
            put("subscriptions", JSONArray().apply {
                subscriptions.forEach { s ->
                    put(JSONObject().apply {
                        put("name", s.name)
                        put("price", s.price)
                        put("currency", s.currency)
                        put("frequency", s.frequency)
                        put("nextRenewalDate", s.nextRenewalDate)
                        put("autopayStatus", s.autopayStatus)
                        put("status", s.status)
                    })
                }
            })
            put("purchases", JSONArray().apply {
                purchases.forEach { p ->
                    put(JSONObject().apply {
                        put("productName", p.productName)
                        put("seller", p.seller)
                        put("amount", p.amount)
                        put("currency", p.currency)
                        put("purchaseDate", p.purchaseDate)
                    })
                }
            })
        }

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "augur_data_export_${DateUtils.todayIso()}.json")
        file.writeText(root.toString(2))

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Augur Personal Data Export")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Export Augur Data"))
    }
}
