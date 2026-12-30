package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.BusinessProfileEntity
import com.example.ui.components.BusinessLogoAvatar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricTile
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

private data class DashboardMetric(
    val label: String,
    val value: String,
    val icon: ImageVector,
    val accentColor: Color,
    val subtitle: String? = null,
    val onClick: (() -> Unit)? = null
)

private data class QuickActionItem(
    val label: String,
    val icon: ImageVector,
    val color: Color,
    val tag: String,
    val onClick: () -> Unit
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
    val quickActions = listOf(
        QuickActionItem("Create Invoice", Icons.Default.Receipt, NavyPrimary, "qa_create_invoice", onCreateInvoice),
        QuickActionItem("Create Quotation", Icons.Default.RequestQuote, TealSecondary, "qa_create_quotation", onCreateQuotation),
        QuickActionItem("Add Customer", Icons.Default.PersonAdd, Color(0xFF1D4ED8), "qa_add_customer", onAddCustomer),
        QuickActionItem("Add Employee", Icons.Default.Badge, Color(0xFF6D28D9), "qa_add_employee", onAddEmployee),
        QuickActionItem("Daily Attendance", Icons.Default.EventAvailable, SuccessGreen, "qa_daily_attendance", onDailyAttendance),
        QuickActionItem("Record Advance", Icons.Default.Payments, WarningAmber, "qa_record_advance", onRecordAdvance),
        QuickActionItem("View Reports", Icons.Default.Assessment, GoldAccent, "qa_view_reports", onViewReports)
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val actionColumns = when {
            maxWidth >= 1200.dp -> 4
            maxWidth >= 600.dp -> 3
            else -> 2
        }
        val metricColumns = if (maxWidth >= 600.dp) 3 else 2

        LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // BizFlow enterprise workspace header
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                colors = CardDefaults.cardColors(containerColor = NavyPrimary)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF0A6ED1), Color(0xFF084A91), Color(0xFF07366B))
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            BusinessLogoAvatar(logoPath = profile.logoPath, size = 52.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "BIZFLOW  /  WORKSPACE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFB9D9F8),
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = profile.businessName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = profile.phone,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFDCEBFA)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "BUSINESS OVERVIEW",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFB9D9F8),
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = state.currentMonthLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White
                                )
                            }
                            Surface(
                                color = Color.White.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "Enterprise",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Responsive Quick Actions: wrap into rows on tablets and desktops.
        item {
            SectionHeader(title = "Quick Actions")
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                quickActions.chunked(actionColumns).forEach { actionRow ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        actionRow.forEach { qa ->
                            Card(
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag(qa.tag)
                                    .clickable(onClick = qa.onClick),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(qa.color.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = qa.icon,
                                            contentDescription = qa.label,
                                            tint = qa.color,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Text(
                                        text = qa.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        repeat((actionColumns - actionRow.size).coerceAtLeast(0)) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Adaptive Business Metrics: two columns on phones, three on larger screens.
        item {
            SectionHeader(title = "Financial & Document Summary")
            Spacer(modifier = Modifier.height(8.dp))
            val metrics = listOf(
                DashboardMetric("Total Revenue", Formatters.formatCurrency(state.totalRevenue, currency), Icons.Default.AccountBalanceWallet, TealSecondary),
                DashboardMetric("Pending Payments", Formatters.formatCurrency(state.pendingPayments, currency), Icons.Default.PendingActions, WarningAmber),
                DashboardMetric("Monthly Income", Formatters.formatCurrency(state.monthlyIncome, currency), Icons.Default.TrendingUp, SuccessGreen, state.currentMonthLabel),
                DashboardMetric("Monthly Expenses", Formatters.formatCurrency(state.monthlyExpenses, currency), Icons.Default.TrendingDown, ErrorRed, state.currentMonthLabel),
                DashboardMetric("Total Invoices", state.totalInvoices.toString(), Icons.AutoMirrored.Filled.ReceiptLong, NavyPrimary, onClick = onOpenDocuments),
                DashboardMetric("Total Quotations", state.totalQuotations.toString(), Icons.Default.Description, GoldAccent, onClick = onOpenDocuments)
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                metrics.chunked(metricColumns).forEach { metricRow ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        metricRow.forEach { metric ->
                            MetricTile(
                                label = metric.label,
                                value = metric.value,
                                icon = metric.icon,
                                accentColor = metric.accentColor,
                                subtitle = metric.subtitle,
                                modifier = Modifier.weight(1f),
                                onClick = metric.onClick
                            )
                        }
                        repeat((metricColumns - metricRow.size).coerceAtLeast(0)) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Visual financial charts: values are derived from the selected business dashboard state.
        item {
            SectionHeader(title = "Business Performance")
            Spacer(modifier = Modifier.height(8.dp))
            val income = state.monthlyIncome.toFloat().coerceAtLeast(0f)
            val expenses = state.monthlyExpenses.toFloat().coerceAtLeast(0f)
            val maxAmount = maxOf(income, expenses, 1f)
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large,
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Income vs Expenses", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(state.currentMonthLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    DashboardChartBar(
                        label = "Income",
                        value = Formatters.formatCurrency(state.monthlyIncome, currency),
                        fraction = (income / maxAmount).coerceIn(0f, 1f),
                        color = SuccessGreen
                    )
                    DashboardChartBar(
                        label = "Expenses",
                        value = Formatters.formatCurrency(state.monthlyExpenses, currency),
                        fraction = (expenses / maxAmount).coerceIn(0f, 1f),
                        color = ErrorRed
                    )
                    val net = state.monthlyIncome - state.monthlyExpenses
                    Surface(
                        color = if (net >= 0) SuccessGreen.copy(alpha = 0.10f) else ErrorRed.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Net for month", style = MaterialTheme.typography.labelLarge)
                            Text(
                                Formatters.formatCurrency(net, currency),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                                fontWeight = FontWeight.Bold,
                                color = if (net >= 0) SuccessGreen else ErrorRed
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large,
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("Documents Overview", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    val invoiceCount = state.totalInvoices.coerceAtLeast(0)
                    val quotationCount = state.totalQuotations.coerceAtLeast(0)
                    val documentMax = maxOf(invoiceCount, quotationCount, 1)
                    DashboardChartBar(
                        label = "Invoices",
                        value = invoiceCount.toString(),
                        fraction = invoiceCount.toFloat() / documentMax.toFloat(),
                        color = NavyPrimary
                    )
                    DashboardChartBar(
                        label = "Quotations",
                        value = quotationCount.toString(),
                        fraction = quotationCount.toFloat() / documentMax.toFloat(),
                        color = GoldAccent
                    )
                    Text(
                        text = "Document totals for this business",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Employee Payroll Summary Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenPayroll),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Employee Payroll Summary",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${state.currentMonthLabel} • ${state.activeEmployeesCount} active staff",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "Open Payroll",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Gross Earned", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                Formatters.formatCurrency(state.monthlyPayrollEarned, currency),
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column {
                            Text("Advances", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                Formatters.formatCurrency(state.monthlyPayrollAdvances, currency),
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                                fontWeight = FontWeight.Bold,
                                color = WarningAmber
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Balance Due", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                Formatters.formatCurrency(state.monthlyPayrollRemaining, currency),
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                                fontWeight = FontWeight.Bold,
                                color = TealSecondary
                            )
                        }
                    }
                }
            }
        }

        // Recent Documents
        item {
            SectionHeader(
                title = "Recent Documents",
                actionLabel = "View All",
                onAction = onOpenDocuments
            )
        }

        if (state.recentDocuments.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.AddBusiness,
                    title = "No Documents Yet",
                    subtitle = "Create your first invoice or quotation to start tracking jobs and payments.",
                    actionLabel = "Create Invoice",
                    onAction = onCreateInvoice
                )
            }
        } else {
            items(state.recentDocuments) { doc ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            when (doc) {
                                is RecentDocumentItem.InvoiceItem -> onOpenInvoice(doc.id)
                                is RecentDocumentItem.QuotationItem -> onOpenQuotation(doc.id)
                            }
                        },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val badgeText = if (doc is RecentDocumentItem.InvoiceItem) "INV" else "QUO"
                                val badgeColor = if (doc is RecentDocumentItem.InvoiceItem) NavyPrimary else TealSecondary
                                Surface(color = badgeColor, shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        text = badgeText,
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = "#${doc.docNumber.ifBlank { "-" }}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = Formatters.formatDate(doc.dateMillis),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = doc.customerName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = Formatters.formatCurrency(doc.amount, currency),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            when (doc) {
                                is RecentDocumentItem.InvoiceItem -> PaymentStatusBadge(status = doc.status)
                                is RecentDocumentItem.QuotationItem -> {
                                    Surface(
                                        color = MaterialTheme.colorScheme.tertiaryContainer,
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = if (doc.convertedInvoiceId != null) "Converted" else "Quotation",
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}


@Composable
private fun DashboardChartBar(
    label: String,
    value: String,
    fraction: Float,
    color: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Text(
                value,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                fontWeight = FontWeight.Bold
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0.025f, 1f))
                    .height(12.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(color.copy(alpha = 0.72f), color)))
            )
        }
    }
}
