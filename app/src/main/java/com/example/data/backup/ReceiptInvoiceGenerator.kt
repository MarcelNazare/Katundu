package com.example.data.backup

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.data.local.SaleWithLineItems
import com.example.domain.model.AppSettings
import com.example.domain.model.DocumentKind
import com.example.domain.model.MoneyFormat
import com.example.domain.model.PaymentMethod
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

object ReceiptInvoiceGenerator {

  fun documentNumber(saleNumber: String, kind: DocumentKind): String {
    return if (saleNumber.startsWith("S-", ignoreCase = true)) {
      "${kind.prefix}-${saleNumber.substring(2)}"
    } else {
      "${kind.prefix}-$saleNumber"
    }
  }

  fun suggestedPdfFilename(saleNumber: String, kind: DocumentKind): String {
    val docNo = documentNumber(saleNumber, kind).replace(Regex("[^A-Za-z0-9._-]"), "_")
    return "Katundu_${kind.label}_$docNo.pdf"
  }

  fun buildShareText(
    saleWithLines: SaleWithLineItems,
    settings: AppSettings,
    kind: DocumentKind,
    customerNameOverride: String? = null,
    customerContactOverride: String? = null,
  ): String {
    val sale = saleWithLines.sale
    val currency = settings.currency
    val docNo = documentNumber(sale.saleNumber, kind)
    val method = PaymentMethod.fromCode(sale.paymentMethod)
    val customerName = (customerNameOverride ?: sale.customerName).trim()
    val customerContact = (customerContactOverride ?: sale.customerContact).trim()
    val dateFmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(sale.createdAt))
    val divider = "--------------------------------"

