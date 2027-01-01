package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.sync.AdminAuditEvent
import com.example.data.sync.AdminBusiness
import com.example.data.sync.AdminOverview
import com.example.data.sync.AdminPayment
import com.example.data.sync.AdminUser
import com.example.ui.localization.localizedUiText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val adminSections = listOf("Overview", "Users", "Businesses", "Payments", "Premium Codes", "Subscriptions", "Audit History", "Admin Settings")

@Composable
fun OwnerAdminDashboardScreen(
    isOwnerAdmin: Boolean,
    isBusy: Boolean,
    overview: AdminOverview?,
    users: List<AdminUser>,
    businesses: List<AdminBusiness>,
    payments: List<AdminPayment>,
    auditEvents: List<AdminAuditEvent>,
    onRefresh: () -> Unit,
    onBackToSettings: () -> Unit,
    onReviewPayment: (String, Boolean) -> Unit,
    onSetCustomerPremium: (String, Boolean) -> Unit,
    onResetTrial: (String) -> Unit,
    onRegeneratePremiumCode: (String) -> Unit
) {
    var selectedSection by remember { mutableStateOf("Overview") }
    var search by remember { mutableStateOf("") }
    val filteredUsers = users.filter {
        search.isBlank() || it.username.contains(search, true) ||
            it.email.orEmpty().contains(search, true) || it.id.contains(search, true)
    }
    val filteredBusinesses = businesses.filter {
        search.isBlank() || it.businessName.contains(search, true) ||
            it.ownerUsername.contains(search, true) || it.email.contains(search, true)
    }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
                Text(localizedUiText("Owner Admin Console"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(localizedUiText("Restricted to verified BizFlow owners"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = onBackToSettings) { Text(localizedUiText("Back to Settings")) }
        }
        if (!isOwnerAdmin) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(localizedUiText("Owner verification required"), fontWeight = FontWeight.Bold)
                    Text(localizedUiText("Verify an approved owner email from Settings before opening this dashboard."))
                    Button(onClick = onBackToSettings) { Text(localizedUiText("Open Settings")) }
                }
            }
            return@Column
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onRefresh, enabled = !isBusy) { Text(localizedUiText("Refresh Admin Data")) }
            if (isBusy) Text(localizedUiText("Loading…"), modifier = Modifier.padding(top = 12.dp))
        }
        overview?.let { data ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricCard(localizedUiText("Accounts"), data.totalAccounts.toString(), Modifier.weight(1f))
                MetricCard(localizedUiText("Pending Payments"), data.pendingPayments.toString(), Modifier.weight(1f))
                MetricCard(localizedUiText("Active Premium"), data.activePremium.toString(), Modifier.weight(1f))
            }
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            adminSections.forEach { section ->
                FilterChip(selected = selectedSection == section, onClick = { selectedSection = section }, label = { Text(localizedUiText(section)) })
            }
        }
        if (selectedSection == "Users" || selectedSection == "Businesses") {
            OutlinedTextField(value = search, onValueChange = { search = it }, label = { Text(localizedUiText("Search accounts and businesses")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        when (selectedSection) {
            "Overview" -> {
                AdminInfoCard("Owner Admin overview", "Use the sections above to manage customer accounts, businesses, payment approvals, Premium access, trials and audit records.")
                AdminInfoCard("Access security", "Only a logged-in account with a verified approved owner email can load or change administrative data. All write actions are checked again by the server.")
            }
            "Users" -> {
                Text(localizedUiText("Customer Accounts"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                filteredUsers.forEach { account ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(account.username, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(account.email ?: localizedUiText("Email not added"))
                            Text(localizedUiText(if (account.emailVerified) "Email verified" else "Email not verified"))
                            Text("${localizedUiText("Account ID")}: ${account.id}", style = MaterialTheme.typography.bodySmall)
                            Text("${localizedUiText("Premium Code")}: ${account.premiumCode ?: localizedUiText("Not generated")}", fontWeight = FontWeight.SemiBold)
                            Text("${localizedUiText("Plan")}: ${account.plan.uppercase()} • ${localizedUiText(account.status.replaceFirstChar { it.uppercase() })}")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { onRegeneratePremiumCode(account.id) }, enabled = !isBusy) { Text(localizedUiText("Regenerate Code")) }
                                Button(onClick = { onSetCustomerPremium(account.id, true) }, enabled = !isBusy && account.status != "active") { Text(localizedUiText("Activate Premium")) }
                                OutlinedButton(onClick = { onSetCustomerPremium(account.id, false) }, enabled = !isBusy && account.status != "free") { Text(localizedUiText("Set Free")) }
                            }
                        }
                    }
                }
                if (filteredUsers.isEmpty()) Text(localizedUiText("No matching accounts."))
            }
            "Businesses" -> {
                Text(localizedUiText("Registered Businesses"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                filteredBusinesses.forEach { business ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(business.businessName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${localizedUiText("Owner")}: ${business.ownerUsername}")
                            Text("${localizedUiText("Business ID")}: ${business.businessId}")
                            if (business.phone.isNotBlank()) Text("${localizedUiText("Phone")}: ${business.phone}")
                            if (business.email.isNotBlank()) Text("${localizedUiText("Email")}: ${business.email}")
                            Text("${localizedUiText("Currency")}: ${business.currencyCode}")
                        }
                    }
                }
                if (filteredBusinesses.isEmpty()) Text(localizedUiText("No registered business profiles were found for these accounts."))
                Text(localizedUiText("Business profiles are shown from each account's own cloud backup. No business data is edited from this list."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            "Payments" -> {
                Text(localizedUiText("Premium Payment Requests"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                payments.forEach { payment ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("LKR ${payment.amountLkr} • ${payment.billingPeriod.replace('_', ' ').uppercase()}", fontWeight = FontWeight.Bold)
                            Text("${localizedUiText("Payer")}: ${payment.payerName}")
                            Text("${localizedUiText("Transfer Reference")}: ${payment.transferReference}")
                            Text("${localizedUiText("Payment Date")}: ${payment.paymentDate}")
                            Text("${localizedUiText("Account ID")}: ${payment.userId}", style = MaterialTheme.typography.bodySmall)
                            Text("${localizedUiText("Status")}: ${localizedUiText(payment.status.replaceFirstChar { it.uppercase() })}")
                            if (payment.status == "pending") {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { onReviewPayment(payment.id, true) }, enabled = !isBusy) { Text(localizedUiText("Approve")) }
                                    OutlinedButton(onClick = { onReviewPayment(payment.id, false) }, enabled = !isBusy) { Text(localizedUiText("Reject")) }
                                }
                            }
                        }
                    }
                }
                if (payments.isEmpty()) Text(localizedUiText("No payment requests found."))
            }
            "Subscriptions" -> {
                Text(localizedUiText("Subscription and Trial Management"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                filteredUsers.forEach { account ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(account.username, fontWeight = FontWeight.Bold)
                            Text("${localizedUiText("Plan")}: ${account.plan.uppercase()} • ${account.status.uppercase()}")
                            Text("${localizedUiText("Trial used")}: ${localizedUiText(if (account.trialUsed) "Yes" else "No")}")
                            account.trialEndsAtMillis?.let { Text("${localizedUiText("Trial ends")}: ${formatAdminDate(it)}") }
                            account.premiumUntilMillis?.let { Text("${localizedUiText("Premium until")}: ${formatAdminDate(it)}") }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onResetTrial(account.id) }, enabled = !isBusy && account.trialUsed && account.status != "active" && account.status != "trial") { Text(localizedUiText("Reset Trial Eligibility")) }
                                OutlinedButton(onClick = { onSetCustomerPremium(account.id, false) }, enabled = !isBusy && account.plan == "premium" && account.status == "active") { Text(localizedUiText("End Premium")) }
                            }
                        }
                    }
                }
            }
            "Premium Codes" -> {
                Text(localizedUiText("Premium Activation Codes"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(localizedUiText("Each customer account has one unique code. Regenerating a code immediately invalidates the previous code."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                filteredUsers.forEach { account ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(account.username, fontWeight = FontWeight.Bold)
                            Text(account.email ?: localizedUiText("Email not added"))
                            Text(account.premiumCode ?: localizedUiText("Not generated"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            OutlinedButton(onClick = { onRegeneratePremiumCode(account.id) }, enabled = !isBusy) {
                                Text(localizedUiText("Generate / Replace Code"))
                            }
                        }
                    }
                }
                if (filteredUsers.isEmpty()) Text(localizedUiText("No matching accounts."))
            }
            "Audit History" -> {
                Text(localizedUiText("Admin Audit History"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                auditEvents.forEach { event ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(localizedUiText(event.action.replace('_', ' ').replaceFirstChar { it.uppercase() }), fontWeight = FontWeight.Bold)
                            Text("${localizedUiText("By")}: ${event.actorUsername ?: "Owner"} • ${formatAdminDate(event.createdAtMillis)}", style = MaterialTheme.typography.bodySmall)
                            event.targetUserId?.let { Text("${localizedUiText("Customer ID")}: $it", style = MaterialTheme.typography.bodySmall) }
                            event.targetPaymentId?.let { Text("${localizedUiText("Payment ID")}: $it", style = MaterialTheme.typography.bodySmall) }
                            event.detailsJson?.let { Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 3) }
                        }
                    }
                }
                if (auditEvents.isEmpty()) Text(localizedUiText("No admin actions recorded yet."))
            }
            "Admin Settings" -> {
                Text(localizedUiText("Admin Audit History"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                auditEvents.forEach { event ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(localizedUiText(event.action.replace('_', ' ').replaceFirstChar { it.uppercase() }), fontWeight = FontWeight.Bold)
                            Text("${localizedUiText("By")}: ${event.actorUsername ?: "Owner"} • ${formatAdminDate(event.createdAtMillis)}", style = MaterialTheme.typography.bodySmall)
                            event.targetUserId?.let { Text("${localizedUiText("Customer ID")}: $it", style = MaterialTheme.typography.bodySmall) }
                            event.targetPaymentId?.let { Text("${localizedUiText("Payment ID")}: $it", style = MaterialTheme.typography.bodySmall) }
                            event.detailsJson?.let { Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 3) }
                        }
                    }
                }
                if (auditEvents.isEmpty()) Text(localizedUiText("No admin actions recorded yet."))
                HorizontalDivider()
                AdminInfoCard("Premium pricing", "Monthly LKR 1,000 • 2 months LKR 2,000 • 3 months LKR 3,000 • Annual LKR 10,000")
                AdminInfoCard("Free trial", "7 days • one trial per account unless the Owner Admin explicitly resets eligibility.")
                AdminInfoCard("Approved Owner Admin emails", "gayan75000@gmail.com • gayan86000@gmail.com")
                AdminInfoCard("Owner verification", "Only verified approved owner accounts can open this console. Every administrative write is checked by the server.")
                AdminInfoCard("Admin language", "This console follows the app language: Sinhala, English or Tamil. Change the language in Settings → Preferences.")
                AdminInfoCard("Data protection", "Customer business records are read-only in this console. Premium, trial and payment changes are recorded in Admin Audit History.")
            }
        }
    }
}

@Composable
private fun MetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AdminInfoCard(title: String, description: String) {
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(localizedUiText(title), fontWeight = FontWeight.Bold)
            Text(localizedUiText(description), style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun formatAdminDate(millis: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(millis))
