package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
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
import android.print.pdf.PrintedPdfDocument
import android.text.TextPaint
import android.util.Log
import com.example.data.local.SaleInvoiceEntity
import com.example.data.model.InvoiceItem
import com.example.data.model.StoreProfile
import com.example.data.model.formatDateTime
import com.example.data.model.formatInr
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale

object InvoiceShareAndPrint {

  fun formatWhatsAppReceipt(
    invoice: SaleInvoiceEntity,
    items: List<InvoiceItem>,
    storeProfile: StoreProfile = StoreProfile(),
  ): String {
    val storeName = storeProfile.storeName.trim().ifBlank { "FA Pharmax" }
    val sb = StringBuilder()
    sb.appendLine("*${storeName.uppercase(Locale.ROOT)}*")
    if (storeProfile.storeAddress.isNotBlank()) {
      sb.appendLine(storeProfile.storeAddress.trim())
    }
    if (storeProfile.phoneNumber.isNotBlank()) {
      sb.appendLine("Ph: ${storeProfile.phoneNumber.trim()}")
    }
    val regParts = buildList {
      if (storeProfile.dlNumber.isNotBlank()) add("DL No: ${storeProfile.dlNumber.trim()}")
      if (storeProfile.gstin.isNotBlank()) add("GSTIN: ${storeProfile.gstin.trim()}")
    }
    if (regParts.isNotEmpty()) {
      sb.appendLine(regParts.joinToString(" • "))
    }
    sb.appendLine("Pharmacy Invoice Receipt")
    sb.appendLine("----------------------------")
    sb.appendLine("Invoice: *${invoice.invoiceNumber}*")
    sb.appendLine("Date: ${formatDateTime(invoice.createdAt)}")
    sb.appendLine("Customer: ${invoice.customerName}")
    if (invoice.customerMobile.isNotBlank()) {
      sb.appendLine("Mobile: ${invoice.customerMobile}")
    }
    sb.appendLine("----------------------------")
    items.forEachIndexed { index, item ->
      sb.appendLine("${index + 1}. *${item.brandName}* (${item.dosageForm})")
      sb.appendLine("   ${item.quantity} x ${formatInr(item.mrp)} = *${formatInr(item.lineTotal)}*")
    }
    sb.appendLine("----------------------------")
    sb.appendLine("Subtotal: ${formatInr(invoice.subtotal)}")
    if (invoice.discountPercent > 0.0) {
      val discLabel = String.format(Locale.US, "%.1f", invoice.discountPercent).removeSuffix(".0")
      sb.appendLine("Discount ($discLabel%): -${formatInr(invoice.discountAmount)}")
    }
    sb.appendLine("*Grand Total: ${formatInr(invoice.grandTotal)}*")
    sb.appendLine("----------------------------")
    sb.append("Thank you for visiting $storeName! Get well soon.")
    return sb.toString()
  }

  fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
  }

  fun shareReceiptText(context: Context, receiptText: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_TEXT, receiptText)
    }
    context.startActivity(Intent.createChooser(intent, "Share Invoice via"))
  }

  fun printInvoice(
    context: Context,
    invoice: SaleInvoiceEntity,
    items: List<InvoiceItem>,
    storeProfile: StoreProfile = StoreProfile(),
  ) {
    val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
    val storeName = storeProfile.storeName.trim().ifBlank { "FA Pharmax" }
    val safeJobPrefix =
      storeName.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').ifBlank { "FA_Pharmax" }
    val jobName = "${safeJobPrefix}_${invoice.invoiceNumber}"

    runCatching {
      val adapter = InvoicePdfPrintAdapter(context, invoice, items, storeProfile, jobName)
      printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }.onFailure { err ->
      Log.e("InvoiceShareAndPrint", "Failed to start native PDF print job", err)
    }
  }

  private class InvoicePdfPrintAdapter(
    private val context: Context,
    private val invoice: SaleInvoiceEntity,
    private val items: List<InvoiceItem>,
    private val storeProfile: StoreProfile,
    private val jobName: String,
  ) : PrintDocumentAdapter() {

    private var printAttributes: PrintAttributes = PrintAttributes.Builder().build()

    override fun onLayout(
      oldAttributes: PrintAttributes?,
      newAttributes: PrintAttributes?,
      cancellationSignal: CancellationSignal?,
      callback: LayoutResultCallback?,
      extras: Bundle?,
    ) {
      if (cancellationSignal?.isCanceled == true) {
        callback?.onLayoutCancelled()
        return
      }
      printAttributes = newAttributes ?: PrintAttributes.Builder().build()
      val totalPages = computePageCount(items.size)
      val info =
        PrintDocumentInfo.Builder("$jobName.pdf")
          .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
          .setPageCount(totalPages)
          .build()
      callback?.onLayoutFinished(info, true)
    }

    override fun onWrite(
      pages: Array<out PageRange>?,
      destination: ParcelFileDescriptor?,
      cancellationSignal: CancellationSignal?,
      callback: WriteResultCallback?,
    ) {
      if (destination == null) {
        callback?.onWriteFailed("Missing output file descriptor")
        return
      }
      val pdfDoc = PrintedPdfDocument(context, printAttributes)
      try {
        val totalPages = computePageCount(items.size)
        val firstPageCapacity = 16
        val laterPageCapacity = 24

        var itemCursor = 0
        for (pageIndex in 0 until totalPages) {
          if (cancellationSignal?.isCanceled == true) {
            callback?.onWriteCancelled()
            return
          }
          val page = pdfDoc.startPage(pageIndex)
          val count =
            if (pageIndex == 0) firstPageCapacity else laterPageCapacity
          val slice =
            if (itemCursor < items.size) {
              items.subList(itemCursor, (itemCursor + count).coerceAtMost(items.size))
            } else {
              emptyList()
            }
          itemCursor += slice.size
          val isLastPage = pageIndex == totalPages - 1
          drawInvoicePage(page, pageIndex == 0, isLastPage, slice)
          pdfDoc.finishPage(page)
        }

        FileOutputStream(destination.fileDescriptor).use { out ->
          pdfDoc.writeTo(out)
        }
        callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
      } catch (e: IOException) {
        Log.e("InvoicePdfPrintAdapter", "Failed writing PDF output", e)
        callback?.onWriteFailed(e.localizedMessage ?: "PDF write failed")
      } finally {
        pdfDoc.close()
      }
    }

    private fun computePageCount(itemCount: Int): Int {
      if (itemCount <= 16) return 1
      val remaining = itemCount - 16
      return 1 + ((remaining + 23) / 24)
    }

    private fun drawInvoicePage(
      page: PdfDocument.Page,
      isFirstPage: Boolean,
      isLastPage: Boolean,
      slice: List<InvoiceItem>,
    ) {
      val canvas = page.canvas
      val pageWidth = page.info.pageWidth.toFloat()
      val margin = 36f
      val rightEdge = pageWidth - margin
      var y = 42f

      val primaryColor = Color.rgb(11, 110, 91)
      val darkText = Color.rgb(17, 34, 31)
      val mutedText = Color.rgb(74, 99, 94)
      val dividerColor = Color.rgb(212, 224, 220)
      val cardBg = Color.rgb(244, 249, 247)

      val titlePaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
          color = primaryColor
          textSize = 18f
          typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
      val headingPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
          color = darkText
          textSize = 11f
          typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
      val bodyPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
          color = darkText
          textSize = 10.5f
          typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
      val mutedPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
          color = mutedText
          textSize = 9.5f
          typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
      val rightBodyPaint =
        TextPaint(bodyPaint).apply { textAlign = Paint.Align.RIGHT }
      val rightHeadingPaint =
        TextPaint(headingPaint).apply { textAlign = Paint.Align.RIGHT }
      val rightTitlePaint =
        TextPaint(titlePaint).apply {
          textSize = 13f
          textAlign = Paint.Align.RIGHT
        }
      val linePaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = dividerColor
          strokeWidth = 1f
        }
      val accentLinePaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = primaryColor
          strokeWidth = 2f
        }

      val storeName = storeProfile.storeName.trim().ifBlank { "FA Pharmax" }

      if (isFirstPage) {
        canvas.drawText(storeName.uppercase(Locale.ROOT), margin, y, titlePaint)
        canvas.drawText("Invoice: ${invoice.invoiceNumber}", rightEdge, y - 2f, rightHeadingPaint)
        y += 15f
        canvas.drawText(formatDateTime(invoice.createdAt), rightEdge, y, TextPaint(mutedPaint).apply {
          textAlign = Paint.Align.RIGHT
        })

        if (storeProfile.storeAddress.isNotBlank()) {
          canvas.drawText(storeProfile.storeAddress.trim().take(72), margin, y, mutedPaint)
          y += 13f
        }
        val contactParts = buildList {
          if (storeProfile.phoneNumber.isNotBlank()) add("Ph: ${storeProfile.phoneNumber.trim()}")
          if (storeProfile.dlNumber.isNotBlank()) add("DL No: ${storeProfile.dlNumber.trim()}")
          if (storeProfile.gstin.isNotBlank()) add("GSTIN: ${storeProfile.gstin.trim()}")
        }
        if (contactParts.isNotEmpty()) {
          canvas.drawText(contactParts.joinToString("  •  "), margin, y, mutedPaint)
          y += 13f
        } else {
          canvas.drawText("Smart Pharmacy Management • Retail Tax Invoice", margin, y, mutedPaint)
          y += 13f
        }

        y += 4f
        canvas.drawLine(margin, y, rightEdge, y, accentLinePaint)
        y += 12f

        val boxPaint = Paint().apply { color = cardBg }
        val boxBottom = y + if (invoice.customerMobile.isNotBlank()) 36f else 24f
        canvas.drawRect(margin, y, rightEdge, boxBottom, boxPaint)
        canvas.drawText("Customer: ${invoice.customerName}", margin + 10f, y + 15f, headingPaint)
        canvas.drawText("Billed By: ${invoice.createdByRole}", rightEdge - 10f, y + 15f, rightBodyPaint)
        if (invoice.customerMobile.isNotBlank()) {
          canvas.drawText("Mobile: ${invoice.customerMobile}", margin + 10f, y + 29f, mutedPaint)
        }
        y = boxBottom + 14f
      } else {
        canvas.drawText("${storeName.uppercase(Locale.ROOT)} • ${invoice.invoiceNumber} (cont.)", margin, y, mutedPaint)
        y += 16f
      }

      // Table column headers
      val amtX = rightEdge
      val mrpX = rightEdge - 78f
      val qtyX = rightEdge - 138f
      canvas.drawText("MEDICINE & DETAILS", margin, y, headingPaint)
      canvas.drawText("QTY", qtyX, y, rightHeadingPaint)
      canvas.drawText("MRP", mrpX, y, rightHeadingPaint)
      canvas.drawText("AMOUNT", amtX, y, rightHeadingPaint)
      y += 6f
      canvas.drawLine(margin, y, rightEdge, y, linePaint)
      y += 14f

      for (item in slice) {
        canvas.drawText(item.brandName.take(44), margin, y, headingPaint)
        canvas.drawText(item.quantity.toString(), qtyX, y, rightBodyPaint)
        canvas.drawText(formatInr(item.mrp), mrpX, y, rightBodyPaint)
        canvas.drawText(formatInr(item.lineTotal), amtX, y, rightHeadingPaint)
        y += 12f
        val detail = "${item.dosageForm} • Batch ${item.batchNo} • ${item.rackLocation}"
        canvas.drawText(detail.take(62), margin, y, mutedPaint)
        y += 7f
        canvas.drawLine(margin, y, rightEdge, y, linePaint)
        y += 13f
      }

      if (isLastPage) {
        y += 6f
        canvas.drawText("Subtotal", mrpX - 10f, y, rightBodyPaint)
        canvas.drawText(formatInr(invoice.subtotal), amtX, y, rightBodyPaint)
        y += 14f

        if (invoice.discountPercent > 0.0) {
          val pct = String.format(Locale.US, "%.1f", invoice.discountPercent).removeSuffix(".0")
          canvas.drawText("Discount ($pct%)", mrpX - 10f, y, rightBodyPaint)
          canvas.drawText("-${formatInr(invoice.discountAmount)}", amtX, y, rightBodyPaint)
          y += 14f
        }

        canvas.drawLine(qtyX - 20f, y - 4f, rightEdge, y - 4f, accentLinePaint)
        y += 10f
        canvas.drawText("Grand Total", mrpX - 10f, y, rightTitlePaint)
        canvas.drawText(formatInr(invoice.grandTotal), amtX, y, rightTitlePaint)
        y += 26f

        canvas.drawLine(margin, y, rightEdge, y, linePaint)
        y += 14f
        val centerPaint =
          TextPaint(mutedPaint).apply { textAlign = Paint.Align.CENTER }
        canvas.drawText(
          "Thank you for visiting $storeName. Please check expiry dates before use.",
          pageWidth / 2f,
          y,
          centerPaint,
        )
      }
    }
  }
}
