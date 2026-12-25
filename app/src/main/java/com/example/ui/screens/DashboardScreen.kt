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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.WorkspaceMode
import com.example.ui.AccountingUiState
import com.example.ui.components.ChartBarPoint
import com.example.ui.components.KpiCard
import com.example.ui.components.SalesPurchasesBarChart
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusChip
import com.example.ui.theme.LocalFinancialColors
import com.example.util.Formatters

private enum class ChartPeriod(val labelAr: String) {
    DAILY("يومي"),
    MONTHLY("شهري"),
    YEARLY("سنوي"),
}

@Composable
fun DashboardScreen(
    state: AccountingUiState,
    onNavigateSales: () -> Unit,
    onNavigatePurchases: () -> Unit,
    onNavigateInventory: () -> Unit,
    onNavigateAccounting: () -> Unit,
    onNavigateContacts: () -> Unit,
    onToggleDemoMode: () -> Unit,
) {
    val fin = LocalFinancialColors.current
    val sym = state.currency.symbol
    val metrics = state.metrics
    var chartPeriod by remember { mutableStateOf(ChartPeriod.MONTHLY) }

    val chartPoints = remember(state.invoices, chartPeriod, state.currency) {
        val active = state.invoices.filter { !it.cancelled }
        when (chartPeriod) {
            ChartPeriod.DAILY -> {
                val grouped = active.groupBy { Formatters.dateShort(it.createdAt?.toDate()).takeLast(5) }
                if (grouped.isEmpty()) listOf(ChartBarPoint("اليوم", 0.0, 0.0))
                else grouped.entries.take(6).map { (label, list) ->
                    ChartBarPoint(
                        label = label,
                        sales = list.filter { it.kind == "SALE" }.sumOf { state.toBase(it.total, it.currencyCode, it.exchangeRate) },
                        purchases = list.filter { it.kind == "PURCHASE" }.sumOf { state.toBase(it.total, it.currencyCode, it.exchangeRate) },
                    )
                }.reversed()
            }
            ChartPeriod.MONTHLY -> {
                val grouped = active.groupBy { Formatters.monthKey(it.createdAt?.toDate()) }
                if (grouped.isEmpty()) listOf(ChartBarPoint("الشهر الحالي", 0.0, 0.0))
                else grouped.entries.take(6).map { (label, list) ->
                    ChartBarPoint(
                        label = label.takeLast(5),
                        sales = list.filter { it.kind == "SALE" }.sumOf { state.toBase(it.total, it.currencyCode, it.exchangeRate) },
                        purchases = list.filter { it.kind == "PURCHASE" }.sumOf { state.toBase(it.total, it.currencyCode, it.exchangeRate) },
                    )
                }.reversed()
            }
            ChartPeriod.YEARLY -> {
                val grouped = active.groupBy { Formatters.yearKey(it.createdAt?.toDate()) }
                if (grouped.isEmpty()) listOf(ChartBarPoint("2026", 0.0, 0.0))
                else grouped.entries.take(5).map { (label, list) ->
                    ChartBarPoint(
                        label = label,
                        sales = list.filter { it.kind == "SALE" }.sumOf { state.toBase(it.total, it.currencyCode, it.exchangeRate) },
                        purchases = list.filter { it.kind == "PURCHASE" }.sumOf { state.toBase(it.total, it.currencyCode, it.exchangeRate) },
                    )
                }.reversed()
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Executive Hero Banner
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                shadowElevation = 4.dp,
                border = BorderStroke(1.dp, fin.gold.copy(alpha = 0.45f)),
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    val previewPainter = if (LocalInspectionMode.current) {
                        painterResource(R.drawable.img_dashboard_banner_1798206249731)
                    } else null
                    AsyncImage(
                        model = R.drawable.img_dashboard_banner_1798206249731,
                        contentDescription = null,
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(178.dp),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(178.dp)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        fin.heroStart.copy(alpha = 0.88f),
                                        fin.heroEnd.copy(alpha = 0.80f),
                                    )
                                )
                            )
                            .padding(20.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = state.profile.companyName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color(0xFFF3EFE2),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "الدور النشط: ${state.activeRole.labelAr}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFD9BE7B),
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (state.mode == WorkspaceMode.DEMO) {
                                        Color(0xFFD9BE7B).copy(alpha = 0.25f)
                                    } else {
                                        Color(0xFF6FD1A2).copy(alpha = 0.22f)
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (state.mode == WorkspaceMode.DEMO) Color(0xFFD9BE7B) else Color(0xFF6FD1A2)
                                    ),
                                    modifier = Modifier
                                        .clickable(onClick = onToggleDemoMode)
                                        .testTag("mode_switch_pill"),
                                ) {
                                    Text(
                                        text = if (state.mode == WorkspaceMode.DEMO) "بيانات تجريبية • تبديل" else "سحابة فعلية • تبديل",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFF6FAF8),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = if (metrics.netProfit >= 0) "صافي الربح التقديري" else "صافي الخسارة التقديرية",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFD8E7E0),
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = Formatters.money(metrics.netProfit, sym),
                                    style = MaterialTheme.typography.displayMedium,
                                    color = Color(0xFFF6FAF8),
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Action Buttons (Large & Accessible)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickActionTile(
                    label = "فاتورة بيع",
                    icon = Icons.Rounded.PointOfSale,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary,
                    onClick = onNavigateSales,
                    modifier = Modifier.weight(1f).testTag("quick_sale"),
                )
                QuickActionTile(
                    label = "مشتريات",
                    icon = Icons.Rounded.AddShoppingCart,
                    containerColor = fin.goldSoft,
                    contentColor = fin.gold,
                    onClick = onNavigatePurchases,
                    modifier = Modifier.weight(1f).testTag("quick_purchase"),
                )
                QuickActionTile(
                    label = "سند مالي",
                    icon = Icons.Rounded.ReceiptLong,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.tertiary,
                    onClick = onNavigateAccounting,
                    modifier = Modifier.weight(1f).testTag("quick_voucher"),
                )
                QuickActionTile(
                    label = "المخزون",
                    icon = Icons.Rounded.Inventory2,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = onNavigateInventory,
                    modifier = Modifier.weight(1f).testTag("quick_inventory"),
                )
            }
        }

        // Primary KPI Grid
        item {
            SectionHeader(title = "الملخص المالي (${state.currency.labelAr})")
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                KpiCard(
                    title = "إجمالي المبيعات",
                    value = Formatters.money(metrics.totalSales, sym),
                    icon = Icons.AutoMirrored.Rounded.TrendingUp,
                    accentColor = fin.profit,
                    onClick = onNavigateSales,
                    modifier = Modifier.weight(1f),
                )
                KpiCard(
                    title = "إجمالي المشتريات",
                    value = Formatters.money(metrics.totalPurchases, sym),
                    icon = Icons.Rounded.ShoppingBag,
                    accentColor = fin.gold,
                    onClick = onNavigatePurchases,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                KpiCard(
                    title = "رصيد الصندوق",
                    value = Formatters.money(metrics.cashBalance, sym),
                    icon = Icons.Rounded.Wallet,
                    accentColor = MaterialTheme.colorScheme.primary,
                    onClick = onNavigateAccounting,
                    modifier = Modifier.weight(1f),
                )
                KpiCard(
                    title = "رصيد البنك",
                    value = Formatters.money(metrics.bankBalance, sym),
                    icon = Icons.Rounded.AccountBalance,
                    accentColor = fin.info,
                    onClick = onNavigateAccounting,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                KpiCard(
                    title = "ديون العملاء",
                    value = Formatters.money(metrics.customerDebts, sym),
                    subtitle = "مستحقات الموردين: ${Formatters.number(metrics.supplierDebts)}",
                    icon = Icons.Rounded.Payments,
                    accentColor = fin.warning,
                    onClick = onNavigateContacts,
                    modifier = Modifier.weight(1f),
                )
                KpiCard(
                    title = "المصروفات التشغيلية",
                    value = Formatters.money(metrics.totalExpenses, sym),
                    icon = Icons.AutoMirrored.Rounded.TrendingDown,
                    accentColor = fin.loss,
                    onClick = onNavigateAccounting,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Interactive Chart Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "حركة المبيعات والمشتريات",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChartPeriod.entries.forEach { period ->
                            FilterChip(
                                selected = chartPeriod == period,
                                onClick = { chartPeriod = period },
                                label = { Text(period.labelAr, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                                ),
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    SalesPurchasesBarChart(points = chartPoints)
                }
            }
        }

        // Low Stock Alerts
        if (state.lowStockProducts.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "تنبيهات نقص المخزون (${state.lowStockProducts.size})",
                    actionLabel = "إدارة المخزون",
                    onAction = onNavigateInventory,
                )
            }
            items(state.lowStockProducts.take(4), key = { it.id }) { prod ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onNavigateInventory),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, fin.warning.copy(alpha = 0.4f)),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(fin.warning.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = fin.warning,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = prod.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${prod.warehouse} • الحد الأدنى: ${Formatters.number(prod.minStock)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        StatusChip(
                            text = "المتبقي ${Formatters.number(prod.stockQty)}",
                            color = fin.loss,
                        )
                    }
                }
            }
        }

        // Exchange Rate Strip
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    RateBadge("USD / YER", Formatters.number(state.profile.usdRate))
                    RateBadge("SAR / YER", Formatters.number(state.profile.sarRate))
                    RateBadge("الضريبة VAT", "${Formatters.number(state.profile.taxRate)}%")
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .height(84.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.16f)),
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(26.dp),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RateBadge(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
        )
    }
}
