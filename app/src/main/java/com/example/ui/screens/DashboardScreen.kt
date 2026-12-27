package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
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
        QuickActionItem("View Reports", Icons.Default.Assessment, GoldAccent, "qa_view_reports", onViewReports)
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Business-specific header: use only the selected profile's own details.
        item {
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    BusinessLogoAvatar(logoPath = profile.logoPath, businessName = profile.businessName, size = 58.dp)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(profile.businessName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        if (profile.phone.isNotBlank()) Text(profile.phone, style = MaterialTheme.typography.bodySmall)
                        if (profile.address.isNotBlank()) Text(profile.address, style = MaterialTheme.typography.bodySmall)
                        if (profile.services.isNotBlank()) Text(profile.services, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("${state.currentMonthLabel} Business Overview", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // Quick Actions Strip
        item {
            SectionHeader(title = "Quick Actions")
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(quickActions) { qa ->
                    Card(
                        modifier = Modifier
                            .width(116.dp)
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
            }
        }

        // Key Business Metrics Grid
        item {
            SectionHeader(title = "Financial & Document Summary")
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricTile(
                        label = "Total Revenue",
                        value = Formatters.formatCurrency(state.totalRevenue, currency),
                        icon = Icons.Default.AccountBalanceWallet,
                        accentColor = TealSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Pending Payments",
                        value = Formatters.formatCurrency(state.pendingPayments, currency),
                        icon = Icons.Default.PendingActions,
                        accentColor = WarningAmber,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricTile(
                        label = "Monthly Income",
                        value = Formatters.formatCurrency(state.monthlyIncome, currency),
                        icon = Icons.Default.TrendingUp,
                        accentColor = SuccessGreen,
                        subtitle = state.currentMonthLabel,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Monthly Expenses",
                        value = Formatters.formatCurrency(state.monthlyExpenses, currency),
                        icon = Icons.Default.TrendingDown,
                        accentColor = ErrorRed,
                        subtitle = state.currentMonthLabel,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricTile(
                        label = "Total Invoices",
                        value = state.totalInvoices.toString(),
                        icon = Icons.AutoMirrored.Filled.ReceiptLong,
                        accentColor = NavyPrimary,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenDocuments
                    )
                    MetricTile(
                        label = "Total Quotations",
                        value = state.totalQuotations.toString(),
                        icon = Icons.Default.Description,
                        accentColor = GoldAccent,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenDocuments
                    )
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
