package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.model.ChannelReviewOrder
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Generates clean, zero-permission PDF invoices into cacheDir/invoices/ using Android's
 * native PdfDocument API and opens/shares them via the existing FileProvider.
 */
object OrderInvoicePdfGenerator {

    fun generateAndShareInvoice(context: Context, order: ChannelReviewOrder): Result<File> {
        return runCatching {
            val safeOrderId = (order.orderId.ifBlank { order.id })
                .replace(Regex("[^A-Za-z0-9_-]"), "_")
                .take(40)
                .ifBlank { "order" }
            val invoicesDir = File(context.cacheDir, "invoices").apply { mkdirs() }
            val pdfFile = File(invoicesDir, "SKRIPZO_Invoice_$safeOrderId.pdf")

            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 @ 72dpi
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            val brandPaint = Paint().apply {
                color = Color.parseColor("#0F9D6E")
                style = Paint.Style.FILL
            }
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 24f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subWhitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E6FFF6")
                textSize = 11f
            }
            val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#10231C")
                textSize = 13f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#334D43")
                textSize = 11f
            }
            val boldBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#10231C")
                textSize = 11.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F9D6E")
                textSize = 15f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val linePaint = Paint().apply {
                color = Color.parseColor("#D6EAE2")
                strokeWidth = 1f
            }
            val cardPaint = Paint().apply {
                color = Color.parseColor("#F3FBF8")
                style = Paint.Style.FILL
            }

            // Header Banner
            canvas.drawRect(0f, 0f, 595f, 110f, brandPaint)
            canvas.drawText("SKRIPZO", 40f, 50f, titlePaint)
            canvas.drawText("A minesaf.in Studio  •  Official Tax Invoice", 40f, 72f, subWhitePaint)
            canvas.drawText("support@minesaf.in", 40f, 89f, subWhitePaint)

            val dateFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
            val createdMs = order.createdAt?.toDate()?.time ?: System.currentTimeMillis()
            val formattedDate = dateFormat.format(Date(createdMs))

            var y = 150f
            canvas.drawText("INVOICE DETAILS", 40f, y, headingPaint)
            y += 22f
            canvas.drawText("Order ID: ${order.orderId.ifBlank { order.id }}", 40f, y, bodyPaint)
            canvas.drawText("Date: $formattedDate", 340f, y, bodyPaint)
            y += 18f
            canvas.drawText("Razorpay Payment ID: ${order.razorpayPaymentId.ifBlank { "Verified" }}", 40f, y, bodyPaint)
            canvas.drawText("Status: ${if (order.paymentVerified) "PAID & VERIFIED" else "PENDING"}", 340f, y, boldBodyPaint)

            y += 22f
            canvas.drawLine(40f, y, 555f, y, linePaint)
            y += 28f

            // Customer Info
            canvas.drawText("BILLED TO", 40f, y, headingPaint)
            y += 20f
            canvas.drawText(order.userName.ifBlank { "SKRIPZO Creator" }, 40f, y, boldBodyPaint)
            y += 17f
            canvas.drawText("Email: ${order.email}", 40f, y, bodyPaint)
            y += 17f
            canvas.drawText("Phone: ${order.primaryPhone}", 40f, y, bodyPaint)
            if (order.niche.isNotBlank()) {
                y += 17f
                canvas.drawText("Channel Niche: ${order.niche}", 40f, y, bodyPaint)
            }

            y += 30f
            // Summary Box
            canvas.drawRoundRect(40f, y, 555f, y + 175f, 12f, 12f, cardPaint)
            y += 28f
            canvas.drawText("SERVICE", 58f, y, headingPaint)
            canvas.drawText("AMOUNT (INR)", 445f, y, headingPaint)
            y += 12f
            canvas.drawLine(58f, y, 537f, y, linePaint)
            y += 24f

            canvas.drawText("Pro Channel Review — ${order.planTitle}", 58f, y, boldBodyPaint)
            canvas.drawText("₹${order.basePrice.toInt()}", 465f, y, boldBodyPaint)
            y += 22f

            if (order.promoDiscountAmount > 0.0) {
                val promoLabel = if (order.promoCode.isNotBlank()) "Promo Discount (${order.promoCode})" else "Promo Discount"
                canvas.drawText(promoLabel, 58f, y, bodyPaint)
                canvas.drawText("-₹${order.promoDiscountAmount.toInt()}", 460f, y, bodyPaint)
                y += 22f
            }

            if (order.gstEnabled) {
                canvas.drawText("GST (${order.gstPercent.toInt()}%)", 58f, y, bodyPaint)
                canvas.drawText("₹${order.gstAmount.toInt()}", 465f, y, bodyPaint)
            } else {
                canvas.drawText("GST (Waived — Special Gift)", 58f, y, bodyPaint)
                canvas.drawText("₹0", 465f, y, bodyPaint)
            }
            y += 18f
            canvas.drawLine(58f, y, 537f, y, linePaint)
            y += 28f

            canvas.drawText("TOTAL PAID", 58f, y, headingPaint)
            canvas.drawText("₹${order.finalPayableAmount.toInt()}", 455f, y, accentPaint)

            y += 70f
            canvas.drawText("Need help or want to share YT Studio / IG Insights screenshots?", 40f, y, boldBodyPaint)
            y += 18f
            canvas.drawText("Email them to support@minesaf.in with Order ID ${order.orderId.ifBlank { order.id }}.", 40f, y, bodyPaint)
            y += 16f
            canvas.drawText("Never share OTPs or passwords with anyone. Only trust the verified caller number in your app.", 40f, y, bodyPaint)

            // Footer
            canvas.drawLine(40f, 775f, 555f, 775f, linePaint)
            canvas.drawText("This is a computer-generated invoice from SKRIPZO (minesaf.in). No physical signature required.", 40f, 798f, bodyPaint)

            doc.finishPage(page)
            FileOutputStream(pdfFile).use { out -> doc.writeTo(out) }
            doc.close()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "SKRIPZO Invoice - ${order.orderId.ifBlank { order.id }}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Save / Share Invoice PDF"))
            pdfFile
        }
    }
}
