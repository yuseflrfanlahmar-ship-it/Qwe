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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.CurrencyCode
import com.example.data.ExportHelper
import com.example.data.RolePermissions
import com.example.data.StaffMember
import com.example.data.StaffRole
import com.example.data.WorkspaceMode
import com.example.ui.AccountingUiState
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusChip
import com.example.ui.theme.LocalFinancialColors
import com.example.util.Formatters

@Composable
fun ReportsScreen(state: AccountingUiState) {
    val context = LocalContext.current
    val fin = LocalFinancialColors.current
    val sym = state.currency.symbol
    var period by remember { mutableStateOf("الكل") }
    val today = Formatters.todayIso().replace("-", "/")
    val thisMonth = Formatters.monthKey(null)
    val thisYear = Formatters.yearKey(null)

    val filteredInvoices = remember(state.invoices, period) {
        state.invoices.filter { inv ->
            if (inv.cancelled) return@filter false
            val d = inv.createdAt?.toDate()
            when (period) {
                "اليوم" -> Formatters.dateShort(d) == today
                "الشهر" -> Formatters.monthKey(d) == thisMonth
                "السنة" -> Formatters.yearKey(d) == thisYear
                else -> true
            }
        }
    }

    val salesTotal = filteredInvoices.filter { it.kind == "SALE" }.sumOf { state.toBase(it.total, it.currencyCode, it.exchangeRate) }
    val purchaseTotal = filteredInvoices.filter { it.kind == "PURCHASE" }.sumOf { state.toBase(it.total, it.currencyCode, it.exchangeRate) }
    val stockValue = state.products.sumOf { state.toBase(it.stockQty * it.costPrice, it.currencyCode) }
    val customerDebts = state.contacts.filter { it.isCustomer }.sumOf { state.toBase(it.balance, it.currencyCode) }
    val supplierDebts = state.contacts.filter { !it.isCustomer }.sumOf { state.toBase(it.balance, it.currencyCode) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("اليوم", "الشهر", "السنة", "الكل").forEach { p ->
                    FilterChip(selected = period == p, onClick = { period = p }, label = { Text(p) })
                }
            }
        }
        item {
            ReportSummaryCard("تقرير المبيعات والمشتريات ($period)", listOf(
                "إجمالي المبيعات" to Formatters.money(salesTotal, sym),
                "إجمالي المشتريات" to Formatters.money(purchaseTotal, sym),
                "الفارق التشغيلي" to Formatters.money(salesTotal - purchaseTotal, sym),
                "عدد الفواتير" to "${filteredInvoices.size} فاتورة",
            ), fin.profit)
        }
        item {
            ReportSummaryCard("تقرير المخزون والديون", listOf(
                "قيمة المخزون بسعر التكلفة" to Formatters.money(stockValue, sym),
                "الأصناف تحت حد التنبيه" to "${state.lowStockProducts.size} صنف",
                "ديون العملاء" to Formatters.money(customerDebts, sym),
                "مستحقات الموردين" to Formatters.money(supplierDebts, sym),
            ), fin.gold)
        }
        item {
            SectionHeader(title = "تصدير التقارير (Excel CSV)")
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = {
                    val headers = listOf("رقم الفاتورة", "النوع", "الطرف", "طريقة الدفع", "العملة", "سعر الصرف", "الإجمالي", "المدفوع", "الحالة")
                    val rows = filteredInvoices.map {
                        listOf(it.invoiceNumber, it.kind, it.contactName, it.paymentMethod, it.currency, it.exchangeRate.toString(), it.total.toString(), it.amountPaid.toString(), it.status)
                    }
                    ExportHelper.shareCsvReport(context, "almizan_invoices_$period", headers, rows)
                },
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("تصدير تقرير الفواتير والمبيعات (Excel CSV)")
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    val headers = listOf("الاسم", "الباركود", "المستودع", "الكمية", "حد التنبيه", "التكلفة", "سعر البيع", "العملة", "تاريخ الصلاحية")
                    val rows = state.products.map {
                        listOf(it.name, it.barcode, it.warehouse, it.stockQty.toString(), it.minStock.toString(), it.costPrice.toString(), it.salePrice.toString(), it.currency, it.expiryDate)
                    }
                    ExportHelper.shareCsvReport(context, "almizan_inventory", headers, rows)
                },
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("تصدير تقرير جرد المخزون (Excel CSV)")
            }
        }
    }
}

