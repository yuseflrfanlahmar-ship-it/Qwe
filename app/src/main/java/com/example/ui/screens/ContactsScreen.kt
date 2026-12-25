package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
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
import com.example.data.Contact
import com.example.data.CurrencyCode
import com.example.ui.AccountingUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusChip
import com.example.ui.theme.LocalFinancialColors
import com.example.util.Formatters

@Composable
fun ContactsScreen(
    state: AccountingUiState,
    onSaveContact: (Contact) -> Unit,
) {
    val fin = LocalFinancialColors.current
    var filterCustomers by remember { mutableStateOf(true) }
    var editing by remember { mutableStateOf<Contact?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var statementContact by remember { mutableStateOf<Contact?>(null) }

    val filtered = remember(state.contacts, filterCustomers) {
        state.contacts.filter { it.isCustomer == filterCustomers }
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
                    selected = filterCustomers,
                    onClick = { filterCustomers = true },
                    label = { Text("العملاء") },
                )
                FilterChip(
                    selected = !filterCustomers,
                    onClick = { filterCustomers = false },
                    label = { Text("الموردون") },
                )
            }

            if (filtered.isEmpty()) {
                Box(Modifier.padding(16.dp)) {
                    EmptyStateCard(
                        title = if (filterCustomers) "لا يوجد عملاء مضافون" else "لا يوجد موردون مضافون",
                        message = "أضف حسابًا لمتابعة الديون ومواعيد الاستحقاق وكشوفات الحساب.",
                        icon = Icons.Rounded.Groups,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(filtered, key = { it.id }) { c ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { statementContact = c },
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(c.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        if (c.phone.isNotBlank()) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Rounded.Phone, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.height(14.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(c.phone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        if (c.dueDate.isNotBlank()) {
                                            Text("تاريخ الاستحقاق: ${c.dueDate}", style = MaterialTheme.typography.labelSmall, color = fin.warning)
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            Formatters.money(c.balance, c.currencyCode.symbol),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (c.balance > 0) fin.warning else fin.profit,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        StatusChip(
                                            text = if (c.balance > 0) (if (c.isCustomer) "مدين لنا" else "مستحق للمورد") else "خالص",
                                            color = if (c.balance > 0) fin.warning else fin.profit,
                                        )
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
                editing = Contact(type = if (filterCustomers) "CUSTOMER" else "SUPPLIER", currency = state.currency.code)
                showForm = true
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.align(Alignment.BottomStart).padding(18.dp),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "إضافة حساب")
        }
    }

    if (showForm) {
        val init = editing ?: Contact(type = if (filterCustomers) "CUSTOMER" else "SUPPLIER", currency = state.currency.code)
        ContactFormSheet(
            initial = init,
            onDismiss = { showForm = false },
            onSave = {
                onSaveContact(it)
                showForm = false
            },
        )
    }

    statementContact?.let { c ->
        val invs = state.invoices.filter { it.contactId == c.id }
        val vows = state.vouchers.filter { it.contactId == c.id }
        AlertDialog(
            onDismissRequest = { statementContact = null },
            title = { Text("كشف حساب: ${c.name}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "الرصيد الحالي: ${Formatters.money(c.balance, c.currencyCode.symbol)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    HorizontalDivider()
                    Text("الفواتير (${invs.size})", style = MaterialTheme.typography.titleSmall)
                    if (invs.isEmpty()) Text("لا توجد فواتير مسجلة", style = MaterialTheme.typography.bodySmall)
                    invs.forEach { inv ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(inv.invoiceNumber, style = MaterialTheme.typography.bodySmall)
                            Text(Formatters.money(inv.total, inv.currencyCode.symbol), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    HorizontalDivider()
                    Text("السندات (${vows.size})", style = MaterialTheme.typography.titleSmall)
                    if (vows.isEmpty()) Text("لا توجد سندات مسجلة", style = MaterialTheme.typography.bodySmall)
                    vows.forEach { v ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(v.voucherNumber, style = MaterialTheme.typography.bodySmall)
                            Text(Formatters.money(v.amount, CurrencyCode.fromRaw(v.currency).symbol), style = MaterialTheme.typography.bodySmall, color = fin.profit)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    editing = c
                    statementContact = null
                    showForm = true
                }) { Text("تعديل البيانات") }
            },
            dismissButton = {
                TextButton(onClick = { statementContact = null }) { Text("إغلاق") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ContactFormSheet(
    initial: Contact,
    onDismiss: () -> Unit,
    onSave: (Contact) -> Unit,
) {
    var name by remember { mutableStateOf(initial.name) }
    var phone by remember { mutableStateOf(initial.phone) }
    var email by remember { mutableStateOf(initial.email) }
    var address by remember { mutableStateOf(initial.address) }
    var balance by remember { mutableStateOf(if (initial.balance != 0.0) initial.balance.toString() else "0") }
    var creditLimit by remember { mutableStateOf(if (initial.creditLimit > 0) initial.creditLimit.toString() else "10000") }
    var dueDate by remember { mutableStateOf(initial.dueDate) }
    var currency by remember { mutableStateOf(initial.currencyCode) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = if (initial.isCustomer) "بيانات العميل" else "بيانات المورد",
                style = MaterialTheme.typography.headlineSmall,
            )
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("الاسم *") }, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("الهاتف") }, modifier = Modifier.weight(1f))
                OutlinedTextField(value = dueDate, onValueChange = { dueDate = it }, label = { Text("تاريخ الاستحقاق") }, modifier = Modifier.weight(1f))
            }
            OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("البريد الإلكتروني") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("العنوان") }, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = balance,
                    onValueChange = { balance = it },
                    label = { Text("الرصيد الافتتاحي") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = creditLimit,
                    onValueChange = { creditLimit = it },
                    label = { Text("سقف الائتمان") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CurrencyCode.entries.forEach { c ->
                    FilterChip(selected = currency == c, onClick = { currency = c }, label = { Text(c.labelAr) })
                }
            }
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            name = name,
                            phone = phone,
                            email = email,
                            address = address,
                            balance = balance.toDoubleOrNull() ?: 0.0,
                            creditLimit = creditLimit.toDoubleOrNull() ?: 0.0,
                            dueDate = dueDate,
                            currency = currency.code,
                        )
                    )
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text("حفظ الحساب") }
        }
    }
}
