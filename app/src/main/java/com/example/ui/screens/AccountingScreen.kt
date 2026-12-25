package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.CurrencyCode
import com.example.data.JournalLine
import com.example.data.Voucher
import com.example.ui.AccountingUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusChip
import com.example.ui.theme.LocalFinancialColors
import com.example.util.Formatters

private enum class AccountingTab(val labelAr: String) {
    ACCOUNTS("دليل الحسابات"),
    JOURNALS("القيود اليومية"),
    VOUCHERS("السندات"),
    STATEMENTS("الميزان والقوائم"),
}

@Composable
fun AccountingScreen(
    state: AccountingUiState,
    onPostJournal: (String, String, CurrencyCode, List<JournalLine>) -> Unit,
    onPostVoucher: (Voucher) -> Unit,
) {
    val fin = LocalFinancialColors.current
    val sym = state.currency.symbol
    var tab by remember { mutableStateOf(AccountingTab.ACCOUNTS) }
    var showJournalSheet by remember { mutableStateOf(false) }
    var showVoucherSheet by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AccountingTab.entries.forEach { t ->
                    FilterChip(
                        selected = tab == t,
                        onClick = { tab = t },
                        label = { Text(t.labelAr) },
                    )
                }
            }

            when (tab) {
                AccountingTab.ACCOUNTS -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(state.accounts, key = { it.id }) { acc ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${acc.code} — ${acc.name}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                        Spacer(Modifier.height(4.dp))
                                        StatusChip(text = acc.typeLabelAr, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Text(
                                        text = Formatters.money(acc.balance, sym),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (acc.balance >= 0) fin.profit else fin.loss,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }

                AccountingTab.JOURNALS -> {
                    if (state.journals.isEmpty()) {
                        Box(Modifier.padding(16.dp)) {
                            EmptyStateCard(
                                title = "لا توجد قيود يومية بعد",
                                message = "يتم إنشاء القيود المزدوجة تلقائيًا عند الفواتير أو يدويًا من زر +.",
                                icon = Icons.Rounded.MenuBook,
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(state.journals, key = { it.id }) { je ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(je.entryNumber, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                            StatusChip(
                                                text = if (je.reversed) "معكوس" else "متوازن",
                                                color = if (je.reversed) fin.loss else fin.profit,
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(je.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                                        Text("${je.entryDate} • مرجع: ${je.reference.ifBlank { "-" }}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        HorizontalDivider(Modifier.padding(vertical = 8.dp))
                                        je.parsedLines.forEach { l ->
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text("${l.accountCode} ${l.accountName}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                                Text("مدين: ${Formatters.number(l.debit)}", style = MaterialTheme.typography.labelSmall, color = fin.profit)
                                                Spacer(Modifier.width(10.dp))
                                                Text("دائن: ${Formatters.number(l.credit)}", style = MaterialTheme.typography.labelSmall, color = fin.gold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                AccountingTab.VOUCHERS -> {
                    if (state.vouchers.isEmpty()) {
                        Box(Modifier.padding(16.dp)) {
                            EmptyStateCard(
                                title = "لا توجد سندات قبض أو صرف",
                                message = "اضغط + لتسجيل سند قبض من عميل أو سند صرف لمورد مع ترحيل القيد آليًا.",
                                icon = Icons.Rounded.Receipt,
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(state.vouchers, key = { it.id }) { v ->
                                val isReceipt = v.kind == "RECEIPT"
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${v.voucherNumber} — ${v.contactName}", style = MaterialTheme.typography.titleSmall)
                                            Text(v.description.ifBlank { if (isReceipt) "سند قبض" else "سند صرف" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Spacer(Modifier.height(4.dp))
                                            StatusChip(
                                                text = if (isReceipt) "سند قبض" else "سند صرف",
                                                color = if (isReceipt) fin.profit else fin.warning,
                                            )
                                        }
                                        Text(
                                            text = Formatters.money(v.amount, CurrencyCode.fromRaw(v.currency).symbol),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (isReceipt) fin.profit else fin.loss,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                AccountingTab.STATEMENTS -> {
                    val totalAssets = state.accounts.filter { it.type == "ASSET" }.sumOf { it.balance }
                    val totalLiab = state.accounts.filter { it.type == "LIABILITY" }.sumOf { it.balance }
                    val totalEquity = state.accounts.filter { it.type == "EQUITY" }.sumOf { it.balance }
                    val totalRev = state.accounts.filter { it.type == "REVENUE" }.sumOf { it.balance }
                    val totalExp = state.accounts.filter { it.type == "EXPENSE" }.sumOf { it.balance }
                    val netIncome = totalRev - totalExp

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            StatementCard(
                                title = "قائمة الأرباح والخسائر",
                                icon = Icons.Rounded.Balance,
                                rows = listOf(
                                    "إجمالي الإيرادات" to Formatters.money(totalRev, sym),
                                    "إجمالي المصروفات والتكاليف" to Formatters.money(totalExp, sym),
                                ),
                                totalLabel = if (netIncome >= 0) "صافي الربح" else "صافي الخسارة",
                                totalValue = Formatters.money(netIncome, sym),
                                accent = if (netIncome >= 0) fin.profit else fin.loss,
                            )
                        }
                        item {
                            StatementCard(
                                title = "الميزانية العمومية (المركز المالي)",
                                icon = Icons.Rounded.AccountBalanceWallet,
                                rows = listOf(
                                    "إجمالي الأصول (الصندوق + البنك + العملاء + المخزون)" to Formatters.money(totalAssets, sym),
                                    "إجمالي الالتزامات (الموردون + الضريبة)" to Formatters.money(totalLiab, sym),
                                    "حقوق الملكية ورأس المال" to Formatters.money(totalEquity, sym),
                                ),
                                totalLabel = "إجمالي الالتزامات وحقوق الملكية",
                                totalValue = Formatters.money(totalLiab + totalEquity + netIncome, sym),
                                accent = MaterialTheme.colorScheme.primary,
                            )
                        }
                        item {
                            StatementCard(
                                title = "ملخص ميزان المراجعة",
                                icon = Icons.Rounded.MenuBook,
                                rows = state.accounts.map {
                                    "${it.code} • ${it.name}" to Formatters.money(it.balance, sym)
                                },
                                totalLabel = "عدد الحسابات النشطة",
                                totalValue = "${state.accounts.size} حساب",
                                accent = fin.gold,
                            )
                        }
                    }
                }
            }
        }

        if (tab == AccountingTab.JOURNALS || tab == AccountingTab.VOUCHERS) {
            FloatingActionButton(
                onClick = {
                    if (tab == AccountingTab.JOURNALS) showJournalSheet = true else showVoucherSheet = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.align(Alignment.BottomStart).padding(18.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "إضافة")
            }
        }
    }

    if (showJournalSheet) {
        ManualJournalSheet(
            state = state,
            onDismiss = { showJournalSheet = false },
            onSubmit = { desc, ref, cur, lines ->
                onPostJournal(desc, ref, cur, lines)
                showJournalSheet = false
            },
        )
    }

    if (showVoucherSheet) {
        VoucherSheet(
            state = state,
            onDismiss = { showVoucherSheet = false },
            onSubmit = {
                onPostVoucher(it)
                showVoucherSheet = false
            },
        )
    }
}

@Composable
private fun StatementCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    rows: List<Pair<String, String>>,
    totalLabel: String,
    totalValue: String,
    accent: androidx.compose.ui.graphics.Color,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = accent)
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            rows.forEach { (label, value) ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(totalLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(totalValue, style = MaterialTheme.typography.titleMedium, color = accent, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManualJournalSheet(
    state: AccountingUiState,
    onDismiss: () -> Unit,
    onSubmit: (String, String, CurrencyCode, List<JournalLine>) -> Unit,
) {
    var description by remember { mutableStateOf("") }
    var reference by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var debitCode by remember { mutableStateOf(state.accounts.firstOrNull { it.code == "5100" }?.code ?: state.accounts.firstOrNull()?.code ?: "5100") }
    var creditCode by remember { mutableStateOf(state.accounts.firstOrNull { it.code == "1010" }?.code ?: state.accounts.lastOrNull()?.code ?: "1010") }
    var currency by remember { mutableStateOf(state.currency) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("إضافة قيد يومية مزدوج متوازن", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("البيان / الوصف *") }, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = reference, onValueChange = { reference = it }, label = { Text("المرجع") }, modifier = Modifier.weight(1f))
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("المبلغ *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
            }
            Text("الحساب المدين (من حـ/)", style = MaterialTheme.typography.labelMedium)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.accounts.forEach { acc ->
                    FilterChip(selected = debitCode == acc.code, onClick = { debitCode = acc.code }, label = { Text(acc.name) })
                }
            }
            Text("الحساب الدائن (إلى حـ/)", style = MaterialTheme.typography.labelMedium)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.accounts.forEach { acc ->
                    FilterChip(selected = creditCode == acc.code, onClick = { creditCode = acc.code }, label = { Text(acc.name) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CurrencyCode.entries.forEach { c ->
                    FilterChip(selected = currency == c, onClick = { currency = c }, label = { Text(c.labelAr) })
                }
            }
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    val dName = state.accounts.firstOrNull { it.code == debitCode }?.name ?: debitCode
                    val cName = state.accounts.firstOrNull { it.code == creditCode }?.name ?: creditCode
                    onSubmit(
                        description,
                        reference,
                        currency,
                        listOf(
                            JournalLine(debitCode, dName, amt, 0.0),
                            JournalLine(creditCode, cName, 0.0, amt),
                        ),
                    )
                },
                enabled = description.isNotBlank() && (amountText.toDoubleOrNull() ?: 0.0) > 0.0 && debitCode != creditCode,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Text("ترحيل القيد المتوازن")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VoucherSheet(
    state: AccountingUiState,
    onDismiss: () -> Unit,
    onSubmit: (Voucher) -> Unit,
) {
    var kind by remember { mutableStateOf("RECEIPT") }
    var paymentMethod by remember { mutableStateOf("CASH") }
    var amountText by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf(state.currency) }
    val contacts = remember(state.contacts, kind) {
        state.contacts.filter { if (kind == "RECEIPT") it.isCustomer else !it.isCustomer }
    }
    var contactId by remember(contacts) { mutableStateOf(contacts.firstOrNull()?.id ?: "") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("تسجيل سند قبض / صرف", style = MaterialTheme.typography.headlineSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = kind == "RECEIPT", onClick = { kind = "RECEIPT" }, label = { Text("سند قبض") })
                FilterChip(selected = kind == "PAYMENT", onClick = { kind = "PAYMENT" }, label = { Text("سند صرف") })
                FilterChip(selected = paymentMethod == "CASH", onClick = { paymentMethod = "CASH" }, label = { Text("صندوق") })
                FilterChip(selected = paymentMethod == "BANK", onClick = { paymentMethod = "BANK" }, label = { Text("بنك") })
            }
            if (contacts.isNotEmpty()) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    contacts.forEach { c ->
                        FilterChip(selected = contactId == c.id, onClick = { contactId = c.id }, label = { Text(c.name) })
                    }
                }
            }
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text("المبلغ *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("البيان / سبب السند") },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CurrencyCode.entries.forEach { c ->
                    FilterChip(selected = currency == c, onClick = { currency = c }, label = { Text(c.code) })
                }
            }
            Button(
                onClick = {
                    val chosen = contacts.firstOrNull { it.id == contactId }
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    val prefix = if (kind == "RECEIPT") "RCV" else "PAY"
                    onSubmit(
                        Voucher(
                            voucherNumber = "$prefix-${(100..999).random()}",
                            kind = kind,
                            contactId = chosen?.id ?: "",
                            contactName = chosen?.name ?: "طرف عام",
                            accountCode = if (kind == "RECEIPT") "1100" else "2010",
                            amount = amt,
                            currency = currency.code,
                            exchangeRate = state.profile.exchangeRateFor(currency),
                            paymentMethod = paymentMethod,
                            description = description,
                            createdBy = state.activeRole.labelAr,
                        )
                    )
                },
                enabled = (amountText.toDoubleOrNull() ?: 0.0) > 0.0,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Text("حفظ وترحيل السند")
            }
        }
    }
}
