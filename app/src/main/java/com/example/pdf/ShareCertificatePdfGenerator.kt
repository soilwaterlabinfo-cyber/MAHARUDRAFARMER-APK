package com.example.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.model.CompanySettings
import com.example.model.MemberProfile
import com.example.model.ShareTransaction
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ShareCertificatePdfGenerator {

    fun generateAndShareCertificate(
        context: Context,
        tx: ShareTransaction,
        member: MemberProfile?,
        settings: CompanySettings
    ): Result<Unit> {
        return try {
            val certDir = File(context.cacheDir, "certificates").apply { mkdirs() }
            val safeCertNo = tx.certificateNumber.ifBlank { "MRF-CERT-${tx.id.takeLast(6).uppercase()}" }
            val pdfFile = File(certDir, "ShareCertificate_$safeCertNo.pdf")

            val document = PdfDocument()
            // A4 Landscape-style certificate (842 x 595 pt)
            val pageInfo = PdfDocument.PageInfo.Builder(842, 595, 1).create()
            val page = document.startPage(pageInfo)
            drawCertificatePage(page.canvas, tx, member, settings, safeCertNo)
            document.finishPage(page)

            FileOutputStream(pdfFile).use { out ->
                document.writeTo(out)
            }
            document.close()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Maharudra FPO Share Certificate - $safeCertNo")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Share Digital Share Certificate PDF")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun drawCertificatePage(
        canvas: Canvas,
        tx: ShareTransaction,
        member: MemberProfile?,
        settings: CompanySettings,
        certNo: String
    ) {
        val emerald = Color.parseColor("#1B4332")
        val gold = Color.parseColor("#D97706")
        val parchment = Color.parseColor("#FAF8F2")
        val charcoal = Color.parseColor("#1A231E")
        val muted = Color.parseColor("#52635A")
        val sage = Color.parseColor("#EDF5F0")

        // Background
        val bgPaint = Paint().apply { color = parchment; style = Paint.Style.FILL }
        canvas.drawRect(0f, 0f, 842f, 595f, bgPaint)

        // Outer Emerald Border
        val outerBorder = Paint().apply {
            color = emerald
            style = Paint.Style.STROKE
            strokeWidth = 8f
        }
        canvas.drawRect(24f, 24f, 818f, 571f, outerBorder)

        // Inner Gold Border
        val innerBorder = Paint().apply {
            color = gold
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        canvas.drawRect(36f, 36f, 806f, 559f, innerBorder)

        // Header Banner
        val headerBg = Paint().apply { color = emerald; style = Paint.Style.FILL }
        canvas.drawRect(44f, 44f, 798f, 134f, headerBg)

        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        canvas.drawText(settings.companyName, 421f, 84f, titlePaint)

        val subPaint = Paint().apply {
            color = Color.parseColor("#E9C46A")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        canvas.drawText(
            "Reg. No: ${settings.registrationNo}  |  Share Capital Ledger  |  Authorized Digital Certificate",
            421f,
            110f,
            subPaint
        )

        // Certificate Ribbon Title
        val ribbonPaint = Paint().apply {
            color = emerald
            textSize = 24f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        canvas.drawText("SHARE CAPITAL CERTIFICATE / शेअर प्रमाणपत्र", 421f, 178f, ribbonPaint)

        // Metadata Row
        val metaPaint = Paint().apply {
            color = charcoal
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        canvas.drawText("Certificate No: $certNo", 68f, 218f, metaPaint)
        val memberNum = tx.memberNumber.ifBlank { member?.memberNumber.orEmpty() }.ifBlank { "PENDING" }
        canvas.drawText("Member No: $memberNum", 340f, 218f, metaPaint)
        val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
            .format(tx.updatedAt?.toDate() ?: tx.createdAt?.toDate() ?: Date())
        canvas.drawText("Issue Date: $dateStr", 610f, 218f, metaPaint)

        // Body Card
        val cardPaint = Paint().apply { color = sage; style = Paint.Style.FILL }
        canvas.drawRect(64f, 238f, 778f, 430f, cardPaint)
        canvas.drawRect(64f, 238f, 778f, 430f, innerBorder)

        val bodyLabel = Paint().apply {
            color = muted
            textSize = 14f
            isAntiAlias = true
        }
        val bodyValue = Paint().apply {
            color = charcoal
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        canvas.drawText("This is to certify that Farmer Member (शेतकरी सभासद):", 88f, 272f, bodyLabel)
        val farmerName = member?.fullName?.ifBlank { tx.memberName } ?: tx.memberName
        canvas.drawText(farmerName.uppercase(Locale.ENGLISH), 88f, 300f, bodyValue)

        val villageInfo = listOfNotNull(
            member?.village?.takeIf { it.isNotBlank() },
            member?.taluka?.takeIf { it.isNotBlank() },
            member?.district?.takeIf { it.isNotBlank() }
        ).joinToString(", ").ifBlank { "Registered Member" }
        canvas.drawText("Village / Location: $villageInfo", 88f, 326f, bodyLabel)

        // Share Table Summary
        val highlightPaint = Paint().apply {
            color = emerald
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        canvas.drawText(
            "Allotted Equity Shares: ${tx.sharesCount} Shares  ×  ₹${tx.sharePrice} Face Value  =  ₹${tx.totalAmount}",
            88f,
            372f,
            highlightPaint
        )
        canvas.drawText(
            "Payment Receipt: ${tx.receiptNumber.ifBlank { "VERIFIED" }}   |   Mode: ${tx.paymentMode}   |   UTR: ${tx.utrReference}",
            88f,
            404f,
            bodyLabel
        )

        // Footer & Seal
        val sealPaint = Paint().apply {
            color = gold
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawCircle(150f, 496f, 40f, sealPaint)
        val sealText = Paint().apply {
            color = emerald
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        canvas.drawText("MAHARUDRA", 150f, 492f, sealText)
        canvas.drawText("FPO SEAL", 150f, 506f, sealText)

        val signPaint = Paint().apply {
            color = charcoal
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
            isAntiAlias = true
        }
        canvas.drawLine(550f, 500f, 760f, 500f, Paint().apply { color = charcoal; strokeWidth = 1.5f })
        canvas.drawText("Authorized Signatory / Managing Director", 760f, 520f, signPaint)
        canvas.drawText(settings.companyName, 760f, 538f, Paint().apply {
            color = muted
            textSize = 10f
            textAlign = Paint.Align.RIGHT
            isAntiAlias = true
        })
    }
}
