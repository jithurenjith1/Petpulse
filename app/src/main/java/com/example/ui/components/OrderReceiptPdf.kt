package com.petpulse.app.ui.components

import android.util.Log
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.petpulse.app.data.model.AdminOrder
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Writes the order receipt as a one-page A4 PDF and opens the share sheet.
 *
 * Still NOT a tax invoice - see OrderReceipt.kt. It becomes one when Wagmiya's GST
 * registration is live and orders are billed in Wagmiya's own name.
 *
 * Returns false if anything fails, so the caller can fall back to sharing the text.
 */
fun shareOrderReceiptPdf(context: Context, order: AdminOrder): Boolean {
    return try {
        val lines = buildOrderReceipt(order).lines()
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        val canvas = page.canvas

        val title = Paint().apply { textSize = 18f; isFakeBoldText = true; color = 0xFF7B2C6E.toInt() }
        val mono = Paint().apply { textSize = 9.5f; color = 0xFF241A22.toInt() }
        val muted = Paint().apply { textSize = 8.5f; color = 0xFF6F6070.toInt() }

        var y = 56f
        val left = 42f
        canvas.drawText("WAGMIYA", left, y, title)
        y += 16f
        canvas.drawText("ORDER RECEIPT", left, y, muted)
        y += 20f

        for (line in lines) {
            if (y > 800f) break
            val paint = when {
                line.contains("not a tax invoice") -> muted
                line.isBlank() -> mono
                else -> mono
            }
            canvas.drawText(line, left, y, paint)
            y += 13f
        }
        doc.finishPage(page)

        val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
        val file = File(dir, "wagmiya-receipt-" + order.orderNumber + ".pdf")
        file.outputStream().use { doc.writeTo(it) }
        doc.close()

        val uri: Uri = FileProvider.getUriForFile(
            context, context.packageName + ".fileprovider", file
        )
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Wagmiya receipt " + order.orderNumber)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Share receipt"))
        true
    } catch (e: Exception) {
        Log.e("Wagmiya/OrderReceiptPdf", "swallowed exception", e)
        false
    }
}
