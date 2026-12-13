package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.backup.ReceiptInvoiceGenerator
import com.example.data.local.SaleWithLineItems
import com.example.domain.model.AppSettings
import com.example.domain.model.DocumentKind
import com.example.domain.model.MoneyFormat
import com.example.domain.model.PaymentMethod
import com.example.ui.theme.LedgerNumberLarge
import com.example.ui.theme.LedgerNumberMedium
import com.example.ui.theme.LedgerNumberSmall
import com.example.ui.theme.LocalSemanticColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ReceiptInvoiceDialog(
  saleWithLines: SaleWithLineItems,
  settings: AppSettings,
  initialKind: DocumentKind = DocumentKind.RECEIPT,
  justCompletedSale: Boolean = false,
  onSaveBusinessProfile: (name: String, phone: String, address: String, taxId: String, footer: String) -> Unit,
  onNotify: (message: String, isError: Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current

  var selectedKind by remember(saleWithLines.sale.id, initialKind) { mutableStateOf(initialKind) }
  var customerName by remember(saleWithLines.sale.id) { mutableStateOf(saleWithLines.sale.customerName) }
  var customerContact by remember(saleWithLines.sale.id) { mutableStateOf(saleWithLines.sale.customerContact) }
  var showCustomize by remember { mutableStateOf(false) }

  // Editable business profile inputs when customizing inline
  var bizName by remember(settings.businessName) { mutableStateOf(settings.businessName) }
  var bizPhone by remember(settings.businessPhone) { mutableStateOf(settings.businessPhone) }
  var bizAddress by remember(settings.businessAddress) { mutableStateOf(settings.businessAddress) }
  var bizTaxId by remember(settings.businessTaxId) { mutableStateOf(settings.businessTaxId) }
  var bizFooter by remember(settings.receiptFooter) { mutableStateOf(settings.receiptFooter) }

  val effectiveSettings =
    if (showCustomize) {
      settings.copy(
        businessName = bizName.ifBlank { "Katundu Store" },
        businessPhone = bizPhone,
        businessAddress = bizAddress,
        businessTaxId = bizTaxId,
        receiptFooter = bizFooter.ifBlank { "Thank you for your business!" },
      )
    } else {
      settings
    }

  val savePdfLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri: Uri? ->
      if (uri != null) {
        scope.launch {
          runCatching {
            withContext(Dispatchers.IO) {
              context.contentResolver.openOutputStream(uri)?.use { out ->
                ReceiptInvoiceGenerator.writePdfToStream(
                  saleWithLines = saleWithLines,
                  settings = effectiveSettings,
                  kind = selectedKind,
                  outputStream = out,
                  customerNameOverride = customerName,
                  customerContactOverride = customerContact,
                )
              } ?: throw IllegalStateException("Could not open destination file.")
            }
          }.onSuccess {
            onNotify("${selectedKind.label} PDF saved", false)
          }.onFailure { err ->
            onNotify("Failed to save PDF: ${err.message ?: "Error"}", true)
          }
        }
      }
    }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = scheme.surfaceContainerLowest,
      border = BorderStroke(1.dp, semantic.cardBorder),
      modifier =
        Modifier
          .fillMaxWidth(0.94f)
          .heightIn(max = 760.dp)
          .testTag("receipt_invoice_dialog"),
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        // Dialog Header
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
          ) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = if (justCompletedSale) semantic.inStockContainer else semantic.mutedSurface,
              border =
                BorderStroke(
                  1.dp,
                  if (justCompletedSale) semantic.inStockBorder else semantic.cardBorder,
                ),
              modifier = Modifier.size(36.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector =
                    if (justCompletedSale) Icons.Rounded.CheckCircle
                    else if (selectedKind == DocumentKind.INVOICE) Icons.Rounded.Description
                    else Icons.AutoMirrored.Rounded.ReceiptLong,
                  contentDescription = null,
                  tint = if (justCompletedSale) semantic.inStock else scheme.onSurface,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
            Column {
              Text(
                text = if (justCompletedSale) "Sale Complete · Digital ${selectedKind.label}" else "Digital ${selectedKind.label} Generator",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = ReceiptInvoiceGenerator.documentNumber(saleWithLines.sale.saleNumber, selectedKind),
                style = LedgerNumberSmall,
                color = scheme.onSurfaceVariant,
              )
            }
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("close_receipt_dialog_button"),
          ) {
            Icon(Icons.Rounded.Close, contentDescription = "Close")
          }
        }

        HorizontalDivider(color = semantic.cardBorder)

        Column(
          modifier =
            Modifier
              .weight(1f, fill = false)
              .verticalScroll(rememberScrollState())
              .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          // Mode switcher + Customize toggle
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            ShadcnTabs(
              options = DocumentKind.entries,
              selected = selectedKind,
              onSelect = { selectedKind = it },
              labelOf = { it.label },
              tagPrefix = "doc_kind",
              modifier = Modifier.weight(1f),
            )
            ShadcnOutlineButton(
              onClick = { showCustomize = !showCustomize },
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
              modifier = Modifier.testTag("toggle_doc_customize_button"),
            ) {
              Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
              Spacer(Modifier.width(4.dp))
              Text(if (showCustomize) "Hide Edit" else "Edit Details")
            }
          }

          AnimatedVisibility(visible = showCustomize) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = semantic.mutedSurface,
              border = BorderStroke(1.dp, semantic.cardBorder),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text("Customer / Bill To (for this document)", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it },
                    label = { Text("Customer Name") },
                    placeholder = { Text("Walk-in / Client") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f).testTag("doc_customer_name_input"),
                  )
                  OutlinedTextField(
                    value = customerContact,
                    onValueChange = { customerContact = it },
                    label = { Text("Phone / Email") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f).testTag("doc_customer_contact_input"),
                  )
                }

                HorizontalDivider(color = semantic.cardBorder)
                Text("Business Header Profile", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(
                    value = bizName,
                    onValueChange = { bizName = it },
                    label = { Text("Store Name") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f),
                  )
                  OutlinedTextField(
                    value = bizPhone,
                    onValueChange = { bizPhone = it },
                    label = { Text("Phone") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f),
                  )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(
                    value = bizAddress,
                    onValueChange = { bizAddress = it },
                    label = { Text("Address") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1.2f),
                  )
                  OutlinedTextField(
                    value = bizTaxId,
                    onValueChange = { bizTaxId = it },
                    label = { Text("Tax ID / TPIN") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f),
                  )
                }
                OutlinedTextField(
                  value = bizFooter,
                  onValueChange = { bizFooter = it },
                  label = { Text("Footer Note") },
                  singleLine = true,
                  shape = MaterialTheme.shapes.medium,
                  modifier = Modifier.fillMaxWidth(),
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                  TextButton(
                    onClick = {
                      onSaveBusinessProfile(bizName, bizPhone, bizAddress, bizTaxId, bizFooter)
                      onNotify("Business profile saved", false)
                    },
                  ) {
                    Text("Save Store Profile as Default")
                  }
                }
              }
            }
          }

          // Authentic Live Digital Paper Preview
          DigitalDocumentPaperPreview(
            saleWithLines = saleWithLines,
            settings = effectiveSettings,
            kind = selectedKind,
            customerName = customerName,
            customerContact = customerContact,
          )
        }

        HorizontalDivider(color = semantic.cardBorder)

        // Action Bar
        Column(
          modifier = Modifier.fillMaxWidth().padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ShadcnPrimaryButton(
              onClick = {
                scope.launch {
                  runCatching {
                    val file =
                      withContext(Dispatchers.IO) {
                        ReceiptInvoiceGenerator.createCachePdfFile(
                          context = context,
                          saleWithLines = saleWithLines,
                          settings = effectiveSettings,
                          kind = selectedKind,
                          customerNameOverride = customerName,
                          customerContactOverride = customerContact,
                        )
                      }
                    val intent =
                      ReceiptInvoiceGenerator.createSharePdfIntent(
                        context = context,
                        file = file,
                        saleNumber = saleWithLines.sale.saleNumber,
                        kind = selectedKind,
                      )
                    context.startActivity(intent)
                  }.onFailure { err ->
                    onNotify("Unable to share PDF: ${err.message ?: "Error"}", true)
                  }
                }
              },
              modifier = Modifier.weight(1f).testTag("share_pdf_button"),
            ) {
              Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Share PDF")
            }

            ShadcnOutlineButton(
              onClick = {
                val filename = ReceiptInvoiceGenerator.suggestedPdfFilename(saleWithLines.sale.saleNumber, selectedKind)
                savePdfLauncher.launch(filename)
              },
              modifier = Modifier.weight(1f).testTag("save_pdf_button"),
            ) {
              Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Save PDF")
            }
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ShadcnOutlineButton(
              onClick = {
                runCatching {
                  ReceiptInvoiceGenerator.printDocument(
                    context = context,
                    saleWithLines = saleWithLines,
                    settings = effectiveSettings,
                    kind = selectedKind,
                    customerNameOverride = customerName,
                    customerContactOverride = customerContact,
                  )
                }.onFailure { err ->
                  onNotify("Print failed: ${err.message ?: "Error"}", true)
                }
              },
              modifier = Modifier.weight(1f).testTag("print_document_button"),
            ) {
              Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(15.dp))
              Spacer(Modifier.width(4.dp))
              Text("Print")
            }

            ShadcnOutlineButton(
              onClick = {
                val text =
                  ReceiptInvoiceGenerator.buildShareText(
                    saleWithLines = saleWithLines,
                    settings = effectiveSettings,
                    kind = selectedKind,
                    customerNameOverride = customerName,
                    customerContactOverride = customerContact,
                  )
                val intent =
                  ReceiptInvoiceGenerator.createShareTextIntent(
                    text = text,
                    saleNumber = saleWithLines.sale.saleNumber,
                    kind = selectedKind,
                  )
                context.startActivity(intent)
              },
              modifier = Modifier.weight(1f).testTag("share_text_button"),
            ) {
              Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(15.dp))
              Spacer(Modifier.width(4.dp))
              Text("Text")
            }

            ShadcnOutlineButton(
              onClick = {
                val text =
                  ReceiptInvoiceGenerator.buildShareText(
                    saleWithLines = saleWithLines,
                    settings = effectiveSettings,
                    kind = selectedKind,
                    customerNameOverride = customerName,
                    customerContactOverride = customerContact,
                  )
                copyToClipboard(context, "${selectedKind.label} ${saleWithLines.sale.saleNumber}", text)
                onNotify("${selectedKind.label} text copied", false)
              },
              modifier = Modifier.weight(1f).testTag("copy_receipt_text_button"),
            ) {
              Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
              Spacer(Modifier.width(4.dp))
              Text("Copy")
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DigitalDocumentPaperPreview(
  saleWithLines: SaleWithLineItems,
  settings: AppSettings,
  kind: DocumentKind,
  customerName: String,
  customerContact: String,
) {
  val sale = saleWithLines.sale
  val currency = settings.currency
  val docNo = ReceiptInvoiceGenerator.documentNumber(sale.saleNumber, kind)
  val method = PaymentMethod.fromCode(sale.paymentMethod)
  val dateFmt = remember(sale.createdAt) {
    SimpleDateFormat("dd MMM yyyy · HH:mm", Locale.getDefault()).format(Date(sale.createdAt))
  }

  val paperBg = Color.White
  val inkDark = Color(0xFF09090B)
  val inkMuted = Color(0xFF52525B)
  val paperBorder = Color(0xFFE4E4E7)
  val paperTint = Color(0xFFF4F4F5)
  val paidGreen = Color(0xFF16A34A)
  val voidRed = Color(0xFFDC2626)

  val displayTotal =
    if (settings.showTaxBreakdown && !settings.taxInclusive) {
      MoneyFormat.calculateDisplayTax(sale.totalCents, settings.taxRateBps, false).grossCents
    } else {
      sale.totalCents
    }

  Surface(
    shape = RoundedCornerShape(10.dp),
    color = paperBg,
    border = BorderStroke(1.dp, paperBorder),
    shadowElevation = 2.dp,
    modifier = Modifier.fillMaxWidth().testTag("digital_document_preview"),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      // Top dark edge accent for Invoices
      if (kind == DocumentKind.INVOICE) {
        Box(modifier = Modifier.fillMaxWidth().height(6.dp).background(inkDark))
      }

      Column(
        modifier = Modifier.fillMaxWidth().padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (kind == DocumentKind.RECEIPT) {
          // Centered Thermal Receipt Header
          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Text(
              text = settings.businessName.ifBlank { "Katundu Store" }.uppercase(Locale.getDefault()),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = inkDark,
              textAlign = TextAlign.Center,
            )
            if (settings.businessAddress.isNotBlank()) {
              Text(settings.businessAddress, fontSize = 11.sp, color = inkMuted, textAlign = TextAlign.Center)
            }
            if (settings.businessPhone.isNotBlank()) {
              Text("Tel: ${settings.businessPhone}", fontSize = 11.sp, color = inkMuted)
            }
            if (settings.businessTaxId.isNotBlank()) {
              Text("Tax ID / TPIN: ${settings.businessTaxId}", fontSize = 11.sp, color = inkMuted)
            }
          }

          DashedPaperDivider(color = paperBorder)

          PaperMetaRow("RECEIPT #", docNo, inkMuted, inkDark)
          PaperMetaRow("DATE", dateFmt, inkMuted, inkDark)
          PaperMetaRow(
            "STATUS",
            if (sale.isVoided) "VOIDED" else "PAID · ${method.label.uppercase(Locale.getDefault())}",
            inkMuted,
            if (sale.isVoided) voidRed else paidGreen,
          )
          if (customerName.isNotBlank() || customerContact.isNotBlank()) {
            PaperMetaRow(
              "CUSTOMER",
              listOf(customerName, customerContact).filter { it.isNotBlank() }.joinToString(" · "),
              inkMuted,
              inkDark,
            )
          }
          DashedPaperDivider(color = paperBorder)
        } else {
          // Commercial Invoice Header
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = settings.businessName.ifBlank { "Katundu Store" },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = inkDark,
              )
              if (settings.businessAddress.isNotBlank()) {
                Text(settings.businessAddress, fontSize = 11.sp, color = inkMuted)
              }
              if (settings.businessPhone.isNotBlank()) {
                Text("Tel: ${settings.businessPhone}", fontSize = 11.sp, color = inkMuted)
              }
              if (settings.businessTaxId.isNotBlank()) {
                Text("TPIN / Tax ID: ${settings.businessTaxId}", fontSize = 11.sp, color = inkMuted)
              }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "INVOICE",
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
                color = inkDark,
              )
              Text(docNo, style = LedgerNumberSmall, fontWeight = FontWeight.Bold, color = inkDark)
              Text(dateFmt, fontSize = 10.sp, color = inkMuted)
              Surface(
                shape = RoundedCornerShape(4.dp),
                color = if (sale.isVoided) Color(0xFFFEE2E2) else Color(0xFFDCFCE7),
              ) {
                Text(
                  text = if (sale.isVoided) "VOIDED" else "PAID",
                  fontSize = 10.sp,
                  fontWeight = FontWeight.Bold,
                  color = if (sale.isVoided) voidRed else paidGreen,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
              }
            }
          }

          Surface(
            shape = RoundedCornerShape(6.dp),
            color = paperTint,
            border = BorderStroke(1.dp, paperBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(10.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("BILL TO", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = inkMuted)
                Text(
                  text = customerName.ifBlank { "Walk-In Customer" },
                  fontSize = 13.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = inkDark,
                )
                if (customerContact.isNotBlank()) {
                  Text(customerContact, fontSize = 11.sp, color = inkMuted)
                }
              }
              Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("PAYMENT", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = inkMuted)
                Text(method.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = inkDark)
                Text("Ref: ${sale.saleNumber}", fontSize = 10.sp, color = inkMuted)
              }
            }
          }

          // Table Header
          Surface(color = paperTint, shape = RoundedCornerShape(4.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text("ITEM", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = inkMuted, modifier = Modifier.weight(1f))
              Text("AMOUNT", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = inkMuted)
            }
          }
        }

        // Line Items
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          saleWithLines.lineItems.forEach { line ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.Top,
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                  text = line.itemNameSnapshot,
                  fontSize = 13.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = inkDark,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
                val skuText = if (line.itemSkuSnapshot.isNotBlank()) " · ${line.itemSkuSnapshot}" else ""
                Text(
                  text = "${line.quantity} × ${MoneyFormat.formatCents(line.unitSellPriceCents, currency)}$skuText",
                  style = LedgerNumberSmall,
                  color = inkMuted,
                )
              }
              Text(
                text = MoneyFormat.formatCents(line.lineTotalCents, currency),
                style = LedgerNumberMedium,
                color = inkDark,
              )
            }
          }
        }

        if (kind == DocumentKind.RECEIPT) {
          DashedPaperDivider(color = paperBorder)
        } else {
          HorizontalDivider(color = paperBorder)
        }

        // Totals Block
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          PaperMetaRow("Subtotal", MoneyFormat.formatCents(sale.subtotalCents, currency), inkMuted, inkDark)
          if (sale.discountCents > 0L) {
            PaperMetaRow("Discount", MoneyFormat.formatCents(-sale.discountCents, currency), inkMuted, Color(0xFFD97706))
          }
          if (settings.showTaxBreakdown) {
            val taxInfo = MoneyFormat.calculateDisplayTax(sale.totalCents, settings.taxRateBps, settings.taxInclusive)
            val mode = if (taxInfo.isInclusive) "incl." else "excl."
            PaperMetaRow(
              "Tax (${taxInfo.ratePercentLabel} $mode)",
              MoneyFormat.formatCents(taxInfo.taxCents, currency),
              inkMuted,
              inkDark,
            )
          }

          Spacer(Modifier.height(2.dp))
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = paperTint,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("TOTAL", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = inkDark)
              Text(
                text = MoneyFormat.formatCents(displayTotal, currency),
                style = LedgerNumberLarge,
                color = inkDark,
              )
            }
          }

          val tendered = sale.cashTenderedCents
          if (tendered != null && method == PaymentMethod.CASH && !sale.isVoided) {
            PaperMetaRow("Cash Tendered", MoneyFormat.formatCents(tendered, currency), inkMuted, inkDark)
            val change = tendered - displayTotal
            if (change >= 0L) {
              PaperMetaRow("Change Due", MoneyFormat.formatCents(change, currency), inkMuted, paidGreen)
            }
          }
        }

        if (sale.note.isNotBlank()) {
          Text("Note: ${sale.note}", fontSize = 11.sp, color = inkMuted)
        }

        if (kind == DocumentKind.RECEIPT) {
          DashedPaperDivider(color = paperBorder)
        } else {
          HorizontalDivider(color = paperBorder)
        }

        Column(
          modifier = Modifier.fillMaxWidth(),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Text(
            text = settings.receiptFooter.ifBlank { "Thank you for your business!" },
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = inkMuted,
            textAlign = TextAlign.Center,
          )
          Text(
            text = "Ref: ${sale.saleNumber}",
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            color = inkMuted,
          )
        }
      }
    }
  }
}

@Composable
private fun PaperMetaRow(
  label: String,
  value: String,
  labelColor: Color,
  valueColor: Color,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(label, fontSize = 11.5.sp, color = labelColor)
    Text(value, style = LedgerNumberSmall, fontWeight = FontWeight.SemiBold, color = valueColor)
  }
}

@Composable
private fun DashedPaperDivider(color: Color) {
  Canvas(modifier = Modifier.fillMaxWidth().height(1.dp)) {
    drawLine(
      color = color,
      start = Offset(0f, 0f),
      end = Offset(size.width, 0f),
      strokeWidth = 2f,
      pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
    )
  }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
  val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
  clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}
