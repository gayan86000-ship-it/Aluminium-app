package com.example.ui.screens

import android.content.Context
import android.app.DownloadManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Slider
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.backup.BackupVerificationResult
import com.example.data.local.AppPreferencesState
import com.example.data.local.BusinessProfileEntity
import com.example.data.sync.SyncStatusReport
import com.example.data.sync.CustomerPaymentRequest
import com.example.data.sync.AdminAuditEvent
import com.example.data.subscription.SubscriptionEntitlements
import com.example.data.subscription.SubscriptionPlan
import com.example.data.subscription.SubscriptionSnapshot
import com.example.documents.ShareHelper
import com.example.documents.DocumentDesign
import com.example.documents.DocumentDesignType
import com.example.ui.components.BusinessLogoAvatar
import com.example.ui.theme.TealSecondary
import com.example.ui.theme.ThemeMode
import com.example.util.Formatters
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    profile: BusinessProfileEntity,
    businesses: List<BusinessProfileEntity>,
    activeBusinessId: Int,
    onSwitchBusiness: (Int) -> Unit,
    onCreateBusiness: (String, String, String, String, String) -> Unit,
    preferences: AppPreferencesState,
    syncReport: SyncStatusReport?,
    isCheckingSync: Boolean,
    cloudConnected: Boolean,
    isCloudBusy: Boolean,
    isOwnerAdmin: Boolean,
    adminOverview: com.example.data.sync.AdminOverview?,
    adminUsers: List<com.example.data.sync.AdminUser>,
    adminPayments: List<com.example.data.sync.AdminPayment>,
    adminAuditEvents: List<AdminAuditEvent>,
    customerPaymentRequests: List<CustomerPaymentRequest>,
    onRefreshCustomerPaymentRequests: () -> Unit,
    onSubmitPremiumPaymentRequest: (String, String, String, String) -> Unit,
    onReviewPayment: (String, Boolean) -> Unit,
    onRequestEmailVerification: (String) -> Unit,
    onVerifyEmail: (String) -> Unit,
    onLoadAdminPanel: () -> Unit,
    onOpenOwnerAdminDashboard: () -> Unit,
    onSetCustomerPremium: (String, Boolean) -> Unit,
    subscriptionSnapshot: SubscriptionSnapshot?,
    isSubscriptionBusy: Boolean,
    onRefreshSubscription: () -> Unit,
    onStartPremiumTrial: () -> Unit,
    canCreateBusiness: Boolean,
    onSaveProfile: (BusinessProfileEntity) -> Unit,
    onUploadLogo: (Uri) -> Unit,
    onRemoveLogo: () -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSaveDocumentDesign: (DocumentDesignType, DocumentDesign) -> Unit,
    onResetDocumentDesign: (DocumentDesignType) -> Unit,
    onSetAppLanguage: (String) -> Unit,
    onSetAppPin: (String) -> Unit,
    onDisableAppPin: () -> Unit,
    onSaveBackendUrl: (String) -> Unit,
    onCheckConnectivity: () -> Unit,
    onCloudLogin: (String, String) -> Unit,
    onCloudRegister: (String, String) -> Unit,
    onCloudUpload: () -> Unit,
    onCloudRestore: () -> Unit,
    onCloudEmailBackup: () -> Unit,
    onCloudLogout: () -> Unit,
    onDeleteCloudAccount: (String) -> Unit,
    onOpenBackupRestore: () -> Unit,
    modifier: Modifier = Modifier
) {
    var businessName by remember(profile) { mutableStateOf(profile.businessName) }
    var phone by remember(profile) { mutableStateOf(profile.phone) }
    var whatsapp by remember(profile) { mutableStateOf(profile.whatsapp) }
    var email by remember(profile) { mutableStateOf(profile.email) }
    var regNumber by remember(profile) { mutableStateOf(profile.registrationNumber) }
    var address by remember(profile) { mutableStateOf(profile.address) }
    var services by remember(profile) { mutableStateOf(profile.services) }
    var currencyCode by remember(profile) { mutableStateOf(profile.currencyCode.takeIf { it in setOf("USD", "LKR", "INR") } ?: "LKR") }
    var languageMenuExpanded by remember { mutableStateOf(false) }
    var currencyMenuExpanded by remember { mutableStateOf(false) }
    var bankName by remember(profile) { mutableStateOf(profile.bankName) }
    var accountName by remember(profile) { mutableStateOf(profile.accountName) }
    var accountNumber by remember(profile) { mutableStateOf(profile.accountNumber) }
    var bankBranch by remember(profile) { mutableStateOf(profile.bankBranch) }
    var backendUrl by remember(preferences.backendBaseUrl) { mutableStateOf(preferences.backendBaseUrl) }
    var cloudUsername by remember(preferences.cloudUsername) { mutableStateOf(preferences.cloudUsername) }
    var cloudPassword by remember { mutableStateOf("") }
    var cloudConfirmPassword by remember { mutableStateOf("") }
    var createCloudAccount by remember { mutableStateOf(false) }
    var cloudEmail by remember { mutableStateOf("") }
    var cloudEmailCode by remember { mutableStateOf("") }
    var paymentBillingPeriod by remember { mutableStateOf("monthly") }
    var paymentPayerName by remember { mutableStateOf("") }
    var paymentTransferReference by remember { mutableStateOf("") }
    var paymentDate by remember { mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())) }
    var selectedSettingsTab by remember { mutableStateOf(0) }
    var showAdminAuditEvents by remember { mutableStateOf(false) }
    var showOwnerAdminControls by remember { mutableStateOf(false) }
    var showAdvancedCloudSettings by remember { mutableStateOf(false) }
    val canRegisterCloudAccount = preferences.backendBaseUrl.contains("bizflow-erp-staging-api.gayan86000.workers.dev", ignoreCase = true)

    LaunchedEffect(cloudConnected, subscriptionSnapshot?.serverVerified) { if (cloudConnected && subscriptionSnapshot?.serverVerified == true) onRefreshCustomerPaymentRequests() }


    var showPinDialog by remember { mutableStateOf(false) }
    var showDeleteCloudAccountDialog by remember { mutableStateOf(false) }
    var deleteCloudPassword by remember { mutableStateOf("") }
    var showCreateBusinessDialog by remember { mutableStateOf(false) }
    var newBusinessName by remember { mutableStateOf("") }
    var newBusinessPhone by remember { mutableStateOf("") }
    var newBusinessWhatsapp by remember { mutableStateOf("") }
    var newBusinessEmail by remember { mutableStateOf("") }
    var newBusinessAddress by remember { mutableStateOf("") }

    if (showDeleteCloudAccountDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isCloudBusy) {
                    showDeleteCloudAccountDialog = false
                    deleteCloudPassword = ""
                }
            },
            title = { Text("Delete BizFlow cloud account?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("This permanently deletes the cloud account, cloud backup, payment records, sessions and document QR records. This cannot be undone. Local offline data on this phone will remain.")
                    OutlinedTextField(
                        value = deleteCloudPassword,
                        onValueChange = { deleteCloudPassword = it.take(128) },
                        label = { Text("Current account password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCloudAccount(deleteCloudPassword)
                        showDeleteCloudAccountDialog = false
                        deleteCloudPassword = ""
                    },
                    enabled = !isCloudBusy && deleteCloudPassword.isNotBlank()
                ) { Text("Permanently delete cloud account") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDeleteCloudAccountDialog = false
                        deleteCloudPassword = ""
                    },
                    enabled = !isCloudBusy
                ) { Text("Cancel") }
            }
        )
    }


    // Zero-permission Android Photo Picker (compliant with Google Play policy)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUploadLogo(uri)
        }
    }

    if (showCreateBusinessDialog && canCreateBusiness) {
        AlertDialog(
            onDismissRequest = { showCreateBusinessDialog = false },
            title = { Text("Add New Business") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(newBusinessName, { newBusinessName = it }, label = { Text("Business Name") }, singleLine = true)
                    OutlinedTextField(newBusinessPhone, { newBusinessPhone = it }, label = { Text("Phone") }, singleLine = true)
                    OutlinedTextField(newBusinessWhatsapp, { newBusinessWhatsapp = it }, label = { Text("WhatsApp") }, singleLine = true)
                    OutlinedTextField(newBusinessEmail, { newBusinessEmail = it }, label = { Text("Email") }, singleLine = true)
                    OutlinedTextField(newBusinessAddress, { newBusinessAddress = it }, label = { Text("Address") }, minLines = 2)
                }
            },
            confirmButton = {
                Button(enabled = newBusinessName.isNotBlank(), onClick = {
                    onCreateBusiness(newBusinessName, newBusinessPhone, newBusinessWhatsapp.ifBlank { newBusinessPhone }, newBusinessEmail, newBusinessAddress)
                    showCreateBusinessDialog = false
                    newBusinessName = ""; newBusinessPhone = ""; newBusinessWhatsapp = ""; newBusinessEmail = ""; newBusinessAddress = ""
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateBusinessDialog = false }) { Text("Cancel") } }
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        val settingsTabs = listOf("Business", "Preferences", "Security", "Cloud & Admin")
        ScrollableTabRow(selectedTabIndex = selectedSettingsTab) {
            settingsTabs.forEachIndexed { index, label ->
                Tab(selected = selectedSettingsTab == index, onClick = { selectedSettingsTab = index }, text = { Text(label) })
            }
        }
        LazyColumn(
        modifier = Modifier.fillMaxSize()
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (selectedSettingsTab == 1) {
        item {
            Text("Settings & Administration", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Manage permanent business details, logo, security, and backups", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val languageOptions = listOf(
                        "en" to "English",
                        "si" to "සිංහල",
                        "ta" to "தமிழ்"
                    )
                    val selectedLanguage = languageOptions.firstOrNull { it.first == preferences.appLanguage }?.second ?: "English"
                    Text("App Language", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    androidx.compose.material3.OutlinedButton(onClick = { languageMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(selectedLanguage)
                    }
                    DropdownMenu(expanded = languageMenuExpanded, onDismissRequest = { languageMenuExpanded = false }) {
                        languageOptions.forEach { (code, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = { onSetAppLanguage(code); languageMenuExpanded = false }
                            )
                        }
                    }
                    Text("Available languages: Sinhala, English and Tamil.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        }

        if (selectedSettingsTab == 0) {
        item {
            val access = subscriptionSnapshot?.let { SubscriptionEntitlements.resolve(it) }
            val planLabel = when {
                subscriptionSnapshot?.serverVerified != true -> "Not verified"
                access?.effectivePlan == SubscriptionPlan.PREMIUM -> "Premium"
                else -> "Free"
            }
            val trialDays = access?.trialRemainingMillis?.let { remaining ->
                ((remaining + 86_399_999L) / 86_400_000L).toInt()
            } ?: 0
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("BizFlow Subscription", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Free: LKR 0 forever",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        "Premium: LKR 1,000 / month, LKR 2,000 / 2 months, LKR 3,000 / 3 months or LKR 10,000 / year",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (cloudConnected && !SubscriptionEntitlements.isLegacyCompatibilityMode(preferences.backendBaseUrl, subscriptionSnapshot)) {
                        HorizontalDivider()
                        Text("Premium bank transfer request", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Make the bank transfer using the official BizFlow payment instructions, then submit the transfer reference below. Premium activates only after owner verification.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = paymentBillingPeriod == "monthly", onClick = { paymentBillingPeriod = "monthly" }, label = { Text("1 month — LKR 1,000") })
                                FilterChip(selected = paymentBillingPeriod == "two_months", onClick = { paymentBillingPeriod = "two_months" }, label = { Text("2 months — LKR 2,000") })
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = paymentBillingPeriod == "three_months", onClick = { paymentBillingPeriod = "three_months" }, label = { Text("3 months — LKR 3,000") })
                                FilterChip(selected = paymentBillingPeriod == "annual", onClick = { paymentBillingPeriod = "annual" }, label = { Text("Annual — LKR 10,000") })
                            }
                        }
                        OutlinedTextField(
                            value = paymentPayerName, onValueChange = { paymentPayerName = it.take(100) },
                            label = { Text("Payer name") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = paymentTransferReference, onValueChange = { paymentTransferReference = it.take(80) },
                            label = { Text("Bank transfer reference") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = paymentDate, onValueChange = { paymentDate = it.take(10) },
                            label = { Text("Payment date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                onSubmitPremiumPaymentRequest(paymentBillingPeriod, paymentPayerName.trim(), paymentTransferReference.trim(), paymentDate.trim())
                                paymentTransferReference = ""
                            },
                            enabled = !isSubscriptionBusy && paymentPayerName.trim().length >= 2 &&
                                paymentTransferReference.trim().length >= 4 && paymentDate.matches(Regex("\\d{4}-\\d{2}-\\d{2}")),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Submit Bank Transfer Request") }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("My payment requests", fontWeight = FontWeight.SemiBold)
                            TextButton(onClick = onRefreshCustomerPaymentRequests) { Text("Refresh") }
                        }
                        customerPaymentRequests.forEach { request ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("LKR ${request.amountLkr} • ${request.billingPeriod.uppercase()}", fontWeight = FontWeight.Bold)
                                    Text("Reference: ${request.transferReference} • ${request.paymentDate}", style = MaterialTheme.typography.bodySmall)
                                    Text("Status: ${request.status.uppercase()}", color = when (request.status) {
                                        "approved" -> TealSecondary
                                        "rejected" -> MaterialTheme.colorScheme.error
                                        else -> MaterialTheme.colorScheme.tertiary
                                    }, fontWeight = FontWeight.SemiBold)
                                    request.decisionNote?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                                }
                            }
                        }
                    } else if (cloudConnected) {
                        Text("Subscription and payment requests are not available on the legacy Alawala API.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Current plan", style = MaterialTheme.typography.bodyMedium)
                        Text(planLabel, style = MaterialTheme.typography.titleSmall, color = TealSecondary, fontWeight = FontWeight.Bold)
                    }
                    when {
                        !cloudConnected -> Text(
                            "Connect your cloud account below to securely check your plan and start the 7-day Premium trial.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SubscriptionEntitlements.isLegacyCompatibilityMode(preferences.backendBaseUrl, subscriptionSnapshot) -> Text(
                            "This existing Alawala cloud service does not support BizFlow subscriptions yet. Your current cloud data and features remain available; subscription and trial controls are unavailable for this server.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        subscriptionSnapshot == null -> Text(
                            "Subscription status has not been verified yet. Refresh to check the server.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        !subscriptionSnapshot.serverVerified -> Text(
                            "The server has not verified this plan. Premium access cannot be activated until verification succeeds.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        access?.isTrial == true -> Text(
                            "Premium trial active — $trialDays day(s) remaining. After the trial, your account returns to Free; your saved records are kept.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        access?.effectivePlan == SubscriptionPlan.PREMIUM -> Text(
                            "Premium is active for this cloud account.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        subscriptionSnapshot.status == com.example.data.subscription.SubscriptionStatus.EXPIRED ||
                            (subscriptionSnapshot.status == com.example.data.subscription.SubscriptionStatus.TRIAL && access?.isTrial == false) -> Text(
                            "Your 7-day Premium trial has ended. Free is active now; all saved records remain available to view.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        else -> Text(
                            "Free includes invoices, quotations, customers and suppliers, finance and expenses, PDF reports and manual backup. Premium adds multi-business support, JPG reports, WhatsApp sharing and cloud backup.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isSubscriptionBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    OutlinedButton(
                        onClick = onRefreshSubscription,
                        enabled = cloudConnected && !isSubscriptionBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Refresh Plan Status") }
                    if (access?.canStartTrial == true && subscriptionSnapshot?.serverVerified == true) {
                        Button(
                            onClick = onStartPremiumTrial,
                            enabled = cloudConnected && !isSubscriptionBusy,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Start 7-Day Premium Trial") }
                        Text(
                            "No card required. No automatic charge when the trial ends.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        }

        if (selectedSettingsTab == 1) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Business Management", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Select which business you are currently managing.", style = MaterialTheme.typography.bodySmall)
                    businesses.forEach { business ->
                        FilterChip(selected = business.id == activeBusinessId, onClick = { onSwitchBusiness(business.id) }, label = { Text(business.businessName) }, modifier = Modifier.fillMaxWidth())
                    }
                    if (canCreateBusiness) {
                        Button(onClick = { showCreateBusinessDialog = true }, modifier = Modifier.fillMaxWidth()) { Text("Add New Business") }
                    } else {
                        Text(
                            "Multiple businesses are a Premium feature. Existing businesses remain available and can still be selected.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        }


        // Business-scoped visual customization for each document family
        if (selectedSettingsTab == 1) {
        item {
            val si = preferences.appLanguage == "si"
            val ta = preferences.appLanguage == "ta"
            val heading = when { si -> "ලේඛන නිර්මාණය"; ta -> "ஆவண வடிவமைப்பு"; else -> "Document Design" }
            val subtitle = when { si -> "Invoice, Quotation සහ Reports වල වර්ණ හා පෙනුම වෙන වෙනම සකසන්න."; ta -> "விலைப்பட்டியல், மேற்கோள் மற்றும் அறிக்கைகளின் தோற்றத்தைத் தனித்தனியாக அமைக்கவும்."; else -> "Customize invoice, quotation and report appearance independently for this business." }
            var selectedType by remember { mutableStateOf(DocumentDesignType.INVOICE) }
            val current = when (selectedType) {
                DocumentDesignType.INVOICE -> preferences.invoiceDesign
                DocumentDesignType.QUOTATION -> preferences.quotationDesign
                DocumentDesignType.REPORT -> preferences.reportDesign
            }
            var headerHex by remember(selectedType, current.headerColor, current.accentColor, current.surfaceColor, current.template, current.fontScale, current.compact) {
                mutableStateOf("#%06X".format(Locale.US, 0xFFFFFF and current.headerColor))
            }
            var accentHex by remember(selectedType, current.headerColor, current.accentColor, current.surfaceColor, current.template, current.fontScale, current.compact) {
                mutableStateOf("#%06X".format(Locale.US, 0xFFFFFF and current.accentColor))
            }
            var surfaceHex by remember(selectedType, current.headerColor, current.accentColor, current.surfaceColor, current.template, current.fontScale, current.compact) {
                mutableStateOf("#%06X".format(Locale.US, 0xFFFFFF and current.surfaceColor))
            }
            var template by remember(selectedType, current.headerColor, current.accentColor, current.surfaceColor, current.template, current.fontScale, current.compact) {
                mutableStateOf(current.template)
            }
            var fontScale by remember(selectedType, current.headerColor, current.accentColor, current.surfaceColor, current.template, current.fontScale, current.compact) {
                mutableStateOf(current.fontScale)
            }
            var compact by remember(selectedType, current.headerColor, current.accentColor, current.surfaceColor, current.template, current.fontScale, current.compact) {
                mutableStateOf(current.compact)
            }
            val header = runCatching { android.graphics.Color.parseColor(headerHex) }.getOrDefault(current.headerColor)
            val accent = runCatching { android.graphics.Color.parseColor(accentHex) }.getOrDefault(current.accentColor)
            val surface = runCatching { android.graphics.Color.parseColor(surfaceHex) }.getOrDefault(current.surfaceColor)
            val palette = listOf(
                Triple("Navy / Teal", 0xFF0F2744.toInt(), 0xFF0D7C7B.toInt()),
                Triple("Royal Blue", 0xFF173B70.toInt(), 0xFF2878C8.toInt()),
                Triple("Forest", 0xFF174D3C.toInt(), 0xFF237347.toInt()),
                Triple("Burgundy", 0xFF64243A.toInt(), 0xFFB34A65.toInt()),
                Triple("Charcoal", 0xFF292D32.toInt(), 0xFF6B7280.toInt())
            )
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(heading, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            DocumentDesignType.INVOICE to if (si) "ඉන්වොයිස්" else if (ta) "விலைப்பட்டியல்" else "Invoice",
                            DocumentDesignType.QUOTATION to if (si) "මිල ගණන්" else if (ta) "மேற்கோள்" else "Quotation",
                            DocumentDesignType.REPORT to if (si) "වාර්තා" else if (ta) "அறிக்கைகள்" else "Reports"
                        ).forEach { (type, label) ->
                            FilterChip(selected = selectedType == type, onClick = { selectedType = type }, label = { Text(label) })
                        }
                    }
                    Text(if (si) "සූදානම් වර්ණ රටා" else if (ta) "வண்ண முன்வடிவங்கள்" else "Color presets", fontWeight = FontWeight.SemiBold)
                    palette.forEach { preset ->
                        FilterChip(
                            selected = header == preset.second && accent == preset.third,
                            onClick = {
                                headerHex = "#%06X".format(Locale.US, 0xFFFFFF and preset.second)
                                accentHex = "#%06X".format(Locale.US, 0xFFFFFF and preset.third)
                            },
                            label = { Text(preset.first) }
                        )
                    }
                    OutlinedTextField(
                        value = headerHex,
                        onValueChange = { headerHex = it.uppercase(Locale.US).take(7) },
                        label = { Text(if (si) "ශීර්ෂ වර්ණය (#RRGGBB)" else if (ta) "தலைப்பு நிறம் (#RRGGBB)" else "Header color (#RRGGBB)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = accentHex,
                        onValueChange = { accentHex = it.uppercase(Locale.US).take(7) },
                        label = { Text(if (si) "වගු / Highlight වර්ණය" else if (ta) "அட்டவணை / சிறப்பு நிறம்" else "Table / accent color") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = surfaceHex,
                        onValueChange = { surfaceHex = it.uppercase(Locale.US).take(7) },
                        label = { Text(if (si) "පසුබිම් වර්ණය (#RRGGBB)" else if (ta) "பின்னணி நிறம் (#RRGGBB)" else "Background color (#RRGGBB)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(if (si) "Template" else if (ta) "வார்ப்புரு" else "Layout template", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("classic", "modern", "minimal").forEach { value ->
                            FilterChip(selected = template == value, onClick = { template = value }, label = { Text(value.replaceFirstChar { it.uppercase() }) })
                        }
                    }
                    Text("${if (si) "අකුරු ප්‍රමාණය" else if (ta) "எழுத்து அளவு" else "Font size"}: ${(fontScale * 100).toInt()}%")
                    Slider(value = fontScale, onValueChange = { fontScale = it }, valueRange = 0.85f..1.2f)
                    FilterChip(
                        selected = compact,
                        onClick = { compact = !compact },
                        label = { Text(if (si) "Compact Layout" else if (ta) "சுருக்கமான அமைப்பு" else "Compact layout") }
                    )
                    Card(colors = CardDefaults.cardColors(containerColor = Color(surface))) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
                        ) {
                            Text(
                                profile.businessName,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = MaterialTheme.typography.titleMedium.fontSize * fontScale
                                ),
                                modifier = Modifier.fillMaxWidth().background(Color(header)).padding(if (compact) 8.dp else 12.dp)
                            )
                            Text(
                                when (selectedType) {
                                    DocumentDesignType.INVOICE -> "INVOICE  •  INV-0001"
                                    DocumentDesignType.QUOTATION -> "QUOTATION  •  QUO-0001"
                                    DocumentDesignType.REPORT -> "BUSINESS REPORT  •  SUMMARY"
                                },
                                color = Color(header),
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = MaterialTheme.typography.titleSmall.fontSize * fontScale
                                )
                            )
                            Row(modifier = Modifier.fillMaxWidth().background(Color(accent)).padding(if (compact) 5.dp else 8.dp)) {
                                Text(
                                    "Item / Description",
                                    color = Color.White,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize * fontScale)
                                )
                                Text(
                                    "Amount",
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize * fontScale)
                                )
                            }
                            Text(
                                "Preview • ${template.replaceFirstChar { it.uppercase() }} • ${(fontScale * 100).toInt()}%",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val parsedHeader = runCatching { android.graphics.Color.parseColor(headerHex) }.getOrNull()
                                val parsedAccent = runCatching { android.graphics.Color.parseColor(accentHex) }.getOrNull()
                                val parsedSurface = runCatching { android.graphics.Color.parseColor(surfaceHex) }.getOrNull()
                                if (parsedHeader != null && parsedAccent != null && parsedSurface != null && parsedHeader != parsedAccent) {
                                    onSaveDocumentDesign(selectedType, DocumentDesign(template, parsedHeader, parsedAccent, parsedSurface, fontScale, compact))
                                }
                            },
                            enabled = headerHex.matches(Regex("#[0-9A-Fa-f]{6}")) && accentHex.matches(Regex("#[0-9A-Fa-f]{6}")) && surfaceHex.matches(Regex("#[0-9A-Fa-f]{6}")) && header != accent && DocumentDesign(template, header, accent, surface, fontScale, compact).hasReadableContrast(),
                            modifier = Modifier.weight(1f)
                        ) { Text(if (si) "සුරකින්න" else if (ta) "சேமி" else "Save Design") }
                        OutlinedButton(onClick = { onResetDocumentDesign(selectedType) }, modifier = Modifier.weight(1f)) {
                            Text(if (si) "Default" else if (ta) "இயல்புநிலை" else "Reset")
                        }
                    }
                    Text(
                        if (si) "මෙම සැකසුම් තෝරාගත් ව්‍යාපාරයට පමණක් සුරැකේ." else if (ta) "இந்த அமைப்புகள் தேர்ந்தெடுக்கப்பட்ட வணிகத்திற்கு மட்டுமே சேமிக்கப்படும்." else "Design settings are saved separately for the selected business.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        }

        // Logo Section
        if (selectedSettingsTab == 0) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Official Business Logo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        BusinessLogoAvatar(logoPath = profile.logoPath, size = 72.dp)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                            Button(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.fillMaxWidth().testTag("upload_logo_btn")
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Upload Logo")
                            }
                            if (!profile.logoPath.isNullOrBlank()) {
                                OutlinedButton(
                                    onClick = onRemoveLogo,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Reset to Default Emblem")
                                }
                            }
                        }
                    }
                }
            }
        }
        }

        // Business Profile
        if (selectedSettingsTab == 0) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Business Profile", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = businessName,
                        onValueChange = { businessName = it },
                        label = { Text("Business Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text("Phone Number") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = whatsapp,
                            onValueChange = { whatsapp = it },
                            label = { Text("WhatsApp") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = regNumber,
                            onValueChange = { regNumber = it },
                            label = { Text("Registration No") },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Business Currency", style = MaterialTheme.typography.labelMedium)
                            OutlinedButton(onClick = { currencyMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) { Text(currencyCode) }
                            DropdownMenu(expanded = currencyMenuExpanded, onDismissRequest = { currencyMenuExpanded = false }) {
                                listOf("USD", "LKR", "INR").forEach { code ->
                                    DropdownMenuItem(text = { Text(code) }, onClick = { currencyCode = code; currencyMenuExpanded = false })
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Business Address") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = services,
                        onValueChange = { services = it },
                        label = { Text("Business Services (comma-separated)") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("Bank Details (Optional — printed on invoices)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = bankName,
                        onValueChange = { bankName = it },
                        label = { Text("Bank Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = accountName,
                        onValueChange = { accountName = it },
                        label = { Text("Account Holder Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = accountNumber,
                            onValueChange = { accountNumber = it },
                            label = { Text("Account Number") },
                            singleLine = true,
                            modifier = Modifier.weight(1.3f)
                        )
                        OutlinedTextField(
                            value = bankBranch,
                            onValueChange = { bankBranch = it },
                            label = { Text("Branch") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Button(
                        onClick = {
                            onSaveProfile(
                                profile.copy(
                                    businessName = businessName.trim().ifBlank { "Alawala Aluminium" },
                                    phone = phone.trim(),
                                    whatsapp = whatsapp.trim(),
                                    email = email.trim(),
                                    registrationNumber = regNumber.trim(),
                                    address = address.trim(),
                                    services = services.trim(),
                                    currencyCode = currencyCode.trim().takeIf { it in setOf("USD", "LKR", "INR") } ?: "LKR",
                                    bankName = bankName.trim(),
                                    accountName = accountName.trim(),
                                    accountNumber = accountNumber.trim(),
                                    bankBranch = bankBranch.trim()
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_business_profile_btn")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Save Business Profile & Bank Details")
                    }
                }
            }
        }
        }

        // Theme Selection
        if (selectedSettingsTab == 1) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Appearance Theme", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            ThemeMode.SYSTEM to "System",
                            ThemeMode.LIGHT to "Light Mode",
                            ThemeMode.DARK to "Dark Mode"
                        ).forEach { (mode, label) ->
                            FilterChip(
                                selected = preferences.themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }
        }

        // Security & Backup
        if (selectedSettingsTab == 2) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Security & Data Protection", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Application PIN Lock", fontWeight = FontWeight.SemiBold)
                            Text(
                                if (preferences.pinEnabled) "Enabled (PIN required at launch)" else "Disabled",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { showPinDialog = true }) {
                                Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (preferences.pinEnabled) "Change" else "Set PIN")
                            }
                            if (preferences.pinEnabled) {
                                TextButton(onClick = onDisableAppPin) {
                                    Text("Disable")
                                }
                            }
                        }
                    }

                    HorizontalDivider()

                    Button(
                        onClick = onOpenBackupRestore,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_backup_restore_btn")
                    ) {
                        Icon(Icons.Default.Backup, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Backup & Restore Database")
                    }
                }
            }
        }
        }

        // Verified Cloudflare account sync and scheduled email backup
        if (selectedSettingsTab == 3) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.CloudSync, contentDescription = null, tint = TealSecondary)
                        Text("Cloud Backup & Sync", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        if (cloudConnected) "Connected to your Alawala cloud account. Your phone keeps working offline; use Sync Now to upload the latest local records."
                        else "Connect using the same username and password you use for the Alawala cloud backup account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Connection status", fontWeight = FontWeight.SemiBold)
                        TextButton(onClick = { showAdvancedCloudSettings = !showAdvancedCloudSettings }) {
                            Text(if (showAdvancedCloudSettings) "Hide advanced" else "Advanced")
                        }
                    }
                    Button(
                        onClick = onCheckConnectivity,
                        enabled = !isCheckingSync && !isCloudBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Check Cloud Connection") }
                    if (showAdvancedCloudSettings) {
                        OutlinedTextField(
                            value = backendUrl,
                            onValueChange = { backendUrl = it },
                            label = { Text("Cloud API URL (HTTPS)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            "Changing and saving the API address disconnects the current cloud session. Only change this when instructed by support.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { onSaveBackendUrl(backendUrl) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Save API Address") }
                    }
                    if (isCheckingSync || isCloudBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    syncReport?.let { rep ->
                        Text(rep.statusMessage, style = MaterialTheme.typography.bodySmall, color = if (rep.isServerReachable == true) TealSecondary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (!cloudConnected) {
                        OutlinedTextField(
                            value = cloudUsername,
                            onValueChange = { cloudUsername = it },
                            label = { Text("Cloud username") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = cloudPassword,
                            onValueChange = { cloudPassword = it },
                            label = { Text(if (createCloudAccount) "Create password (12+ characters)" else "Cloud password") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (createCloudAccount) {
                            OutlinedTextField(
                                value = cloudConfirmPassword,
                                onValueChange = { cloudConfirmPassword = it },
                                label = { Text("Confirm password") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text("Use a username with 4-32 letters or numbers. Keep your password safe; it protects your cloud backup.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (!canRegisterCloudAccount) {
                                Text(
                                    "Online sign-up is prepared but is not enabled on the production server yet. You can use BizFlow offline now or connect an existing cloud account.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            Button(
                                onClick = {
                                    onCloudRegister(cloudUsername, cloudPassword)
                                    cloudPassword = ""
                                    cloudConfirmPassword = ""
                                },
                                enabled = canRegisterCloudAccount && !isCloudBusy && cloudUsername.matches(Regex("[A-Za-z0-9_.-]{4,32}")) && cloudPassword.length >= 12 && cloudPassword == cloudConfirmPassword,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Create BizFlow Account") }
                            TextButton(onClick = { createCloudAccount = false; cloudPassword = ""; cloudConfirmPassword = "" }) {
                                Text("I already have an account — Log in")
                            }
                        } else {
                            Button(
                                onClick = { onCloudLogin(cloudUsername, cloudPassword); cloudPassword = "" },
                                enabled = !isCloudBusy && cloudUsername.isNotBlank() && cloudPassword.isNotBlank(),
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Connect Cloud Account") }
                            TextButton(onClick = { createCloudAccount = true }) { Text("New to BizFlow? Create an account") }
                        }
                    } else {
                        Text("Connected account: " + preferences.cloudUsername, fontWeight = FontWeight.SemiBold)
                        HorizontalDivider()
                        Text("Verify account email", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "Owner Admin access is granted only after verifying one of the two approved owner email addresses.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = cloudEmail,
                            onValueChange = { cloudEmail = it },
                            label = { Text("Account email address") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(
                            onClick = { onRequestEmailVerification(cloudEmail) },
                            enabled = !isCloudBusy && cloudEmail.contains("@"),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Send Email Verification Code") }
                        OutlinedTextField(
                            value = cloudEmailCode,
                            onValueChange = { cloudEmailCode = it.filter(Char::isDigit).take(6) },
                            label = { Text("6-digit email verification code") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { onVerifyEmail(cloudEmailCode); cloudEmailCode = "" },
                            enabled = !isCloudBusy && cloudEmailCode.length == 6,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Verify Email Address") }
                        OutlinedButton(
                            onClick = onLoadAdminPanel,
                            enabled = !isCloudBusy,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Check Owner Admin Access") }
                        if (isOwnerAdmin) {
                            Button(
                                onClick = onOpenOwnerAdminDashboard,
                                enabled = !isCloudBusy,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Open Owner Admin Dashboard") }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Owner Admin", fontWeight = FontWeight.SemiBold)
                                TextButton(onClick = { showOwnerAdminControls = !showOwnerAdminControls }) {
                                    Text(if (showOwnerAdminControls) "Hide controls" else "Open controls")
                                }
                            }
                            if (showOwnerAdminControls) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            HorizontalDivider()
                            Text("BizFlow Owner Admin Control", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            adminOverview?.let { overview ->
                                Text("Accounts: ${overview.totalAccounts}  •  Pending payments: ${overview.pendingPayments}  •  Active Premium: ${overview.activePremium}")
                            }
                            Text("Pending and completed bank transfers", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            adminPayments.forEach { payment ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("LKR ${payment.amountLkr} • ${payment.billingPeriod.uppercase()}", fontWeight = FontWeight.Bold)
                                        Text("Payer: ${payment.payerName}")
                                        Text("Reference: ${payment.transferReference}")
                                        Text("Date: ${payment.paymentDate} • ${payment.status.uppercase()}", style = MaterialTheme.typography.bodySmall)
                                        if (payment.status == "pending") {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Button(onClick = { onReviewPayment(payment.id, true) }, enabled = !isCloudBusy) { Text("Approve") }
                                                OutlinedButton(onClick = { onReviewPayment(payment.id, false) }, enabled = !isCloudBusy) { Text("Reject") }
                                            }
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Admin Audit History", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                TextButton(onClick = { showAdminAuditEvents = !showAdminAuditEvents }) {
                                    Text(if (showAdminAuditEvents) "Hide history" else "Show history")
                                }
                            }
                            if (showAdminAuditEvents && adminAuditEvents.isEmpty()) {
                                Text("No admin actions recorded yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else if (showAdminAuditEvents) {
                                adminAuditEvents.take(20).forEach { event ->
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(event.action.replace('_', ' ').uppercase(), fontWeight = FontWeight.Bold)
                                            Text("By: ${event.actorUsername ?: "Owner"} • ${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(event.createdAtMillis))}", style = MaterialTheme.typography.bodySmall)
                                            event.targetUserId?.let { Text("Customer ID: $it", style = MaterialTheme.typography.bodySmall) }
                                            event.targetPaymentId?.let { Text("Payment ID: $it", style = MaterialTheme.typography.bodySmall) }
                                            event.detailsJson?.let { Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 2) }
                                        }
                                    }
                                }
                            }
                            Text("Customer accounts and Premium activation codes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            adminUsers.forEach { account ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(account.username, fontWeight = FontWeight.Bold)
                                        Text(account.email ?: "Email not added", style = MaterialTheme.typography.bodySmall)
                                        Text(if (account.emailVerified) "Email verified" else "Email not verified", style = MaterialTheme.typography.bodySmall)
                                        Text("Plan: ${account.plan.uppercase()} • ${account.status}", style = MaterialTheme.typography.bodySmall)
                                        Text("Premium Code: ${account.premiumCode ?: "Not generated"}", fontWeight = FontWeight.SemiBold)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { onSetCustomerPremium(account.id, true) },
                                                enabled = !isCloudBusy && account.status != "active"
                                            ) { Text("Activate Premium") }
                                            OutlinedButton(
                                                onClick = { onSetCustomerPremium(account.id, false) },
                                                enabled = !isCloudBusy && account.status != "free"
                                            ) { Text("Set Free") }
                                        }
                                    }
                                }
                            }

                                }
                            }
                            }
                        }
                        Button(onClick = onCloudUpload, enabled = !isCloudBusy, modifier = Modifier.fillMaxWidth()) {
                            Text("Sync Now — Upload Phone Data")
                        }
                        OutlinedButton(onClick = onCloudRestore, enabled = !isCloudBusy, modifier = Modifier.fillMaxWidth()) {
                            Text("Download Cloud Data & Review Restore")
                        }
                        OutlinedButton(onClick = onCloudEmailBackup, enabled = !isCloudBusy, modifier = Modifier.fillMaxWidth()) {
                            Text("Email Saved Cloud Copy")
                        }
                        TextButton(onClick = onCloudLogout, enabled = !isCloudBusy) { Text("Disconnect Cloud Account") }
                        if (preferences.backendBaseUrl.contains("bizflow-erp", ignoreCase = true)) {
                            TextButton(
                                onClick = { showDeleteCloudAccountDialog = true },
                                enabled = !isCloudBusy
                            ) { Text("Delete BizFlow Cloud Account & Data") }
                        }
                    }
                    Text(
                        "Daily email backups are scheduled on the cloud server. Press Sync Now before emailing to include this phone's latest data. Downloading cloud data never overwrites this phone until you confirm Restore.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        }

        // App update checker (release APKs are published by the GitHub Actions workflow)
        if (selectedSettingsTab == 1) {
        item {
            var updateMessage by remember { mutableStateOf("Check for the newest BizFlow ERP version.") }
            var checkingUpdate by remember { mutableStateOf(false) }
            var downloadStarted by remember { mutableStateOf(false) }
            val updateScope = rememberCoroutineScope()
            val context = LocalContext.current
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("App Updates", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(updateMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (checkingUpdate) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            checkingUpdate = true
                            downloadStarted = false
                            updateScope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val connection = URL("https://api.github.com/repos/gayan86000-ship-it/Aluminium-app/releases/latest").openConnection()
                                        connection.connectTimeout = 12000
                                        connection.readTimeout = 12000
                                        connection.setRequestProperty("Accept", "application/vnd.github+json")
                                        val json = JSONObject(connection.getInputStream().bufferedReader().use { it.readText() })
                                        val tag = json.optString("tag_name")
                                        val latest = tag.removePrefix("app-v").toLongOrNull()
                                            ?: error("Release version information is invalid.")
                                        val current = if (Build.VERSION.SDK_INT >= 28) {
                                            context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode
                                        } else {
                                            @Suppress("DEPRECATION")
                                            context.packageManager.getPackageInfo(context.packageName, 0).versionCode.toLong()
                                        }
                                        val apk = json.optJSONArray("assets")?.let { assets ->
                                            (0 until assets.length()).map { assets.getJSONObject(it) }
                                                .firstOrNull { it.optString("name") == "Alawala-Aluminium.apk" }
                                                ?.optString("browser_download_url")
                                        }.orEmpty()
                                        Triple(latest, current, apk)
                                    }
                                }
                                checkingUpdate = false
                                result.onSuccess { (latest, current, apk) ->
                                    if (latest > current && apk.isNotBlank()) {
                                        updateMessage = "Version $latest found. Downloading automatically..."
                                        runCatching {
                                            val request = DownloadManager.Request(Uri.parse(apk))
                                                .setTitle("BizFlow ERP update")
                                                .setDescription("Downloading version $latest")
                                                .setMimeType("application/vnd.android.package-archive")
                                                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                                .setAllowedOverMetered(true)
                                                .setAllowedOverRoaming(false)
                                                .setDestinationInExternalFilesDir(
                                                    context,
                                                    Environment.DIRECTORY_DOWNLOADS,
                                                    "Alawala-Aluminium-update.apk"
                                                )
                                            val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                                            manager to manager.enqueue(request)
                                        }.onSuccess { (manager, downloadId) ->
                                            downloadStarted = true
                                            updateMessage = "Downloading version $latest. The installer will open when the download finishes."
                                            updateScope.launch {
                                                var finished = false
                                                while (!finished) {
                                                    kotlinx.coroutines.delay(1000)
                                                    val cursor = manager.query(DownloadManager.Query().setFilterById(downloadId))
                                                    cursor?.use {
                                                        if (it.moveToFirst()) {
                                                            when (it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))) {
                                                                DownloadManager.STATUS_SUCCESSFUL -> {
                                                                    finished = true
                                                                    val apkUri = manager.getUriForDownloadedFile(downloadId)
                                                                    if (apkUri != null) {
                                                                        updateMessage = "Download complete. Opening Android installer..."
                                                                        runCatching {
                                                                            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                                                                                setDataAndType(apkUri, "application/vnd.android.package-archive")
                                                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                                            }
                                                                            context.startActivity(installIntent)
                                                                        }.onFailure {
                                                                            updateMessage = "Download complete. Tap the Alawala Aluminium download notification to install."
                                                                        }
                                                                    } else {
                                                                        updateMessage = "Download finished, but the APK could not be opened. Tap its download notification."
                                                                    }
                                                                }
                                                                DownloadManager.STATUS_FAILED -> {
                                                                    finished = true
                                                                    val reason = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                                                                    updateMessage = "Download failed (code $reason). Please check your connection and try again."
                                                                }
                                                            }
                                                        } else {
                                                            finished = true
                                                            updateMessage = "Download status unavailable. Check the download notification."
                                                        }
                                                    } ?: run {
                                                        finished = true
                                                        updateMessage = "Could not check download status. Tap the download notification when ready."
                                                    }
                                                }
                                            }
                                        }.onFailure {
                                            updateMessage = "Could not start the update download. Please try again."
                                        }
                                    } else {
                                        updateMessage = "Your app is up to date (version $current)."
                                    }
                                }.onFailure {
                                    updateMessage = "Could not check for updates. Please check your internet connection and try again."
                                }
                            }
                        },
                        enabled = !checkingUpdate,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (checkingUpdate) "Checking..." else "Check for Updates")
                    }
                    Text(
                        "Your invoices and customer records stay on the phone during updates. The APK downloads automatically; Android will ask you to approve installation. If prompted, allow installs from this app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        }

        // Legal documents required for app-store transparency
        if (selectedSettingsTab == 1) {
        item { LegalDocumentsSection(preferences.appLanguage) }
        }

        // About Application
        if (selectedSettingsTab == 1) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("About Application", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text("BizFlow ERP • Business Management", fontWeight = FontWeight.SemiBold)
                    Text(
                        "Offline-first native Android solution for invoices, quotations, PDF & WhatsApp JPG sharing, customer directories, employee attendance, monetary OT, advances, monthly payroll, expenses, and verified backups.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text("Reg No: ${profile.registrationNumber} • Support: ${profile.email}", style = MaterialTheme.typography.bodySmall)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
        }
    }

    if (showPinDialog) {
        SetPinDialog(
            onDismiss = { showPinDialog = false },
            onConfirm = { newPin ->
                onSetAppPin(newPin)
                showPinDialog = false
            }
        )
    }
    }
}

@Composable
private fun SetPinDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Set Application PIN", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) pin = it },
                    label = { Text("New PIN (4-8 digits)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) confirmPin = it },
                    label = { Text("Confirm PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                errorMsg?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                when {
                    pin.length < 4 -> errorMsg = "PIN must be at least 4 digits."
                    pin != confirmPin -> errorMsg = "PINs do not match."
                    else -> onConfirm(pin)
                }
            }) {
                Text("Save PIN")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupRestoreScreen(
    lastBackupMillis: Long,
    pendingRestore: Pair<String, BackupVerificationResult>?,
    onExportBackupToUri: (Uri) -> Unit,
    onPrepareShareBackup: ((File, String) -> Unit) -> Unit,
    onVerifyRestoreUri: (Uri) -> Unit,
    onConfirmRestore: () -> Unit,
    onCancelRestore: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            onExportBackupToUri(uri)
        }
    }

    val openRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onVerifyRestoreUri(uri)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.primary,
                    navigationIconContentColor = MaterialTheme.colorScheme.primary,
                    actionIconContentColor = MaterialTheme.colorScheme.primary
                ),
                title = { Text("Backup & Restore") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Manual Database Backup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Export invoices, quotations, customers, employees, payroll, finance, stock, projects, suppliers, purchases, material movements, reminders, and business settings into a verified JSON backup file.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (lastBackupMillis > 0L) {
                            Text(
                                "Last Backup: ${Formatters.formatDate(lastBackupMillis)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = TealSecondary
                            )
                        }
                        Button(
                            onClick = {
                                val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                createBackupLauncher.launch("Alawala_Aluminium_Backup_$stamp.json")
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("export_backup_file_btn")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Export Backup File to Device")
                        }
                        OutlinedButton(
                            onClick = {
                                onPrepareShareBackup { file, bizName ->
                                    ShareHelper.shareBackupJson(context, file, bizName)
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("share_backup_gmail_btn")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Share Backup (Gmail / Drive)")
                        }
                    }
                }
            }

            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Restore From Backup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Select an Alawala Aluminium JSON backup file. The app verifies format integrity and shows record counts before asking for confirmation.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { openRestoreLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("restore_backup_btn")
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Select Backup File to Verify & Restore")
                        }
                    }
                }
            }
        }
    }

    pendingRestore?.let { (_, result) ->
        AlertDialog(
            onDismissRequest = onCancelRestore,
            title = { Text("Confirm Database Restore", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Backup verified for: ${result.businessName}")
                    if (result.exportedAtMillis > 0L) {
                        Text("Exported on: ${Formatters.formatDate(result.exportedAtMillis)}")
                    }
                    HorizontalDivider()
                    Text("• Customers: ${result.customerCount}")
                    Text("• Invoices: ${result.invoiceCount}")
                    Text("• Quotations: ${result.quotationCount}")
                    Text("• Employees: ${result.employeeCount}")
                    Text("• Attendance Records: ${result.attendanceCount}")
                    Text("• Finance Transactions: ${result.financeCount}")
                    if (result.inventoryCount + result.projectCount + result.supplierCount + result.reminderCount > 0) {
                        Text("• Stock Items: ${result.inventoryCount}")
                        Text("• Projects: ${result.projectCount}")
                        Text("• Suppliers: ${result.supplierCount}")
                        Text("• Reminders: ${result.reminderCount}")
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Restoring will replace your current local database records with this backup. Do you want to proceed?",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            confirmButton = {
                Button(onClick = onConfirmRestore) {
                    Text("Restore Now")
                }
            },
            dismissButton = {
                TextButton(onClick = onCancelRestore) {
                    Text("Cancel")
                }
            }
        )
    }
}
