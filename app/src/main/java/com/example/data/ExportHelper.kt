package com.example.data

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.util.Formatters
import java.io.File
import java.io.FileOutputStream

object ExportHelper {

    fun printInvoicePdf(
        context: Context,
        companyName: String,
        invoice: Invoice,
        thermal: Boolean,
    ) {
        val printManager = context.getSystemService(PrintManager::class.java) ?: return
        val jobName = "${companyName}_${invoice.invoiceNumber}"
        val attrs = if (thermal) {
            PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize("THERMAL_80", "Thermal 80mm", 3150, 8000))
                .setColorMode(PrintAttributes.COLOR_MODE_MONOCHROME)
                .build()
        } else {
            PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                .build()
        }

        printManager.print(jobName, object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?,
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
                callback: WriteResultCallback,
            ) {
                val pdf = PdfDocument()
                val pageWidth = if (thermal) 226 else 595
                val pageHeight = if (thermal) 520 else 842
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
                val page = pdf.startPage(pageInfo)
                val canvas = page.canvas

                val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#145240")
                    textSize = if (thermal) 11f else 20f
                    isFakeBoldText = true
                    textAlign = Paint.Align.CENTER
                }
                val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#1B2A24")
                    textSize = if (thermal) 8.5f else 12f
                    textAlign = Paint.Align.RIGHT
                }
                val linePaint = Paint().apply {
                    color = Color.parseColor("#B38D3D")
                    strokeWidth = if (thermal) 1f else 2f
                }

                val centerX = pageWidth / 2f
                val rightX = pageWidth - (if (thermal) 10f else 36f)
                val leftX = if (thermal) 10f else 36f
                var y = if (thermal) 24f else 54f

                canvas.drawText(companyName, centerX, y, titlePaint)
                y += if (thermal) 16f else 26f
                val kindLabel = when (invoice.kind) {
                    "SALE" -> "فاتورة مبيعات"
                    "SALE_RETURN" -> "مرتجع مبيعات"
                    "PURCHASE" -> "فاتورة مشتريات"
                    else -> "مرتجع مشتريات"
                }
                bodyPaint.textAlign = Paint.Align.CENTER
                canvas.drawText("$kindLabel — ${invoice.invoiceNumber}", centerX, y, bodyPaint)
                y += if (thermal) 10f else 16f
                canvas.drawLine(leftX, y, rightX, y, linePaint)
                y += if (thermal) 16f else 26f

                bodyPaint.textAlign = Paint.Align.RIGHT
                canvas.drawText("الطرف: ${invoice.contactName}", rightX, y, bodyPaint)
                y += if (thermal) 14f else 20f
                canvas.drawText("التاريخ: ${Formatters.dateTimeShort(invoice.createdAt?.toDate())}", rightX, y, bodyPaint)
                y += if (thermal) 14f else 20f
                canvas.drawText("العملة: ${invoice.currencyCode.labelAr} (سعر الصرف: ${Formatters.number(invoice.exchangeRate)})", rightX, y, bodyPaint)
                y += if (thermal) 12f else 20f
                canvas.drawLine(leftX, y, rightX, y, linePaint)
                y += if (thermal) 16f else 24f

                val sym = invoice.currencyCode.symbol
                invoice.parsedItems.forEach { item ->
                    canvas.drawText("${item.name} (${Formatters.number(item.qty)} × ${Formatters.number(item.unitPrice)}) = ${Formatters.money(item.total, sym)}", rightX, y, bodyPaint)
                    y += if (thermal) 14f else 20f
                }

                y += if (thermal) 6f else 10f
                canvas.drawLine(leftX, y, rightX, y, linePaint)
                y += if (thermal) 16f else 24f

                canvas.drawText("المجموع الفرعي: ${Formatters.money(invoice.subtotal, sym)}", rightX, y, bodyPaint)
                y += if (thermal) 14f else 20f
                canvas.drawText("الخصم: ${Formatters.money(invoice.discount, sym)}", rightX, y, bodyPaint)
                y += if (thermal) 14f else 20f
                canvas.drawText("الضريبة: ${Formatters.money(invoice.tax, sym)}", rightX, y, bodyPaint)
                y += if (thermal) 16f else 24f
                titlePaint.textSize = if (thermal) 10.5f else 16f
                titlePaint.textAlign = Paint.Align.RIGHT
                canvas.drawText("الإجمالي النهائي: ${Formatters.money(invoice.total, sym)}", rightX, y, titlePaint)
                y += if (thermal) 14f else 22f
                canvas.drawText("المدفوع: ${Formatters.money(invoice.amountPaid, sym)} | المتبقي: ${Formatters.money(invoice.remaining, sym)}", rightX, y, bodyPaint)

                pdf.finishPage(page)
                try {
                    FileOutputStream(destination.fileDescriptor).use { out ->
                        pdf.writeTo(out)
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                } finally {
                    pdf.close()
                }
            }
        }, attrs)
    }

    fun shareCsvReport(
        context: Context,
        fileName: String,
        headers: List<String>,
        rows: List<List<String>>,
    ): Result<Unit> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "$fileName.csv")
        val sb = StringBuilder()
        // UTF-8 BOM ensures Microsoft Excel renders Arabic text accurately
        sb.append('\uFEFF')
        sb.appendLine(headers.joinToString(",") { escapeCsv(it) })
        rows.forEach { row ->
            sb.appendLine(row.joinToString(",") { escapeCsv(it) })
        }
        file.writeText(sb.toString(), Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, fileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة / تصدير التقرير (Excel CSV)"))
    }

    private fun escapeCsv(value: String): String {
        val clean = value.replace("\"", "\"\"")
        return "\"$clean\""
    }
}
