package com.example.ui.screens

import com.example.BuildConfig
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.BusinessProfileEntity
import com.example.ui.components.BusinessLogoAvatar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PaymentStatusBadge
import com.example.ui.components.SectionHeader
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TealSecondary
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.DashboardUiState
import com.example.ui.viewmodel.RecentDocumentItem
import com.example.util.Formatters
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class DashboardAction(
    val label: String,
    val icon: ImageVector,
    val tint: Color,
    val tag: String,
    val action: () -> Unit
)

@Composable
fun DashboardScreen(
    profile: BusinessProfileEntity,
    state: DashboardUiState,
    onCreateInvoice: () -> Unit,
    onCreateQuotation: () -> Unit,
    onAddCustomer: () -> Unit,
    onAddEmployee: () -> Unit,
    onDailyAttendance: () -> Unit,
    onRecordAdvance: () -> Unit,
    onViewReports: () -> Unit,
    onOpenDocuments: () -> Unit,
    onOpenInvoice: (Long) -> Unit,
    onOpenQuotation: (Long) -> Unit,
    onOpenPayroll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = profile.currencyCode
    val actions = listOf(
        DashboardAction("Create Invoice", Icons.Default.Receipt, NavyPrimary, "qa_create_invoice", onCreateInvoice),
        DashboardAction("Create Quotation", Icons.Default.RequestQuote, TealSecondary, "qa_create_quotation", onCreateQuotation),
        DashboardAction("Add Customer", Icons.Default.PersonAdd, Color(0xFF2563EB), "qa_add_customer", onAddCustomer),
        DashboardAction("Add Employee", Icons.Default.Badge, Color(0xFF6D28D9), "qa_add_employee", onAddEmployee),
        DashboardAction("Attendance", Icons.Default.EventAvailable, SuccessGreen, "qa_daily_attendance", onDailyAttendance),
        DashboardAction("Record Advance", Icons.Default.Payments, WarningAmber, "qa_record_advance", onRecordAdvance),
        DashboardAction("View Reports", Icons.Default.Assessment, GoldAccent, "qa_view_reports", onViewReports)
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val columns = if (maxWidth >= 700.dp) 4 else 2
        val metricColumns = if (maxWidth >= 700.dp) 3 else 2
        LazyColumn(
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (BuildConfig.BIZFLOW_EDITION) {
                            Image(
                                painter = painterResource(id = R.drawable.bizflow_logo),
                                contentDescription = "BizFlow ERP",
                                modifier = Modifier.size(42.dp)
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.app_icon_foreground_1796110059677),
                                contentDescription = "Alawala Aluminium logo",
                                modifier = Modifier.size(42.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(if (BuildConfig.BIZFLOW_EDITION) "BizFlow ERP" else "Alawala Aluminium", style = MaterialTheme.typography.titleMedium, color = NavyPrimary, fontWeight = FontWeight.ExtraBold)
                            Text(profile.businessName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        BusinessLogoAvatar(logoPath = profile.logoPath, size = 42.dp)
                    }
                    Text("My Dashboard", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = NavyPrimary),
                        elevation = CardDefaults.cardElevation(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().background(
                                Brush.linearGradient(listOf(NavyPrimary, Color(0xFF07519A), TealSecondary))
                            ).padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("BUSINESS OVERVIEW", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f), fontWeight = FontWeight.Bold)
                                Text(state.currentMonthLabel, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.SemiBold)
                            }
                            Text(if (BuildConfig.BIZFLOW_EDITION) "ERP WORKSPACE" else "BUSINESS WORKSPACE", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            item {
                SectionHeader(title = "Quick Access")
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    actions.chunked(columns).forEach { rowActions ->
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                            rowActions.forEach { item ->
                                Card(
                                    modifier = Modifier.weight(1f).testTag(item.tag).clickable(onClick = item.action),
                                    shape = RoundedCornerShape(8.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    elevation = CardDefaults.cardElevation(1.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 13.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                                    ) {
                                        Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(item.tint.copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
                                            Icon(item.icon, contentDescription = item.label, tint = item.tint, modifier = Modifier.size(20.dp))
                                        }
                                        Text(item.label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                            repeat((columns - rowActions.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }

            item {
                SectionHeader(title = "Key Performance Indicators")
                Spacer(Modifier.height(8.dp))
                val metrics = listOf(
                    Triple("Total Revenue", Formatters.formatCurrency(state.totalRevenue, currency), TealSecondary),
                    Triple("Outstanding", Formatters.formatCurrency(state.pendingPayments, currency), WarningAmber),
                    Triple("Monthly Income", Formatters.formatCurrency(state.monthlyIncome, currency), SuccessGreen),
                    Triple("Monthly Expenses", Formatters.formatCurrency(state.monthlyExpenses, currency), ErrorRed),
                    Triple("Invoices", state.totalInvoices.toString(), NavyPrimary),
                    Triple("Quotations", state.totalQuotations.toString(), GoldAccent)
                )
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    metrics.chunked(metricColumns).forEach { rowMetrics ->
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                            rowMetrics.forEach { metric ->
                                Card(
                                    modifier = Modifier.weight(1f).then(if (metric.first == "Invoices" || metric.first == "Quotations") Modifier.clickable(onClick = onOpenDocuments) else Modifier),
                                    shape = RoundedCornerShape(8.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    elevation = CardDefaults.cardElevation(1.dp)
                                ) {
                                    Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                        Box(Modifier.width(28.dp).height(3.dp).clip(RoundedCornerShape(50)).background(metric.third))
                                        Text(metric.first, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                        Text(metric.second, style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono), fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                            repeat((metricColumns - rowMetrics.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }

            item {
                SectionHeader(title = "Financial Performance")
                Spacer(Modifier.height(8.dp))
                val income = state.monthlyIncome.toFloat().coerceAtLeast(0f)
                val expenses = state.monthlyExpenses.toFloat().coerceAtLeast(0f)
                val maxAmount = maxOf(income, expenses, 1f)
                val net = state.monthlyIncome - state.monthlyExpenses
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), elevation = CardDefaults.cardElevation(1.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("Income vs Expenses", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(state.currentMonthLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = TealSecondary)
                        }
                        DashboardChartBar("Income", Formatters.formatCurrency(state.monthlyIncome, currency), income / maxAmount, SuccessGreen)
                        DashboardChartBar("Expenses", Formatters.formatCurrency(state.monthlyExpenses, currency), expenses / maxAmount, ErrorRed)
                        Surface(color = if (net >= 0) SuccessGreen.copy(alpha = 0.10f) else ErrorRed.copy(alpha = 0.10f), shape = RoundedCornerShape(10.dp)) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Net result", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                Text(Formatters.formatCurrency(net, currency), style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono), fontWeight = FontWeight.Bold, color = if (net >= 0) SuccessGreen else ErrorRed)
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader(title = "Daily Summary")
                Spacer(Modifier.height(8.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(1.dp)
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text("Today's income", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(Formatters.formatCurrency(state.todayIncome, currency), style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono), fontWeight = FontWeight.Bold, color = SuccessGreen)
                            }
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                Text("Today's expenses", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(Formatters.formatCurrency(state.todayExpenses, currency), style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono), fontWeight = FontWeight.Bold, color = ErrorRed)
                            }
                        }
                        androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, tint = NavyPrimary)
                                Text("Invoices today", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(state.todayInvoices.toString(), style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono), fontWeight = FontWeight.Bold)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                Icon(Icons.Default.RequestQuote, contentDescription = null, tint = GoldAccent)
                                Text("Quotations today", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(state.todayQuotations.toString(), style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            item {
                SectionHeader(title = "Document Status")
                Spacer(Modifier.height(8.dp))
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), elevation = CardDefaults.cardElevation(1.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Invoices", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(state.totalInvoices.toString(), style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono), fontWeight = FontWeight.Bold, color = NavyPrimary)
                        }
                        DashboardChartBar("Invoices", state.totalInvoices.toString(), state.totalInvoices.toFloat() / maxOf(state.totalInvoices, state.totalQuotations, 1), NavyPrimary)
                        DashboardChartBar("Quotations", state.totalQuotations.toString(), state.totalQuotations.toFloat() / maxOf(state.totalInvoices, state.totalQuotations, 1), GoldAccent)
                        Text("Tap to view all documents", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable(onClick = onOpenDocuments))
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenPayroll), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), elevation = CardDefaults.cardElevation(1.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("Payroll & Attendance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("${state.currentMonthLabel}  •  ${state.activeEmployeesCount} active employees", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Default.Badge, contentDescription = null, tint = TealSecondary)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text("Earned", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(Formatters.formatCurrency(state.monthlyPayrollEarned, currency), style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono), fontWeight = FontWeight.Bold)
                            }
                            Column(Modifier.weight(1f)) {
                                Text("Advances", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(Formatters.formatCurrency(state.monthlyPayrollAdvances, currency), style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono), fontWeight = FontWeight.Bold, color = WarningAmber)
                            }
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                Text("Balance Due", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(Formatters.formatCurrency(state.monthlyPayrollRemaining, currency), style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono), fontWeight = FontWeight.Bold, color = TealSecondary)
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader(title = "Upcoming Activities")
                Spacer(Modifier.height(8.dp))
            }
            if (state.upcomingReminders.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(1.dp)
                    ) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.EventAvailable, contentDescription = null, tint = TealSecondary)
                            Text("No upcoming activities scheduled.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            } else {
                items(state.upcomingReminders, key = { it.id }) { reminder ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(1.dp)
                    ) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(Icons.Default.EventAvailable, contentDescription = null, tint = TealSecondary, modifier = Modifier.size(24.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(reminder.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (reminder.description.isNotBlank()) {
                                    Text(reminder.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                Text(
                                    SimpleDateFormat("EEE, dd MMM • hh:mm a", Locale.getDefault()).format(Date(reminder.dueAtMillis)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader(title = "Recent Documents", actionLabel = "View All", onAction = onOpenDocuments)
            }
            if (state.recentDocuments.isEmpty()) {
                item {
                    EmptyStateCard(icon = Icons.Default.AddBusiness, title = "No Documents Yet", subtitle = "Create your first invoice or quotation to start tracking jobs and payments.", actionLabel = "Create Invoice", onAction = onCreateInvoice)
                }
            } else {
                items(state.recentDocuments) { doc ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable {
                            when (doc) {
                                is RecentDocumentItem.InvoiceItem -> onOpenInvoice(doc.id)
                                is RecentDocumentItem.QuotationItem -> onOpenQuotation(doc.id)
                            }
                        },
                        shape = RoundedCornerShape(13.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(1.dp)
                    ) {
                        Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            val isInvoice = doc is RecentDocumentItem.InvoiceItem
                            Surface(color = (if (isInvoice) NavyPrimary else TealSecondary).copy(alpha = 0.12f), shape = RoundedCornerShape(8.dp)) {
                                Icon(if (isInvoice) Icons.AutoMirrored.Filled.ReceiptLong else Icons.Default.Description, contentDescription = null, tint = if (isInvoice) NavyPrimary else TealSecondary, modifier = Modifier.padding(9.dp).size(20.dp))
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text((if (isInvoice) "INV" else "QUO") + "  #${doc.docNumber.ifBlank { "-" }}", style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono), fontWeight = FontWeight.Bold)
                                Text(doc.customerName, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(Formatters.formatDate(doc.dateMillis), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(Formatters.formatCurrency(doc.amount, currency), style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono), fontWeight = FontWeight.Bold)
                                when (doc) {
                                    is RecentDocumentItem.InvoiceItem -> PaymentStatusBadge(status = doc.status)
                                    is RecentDocumentItem.QuotationItem -> Text(if (doc.convertedInvoiceId != null) "Converted" else "Quotation", style = MaterialTheme.typography.labelSmall, color = TealSecondary)
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun DashboardChartBar(label: String, value: String, fraction: Float, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Text(value, style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono), fontWeight = FontWeight.Bold)
        }
        Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceVariant)) {
            Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(10.dp).clip(RoundedCornerShape(50)).background(Brush.horizontalGradient(listOf(color.copy(alpha = 0.65f), color))))
        }
    }
}