@Composable
private fun ReportSummaryCard(title: String, rows: List<Pair<String, String>>, accent: androidx.compose.ui.graphics.Color) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = accent, fontWeight = FontWeight.Bold)
            rows.forEach { (k, v) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(k, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(v, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsersRolesScreen(
    state: AccountingUiState,
    onSaveStaff: (StaffMember) -> Unit,
) {
    val fin = LocalFinancialColors.current
    var showLogs by remember { mutableStateOf(false) }
    var showAddStaff by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(selected = !showLogs, onClick = { showLogs = false }, label = { Text("المستخدمون والصلاحيات") })
                FilterChip(selected = showLogs, onClick = { showLogs = true }, label = { Text("سجل العمليات (${state.auditLogs.size})") })
            }

            if (!showLogs) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.staff, key = { it.id }) { m ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(Modifier.padding(14.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(8.dp))
                                        Column {
                                            Text(m.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Text(m.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    StatusChip(text = m.roleEnum.shortAr, color = fin.gold)
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "الصلاحيات: ${m.permissions.joinToString(" • ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.auditLogs, key = { it.id }) { log ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                                Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(log.action, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(Formatters.dateTimeShort(log.createdAt?.toDate()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(log.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                    Text("بواسطة: ${log.actorName} (${StaffRole.fromRaw(log.actorRole).shortAr})", style = MaterialTheme.typography.labelSmall, color = fin.gold)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!showLogs && RolePermissions.canManageUsers(state.activeRole)) {
            FloatingActionButton(
                onClick = { showAddStaff = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.align(Alignment.BottomStart).padding(18.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "إضافة مستخدم")
            }
        }
    }

    if (showAddStaff) {
        var name by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var role by remember { mutableStateOf(StaffRole.SALESPERSON) }
        ModalBottomSheet(onDismissRequest = { showAddStaff = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("إضافة مستخدم وتحديد الصلاحيات", style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("الاسم الكامل *") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("البريد الإلكتروني *") }, modifier = Modifier.fillMaxWidth())
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StaffRole.entries.forEach { r ->
                        FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r.labelAr) })
                    }
                }
                Button(
                    onClick = {
                        onSaveStaff(StaffMember(name = name, email = email, role = role.name, active = true))
                        showAddStaff = false
                    },
                    enabled = name.isNotBlank() && email.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) { Text("حفظ المستخدم") }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    state: AccountingUiState,
    onToggleDarkMode: () -> Unit,
    onSwitchMode: (WorkspaceMode) -> Unit,
    onSaveSettings: (String, CurrencyCode, Double, Double, Double, StaffRole, String, String) -> Unit,
    onSignOut: () -> Unit,
) {
    val fin = LocalFinancialColors.current
    var companyName by remember(state.profile.companyName) { mutableStateOf(state.profile.companyName) }
    var currency by remember(state.profile.defaultCurrency) { mutableStateOf(state.currency) }
    var taxRate by remember(state.profile.taxRate) { mutableStateOf(state.profile.taxRate.toString()) }
    var usdRate by remember(state.profile.usdRate) { mutableStateOf(state.profile.usdRate.toString()) }
    var sarRate by remember(state.profile.sarRate) { mutableStateOf(state.profile.sarRate.toString()) }
    var role by remember(state.profile.activeRole) { mutableStateOf(state.activeRole) }
    var phone by remember(state.profile.phone) { mutableStateOf(state.profile.phone) }
    var address by remember(state.profile.address) { mutableStateOf(state.profile.address) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Workspace Mode Separation Card (Real vs Demo)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, if (state.mode == WorkspaceMode.DEMO) fin.gold else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("بيئة البيانات (فصل تام بين التجريبي والفعلي)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = state.mode == WorkspaceMode.REAL,
                        onClick = { onSwitchMode(WorkspaceMode.REAL) },
                        leadingIcon = { Icon(Icons.Rounded.CloudDone, contentDescription = null) },
                        label = { Text("البيانات الفعلية") },
                    )
                    FilterChip(
                        selected = state.mode == WorkspaceMode.DEMO,
                        onClick = { onSwitchMode(WorkspaceMode.DEMO) },
                        leadingIcon = { Icon(Icons.Rounded.Science, contentDescription = null) },
                        label = { Text("البيانات التجريبية") },
                    )
                }
            }
        }

        // Eye-Comfort Theme Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (state.profile.darkModeEnabled) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                        contentDescription = null,
                        tint = fin.gold,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("الوضع الليلي المريح للعين", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("ألوان خافتة بدون وهج لساعات العمل الطويلة", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Switch(checked = state.profile.darkModeEnabled, onCheckedChange = { onToggleDarkMode() })
            }
        }

        // Company, Currencies & Exchange Rates
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("إعدادات الشركة والعملات", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = companyName, onValueChange = { companyName = it }, label = { Text("اسم الشركة / المحل") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("الهاتف") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("العنوان") }, modifier = Modifier.weight(1f))
                }
                Text("العملة الافتراضية", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CurrencyCode.entries.forEach { c ->
                        FilterChip(selected = currency == c, onClick = { currency = c }, label = { Text(c.labelAr) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = usdRate,
                        onValueChange = { usdRate = it },
                        label = { Text("USD → YER") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = sarRate,
                        onValueChange = { sarRate = it },
                        label = { Text("SAR → YER") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = taxRate,
                        onValueChange = { taxRate = it },
                        label = { Text("الضريبة %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(0.8f),
                    )
                }
                Text("معاينة الدور / الصلاحية النشطة", style = MaterialTheme.typography.labelMedium)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StaffRole.entries.forEach { r ->
                        FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r.shortAr) })
                    }
                }
                Button(
                    onClick = {
                        onSaveSettings(
                            companyName,
                            currency,
                            taxRate.toDoubleOrNull() ?: 15.0,
                            usdRate.toDoubleOrNull() ?: 530.0,
                            sarRate.toDoubleOrNull() ?: 140.0,
                            role,
                            phone,
                            address,
                        )
                    },
                    enabled = !state.isSaving,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("حفظ الإعدادات")
                }
            }
        }

        HorizontalDivider()
        OutlinedButton(
            onClick = onSignOut,
            modifier = Modifier.fillMaxWidth().height(50.dp),
        ) {
            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = fin.loss)
            Spacer(Modifier.width(8.dp))
            Text("تسجيل الخروج من الحساب", color = fin.loss)
        }
        Spacer(Modifier.height(16.dp))
    }
}
