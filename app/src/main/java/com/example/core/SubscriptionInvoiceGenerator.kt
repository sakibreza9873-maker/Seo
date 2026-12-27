package com.example.core

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.model.PaymentCheckoutReceipt
import com.example.data.model.PaymentRecord
import com.example.data.model.UserProfile
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SubscriptionInvoiceData(
    val invoiceId: String,
    val razorpayPaymentId: String,
    val dateMillis: Long,
    val userName: String,
    val userEmail: String,
    val userPhone: String,
    val planName: String,
    val durationDays: Int,
    val aiCreditsGranted: Int,
    val basePriceInr: Int,
    val promoCode: String,
    val discountAmountInr: Int,
    val gstEnabled: Boolean,
    val gstPercent: Int,
    val gstOffLabel: String,
    val gstAmountInr: Int,
    val finalPayableInr: Int,
    val statusLabel: String
) {
    companion object {
        fun fromPaymentRecord(record: PaymentRecord, profile: UserProfile?): SubscriptionInvoiceData {
            val resolvedBase = if (record.baseAmountInr > 0L) record.baseAmountInr.toInt()
            else (record.amountInr - record.gstAmountInr + record.discountAmountInr).coerceAtLeast(0L).toInt()
            val resolvedGst = record.gstAmountInr.toInt().coerceAtLeast(0)
            val resolvedGstEnabled = record.gstEnabled || resolvedGst > 0
            val resolvedCredits = if (record.aiCreditsGranted > 0L) record.aiCreditsGranted.toInt()
            else record.creditsGranted.toInt()
            return SubscriptionInvoiceData(
                invoiceId = record.subscriptionId.ifBlank { record.id }.ifBlank { "SKZ-SUB" },
                razorpayPaymentId = record.paymentId.ifBlank { "Verified" },
                dateMillis = record.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                userName = record.userName.ifBlank { profile?.fullName.orEmpty() }.ifBlank { "SKRIPZO Creator" },
                userEmail = record.userEmail.ifBlank { profile?.email.orEmpty() }.ifBlank { "—" },
                userPhone = record.userPhone.ifBlank { profile?.primaryPhone.orEmpty() }.ifBlank { "—" },
                planName = record.planName.ifBlank { "SKRIPZO Pro Plan" },
                durationDays = record.durationDays.toInt().coerceAtLeast(1),
                aiCreditsGranted = resolvedCredits.coerceAtLeast(0),
                basePriceInr = resolvedBase,
                promoCode = record.promoCode,
                discountAmountInr = record.discountAmountInr.toInt().coerceAtLeast(0),
                gstEnabled = resolvedGstEnabled,
                gstPercent = record.gstPercent.toInt().coerceAtLeast(0),
                gstOffLabel = record.gstOffLabel.ifBlank { "GST FREE — Special Gift From SKRIPZO!" },
                gstAmountInr = resolvedGst,
                finalPayableInr = record.amountInr.toInt().coerceAtLeast(0),
                statusLabel = if (record.status.equals("successful", ignoreCase = true)) "PAID & VERIFIED" else record.status.uppercase(Locale.US)
            )
        }

        fun fromReceipt(receipt: PaymentCheckoutReceipt, profile: UserProfile?): SubscriptionInvoiceData {
            return SubscriptionInvoiceData(
                invoiceId = receipt.subscriptionId.ifBlank { "SKZ-SUB" },
                razorpayPaymentId = receipt.paymentId.ifBlank { "Verified" },
                dateMillis = System.currentTimeMillis(),
                userName = profile?.fullName.orEmpty().ifBlank { "SKRIPZO Creator" },
                userEmail = profile?.email.orEmpty().ifBlank { "—" },
                userPhone = profile?.primaryPhone.orEmpty().ifBlank { "—" },
                planName = receipt.planName.ifBlank { "SKRIPZO Pro Plan" },
                durationDays = receipt.durationDays.coerceAtLeast(1),
                aiCreditsGranted = receipt.aiCreditsGranted.coerceAtLeast(0),
                basePriceInr = (receipt.baseAmountInr + receipt.discountAmountInr).coerceAtLeast(receipt.baseAmountInr),
                promoCode = receipt.promoCode,
                discountAmountInr = receipt.discountAmountInr.coerceAtLeast(0),
                gstEnabled = receipt.gstEnabled || receipt.gstAmountInr > 0,
                gstPercent = receipt.gstPercent.coerceAtLeast(0),
                gstOffLabel = receipt.gstOffLabel.ifBlank { "GST FREE — Special Gift From SKRIPZO!" },
                gstAmountInr = receipt.gstAmountInr.coerceAtLeast(0),
                finalPayableInr = receipt.totalAmountInr.coerceAtLeast(0),
                statusLabel = "PAID & VERIFIED"
            )
        }
    }
}

/**
 * Generates zero-permission PDF & PNG subscription invoices with the official SKRIPZO logo.
 * - PDF is created via Android PdfDocument into cacheDir/invoices/ and shared via FileProvider.
 * - PNG is rendered at 2x resolution and saved to Pictures/SKRIPZO via MediaStore on API 29+
 *   (no broad storage permissions required), with FileProvider share fallback on API < 29.
 */
