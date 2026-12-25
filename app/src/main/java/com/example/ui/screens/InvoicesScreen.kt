package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CurrencyCode
import com.example.data.ExportHelper
import com.example.data.Invoice
import com.example.data.InvoiceLineItem
import com.example.data.RolePermissions
import com.example.ui.AccountingUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusChip
import com.example.ui.theme.LocalFinancialColors
import com.example.util.Formatters

@Composable
fun InvoicesScreen(
    state: AccountingUiState,
    isSalesMode: Boolean,
    onPostInvoice: (Invoice) -> Unit,
    onCancelInvoice: (Invoice) -> Unit,
) {
    val context = LocalContext.current
    val fin = LocalFinancialColors.current
    var showReturnOnly by remember(isSalesMode) { mutableStateOf(false) }
    var showComposer by remember { mutableStateOf(false) }
    var composerIsReturn by remember { mutableStateOf(false) }
    var cancelTarget by remember { mutableStateOf<Invoice?>(null) }

    val filtered = remember(state.invoices, isSalesMode, showReturnOnly) {
        state.invoices.filter { inv ->
            when {
                isSalesMode && showReturnOnly -> inv.kind == "SALE_RETURN"
                isSalesMode -> inv.kind == "SALE"
                showReturnOnly -> inv.kind == "PURCHASE_RETURN"
                else -> inv.kind == "PURCHASE"
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = !showReturnOnly,
                    onClick = { showReturnOnly = false },
                    label = { Text(if (isSalesMode) "فواتير المبيعات" else "فواتير المشتريات") },
                )
                FilterChip(
                    selected = showReturnOnly,
                    onClick = { showReturnOnly = true },
                    label = { Text(if (isSalesMode) "مرتجعات المبيعات" else "مرتجعات المشتريات") },
                )
            }

            if (filtered.isEmpty()) {
                Box(modifier = Modifier.padding(16.dp)) {
                    EmptyStateCard(
                        title = if (isSalesMode) "لا توجد فواتير مبيعات بعد" else "لا توجد فواتير مشتريات بعد",
                        message = "اضغط على زر + لإنشاء فاتورة مع خصم/إضافة المخزون تلقائيًا وإنشاء القيد المحاسبي المزدوج.",
                        icon = if (isSalesMode) Icons.Rounded.PointOfSale else Icons.Rounded.ShoppingBag,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(filtered, key = { it.id }) { inv ->
                        val sym = inv.currencyCode.symbol
                        val payLabel = when (inv.paymentMethod) {
                            "CASH" -> "نقدًا"
                            "BANK" -> "تحويل بنكي"
                            else -> "آجل"
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (inv.cancelled) fin.loss.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
                            ),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${inv.invoiceNumber} — ${inv.contactName}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${Formatters.dateTimeShort(inv.createdAt?.toDate())} • $payLabel • ${inv.currencyCode.labelAr} (${Formatters.number(inv.exchangeRate)})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    StatusChip(
                                        text = if (inv.cancelled) "ملغاة" else if (inv.remaining > 0.01) "آجل جزئي" else "مرّحلة",
                                        color = if (inv.cancelled) fin.loss else if (inv.remaining > 0.01) fin.warning else fin.profit,
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text("الإجمالي", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            text = Formatters.money(inv.total, sym),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        if (inv.remaining > 0.01) {
                                            Text(
                                                text = "المتبقي: ${Formatters.money(inv.remaining, sym)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = fin.warning,
                                            )
                                        }
                                    }
                                    Row {
                                        IconButton(
                                            onClick = {
                                                ExportHelper.printInvoicePdf(context, state.profile.companyName, inv, thermal = false)
                                            }
                                        ) {
                                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = "طباعة PDF", tint = MaterialTheme.colorScheme.primary)
                                        }
                                        IconButton(
                                            onClick = {
                                                ExportHelper.printInvoicePdf(context, state.profile.companyName, inv, thermal = true)
                                            }
                                        ) {
                                            Icon(Icons.Rounded.Print, contentDescription = "طباعة حرارية 80مم", tint = fin.gold)
                                        }
                                        if (!inv.cancelled && RolePermissions.canCancelInvoice(state.activeRole)) {
                                            IconButton(onClick = { cancelTarget = inv }) {
                                                Icon(Icons.Rounded.Cancel, contentDescription = "إلغاء الفاتورة", tint = fin.loss)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                composerIsReturn = showReturnOnly
                showComposer = true
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(18.dp)
                .testTag(if (isSalesMode) "new_sale_fab" else "new_purchase_fab"),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "فاتورة جديدة")
        }
    }

    if (showComposer) {
        InvoiceComposerSheet(
            state = state,
            kind = when {
                isSalesMode && composerIsReturn -> "SALE_RETURN"
                isSalesMode -> "SALE"
                composerIsReturn -> "PURCHASE_RETURN"
                else -> "PURCHASE"
            },
            onDismiss = { showComposer = false },
            onSubmit = {
                onPostInvoice(it)
                showComposer = false
            },
        )
    }

    cancelTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { cancelTarget = null },
            title = { Text("إلغاء الفاتورة ${target.invoiceNumber}") },
            text = { Text("سيتم تغيير حالة الفاتورة إلى ملغاة بشكل نهائي وإعادة الكميات للمخزون. هل أنت متأكد؟") },
            confirmButton = {
                Button(onClick = {
                    onCancelInvoice(target)
                    cancelTarget = null
                }) { Text("تأكيد الإلغاء") }
            },
            dismissButton = {
                TextButton(onClick = { cancelTarget = null }) { Text("تراجع") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InvoiceComposerSheet(
    state: AccountingUiState,
    kind: String,
    onDismiss: () -> Unit,
    onSubmit: (Invoice) -> Unit,
) {
    val isSale = kind.startsWith("SALE")
    val relevantContacts = remember(state.contacts, isSale) {
        state.contacts.filter { if (isSale) it.isCustomer else !it.isCustomer }
    }
    var selectedContactId by remember { mutableStateOf(relevantContacts.firstOrNull()?.id ?: "") }
    var customContactName by remember { mutableStateOf(if (isSale) "عميل نقدي" else "مورد عام") }
    var paymentMethod by remember { mutableStateOf("CASH") }
    var currency by remember { mutableStateOf(state.currency) }
    var exchangeRateText by remember { mutableStateOf(state.profile.exchangeRateFor(state.currency).toString()) }
    var discountText by remember { mutableStateOf("0") }
    var applyTax by remember { mutableStateOf(isSale) }
    var notes by remember { mutableStateOf("") }
    var productSearch by remember { mutableStateOf("") }
    val lineItems = remember { mutableStateListOf<InvoiceLineItem>() }

    val matchingProducts = remember(state.products, productSearch) {
        val q = productSearch.trim()
        state.products.filter {
            q.isEmpty() || it.name.contains(q, true) || it.barcode.contains(q, true)
        }.take(6)
    }

    val subtotal = lineItems.sumOf { it.total }
    val discount = (discountText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, subtotal)
    val tax = if (applyTax) ((subtotal - discount) * (state.profile.taxRate / 100.0)) else 0.0
    val total = (subtotal - discount + tax).coerceAtLeast(0.0)
    val prefix = when (kind) {
        "SALE" -> "SL"
        "SALE_RETURN" -> "SR"
        "PURCHASE" -> "PR"
        else -> "PRT"
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = when (kind) {
                    "SALE" -> "فاتورة مبيعات جديدة"
                    "SALE_RETURN" -> "مرتجع مبيعات"
                    "PURCHASE" -> "فاتورة مشتريات جديدة"
                    else -> "مرتجع مشتريات"
                },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            // Contact Picker
            if (relevantContacts.isNotEmpty()) {
                Text(if (isSale) "اختر العميل" else "اختر المورد", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    relevantContacts.forEach { c ->
                        FilterChip(
                            selected = selectedContactId == c.id,
                            onClick = { selectedContactId = c.id },
                            label = { Text(c.name) },
                        )
                    }
                }
            } else {
                OutlinedTextField(
                    value = customContactName,
                    onValueChange = { customContactName = it },
                    label = { Text(if (isSale) "اسم العميل" else "اسم المورد") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Payment Method & Currency
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("CASH" to "نقدًا", "BANK" to "بنكي", "CREDIT" to "آجل").forEach { (code, label) ->
                    FilterChip(
                        selected = paymentMethod == code,
                        onClick = { paymentMethod = code },
                        label = { Text(label) },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CurrencyCode.entries.forEach { c ->
                    FilterChip(
                        selected = currency == c,
                        onClick = {
                            currency = c
                            exchangeRateText = state.profile.exchangeRateFor(c).toString()
                        },
                        label = { Text(c.code) },
                    )
                }
                OutlinedTextField(
                    value = exchangeRateText,
                    onValueChange = { exchangeRateText = it },
                    label = { Text("سعر الصرف") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            // Product Search & Quick Add
            OutlinedTextField(
                value = productSearch,
                onValueChange = { productSearch = it },
                label = { Text("ابحث عن منتج أو أدخل الباركود لإضافته") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (matchingProducts.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    matchingProducts.forEach { prod ->
                        val unitPrice = if (isSale) prod.salePrice else prod.costPrice
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val idx = lineItems.indexOfFirst { it.productId == prod.id }
                                    if (idx >= 0) {
                                        val cur = lineItems[idx]
                                        val nextQty = cur.qty + 1.0
                                        lineItems[idx] = cur.copy(qty = nextQty, total = nextQty * cur.unitPrice)
                                    } else {
                                        lineItems.add(
                                            InvoiceLineItem(
                                                productId = prod.id,
                                                name = prod.name,
                                                qty = 1.0,
                                                unitPrice = unitPrice,
                                                total = unitPrice,
                                            )
                                        )
                                    }
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(prod.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("المتوفر: ${Formatters.number(prod.stockQty)} ${prod.unit}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    "+ ${Formatters.money(unitPrice, prod.currencyCode.symbol)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }

            // Added Lines
            if (lineItems.isNotEmpty()) {
                HorizontalDivider()
                Text("الأصناف المضافة (${lineItems.size})", style = MaterialTheme.typography.titleSmall)
                lineItems.forEachIndexed { idx, line ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(line.name, style = MaterialTheme.typography.bodyMedium)
                            Text("${Formatters.number(line.qty)} × ${Formatters.number(line.unitPrice)} = ${Formatters.money(line.total, currency.symbol)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Row {
                            OutlinedButton(
                                onClick = {
                                    val next = line.qty + 1.0
                                    lineItems[idx] = line.copy(qty = next, total = next * line.unitPrice)
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp),
                            ) { Text("+") }
                            IconButton(onClick = { lineItems.removeAt(idx) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "إزالة")
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = discountText,
                    onValueChange = { discountText = it },
                    label = { Text("الخصم") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                FilterChip(
                    selected = applyTax,
                    onClick = { applyTax = !applyTax },
                    label = { Text("ضريبة ${Formatters.number(state.profile.taxRate)}%") },
                )
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("ملاحظات الفاتورة") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            // Summary Box
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("المجموع الفرعي", style = MaterialTheme.typography.bodySmall)
                        Text(Formatters.money(subtotal, currency.symbol), style = MaterialTheme.typography.bodySmall)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("الخصم / الضريبة", style = MaterialTheme.typography.bodySmall)
                        Text("-${Formatters.number(discount)} / +${Formatters.number(tax)}", style = MaterialTheme.typography.bodySmall)
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("الإجمالي النهائي", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            Formatters.money(total, currency.symbol),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            Button(
                onClick = {
                    val chosen = relevantContacts.firstOrNull { it.id == selectedContactId }
                    val rate = (exchangeRateText.toDoubleOrNull() ?: state.profile.exchangeRateFor(currency)).coerceAtLeast(1.0)
                    val inv = Invoice(
                        invoiceNumber = "$prefix-${(1000..9999).random()}",
                        kind = kind,
                        contactId = chosen?.id ?: "",
                        contactName = chosen?.name ?: customContactName.ifBlank { "عميل عام" },
                        paymentMethod = paymentMethod,
                        currency = currency.code,
                        exchangeRate = rate,
                        subtotal = subtotal,
                        discount = discount,
                        tax = tax,
                        total = total,
                        amountPaid = if (paymentMethod == "CREDIT") 0.0 else total,
                        status = "POSTED",
                        items = lineItems.map { it.toMap() },
                        notes = notes,
                        createdBy = state.activeRole.labelAr,
                    )
                    onSubmit(inv)
                },
                enabled = lineItems.isNotEmpty() && !state.isSaving,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(Icons.Rounded.ReceiptLong, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("ترحيل الفاتورة وتحديث المخزون", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
