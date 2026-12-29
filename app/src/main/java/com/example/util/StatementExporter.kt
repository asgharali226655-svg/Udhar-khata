package com.example.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.CustomerSummary
import com.example.data.model.TransactionType
import com.example.data.model.TransactionWithBalance
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object StatementExporter {

    fun buildWhatsAppMessage(
        context: Context,
        shopName: String,
        summary: CustomerSummary,
        transactions: List<TransactionWithBalance>,
        isUrdu: Boolean
    ): String {
        val currency = context.getString(R.string.currency_code)
        val effectiveShop = shopName.ifBlank { context.getString(R.string.default_shop_name) }
        val sb = StringBuilder()

        sb.appendLine(context.getString(R.string.statement_greeting, summary.customer.name))
        sb.appendLine(context.getString(R.string.statement_from, effectiveShop))
        sb.appendLine("------------------------")
        sb.appendLine(
            "${context.getString(R.string.statement_total_udhaar)}: ${
                BalanceCalculator.formatPkr(summary.totalUdhaarPaisa, currency)
            }"
        )
        sb.appendLine(
            "${context.getString(R.string.statement_total_jama)}: ${
                BalanceCalculator.formatPkr(summary.totalJamaPaisa, currency)
            }"
        )
        val statusLabel = when {
            summary.balancePaisa > 0L -> context.getString(R.string.status_you_will_get)
            summary.balancePaisa < 0L -> context.getString(R.string.status_you_will_give)
            else -> context.getString(R.string.status_settled)
        }
        sb.appendLine(
            "${context.getString(R.string.statement_balance)}: ${
                BalanceCalculator.formatPkr(kotlin.math.abs(summary.balancePaisa), currency)
            } ($statusLabel)"
        )

        val recent = transactions.take(10)
        if (recent.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("${context.getString(R.string.statement_recent_entries)}:")
            for (item in recent) {
                val tx = item.transaction
                val typeLabel = if (tx.type == TransactionType.UDHAAR) {
                    context.getString(R.string.udhaar_label)
                } else {
                    context.getString(R.string.jama_label)
                }
                val date = BalanceCalculator.formatDate(tx.timestamp, isUrdu)
                val notePart = if (tx.note.isNotBlank()) " (${tx.note})" else ""
                sb.appendLine(
                    "• $date | $typeLabel: ${
                        BalanceCalculator.formatPkr(tx.amountPaisa, currency)
                    }$notePart"
                )
            }
        }

        sb.appendLine()
        sb.append(context.getString(R.string.statement_footer))
        return sb.toString()
    }

    /** Returns true if opened WhatsApp directly, false if fell back to generic share sheet. */
    fun shareViaWhatsApp(
        context: Context,
        phone: String,
        message: String
    ): Boolean {
        val normalized = BalanceCalculator.normalizePakistanPhoneForWhatsApp(phone)
        if (normalized.isNotBlank()) {
            try {
                val encoded = URLEncoder.encode(message, "UTF-8")
                val uri = Uri.parse("https://wa.me/$normalized?text=$encoded")
                val directIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                // Prefer WhatsApp package if installed
                val pm = context.packageManager
                val waInstalled = try {
                    pm.getPackageInfo("com.whatsapp", 0)
                    true
                } catch (_: Exception) {
                    false
                }
                val waBusinessInstalled = try {
                    pm.getPackageInfo("com.whatsapp.w4b", 0)
                    true
                } catch (_: Exception) {
                    false
                }
                when {
                    waInstalled -> {
                        directIntent.setPackage("com.whatsapp")
                        context.startActivity(directIntent)
                        return true
                    }
                    waBusinessInstalled -> {
                        directIntent.setPackage("com.whatsapp.w4b")
                        context.startActivity(directIntent)
                        return true
                    }
                }
            } catch (_: Exception) {
                // Fall back to Android share chooser below
            }
        }

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        val chooser = Intent.createChooser(shareIntent, context.getString(R.string.action_whatsapp))
            .apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        try {
            context.startActivity(chooser)
        } catch (_: ActivityNotFoundException) {
            // No handler available on this device
        }
        return false
    }

    fun openDialer(context: Context, phone: String): Boolean {
        val clean = phone.trim().filter { it.isDigit() || it == '+' }
        if (clean.length < 5) return false
        return try {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    /** Generates a clean A4 blue-and-white multi-page PDF statement file in cacheDir/pdfs/. */
    fun generateStatementPdfFile(
        context: Context,
        shopName: String,
        summary: CustomerSummary,
        transactions: List<TransactionWithBalance>,
        isUrdu: Boolean
    ): File {
        val pdfDir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val safeName = summary.customer.name
            .replace(Regex("[^a-zA-Z0-9_-]"), "_")
            .take(24)
            .ifBlank { "customer" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val outFile = File(pdfDir, "Khata_${safeName}_$stamp.pdf")

        val document = generatePdfDocument(context, shopName, summary, transactions, isUrdu)
        try {
            FileOutputStream(outFile).use { fos ->
                document.writeTo(fos)
            }
        } finally {
            document.close()
        }
        return outFile
    }

    fun sharePdfFile(context: Context, pdfFile: File, title: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun shareBackupJsonFile(context: Context, jsonContent: String, title: String): File {
        val dir = File(context.cacheDir, "backups").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val outFile = File(dir, "SmartKhata_Backup_$stamp.json")
        outFile.writeText(jsonContent, Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        return outFile
    }

    private fun generatePdfDocument(
        context: Context,
        shopName: String,
        summary: CustomerSummary,
        transactions: List<TransactionWithBalance>,
        isUrdu: Boolean
    ): PdfDocument {
        val pageWidth = 595 // A4 points
        val pageHeight = 842
        val margin = 36f
        val contentWidth = pageWidth - margin * 2

        val primaryColor = Color.parseColor("#155EEF")
        val darkBlue = Color.parseColor("#0D3B99")
        val softBlueBg = Color.parseColor("#EEF4FF")
        val lightGrayRow = Color.parseColor("#F8FAFD")
        val borderColor = Color.parseColor("#D8E2F2")
        val inkColor = Color.parseColor("#101828")
        val mutedColor = Color.parseColor("#475467")
        val redColor = Color.parseColor("#D92D20")
        val greenColor = Color.parseColor("#067647")

        val baseFont: Typeface = try {
            val resId = if (isUrdu) R.font.noto_naskh_arabic else R.font.plus_jakarta_sans
            ResourcesCompat.getFont(context, resId) ?: Typeface.DEFAULT
        } catch (_: Exception) {
            Typeface.DEFAULT
        }
        val boldFont = Typeface.create(baseFont, Typeface.BOLD)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = baseFont
            color = inkColor
            textSize = 10f
        }

        val effectiveShop = shopName.ifBlank { context.getString(R.string.default_shop_name) }
        val currency = context.getString(R.string.currency_code)
        val generatedOn = BalanceCalculator.formatDateTime(System.currentTimeMillis(), isUrdu)
        val entriesAsc = transactions.sortedWith(
            compareBy<TransactionWithBalance> { it.transaction.timestamp }
                .thenBy { it.transaction.id }
        )

        val rowsPerFirstPage = 16
        val rowsPerNextPage = 24
        val pagesData = mutableListOf<List<TransactionWithBalance>>()
        if (entriesAsc.isEmpty()) {
            pagesData.add(emptyList())
        } else {
            pagesData.add(entriesAsc.take(rowsPerFirstPage))
            var offset = rowsPerFirstPage
            while (offset < entriesAsc.size) {
                pagesData.add(entriesAsc.subList(offset, minOf(offset + rowsPerNextPage, entriesAsc.size)))
                offset += rowsPerNextPage
            }
        }
        val totalPages = pagesData.size
        val pdf = PdfDocument()

        val colWidths = floatArrayOf(82f, 185f, 84f, 84f, 88f) // total 523f = contentWidth

        pagesData.forEachIndexed { pageIndex, pageRows ->
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIndex + 1).create()
            val page = pdf.startPage(pageInfo)
            val canvas: Canvas = page.canvas
            var y = margin

            if (pageIndex == 0) {
                // Header banner
                paint.color = primaryColor
                canvas.drawRoundRect(RectF(margin, y, pageWidth - margin, y + 76f), 10f, 10f, paint)

                // Accent corner circle
                paint.color = darkBlue
                canvas.drawCircle(pageWidth - margin - 26f, y + 26f, 20f, paint)

                textPaint.typeface = boldFont
                textPaint.color = Color.WHITE
                textPaint.textSize = 18f
                drawSingleLineText(canvas, effectiveShop, margin + 18f, y + 16f, contentWidth - 40f, textPaint, isUrdu)

                textPaint.typeface = baseFont
                textPaint.color = Color.parseColor("#DCE8FF")
                textPaint.textSize = 10f
                drawSingleLineText(
                    canvas,
                    "${context.getString(R.string.statement_header)}  •  ${context.getString(R.string.statement_generated_on)}: $generatedOn",
                    margin + 18f,
                    y + 44f,
                    contentWidth - 40f,
                    textPaint,
                    isUrdu
                )
                y += 92f

                // Customer details strip
                paint.color = softBlueBg
                canvas.drawRoundRect(RectF(margin, y, pageWidth - margin, y + 48f), 8f, 8f, paint)
                paint.color = borderColor
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 0.8f
                canvas.drawRoundRect(RectF(margin, y, pageWidth - margin, y + 48f), 8f, 8f, paint)
                paint.style = Paint.Style.FILL

                textPaint.typeface = boldFont
                textPaint.color = inkColor
                textPaint.textSize = 12f
                drawSingleLineText(
                    canvas,
                    "${context.getString(R.string.statement_customer)}: ${summary.customer.name}",
                    margin + 14f,
                    y + 10f,
                    contentWidth - 28f,
                    textPaint,
                    isUrdu
                )
                textPaint.typeface = baseFont
                textPaint.color = mutedColor
                textPaint.textSize = 10f
                drawSingleLineText(
                    canvas,
                    "${context.getString(R.string.statement_phone)}: ${summary.customer.phone}",
                    margin + 14f,
                    y + 28f,
                    contentWidth - 28f,
                    textPaint,
                    isUrdu
                )
                y += 62f

                // 3 summary metric boxes
                val boxGap = 10f
                val boxWidth = (contentWidth - boxGap * 2) / 3f
                val boxHeight = 56f

                drawSummaryBox(
                    canvas, paint, textPaint, baseFont, boldFont,
                    margin, y, boxWidth, boxHeight,
                    context.getString(R.string.statement_total_udhaar),
                    BalanceCalculator.formatPkr(summary.totalUdhaarPaisa, currency),
                    redColor, Color.parseColor("#FEF3F2"), Color.parseColor("#FECDCA"),
                    isUrdu
                )
                drawSummaryBox(
                    canvas, paint, textPaint, baseFont, boldFont,
                    margin + boxWidth + boxGap, y, boxWidth, boxHeight,
                    context.getString(R.string.statement_total_jama),
                    BalanceCalculator.formatPkr(summary.totalJamaPaisa, currency),
                    greenColor, Color.parseColor("#ECFDF3"), Color.parseColor("#ABEFC6"),
                    isUrdu
                )
                val balAccent = when {
                    summary.balancePaisa > 0L -> redColor
                    summary.balancePaisa < 0L -> greenColor
                    else -> primaryColor
                }
                val balStatus = when {
                    summary.balancePaisa > 0L -> context.getString(R.string.status_you_will_get)
                    summary.balancePaisa < 0L -> context.getString(R.string.status_you_will_give)
                    else -> context.getString(R.string.status_settled)
                }
                drawSummaryBox(
                    canvas, paint, textPaint, baseFont, boldFont,
                    margin + (boxWidth + boxGap) * 2, y, boxWidth, boxHeight,
                    "${context.getString(R.string.statement_balance)} ($balStatus)",
                    BalanceCalculator.formatPkr(kotlin.math.abs(summary.balancePaisa), currency),
                    balAccent, softBlueBg, borderColor,
                    isUrdu
                )
                y += boxHeight + 18f
            } else {
                // Compact continuation header
                textPaint.typeface = boldFont
                textPaint.color = primaryColor
                textPaint.textSize = 12f
                drawSingleLineText(
                    canvas,
                    "$effectiveShop — ${summary.customer.name}",
                    margin,
                    y,
                    contentWidth,
                    textPaint,
                    isUrdu
                )
                y += 26f
            }

            // Table header
            val headerHeight = 28f
            paint.color = darkBlue
            canvas.drawRoundRect(RectF(margin, y, pageWidth - margin, y + headerHeight), 5f, 5f, paint)

            val headers = listOf(
                context.getString(R.string.statement_table_date),
                context.getString(R.string.statement_table_note),
                context.getString(R.string.statement_table_udhaar),
                context.getString(R.string.statement_table_jama),
                context.getString(R.string.statement_table_balance)
            )
            var x = margin
            textPaint.typeface = boldFont
            textPaint.color = Color.WHITE
            textPaint.textSize = 9.5f
            headers.forEachIndexed { i, title ->
                val align = if (i >= 2) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL
                drawCellText(canvas, title, x + 6f, y + 7f, colWidths[i] - 12f, textPaint, align)
                x += colWidths[i]
            }
            y += headerHeight

            if (pageRows.isEmpty()) {
                val emptyHeight = 40f
                paint.color = lightGrayRow
                canvas.drawRect(margin, y, pageWidth - margin, y + emptyHeight, paint)
                textPaint.typeface = baseFont
                textPaint.color = mutedColor
                textPaint.textSize = 10f
                drawCellText(
                    canvas,
                    context.getString(R.string.empty_transactions_title),
                    margin + 12f,
                    y + 13f,
                    contentWidth - 24f,
                    textPaint,
                    Layout.Alignment.ALIGN_CENTER
                )
            } else {
                pageRows.forEachIndexed { rowIdx, item ->
                    val tx = item.transaction
                    val rowHeight = 26f
                    if (rowIdx % 2 == 1) {
                        paint.color = lightGrayRow
                        canvas.drawRect(margin, y, pageWidth - margin, y + rowHeight, paint)
                    }
                    paint.color = borderColor
                    paint.strokeWidth = 0.5f
                    canvas.drawLine(margin, y + rowHeight, pageWidth - margin, y + rowHeight, paint)

                    x = margin
                    textPaint.typeface = baseFont
                    textPaint.textSize = 9f
                    textPaint.color = mutedColor
                    drawCellText(
                        canvas,
                        BalanceCalculator.formatDateShort(tx.timestamp),
                        x + 6f, y + 7f, colWidths[0] - 12f, textPaint, Layout.Alignment.ALIGN_NORMAL
                    )
                    x += colWidths[0]

                    textPaint.color = inkColor
                    val noteText = tx.note.ifBlank { context.getString(R.string.statement_no_note) }
                    drawCellText(
                        canvas,
                        noteText,
                        x + 6f, y + 7f, colWidths[1] - 12f, textPaint, Layout.Alignment.ALIGN_NORMAL
                    )
                    x += colWidths[1]

                    // Udhaar column
                    textPaint.color = if (tx.type == TransactionType.UDHAAR) redColor else mutedColor
                    textPaint.typeface = if (tx.type == TransactionType.UDHAAR) boldFont else baseFont
                    val udhaarCell = if (tx.type == TransactionType.UDHAAR) {
                        BalanceCalculator.formatPkr(tx.amountPaisa, "")
                            .trim()
                    } else "-"
                    drawCellText(
                        canvas, udhaarCell, x + 6f, y + 7f, colWidths[2] - 12f, textPaint, Layout.Alignment.ALIGN_OPPOSITE
                    )
                    x += colWidths[2]

                    // Jama column
                    textPaint.color = if (tx.type == TransactionType.JAMA) greenColor else mutedColor
                    textPaint.typeface = if (tx.type == TransactionType.JAMA) boldFont else baseFont
                    val jamaCell = if (tx.type == TransactionType.JAMA) {
                        BalanceCalculator.formatPkr(tx.amountPaisa, "")
                            .trim()
                    } else "-"
                    drawCellText(
                        canvas, jamaCell, x + 6f, y + 7f, colWidths[3] - 12f, textPaint, Layout.Alignment.ALIGN_OPPOSITE
                    )
                    x += colWidths[3]

                    // Running balance column
                    textPaint.typeface = boldFont
                    textPaint.color = when {
                        item.runningBalancePaisa > 0L -> redColor
                        item.runningBalancePaisa < 0L -> greenColor
                        else -> inkColor
                    }
                    drawCellText(
                        canvas,
                        BalanceCalculator.formatPkr(item.runningBalancePaisa, "").trim(),
                        x + 6f, y + 7f, colWidths[4] - 12f, textPaint, Layout.Alignment.ALIGN_OPPOSITE
                    )
                    y += rowHeight
                }
            }

            // Footer
            val footerY = pageHeight - margin - 14f
            paint.color = borderColor
            paint.strokeWidth = 0.7f
            canvas.drawLine(margin, footerY - 8f, pageWidth - margin, footerY - 8f, paint)
            textPaint.typeface = baseFont
            textPaint.color = mutedColor
            textPaint.textSize = 8.5f
            drawCellText(
                canvas,
                context.getString(R.string.statement_footer),
                margin, footerY, contentWidth / 2f, textPaint, Layout.Alignment.ALIGN_NORMAL
            )
            drawCellText(
                canvas,
                context.getString(R.string.statement_page_of, pageIndex + 1, totalPages),
                margin + contentWidth / 2f, footerY, contentWidth / 2f, textPaint, Layout.Alignment.ALIGN_OPPOSITE
            )

            pdf.finishPage(page)
        }
        return pdf
    }

    private fun drawSummaryBox(
        canvas: Canvas,
        paint: Paint,
        textPaint: TextPaint,
        baseFont: Typeface,
        boldFont: Typeface,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        label: String,
        value: String,
        accentColor: Int,
        bgColor: Int,
        borderColor: Int,
        isUrdu: Boolean
    ) {
        paint.color = bgColor
        canvas.drawRoundRect(RectF(x, y, x + width, y + height), 8f, 8f, paint)
        paint.color = borderColor
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.8f
        canvas.drawRoundRect(RectF(x, y, x + width, y + height), 8f, 8f, paint)
        paint.style = Paint.Style.FILL

        textPaint.typeface = baseFont
        textPaint.color = Color.parseColor("#475467")
        textPaint.textSize = 8.5f
        drawSingleLineText(canvas, label, x + 10f, y + 10f, width - 20f, textPaint, isUrdu)

        textPaint.typeface = boldFont
        textPaint.color = accentColor
        textPaint.textSize = 12.5f
        drawSingleLineText(canvas, value, x + 10f, y + 29f, width - 20f, textPaint, isUrdu)
    }

    private fun drawSingleLineText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        width: Float,
        textPaint: TextPaint,
        isUrdu: Boolean
    ) {
        val align = if (isUrdu) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL
        drawCellText(canvas, text, x, y, width, textPaint, align)
    }

    private fun drawCellText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        width: Float,
        textPaint: TextPaint,
        alignment: Layout.Alignment
    ) {
        val safeWidth = width.toInt().coerceAtLeast(10)
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, textPaint, safeWidth)
            .setAlignment(alignment)
            .setMaxLines(1)
            .setEllipsize(android.text.TextUtils.TruncateAt.END)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }
}