    return buildString {
      appendLine(settings.businessName.ifBlank { "Katundu Store" }.uppercase(Locale.getDefault()))
      if (settings.businessAddress.isNotBlank()) appendLine(settings.businessAddress)
      if (settings.businessPhone.isNotBlank()) appendLine("Tel: ${settings.businessPhone}")
      if (settings.businessTaxId.isNotBlank()) appendLine("Tax ID / TPIN: ${settings.businessTaxId}")
      appendLine(divider)
      appendLine("${kind.label.uppercase(Locale.getDefault())}: $docNo")
      appendLine("Ref Sale: ${sale.saleNumber}")
      appendLine("Date: $dateFmt")
      appendLine("Status: ${if (sale.isVoided) "VOIDED" else "PAID (${method.label})"}")
      if (customerName.isNotBlank() || customerContact.isNotBlank()) {
        appendLine(divider)
        appendLine(if (kind == DocumentKind.INVOICE) "BILL TO:" else "CUSTOMER:")
        if (customerName.isNotBlank()) appendLine(customerName)
        if (customerContact.isNotBlank()) appendLine(customerContact)
      }
      appendLine(divider)
      for (line in saleWithLines.lineItems) {
        val lineTotal = MoneyFormat.formatCents(line.lineTotalCents, currency)
        val unitPrice = MoneyFormat.formatCents(line.unitSellPriceCents, currency)
        appendLine("${line.itemNameSnapshot}")
        val skuPart = if (line.itemSkuSnapshot.isNotBlank()) " [${line.itemSkuSnapshot}]" else ""
        appendLine("  ${line.quantity} x $unitPrice$skuPart = $lineTotal")
      }
      appendLine(divider)
      appendLine("Subtotal: ${MoneyFormat.formatCents(sale.subtotalCents, currency)}")
      if (sale.discountCents > 0L) {
        appendLine("Discount: ${MoneyFormat.formatCents(-sale.discountCents, currency)}")
      }
      if (settings.showTaxBreakdown) {
        val taxInfo = MoneyFormat.calculateDisplayTax(sale.totalCents, settings.taxRateBps, settings.taxInclusive)
        val mode = if (taxInfo.isInclusive) "incl." else "excl."
        appendLine("Tax (${taxInfo.ratePercentLabel} $mode): ${MoneyFormat.formatCents(taxInfo.taxCents, currency)}")
        if (!taxInfo.isInclusive) {
          appendLine("Net Amount: ${MoneyFormat.formatCents(taxInfo.netCents, currency)}")
        }
      }
      val displayTotal =
        if (settings.showTaxBreakdown && !settings.taxInclusive) {
          MoneyFormat.calculateDisplayTax(sale.totalCents, settings.taxRateBps, false).grossCents
        } else {
          sale.totalCents
        }
      appendLine("TOTAL: ${MoneyFormat.formatCents(displayTotal, currency)}")
      val tendered = sale.cashTenderedCents
      if (tendered != null && method == PaymentMethod.CASH && !sale.isVoided) {
        appendLine("Cash Tendered: ${MoneyFormat.formatCents(tendered, currency)}")
        val change = tendered - displayTotal
        if (change >= 0L) {
          appendLine("Change Due: ${MoneyFormat.formatCents(change, currency)}")
        }
      }
      if (sale.note.isNotBlank()) {
        appendLine(divider)
        appendLine("Note: ${sale.note}")
      }
      appendLine(divider)
      appendLine(settings.receiptFooter.ifBlank { "Thank you for your business!" })
    }.trimEnd()
  }

  fun writePdfToStream(
    saleWithLines: SaleWithLineItems,
    settings: AppSettings,
    kind: DocumentKind,
    outputStream: OutputStream,
    customerNameOverride: String? = null,
    customerContactOverride: String? = null,
  ) {
    val pdfDocument = PdfDocument()
    try {
      when (kind) {
        DocumentKind.RECEIPT ->
          renderReceiptPdf(
            pdfDocument = pdfDocument,
            saleWithLines = saleWithLines,
            settings = settings,
            customerName = (customerNameOverride ?: saleWithLines.sale.customerName).trim(),
            customerContact = (customerContactOverride ?: saleWithLines.sale.customerContact).trim(),
          )
        DocumentKind.INVOICE ->
          renderInvoicePdf(
            pdfDocument = pdfDocument,
            saleWithLines = saleWithLines,
            settings = settings,
            customerName = (customerNameOverride ?: saleWithLines.sale.customerName).trim(),
            customerContact = (customerContactOverride ?: saleWithLines.sale.customerContact).trim(),
          )
      }
      pdfDocument.writeTo(outputStream)
      outputStream.flush()
    } finally {
      pdfDocument.close()
    }
  }

  fun createCachePdfFile(
    context: Context,
    saleWithLines: SaleWithLineItems,
    settings: AppSettings,
    kind: DocumentKind,
    customerNameOverride: String? = null,
    customerContactOverride: String? = null,
  ): File {
    val dir = File(context.cacheDir, "shared_docs").apply { if (!exists()) mkdirs() }
    val filename = suggestedPdfFilename(saleWithLines.sale.saleNumber, kind)
    val file = File(dir, filename)
    FileOutputStream(file).use { out ->
      writePdfToStream(
        saleWithLines = saleWithLines,
        settings = settings,
        kind = kind,
        outputStream = out,
        customerNameOverride = customerNameOverride,
        customerContactOverride = customerContactOverride,
      )
    }
    return file
  }

  fun getShareablePdfUri(context: Context, file: File): Uri {
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
  }

  fun createSharePdfIntent(
    context: Context,
    file: File,
    saleNumber: String,
    kind: DocumentKind,
  ): Intent {
    val uri = getShareablePdfUri(context, file)
    val docNo = documentNumber(saleNumber, kind)
    val shareIntent =
      Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, "${kind.label} $docNo")
        putExtra(Intent.EXTRA_TEXT, "Attached ${kind.label.lowercase(Locale.getDefault())} $docNo.")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    return Intent.createChooser(shareIntent, "Share ${kind.label} PDF")
  }

  fun createShareTextIntent(
    text: String,
    saleNumber: String,
    kind: DocumentKind,
  ): Intent {
    val docNo = documentNumber(saleNumber, kind)
    val shareIntent =
      Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "${kind.label} $docNo")
        putExtra(Intent.EXTRA_TEXT, text)
      }
    return Intent.createChooser(shareIntent, "Share ${kind.label} Text")
  }

  fun printDocument(
    context: Context,
    saleWithLines: SaleWithLineItems,
    settings: AppSettings,
    kind: DocumentKind,
    customerNameOverride: String? = null,
    customerContactOverride: String? = null,
  ) {
    val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
    val docNo = documentNumber(saleWithLines.sale.saleNumber, kind)
    val jobName = "Katundu_${kind.label}_$docNo"

    val adapter =
      object : PrintDocumentAdapter() {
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
          val info =
            PrintDocumentInfo.Builder(suggestedPdfFilename(saleWithLines.sale.saleNumber, kind))
              .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
              .setPageCount(1)
              .build()
          callback.onLayoutFinished(info, true)
        }

        override fun onWrite(
          pages: Array<out PageRange>,
          destination: ParcelFileDescriptor,
          cancellationSignal: CancellationSignal?,
          callback: WriteResultCallback,
        ) {
          if (cancellationSignal?.isCanceled == true) {
            callback.onWriteCancelled()
            return
          }
          try {
            FileOutputStream(destination.fileDescriptor).use { out ->
              writePdfToStream(
                saleWithLines = saleWithLines,
                settings = settings,
                kind = kind,
                outputStream = out,
                customerNameOverride = customerNameOverride,
                customerContactOverride = customerContactOverride,
              )
            }
            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
          } catch (e: Exception) {
            callback.onWriteFailed(e.message)
          }
        }
      }

    printManager.print(jobName, adapter, PrintAttributes.Builder().build())
  }

  private fun renderReceiptPdf(
    pdfDocument: PdfDocument,
    saleWithLines: SaleWithLineItems,
    settings: AppSettings,
    customerName: String,
    customerContact: String,
  ) {
    val sale = saleWithLines.sale
    val currency = settings.currency
    val docNo = documentNumber(sale.saleNumber, DocumentKind.RECEIPT)
    val method = PaymentMethod.fromCode(sale.paymentMethod)
    val dateFmt = SimpleDateFormat("dd MMM yyyy · HH:mm", Locale.getDefault()).format(Date(sale.createdAt))

    val pageWidth = 300
    val estimatedHeight =
      max(
        420,
        300 +
          saleWithLines.lineItems.size * 34 +
          (if (customerName.isNotBlank() || customerContact.isNotBlank()) 44 else 0) +
          (if (sale.discountCents > 0L) 16 else 0) +
          (if (settings.showTaxBreakdown) 16 else 0) +
          (if (sale.cashTenderedCents != null) 28 else 0) +
          (if (sale.isVoided) 18 else 0) +
          (if (sale.note.isNotBlank()) 32 else 0),
      )

    val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, estimatedHeight, 1).create()
    val page = pdfDocument.startPage(pageInfo)
    val c: Canvas = page.canvas
    c.drawColor(Color.WHITE)

    val margin = 18f
    val rightX = pageWidth - margin
    var y = 26f

    val titlePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#09090B")
        textSize = 14f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
      }
    val centerMutedPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#52525B")
        textSize = 8.5f
        textAlign = Paint.Align.CENTER
      }
    val labelPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#52525B")
        textSize = 8.5f
      }
    val valuePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#09090B")
        textSize = 9f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        textAlign = Paint.Align.RIGHT
      }
    val itemTitlePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#09090B")
        textSize = 9.5f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
    val totalLabelPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#09090B")
        textSize = 11.5f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
    val totalValPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#09090B")
        textSize = 12f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.RIGHT
      }
    val dashPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#D4D4D8")
        strokeWidth = 1f
        pathEffect = DashPathEffect(floatArrayOf(4f, 3f), 0f)
      }

    val centerX = pageWidth / 2f
    c.drawText(settings.businessName.ifBlank { "Katundu Store" }.uppercase(Locale.getDefault()), centerX, y, titlePaint)
    y += 13f
    if (settings.businessAddress.isNotBlank()) {
      c.drawText(settings.businessAddress, centerX, y, centerMutedPaint)
      y += 11f
    }
    if (settings.businessPhone.isNotBlank()) {
      c.drawText("Tel: ${settings.businessPhone}", centerX, y, centerMutedPaint)
      y += 11f
    }
    if (settings.businessTaxId.isNotBlank()) {
      c.drawText("TPIN / Tax ID: ${settings.businessTaxId}", centerX, y, centerMutedPaint)
      y += 11f
    }

    y += 4f
    c.drawLine(margin, y, rightX, y, dashPaint)
    y += 14f

    c.drawText("RECEIPT NO", margin, y, labelPaint)
    c.drawText(docNo, rightX, y, valuePaint)
    y += 12f
    c.drawText("DATE", margin, y, labelPaint)
    c.drawText(dateFmt, rightX, y, valuePaint)
    y += 12f
    c.drawText("PAYMENT", margin, y, labelPaint)
    c.drawText(if (sale.isVoided) "VOIDED" else method.label.uppercase(Locale.getDefault()), rightX, y, valuePaint)
    y += 8f

    if (customerName.isNotBlank() || customerContact.isNotBlank()) {
      y += 4f
      c.drawLine(margin, y, rightX, y, dashPaint)
      y += 12f
      c.drawText("CUSTOMER", margin, y, labelPaint)
      if (customerName.isNotBlank()) {
        c.drawText(customerName, rightX, y, valuePaint)
      }
      if (customerContact.isNotBlank()) {
        y += 12f
        c.drawText(customerContact, rightX, y, valuePaint)
      }
      y += 6f
    }

    y += 4f
    c.drawLine(margin, y, rightX, y, dashPaint)
    y += 14f

    for (line in saleWithLines.lineItems) {
      val name = ellipsize(line.itemNameSnapshot, 28)
      c.drawText(name, margin, y, itemTitlePaint)
      c.drawText(MoneyFormat.formatCents(line.lineTotalCents, currency), rightX, y, valuePaint)
      y += 11f
      val qtyLine = "${line.quantity} × ${MoneyFormat.formatCents(line.unitSellPriceCents, currency)}"
      c.drawText(qtyLine, margin + 4f, y, labelPaint)
      y += 14f
    }

    c.drawLine(margin, y, rightX, y, dashPaint)
    y += 14f

    c.drawText("Subtotal", margin, y, labelPaint)
    c.drawText(MoneyFormat.formatCents(sale.subtotalCents, currency), rightX, y, valuePaint)
    y += 12f

    if (sale.discountCents > 0L) {
      c.drawText("Discount", margin, y, labelPaint)
      c.drawText(MoneyFormat.formatCents(-sale.discountCents, currency), rightX, y, valuePaint)
      y += 12f
    }

    val displayTotal =
      if (settings.showTaxBreakdown) {
        val taxInfo = MoneyFormat.calculateDisplayTax(sale.totalCents, settings.taxRateBps, settings.taxInclusive)
        val mode = if (taxInfo.isInclusive) "incl." else "excl."
        c.drawText("Tax (${taxInfo.ratePercentLabel} $mode)", margin, y, labelPaint)
        c.drawText(MoneyFormat.formatCents(taxInfo.taxCents, currency), rightX, y, valuePaint)
        y += 12f
        if (taxInfo.isInclusive) sale.totalCents else taxInfo.grossCents
      } else {
        sale.totalCents
      }

    y += 2f
    c.drawText("TOTAL", margin, y, totalLabelPaint)
    c.drawText(MoneyFormat.formatCents(displayTotal, currency), rightX, y, totalValPaint)
    y += 14f

    val tendered = sale.cashTenderedCents
    if (tendered != null && method == PaymentMethod.CASH && !sale.isVoided) {
      c.drawText("Cash Tendered", margin, y, labelPaint)
      c.drawText(MoneyFormat.formatCents(tendered, currency), rightX, y, valuePaint)
      y += 12f
      val change = tendered - displayTotal
      if (change >= 0L) {
        c.drawText("Change Due", margin, y, labelPaint)
        c.drawText(MoneyFormat.formatCents(change, currency), rightX, y, valuePaint)
        y += 12f
      }
    }

    if (sale.note.isNotBlank()) {
      y += 2f
      c.drawText("Note: ${ellipsize(sale.note, 34)}", margin, y, labelPaint)
      y += 14f
    }

    y += 4f
    c.drawLine(margin, y, rightX, y, dashPaint)
    y += 16f

    if (sale.isVoided) {
      val voidPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.parseColor("#DC2626")
          textSize = 11f
          typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
          textAlign = Paint.Align.CENTER
        }
      c.drawText("*** VOIDED SALE ***", centerX, y, voidPaint)
      y += 14f
    }

    c.drawText(settings.receiptFooter.ifBlank { "Thank you for your business!" }, centerX, y, centerMutedPaint)
    y += 12f
    c.drawText("Sale Ref: ${sale.saleNumber}", centerX, y, centerMutedPaint)

    pdfDocument.finishPage(page)
  }

  private fun renderInvoicePdf(
    pdfDocument: PdfDocument,
    saleWithLines: SaleWithLineItems,
    settings: AppSettings,
    customerName: String,
    customerContact: String,
  ) {
    val sale = saleWithLines.sale
    val currency = settings.currency
    val docNo = documentNumber(sale.saleNumber, DocumentKind.INVOICE)
    val method = PaymentMethod.fromCode(sale.paymentMethod)
    val dateFmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(sale.createdAt))

    // Standard A4 in PostScript points
    val pageWidth = 595
    val pageHeight = 842
    val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
    val page = pdfDocument.startPage(pageInfo)
    val c: Canvas = page.canvas
    c.drawColor(Color.WHITE)

    val margin = 42f
    val rightX = pageWidth - margin
    val darkText = Color.parseColor("#09090B")
    val mutedText = Color.parseColor("#52525B")
    val borderColor = Color.parseColor("#E4E4E7")
    val mutedBg = Color.parseColor("#F4F4F5")

    val headerTitlePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = darkText
        textSize = 20f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
    val invoiceBadgePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = darkText
        textSize = 22f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.RIGHT
      }
    val bodyPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = darkText
        textSize = 10f
      }
    val boldBodyPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = darkText
        textSize = 10f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
    val mutedPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = mutedText
        textSize = 9.5f
      }
    val rightMonoPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = darkText
        textSize = 10f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        textAlign = Paint.Align.RIGHT
      }
    val rightBoldMonoPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = darkText
        textSize = 11f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.RIGHT
      }
    val linePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = borderColor
        strokeWidth = 1f
      }
    val fillPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = mutedBg
        style = Paint.Style.FILL
      }

    // Top accent bar
    val accentBarPaint = Paint().apply { color = darkText }
    c.drawRect(0f, 0f, pageWidth.toFloat(), 8f, accentBarPaint)

    var y = 48f
    c.drawText(settings.businessName.ifBlank { "Katundu Store" }, margin, y, headerTitlePaint)
    c.drawText("INVOICE", rightX, y, invoiceBadgePaint)

    y += 18f
    val leftStartY = y
    if (settings.businessAddress.isNotBlank()) {
      c.drawText(settings.businessAddress, margin, y, mutedPaint)
      y += 14f
    }
    if (settings.businessPhone.isNotBlank()) {
      c.drawText("Tel: ${settings.businessPhone}", margin, y, mutedPaint)
      y += 14f
    }
    if (settings.businessTaxId.isNotBlank()) {
      c.drawText("Tax ID / TPIN: ${settings.businessTaxId}", margin, y, mutedPaint)
      y += 14f
    }

    var rightY = leftStartY
    c.drawText("Invoice #: $docNo", rightX, rightY, rightBoldMonoPaint)
    rightY += 15f
    c.drawText("Sale Ref: ${sale.saleNumber}", rightX, rightY, rightMonoPaint)
    rightY += 15f
    c.drawText("Issued: $dateFmt", rightX, rightY, rightMonoPaint)
    rightY += 15f
    val statusPaint =
      Paint(rightBoldMonoPaint).apply {
        color = if (sale.isVoided) Color.parseColor("#DC2626") else Color.parseColor("#16A34A")
      }
    c.drawText("Status: ${if (sale.isVoided) "VOIDED" else "PAID"}", rightX, rightY, statusPaint)

    y = max(y, rightY) + 22f

    // Bill To + Payment Summary Card
    val cardRect = RectF(margin, y, rightX, y + 66f)
    c.drawRoundRect(cardRect, 6f, 6f, fillPaint)
    val cardStroke =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = borderColor
        style = Paint.Style.STROKE
        strokeWidth = 1f
      }
    c.drawRoundRect(cardRect, 6f, 6f, cardStroke)

    val cardTop = y + 18f
    c.drawText("BILL TO", margin + 14f, cardTop, mutedPaint)
    c.drawText(customerName.ifBlank { "Walk-In Customer" }, margin + 14f, cardTop + 16f, boldBodyPaint)
    if (customerContact.isNotBlank()) {
      c.drawText(customerContact, margin + 14f, cardTop + 31f, mutedPaint)
    }

    c.drawText("PAYMENT METHOD", rightX - 14f, cardTop, Paint(mutedPaint).apply { textAlign = Paint.Align.RIGHT })
    c.drawText(method.label, rightX - 14f, cardTop + 16f, Paint(boldBodyPaint).apply { textAlign = Paint.Align.RIGHT })

    y += 88f

    // Line items table header
    val colItemX = margin + 10f
    val colQtyX = 335f
    val colUnitX = 435f
    val colTotalX = rightX - 10f

    val thRect = RectF(margin, y, rightX, y + 26f)
    c.drawRoundRect(thRect, 4f, 4f, fillPaint)
    val thY = y + 17f
    c.drawText("DESCRIPTION", colItemX, thY, boldBodyPaint)
    c.drawText("QTY", colQtyX, thY, Paint(boldBodyPaint).apply { textAlign = Paint.Align.RIGHT })
    c.drawText("UNIT PRICE", colUnitX, thY, Paint(boldBodyPaint).apply { textAlign = Paint.Align.RIGHT })
    c.drawText("AMOUNT", colTotalX, thY, Paint(boldBodyPaint).apply { textAlign = Paint.Align.RIGHT })
    y += 38f

    for (line in saleWithLines.lineItems) {
      if (y > pageHeight - 190f) break
      c.drawText(ellipsize(line.itemNameSnapshot, 40), colItemX, y, boldBodyPaint)
      c.drawText(line.quantity.toString(), colQtyX, y, rightMonoPaint)
      c.drawText(MoneyFormat.formatCents(line.unitSellPriceCents, currency), colUnitX, y, rightMonoPaint)
      c.drawText(MoneyFormat.formatCents(line.lineTotalCents, currency), colTotalX, y, rightMonoPaint)
      if (line.itemSkuSnapshot.isNotBlank()) {
        y += 13f
        c.drawText("SKU: ${line.itemSkuSnapshot}", colItemX, y, mutedPaint)
      }
      y += 12f
      c.drawLine(margin, y, rightX, y, linePaint)
      y += 18f
    }

    y += 8f
    val summaryLabelX = 365f
    c.drawText("Subtotal", summaryLabelX, y, mutedPaint)
    c.drawText(MoneyFormat.formatCents(sale.subtotalCents, currency), colTotalX, y, rightMonoPaint)
    y += 16f

    if (sale.discountCents > 0L) {
      c.drawText("Discount", summaryLabelX, y, mutedPaint)
      c.drawText(MoneyFormat.formatCents(-sale.discountCents, currency), colTotalX, y, rightMonoPaint)
      y += 16f
    }

    val displayTotal =
      if (settings.showTaxBreakdown) {
        val taxInfo = MoneyFormat.calculateDisplayTax(sale.totalCents, settings.taxRateBps, settings.taxInclusive)
        val mode = if (taxInfo.isInclusive) "incl." else "excl."
        c.drawText("Tax (${taxInfo.ratePercentLabel} $mode)", summaryLabelX, y, mutedPaint)
        c.drawText(MoneyFormat.formatCents(taxInfo.taxCents, currency), colTotalX, y, rightMonoPaint)
        y += 16f
        if (taxInfo.isInclusive) sale.totalCents else taxInfo.grossCents
      } else {
        sale.totalCents
      }

    c.drawLine(summaryLabelX, y - 4f, rightX, y - 4f, linePaint)
    y += 14f

    val totalBox = RectF(summaryLabelX - 10f, y - 16f, rightX, y + 12f)
    c.drawRoundRect(totalBox, 4f, 4f, fillPaint)
    c.drawText("TOTAL", summaryLabelX, y + 2f, Paint(boldBodyPaint).apply { textSize = 12f })
    c.drawText(MoneyFormat.formatCents(displayTotal, currency), colTotalX, y + 2f, Paint(rightBoldMonoPaint).apply { textSize = 12.5f })
    y += 28f

    val tendered = sale.cashTenderedCents
    if (tendered != null && method == PaymentMethod.CASH && !sale.isVoided) {
      c.drawText("Cash Tendered", summaryLabelX, y, mutedPaint)
      c.drawText(MoneyFormat.formatCents(tendered, currency), colTotalX, y, rightMonoPaint)
      y += 15f
      val change = tendered - displayTotal
      if (change >= 0L) {
        c.drawText("Change Due", summaryLabelX, y, mutedPaint)
        c.drawText(MoneyFormat.formatCents(change, currency), colTotalX, y, rightMonoPaint)
        y += 15f
      }
    }

    if (sale.note.isNotBlank()) {
      y += 12f
      c.drawText("Notes: ${sale.note}", margin, y, bodyPaint)
    }

    // Footer at bottom of page
    val footerY = pageHeight - 44f
    c.drawLine(margin, footerY - 16f, rightX, footerY - 16f, linePaint)
    val footerPaint = Paint(mutedPaint).apply { textAlign = Paint.Align.CENTER }
    c.drawText(
      settings.receiptFooter.ifBlank { "Thank you for your business!" },
      pageWidth / 2f,
      footerY,
      footerPaint,
    )

    pdfDocument.finishPage(page)
  }

  private fun ellipsize(text: String, maxChars: Int): String {
    return if (text.length <= maxChars) text else text.take(maxChars - 1) + "…"
  }
}
