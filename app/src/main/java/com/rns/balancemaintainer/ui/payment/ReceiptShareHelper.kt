package com.rns.balancemaintainer.ui.payment

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import com.rns.balancemaintainer.data.model.BalanceTransaction
import com.rns.balancemaintainer.ui.viewmodel.WhatsAppBalanceNotification
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReceiptShareHelper {

    fun createReceiptImageUri(context: Context, notif: WhatsAppBalanceNotification): Uri? {
        return runCatching {
            val width = 1080
            val height = 1320
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            val currency = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
            val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())

            // Background
            canvas.drawColor(Color.parseColor("#F5F7FB"))

            // Main white card
            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#DCE3F0")
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
            val cardRect = RectF(56f, 56f, width - 56f, height - 56f)
            canvas.drawRoundRect(cardRect, 36f, 36f, cardPaint)
            canvas.drawRoundRect(cardRect, 36f, 36f, borderPaint)

            // Header banner
            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1D4ED8") }
            val headerRect = RectF(56f, 56f, width - 56f, 250f)
            canvas.drawRoundRect(headerRect, 36f, 36f, headerPaint)
            canvas.drawRect(56f, 200f, width - 56f, 250f, headerPaint)

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 46f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#DBEAFE")
                textSize = 28f
            }
            canvas.drawText("Balance Summary", 104f, 145f, titlePaint)
            canvas.drawText(
                if (notif.viaSuperMoney) "SuperMoney Payment Receipt" else "Balance Update Receipt",
                104f,
                198f,
                subTitlePaint
            )

            // Status pill
            val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (notif.isAdded) Color.parseColor("#DCFCE7") else Color.parseColor("#DBEAFE")
            }
            val pillText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (notif.isAdded) Color.parseColor("#166534") else Color.parseColor("#1E40AF")
                textSize = 30f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val badgeLabel = when {
                notif.viaSuperMoney -> "PAID VIA SUPERMONEY"
                notif.isAdded -> "AMOUNT ADDED"
                else -> "AMOUNT SUBTRACTED"
            }
            canvas.drawRoundRect(RectF(104f, 290f, 560f, 355f), 28f, 28f, pillBg)
            canvas.drawText(badgeLabel, 132f, 334f, pillText)

            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#64748B")
                textSize = 30f
            }
            val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
                textSize = 36f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E2E8F0")
                strokeWidth = 2f
            }

            var y = 435f
            fun drawRow(label: String, value: String, valueColor: Int = Color.parseColor("#0F172A")) {
                canvas.drawText(label, 104f, y, labelPaint)
                valuePaint.color = valueColor
                valuePaint.textAlign = Paint.Align.RIGHT
                canvas.drawText(value, width - 104f, y, valuePaint)
                valuePaint.textAlign = Paint.Align.LEFT
                y += 32f
                canvas.drawLine(104f, y, width - 104f, y, dividerPaint)
                y += 66f
            }

            drawRow("Person", notif.personName)
            if (notif.phoneNumber.isNotBlank()) {
                drawRow("Phone", notif.phoneNumber)
            }
            drawRow("Previous Balance", currency.format(notif.previousBalance))

            val sign = if (notif.isAdded) "+" else "-"
            val changeColor = if (notif.isAdded) Color.parseColor("#15803D") else Color.parseColor("#B91C1C")
            drawRow(
                if (notif.isAdded) "Added Now" else "Subtracted Now",
                "$sign${currency.format(notif.amount)}",
                changeColor
            )
            drawRow("Current Balance", currency.format(notif.currentBalance), Color.parseColor("#1D4ED8"))

            if (!notif.upiTxnId.isNullOrBlank()) {
                drawRow("UPI Txn ID", notif.upiTxnId.take(24))
            }
            if (!notif.txnRef.isNullOrBlank()) {
                drawRow("Reference", notif.txnRef.take(24))
            }
            if (!notif.note.isNullOrBlank()) {
                drawRow("Note", notif.note.take(28))
            }
            drawRow("Date & Time", dateStr)

            val receiptsDir = File(context.cacheDir, "receipts").apply { mkdirs() }
            val outFile = File(receiptsDir, "rns_receipt_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            bitmap.recycle()

            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        }.getOrNull()
    }

    fun createStatementImageUri(
        context: Context,
        personName: String,
        phoneNumber: String,
        currentBalance: Double,
        totalAdded: Double,
        totalMinus: Double,
        transactions: List<BalanceTransaction>
    ): Uri? {
        return runCatching {
            val shownTxs = transactions.sortedByDescending { it.createdAt }.take(10)
            val width = 1080
            val height = 860 + (shownTxs.size * 84)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            val currency = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
            val dateFmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
            val generatedAt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())

            canvas.drawColor(Color.parseColor("#F5F7FB"))

            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#DCE3F0")
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
            val cardRect = RectF(48f, 48f, width - 48f, height - 48f)
            canvas.drawRoundRect(cardRect, 36f, 36f, cardPaint)
            canvas.drawRoundRect(cardRect, 36f, 36f, borderPaint)

            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1D4ED8") }
            canvas.drawRoundRect(RectF(48f, 48f, width - 48f, 240f), 36f, 36f, headerPaint)
            canvas.drawRect(48f, 190f, width - 48f, 240f, headerPaint)

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 44f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#DBEAFE")
                textSize = 26f
            }
            canvas.drawText("Balance Summary", 96f, 134f, titlePaint)
            canvas.drawText("Current Balance & Statement • $generatedAt", 96f, 188f, subPaint)

            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#64748B")
                textSize = 28f
            }
            val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
                textSize = 34f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E2E8F0")
                strokeWidth = 2f
            }

            var y = 320f
            fun drawSummaryRow(label: String, value: String, colorInt: Int = Color.parseColor("#0F172A")) {
                canvas.drawText(label, 96f, y, labelPaint)
                valuePaint.color = colorInt
                valuePaint.textAlign = Paint.Align.RIGHT
                canvas.drawText(value, width - 96f, y, valuePaint)
                valuePaint.textAlign = Paint.Align.LEFT
                y += 28f
                canvas.drawLine(96f, y, width - 96f, y, dividerPaint)
                y += 58f
            }

            drawSummaryRow("Person", personName)
            if (phoneNumber.isNotBlank()) {
                drawSummaryRow("Phone", phoneNumber)
            }
            drawSummaryRow("Total Added", currency.format(totalAdded), Color.parseColor("#15803D"))
            drawSummaryRow("Total Subtracted", currency.format(totalMinus), Color.parseColor("#B91C1C"))
            drawSummaryRow("Current Balance", currency.format(currentBalance), Color.parseColor("#1D4ED8"))

            if (shownTxs.isNotEmpty()) {
                y += 10f
                val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#1D4ED8")
                    textSize = 30f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                canvas.drawText("Recent Transactions (${transactions.size} total)", 96f, y, sectionPaint)
                y += 46f

                val txPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#0F172A")
                    textSize = 26f
                }
                val txAmtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = 28f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.RIGHT
                }
                shownTxs.forEach { tx ->
                    val isAdded = tx.type == "RECEIVED"
                    val sign = if (isAdded) "+" else "-"
                    val tag = if (isAdded) "Added" else "Minus"
                    val notePart = tx.note?.take(18)?.let { " • $it" }.orEmpty()
                    val leftText = "$tag (${dateFmt.format(Date(tx.createdAt))})$notePart"
                    canvas.drawText(leftText, 96f, y, txPaint)
                    txAmtPaint.color = if (isAdded) Color.parseColor("#15803D") else Color.parseColor("#B91C1C")
                    canvas.drawText("$sign${currency.format(tx.amount)}", width - 96f, y, txAmtPaint)
                    y += 24f
                    canvas.drawLine(96f, y, width - 96f, y, dividerPaint)
                    y += 54f
                }
            }

            val receiptsDir = File(context.cacheDir, "receipts").apply { mkdirs() }
            val outFile = File(receiptsDir, "rns_statement_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            bitmap.recycle()

            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        }.getOrNull()
    }
}
