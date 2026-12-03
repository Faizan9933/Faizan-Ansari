package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.print.PrintAttributes
import android.print.PrintManager
import android.text.TextUtils
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.data.local.SaleInvoiceEntity
import com.example.data.model.InvoiceItem
import com.example.data.model.formatDateTime
import com.example.data.model.formatInr
import java.util.Locale

object InvoiceShareAndPrint {

  fun formatWhatsAppReceipt(invoice: SaleInvoiceEntity, items: List<InvoiceItem>): String {
    val sb = StringBuilder()
    sb.appendLine("*FAIZAN MEDICAL STORE*")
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
    sb.append("Thank you for visiting Faizan Medical Store! Get well soon.")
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

  fun printInvoice(context: Context, invoice: SaleInvoiceEntity, items: List<InvoiceItem>) {
    val webView = WebView(context)
    webView.webViewClient = object : WebViewClient() {
      override fun onPageFinished(view: WebView?, url: String?) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val jobName = "FaizanMedicalStore_${invoice.invoiceNumber}"
        val adapter = webView.createPrintDocumentAdapter(jobName)
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
      }
    }

    val rowsHtml = items.joinToString("\n") { item ->
      """
      <tr>
        <td>
          <strong>${TextUtils.htmlEncode(item.brandName)}</strong><br/>
          <span class="sub">${TextUtils.htmlEncode(item.dosageForm)} • Batch ${TextUtils.htmlEncode(item.batchNo)} • ${TextUtils.htmlEncode(item.rackLocation)}</span>
        </td>
        <td class="num">${item.quantity}</td>
        <td class="num">${TextUtils.htmlEncode(formatInr(item.mrp))}</td>
        <td class="num"><strong>${TextUtils.htmlEncode(formatInr(item.lineTotal))}</strong></td>
      </tr>
      """.trimIndent()
    }

    val discountRow = if (invoice.discountPercent > 0.0) {
      val pct = String.format(Locale.US, "%.1f", invoice.discountPercent).removeSuffix(".0")
      """
      <tr>
        <td colspan="3" class="num">Discount ($pct%)</td>
        <td class="num">-${TextUtils.htmlEncode(formatInr(invoice.discountAmount))}</td>
      </tr>
      """.trimIndent()
    } else ""

    val mobileHtml = if (invoice.customerMobile.isNotBlank()) {
      "<div><strong>Mobile:</strong> ${TextUtils.htmlEncode(invoice.customerMobile)}</div>"
    } else ""

    val html = """
      <!DOCTYPE html>
      <html>
      <head>
        <meta charset="utf-8" />
        <style>
          body { font-family: sans-serif; color: #11221F; padding: 24px; max-width: 720px; margin: 0 auto; }
          .header { border-bottom: 2px solid #0B6E5B; padding-bottom: 12px; margin-bottom: 16px; display: flex; justify-content: space-between; align-items: flex-end; }
          .store { font-size: 22px; font-weight: 700; color: #0B6E5B; }
          .tag { font-size: 12px; color: #4A635E; }
          .meta { display: flex; justify-content: space-between; font-size: 13px; margin-bottom: 16px; background: #F4F9F7; padding: 12px; border-radius: 8px; }
          table { width: 100%; border-collapse: collapse; margin-bottom: 16px; }
          th { text-align: left; font-size: 12px; text-transform: uppercase; color: #4A635E; border-bottom: 1px solid #DCE6E3; padding: 8px 6px; }
          td { padding: 10px 6px; border-bottom: 1px solid #EEF3F1; font-size: 13px; vertical-align: top; }
          .sub { font-size: 11px; color: #5B716D; }
          .num { text-align: right; white-space: nowrap; }
          .totals td { border-bottom: none; padding: 5px 6px; }
          .grand td { border-top: 2px solid #0B6E5B; font-size: 16px; font-weight: 700; color: #0B6E5B; padding-top: 10px; }
          .footer { margin-top: 28px; text-align: center; font-size: 12px; color: #5B716D; border-top: 1px dashed #CBD8D4; padding-top: 12px; }
        </style>
      </head>
      <body>
        <div class="header">
          <div>
            <div class="store">FAIZAN MEDICAL STORE</div>
            <div class="tag">Retail Pharmacy &amp; Healthcare Counter</div>
          </div>
          <div style="text-align:right; font-size:12px;">
            <div><strong>Invoice:</strong> ${TextUtils.htmlEncode(invoice.invoiceNumber)}</div>
            <div>${TextUtils.htmlEncode(formatDateTime(invoice.createdAt))}</div>
          </div>
        </div>
        <div class="meta">
          <div>
            <div><strong>Customer:</strong> ${TextUtils.htmlEncode(invoice.customerName)}</div>
            $mobileHtml
          </div>
          <div style="text-align:right;">
            <div><strong>Billed By:</strong> ${TextUtils.htmlEncode(invoice.createdByRole)}</div>
          </div>
        </div>
        <table>
          <thead>
            <tr>
              <th>Medicine &amp; Details</th>
              <th class="num">Qty</th>
              <th class="num">MRP</th>
              <th class="num">Amount</th>
            </tr>
          </thead>
          <tbody>
            $rowsHtml
          </tbody>
          <tfoot class="totals">
            <tr>
              <td colspan="3" class="num">Subtotal</td>
              <td class="num">${TextUtils.htmlEncode(formatInr(invoice.subtotal))}</td>
            </tr>
            $discountRow
            <tr class="grand">
              <td colspan="3" class="num">Grand Total</td>
              <td class="num">${TextUtils.htmlEncode(formatInr(invoice.grandTotal))}</td>
            </tr>
          </tfoot>
        </table>
        <div class="footer">
          Thank you for your visit. Please check expiry dates before use.
        </div>
      </body>
      </html>
    """.trimIndent()

    webView.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
  }
}