object SubscriptionInvoiceGenerator {

    private const val PAGE_W = 595
    private const val PAGE_H = 842

    fun generateAndSharePdf(context: Context, invoice: SubscriptionInvoiceData): Result<File> {
        return runCatching {
            val safeId = sanitizeId(invoice.invoiceId)
            val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
            val pdfFile = File(dir, "SKRIPZO_Sub_Invoice_$safeId.pdf")

            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create()
            val page = doc.startPage(pageInfo)
            drawInvoiceCanvas(context, page.canvas, invoice, 1f)
            doc.finishPage(page)

            FileOutputStream(pdfFile).use { out -> doc.writeTo(out) }
            doc.close()

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "SKRIPZO Subscription Invoice - ${invoice.invoiceId}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Download / Share PDF Invoice"))
            pdfFile
        }
    }

    fun saveAsPngImage(context: Context, invoice: SubscriptionInvoiceData): Result<String> {
        return runCatching {
            val safeId = sanitizeId(invoice.invoiceId)
            val fileName = "SKRIPZO_Invoice_${safeId}_${System.currentTimeMillis() % 10000}.png"
            val scale = 2
            val bitmap = Bitmap.createBitmap(PAGE_W * scale, PAGE_H * scale, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawInvoiceCanvas(context, canvas, invoice, scale.toFloat())

            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/SKRIPZO")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val resolver = context.contentResolver
                    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: error("Unable to create image entry in gallery.")
                    resolver.openOutputStream(uri)?.use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    } ?: error("Unable to write PNG invoice.")
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    "Saved to Pictures/SKRIPZO/$fileName"
                } else {
                    val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
                    val pngFile = File(dir, fileName)
                    FileOutputStream(pngFile).use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pngFile)
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "image/png"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, "SKRIPZO Subscription Invoice - ${invoice.invoiceId}")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Save / Share PNG Invoice"))
                    "Invoice image ready to save"
                }
            } finally {
                bitmap.recycle()
            }
        }
    }

    private fun drawInvoiceCanvas(
        context: Context,
        canvas: Canvas,
        invoice: SubscriptionInvoiceData,
        scale: Float
    ) {
        canvas.save()
        canvas.scale(scale, scale)

        // Base clean white canvas
        canvas.drawColor(Color.WHITE)

        val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F1F3FF")
            style = Paint.Style.FILL
        }
        val accentStrip = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#14B8A6")
            style = Paint.Style.FILL
        }
        val titleInk = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0B0F17")
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        val subInk = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 11f
        }
        val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#14B8A6")
            style = Paint.Style.FILL
        }
        val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#042F2E")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val heading = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0B0F17")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.05f
        }
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 11f
        }
        val bodyBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0B0F17")
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val accentBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0D9488")
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val giftText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F766E")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val line = Paint().apply {
            color = Color.parseColor("#DCE4F0")
            strokeWidth = 1f
        }
        val softCard = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F4F7FB")
            style = Paint.Style.FILL
        }
        val giftCard = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E6F8F5")
            style = Paint.Style.FILL
        }
        val rightBody = Paint(body).apply { textAlign = Paint.Align.RIGHT }
        val rightBold = Paint(bodyBold).apply { textAlign = Paint.Align.RIGHT }
        val rightAccent = Paint(accentBold).apply { textAlign = Paint.Align.RIGHT }
        val rightHeading = Paint(heading).apply { textAlign = Paint.Align.RIGHT }

        // Top clean light header seamlessly matching the new SKRIPZO logo (#F3F6FF)
        canvas.drawRect(0f, 0f, PAGE_W.toFloat(), 118f, headerBg)
        canvas.drawRect(0f, 118f, PAGE_W.toFloat(), 123f, accentStrip)

        // Draw official SKRIPZO logo
        runCatching {
            val rawLogo = BitmapFactory.decodeResource(context.resources, R.drawable.skripzo_brand_logo)
            if (rawLogo != null) {
                val logoDst = RectF(36f, 24f, 106f, 94f)
                canvas.drawBitmap(rawLogo, null, logoDst, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
                rawLogo.recycle()
            }
        }

        canvas.drawText("SKRIPZO", 118f, 54f, titleInk)
        canvas.drawText("A minesaf.in Studio  •  Subscription Receipt & Tax Invoice", 118f, 75f, subInk)
        canvas.drawText("support@minesaf.in  •  minesaf.in", 118f, 92f, subInk)

        // Paid pill in top right
        val pillRect = RectF(442f, 44f, 558f, 72f)
        canvas.drawRoundRect(pillRect, 14f, 14f, badgeBg)
        val statusTxt = invoice.statusLabel.take(18)
        val statusW = badgeText.measureText(statusTxt)
        canvas.drawText(statusTxt, pillRect.centerX() - statusW / 2f, pillRect.centerY() + 3.5f, badgeText)

        val dateFmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
        val formattedDate = dateFmt.format(Date(invoice.dateMillis))

        var y = 160f
        canvas.drawText("INVOICE DETAILS", 40f, y, heading)
        canvas.drawText("DATE & TIME", 555f, y, rightHeading)
        y += 20f
        canvas.drawText("Invoice / Order ID: ${invoice.invoiceId}", 40f, y, bodyBold)
        canvas.drawText(formattedDate, 555f, y, rightBody)
        y += 18f
        canvas.drawText("Razorpay Payment ID: ${invoice.razorpayPaymentId}", 40f, y, body)

        y += 24f
        canvas.drawLine(40f, y, 555f, y, line)
        y += 26f

        // Billed To
        canvas.drawText("BILLED TO", 40f, y, heading)
        y += 20f
        canvas.drawText(invoice.userName, 40f, y, bodyBold)
        y += 17f
        canvas.drawText("Email: ${invoice.userEmail}", 40f, y, body)
        y += 17f
        canvas.drawText("Phone: ${invoice.userPhone}", 40f, y, body)

        y += 30f
        // Plan summary pill card
        canvas.drawRoundRect(RectF(40f, y, 555f, y + 62f), 12f, 12f, softCard)
        canvas.drawText("SUBSCRIPTION PLAN", 58f, y + 22f, heading)
        canvas.drawText("VALIDITY & AI CREDITS", 537f, y + 22f, rightHeading)
        canvas.drawText(invoice.planName, 58f, y + 44f, bodyBold)
        val creditsLabel = if (invoice.aiCreditsGranted > 0) "${invoice.durationDays} Days  •  ${invoice.aiCreditsGranted} AI Credits" else "${invoice.durationDays} Days"
        canvas.drawText(creditsLabel, 537f, y + 44f, rightBold)

        y += 86f
        // Itemized Price Breakdown
        val boxStart = y
        val extraPromoRow = if (invoice.discountAmountInr > 0) 24f else 0f
        val extraGiftNote = if (!invoice.gstEnabled) 32f else 0f
        val boxHeight = 166f + extraPromoRow + extraGiftNote
        canvas.drawRoundRect(RectF(40f, boxStart, 555f, boxStart + boxHeight), 12f, 12f, softCard)

        y += 28f
        canvas.drawText("DESCRIPTION", 58f, y, heading)
        canvas.drawText("AMOUNT (INR)", 537f, y, rightHeading)
        y += 12f
        canvas.drawLine(58f, y, 537f, y, line)
        y += 24f

        canvas.drawText("Base Plan Price (${invoice.planName})", 58f, y, bodyBold)
        canvas.drawText("₹${invoice.basePriceInr}", 537f, y, rightBold)
        y += 24f

        if (invoice.discountAmountInr > 0) {
            val promoLabel = if (invoice.promoCode.isNotBlank()) "Promo Discount (${invoice.promoCode})" else "Promo Discount"
            canvas.drawText(promoLabel, 58f, y, body)
            canvas.drawText("-₹${invoice.discountAmountInr}", 537f, y, rightBody)
            y += 24f
        }

        if (invoice.gstEnabled && invoice.gstPercent > 0) {
            canvas.drawText("GST (${invoice.gstPercent}%)", 58f, y, body)
            canvas.drawText("₹${invoice.gstAmountInr}", 537f, y, rightBody)
            y += 20f
        } else {
            canvas.drawText("GST", 58f, y, body)
            canvas.drawText("₹0 (Waived)", 537f, y, rightBody)
            y += 14f
            val giftRect = RectF(58f, y, 537f, y + 24f)
            canvas.drawRoundRect(giftRect, 8f, 8f, giftCard)
            canvas.drawText(invoice.gstOffLabel.take(56), 70f, y + 16f, giftText)
            y += 32f
        }

        canvas.drawLine(58f, y, 537f, y, line)
        y += 28f
        canvas.drawText("TOTAL PAID", 58f, y, heading)
        canvas.drawText("₹${invoice.finalPayableInr}", 537f, y, rightAccent)

        // Notes & Trust Footer
        y = boxStart + boxHeight + 48f
        canvas.drawText("Thank you for upgrading with SKRIPZO!", 40f, y, bodyBold)
        y += 18f
        canvas.drawText("Your Ad-Free Studio, expanded full-screen workspace, and AI credits are linked to your account.", 40f, y, body)
        y += 16f
        canvas.drawText("For billing questions, email support@minesaf.in with Invoice ID ${invoice.invoiceId}.", 40f, y, body)

        canvas.drawLine(40f, 772f, 555f, 772f, line)
        canvas.drawText("This is a computer-generated invoice from SKRIPZO (A minesaf.in Studio). No signature required.", 40f, 796f, body)
        canvas.drawText("Powered by minesaf.in", 555f, 796f, rightBody)

        canvas.restore()
    }

    private fun sanitizeId(raw: String): String =
        raw.replace(Regex("[^A-Za-z0-9_-]"), "_").take(40).ifBlank { "invoice" }
}
