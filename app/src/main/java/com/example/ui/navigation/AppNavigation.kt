package com.example.ui.navigation

import com.example.BuildConfig
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.ui.components.QuickAdvanceDialog
import com.example.ui.screens.BackupRestoreScreen
import com.example.ui.screens.AssetRegisterScreen
import com.example.ui.screens.BusinessOperationsScreen
import com.example.ui.screens.AccountsMenuScreen
import com.example.ui.screens.BankLedgerScreen
import com.example.ui.screens.FinancialPositionCategoryScreen
import com.example.ui.screens.CustomerDetailScreen
import com.example.ui.screens.CustomersScreen
import com.example.ui.screens.DailyAttendanceScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DocumentsHistoryScreen
import com.example.ui.screens.DocumentQrVerificationScreen
import com.example.ui.screens.EmployeeDetailScreen
import com.example.ui.screens.FinanceScreen
import com.example.ui.screens.FinancialStatementsScreen
import com.example.ui.screens.InvoiceEditorScreen
import com.example.ui.screens.InvoicePreviewScreen
import com.example.ui.screens.MonthlyPayrollReportScreen
import com.example.ui.screens.PayrollHubScreen
import com.example.ui.screens.PremiumAccessRequiredScreen
import com.example.ui.screens.QuotationEditorScreen
import com.example.ui.screens.QuotationPreviewScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.Text
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.OwnerAdminDashboardScreen
import com.example.ui.localization.localizedUiText
import com.example.ui.viewmodel.DocumentsViewModel
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.PeopleFinanceViewModel
import com.example.data.subscription.SubscriptionEntitlements

object Routes {
    const val DASHBOARD = "dashboard"
    const val DOCUMENTS = "documents"
    const val CUSTOMERS = "customers"
    const val PAYROLL = "payroll"
    const val FINANCE = "finance"
    const val BUSINESS_OPERATIONS = "business_operations"
    const val ASSET_REGISTER = "asset_register"
    const val ACCOUNTS_MENU = "accounts_menu"
    const val BANK_LEDGER = "bank_ledger"
    const val ACCOUNT_CATEGORY = "account_category/{category}"
    fun accountCategory(category: String) = "account_category/$category"
    const val SETTINGS = "settings"
    const val OWNER_ADMIN = "owner_admin"

    const val INVOICE_EDITOR = "invoice_editor?invoiceId={invoiceId}&duplicateFromId={duplicateFromId}&fromQuoteId={fromQuoteId}&customerId={customerId}"
    const val QUOTATION_EDITOR = "quotation_editor?quoteId={quoteId}&duplicateFromId={duplicateFromId}&customerId={customerId}"
    const val INVOICE_PREVIEW = "invoice_preview/{invoiceId}"
    const val QUOTATION_PREVIEW = "quotation_preview/{quoteId}"
    const val CUSTOMER_DETAIL = "customer_detail/{customerId}"
    const val EMPLOYEE_DETAIL = "employee_detail/{employeeId}"
    const val DAILY_ATTENDANCE = "daily_attendance?attendanceId={attendanceId}"
    const val MONTHLY_PAYROLL = "monthly_payroll"
    const val REPORTS = "reports"
    const val FINANCIAL_STATEMENTS = "financial_statements"
    const val BACKUP_RESTORE = "backup_restore"
    const val DOCUMENT_QR_VERIFY = "document_qr_verify"

    fun invoiceEditor(
        invoiceId: Long? = null,
        duplicateFromId: Long? = null,
        fromQuoteId: Long? = null,
        customerId: Long? = null
    ): String =
        "invoice_editor?invoiceId=${invoiceId ?: -1L}&duplicateFromId=${duplicateFromId ?: -1L}&fromQuoteId=${fromQuoteId ?: -1L}&customerId=${customerId ?: -1L}"

    fun quotationEditor(
        quoteId: Long? = null,
        duplicateFromId: Long? = null,
        customerId: Long? = null
    ): String =
        "quotation_editor?quoteId=${quoteId ?: -1L}&duplicateFromId=${duplicateFromId ?: -1L}&customerId=${customerId ?: -1L}"

    fun invoicePreview(id: Long) = "invoice_preview/$id"
    fun quotationPreview(id: Long) = "quotation_preview/$id"
    fun customerDetail(id: Long) = "customer_detail/$id"
    fun employeeDetail(id: Long) = "employee_detail/$id"
    fun dailyAttendance(attendanceId: Long? = null) = "daily_attendance?attendanceId=${attendanceId ?: -1L}"
}

private data class BottomNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private fun tabIconTint(route: String): Color = when (route) {
    Routes.DASHBOARD -> Color(0xFF0A6ED1)
    Routes.DOCUMENTS -> Color(0xFF0F828F)
    Routes.CUSTOMERS -> Color(0xFF6D5BD0)
    Routes.FINANCE, Routes.ACCOUNTS_MENU, Routes.BANK_LEDGER -> Color(0xFF15803D)
    Routes.REPORTS, Routes.FINANCIAL_STATEMENTS -> Color(0xFFB87900)
    Routes.PAYROLL -> Color(0xFF2563EB)
    Routes.ASSET_REGISTER, Routes.BUSINESS_OPERATIONS -> Color(0xFF0F828F)
    Routes.SETTINGS, Routes.BACKUP_RESTORE -> Color(0xFF64748B)
    else -> Color(0xFF0A6ED1)
}

// Keep the primary workspace focused on the agreed core modules. Legacy feature routes remain
// registered below so existing data and deep links are not deleted by this navigation cleanup.
private val mainTabs = listOf(
    BottomNavTab(Routes.DASHBOARD, "Dashboard", Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_dashboard"),
    BottomNavTab(Routes.DOCUMENTS, "Invoices & Quotations", Icons.Filled.Description, Icons.Outlined.Description, "nav_documents"),
    BottomNavTab(Routes.CUSTOMERS, "Customers & Suppliers", Icons.Filled.People, Icons.Outlined.People, "nav_customers"),
    BottomNavTab(Routes.FINANCE, "Finance & Expenses", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_finance"),
    BottomNavTab(Routes.SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
)


private val mobileMoreTabs = listOf(
    BottomNavTab(Routes.REPORTS, "Reports", Icons.Filled.Description, Icons.Outlined.Description, "nav_reports"),
    BottomNavTab(Routes.DOCUMENT_QR_VERIFY, "Verify Document QR", Icons.Filled.Description, Icons.Outlined.Description, "nav_document_qr_verify"),
    BottomNavTab(Routes.BACKUP_RESTORE, "Reports & Backups", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_backup_restore"),
    BottomNavTab(Routes.PAYROLL, "Payroll & Attendance", Icons.Filled.Badge, Icons.Outlined.Badge, "nav_payroll"),
    BottomNavTab(Routes.ASSET_REGISTER, "Assets", Icons.Filled.Work, Icons.Outlined.Work, "nav_assets"),
    BottomNavTab(Routes.BUSINESS_OPERATIONS, "Business Operations", Icons.Filled.Work, Icons.Outlined.Work, "nav_business_operations"),
    BottomNavTab(Routes.ACCOUNTS_MENU, "Accounts", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_accounts"),
    BottomNavTab(Routes.FINANCIAL_STATEMENTS, "Financial Statements", Icons.Filled.Description, Icons.Outlined.Description, "nav_financial_statements"),
    BottomNavTab(Routes.SETTINGS, "Settings & Admin", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNavigation(
    mainViewModel: MainViewModel,
    documentsViewModel: DocumentsViewModel,
    peopleFinanceViewModel: PeopleFinanceViewModel
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val profile by mainViewModel.businessProfile.collectAsStateWithLifecycle()
    val businesses by mainViewModel.businesses.collectAsStateWithLifecycle()
    val preferences by mainViewModel.preferences.collectAsStateWithLifecycle()
    val dashboardState by mainViewModel.dashboardState.collectAsStateWithLifecycle()
    val syncReport by mainViewModel.syncReport.collectAsStateWithLifecycle()
    val isCheckingSync by mainViewModel.isCheckingSync.collectAsStateWithLifecycle()
    val cloudConnected by mainViewModel.cloudConnected.collectAsStateWithLifecycle()
    val isCloudBusy by mainViewModel.isCloudBusy.collectAsStateWithLifecycle()
    val isOwnerAdmin by mainViewModel.isOwnerAdmin.collectAsStateWithLifecycle()
    val adminOverview by mainViewModel.adminOverview.collectAsStateWithLifecycle()
    val adminUsers by mainViewModel.adminUsers.collectAsStateWithLifecycle()
    val adminBusinesses by mainViewModel.adminBusinesses.collectAsStateWithLifecycle()
    val adminPayments by mainViewModel.adminPayments.collectAsStateWithLifecycle()
    val adminAuditEvents by mainViewModel.adminAuditEvents.collectAsStateWithLifecycle()
    val customerPaymentRequests by mainViewModel.customerPaymentRequests.collectAsStateWithLifecycle()
    val subscriptionSnapshot by mainViewModel.subscriptionSnapshot.collectAsStateWithLifecycle()
    val isSubscriptionBusy by mainViewModel.isSubscriptionBusy.collectAsStateWithLifecycle()
    val premiumFeaturesEnabled = SubscriptionEntitlements.premiumFeaturesEnabledForClient(preferences.backendBaseUrl, subscriptionSnapshot)
    val pendingRestore by mainViewModel.pendingRestoreJson.collectAsStateWithLifecycle()

    val mainMsg by mainViewModel.statusMessage.collectAsStateWithLifecycle()
    val docsMsg by documentsViewModel.message.collectAsStateWithLifecycle()
    val qrVerificationResult by documentsViewModel.verificationResult.collectAsStateWithLifecycle()
    val isVerifyingQr by documentsViewModel.isVerifyingQr.collectAsStateWithLifecycle()
    val peopleMsg by peopleFinanceViewModel.message.collectAsStateWithLifecycle()

    LaunchedEffect(mainMsg) {
        mainMsg?.let {
            snackbarHostState.showSnackbar(it)
            mainViewModel.clearStatusMessage()
        }
    }
    LaunchedEffect(docsMsg) {
        docsMsg?.let {
            snackbarHostState.showSnackbar(it)
            documentsViewModel.clearMessage()
        }
    }
    LaunchedEffect(peopleMsg) {
        peopleMsg?.let {
            snackbarHostState.showSnackbar(it)
            peopleFinanceViewModel.clearMessage()
        }
    }

    var openAddCustomerDialog by remember { mutableStateOf(false) }
    var openAddEmployeeDialog by remember { mutableStateOf(false) }
    var showQuickAdvanceDialog by remember { mutableStateOf(false) }
    var showMobileMenu by remember { mutableStateOf(false) }

    val allCustomers by peopleFinanceViewModel.allCustomers.collectAsStateWithLifecycle()
    val allEmployees by peopleFinanceViewModel.allEmployees.collectAsStateWithLifecycle()
    val allAttendance by peopleFinanceViewModel.allAttendance.collectAsStateWithLifecycle()
    val allFinance by peopleFinanceViewModel.allFinanceTransactions.collectAsStateWithLifecycle()
    val allFinancialPositionItems by peopleFinanceViewModel.allFinancialPositionItems.collectAsStateWithLifecycle()
    val allBankAccounts by peopleFinanceViewModel.allBankAccounts.collectAsStateWithLifecycle()
    val allBankTransactions by peopleFinanceViewModel.allBankTransactions.collectAsStateWithLifecycle()
    val allBankStatementLines by peopleFinanceViewModel.allBankStatementLines.collectAsStateWithLifecycle()
    val allBankReconciliations by peopleFinanceViewModel.allBankReconciliations.collectAsStateWithLifecycle()

    val allInventoryItems by peopleFinanceViewModel.allInventoryItems.collectAsStateWithLifecycle()
    val allInventoryMovements by peopleFinanceViewModel.allInventoryMovements.collectAsStateWithLifecycle()
    val allPurchaseOrders by peopleFinanceViewModel.allPurchaseOrders.collectAsStateWithLifecycle()
    val allPurchaseOrderItems by peopleFinanceViewModel.allPurchaseOrderItems.collectAsStateWithLifecycle()
    val allGoodsReceipts by peopleFinanceViewModel.allGoodsReceipts.collectAsStateWithLifecycle()
    val allGoodsReceiptItems by peopleFinanceViewModel.allGoodsReceiptItems.collectAsStateWithLifecycle()
    val allSupplierReturns by peopleFinanceViewModel.allSupplierReturns.collectAsStateWithLifecycle()
    val allSupplierReturnItems by peopleFinanceViewModel.allSupplierReturnItems.collectAsStateWithLifecycle()
    val allSuppliers by peopleFinanceViewModel.allSuppliers.collectAsStateWithLifecycle()
    val allProjects by peopleFinanceViewModel.allProjects.collectAsStateWithLifecycle()
    val allProjectCosts by peopleFinanceViewModel.allProjectCosts.collectAsStateWithLifecycle()
    val allPurchases by peopleFinanceViewModel.allPurchases.collectAsStateWithLifecycle()
    val allBusinessReminders by peopleFinanceViewModel.allBusinessReminders.collectAsStateWithLifecycle()
    val allAssets by peopleFinanceViewModel.allAssets.collectAsStateWithLifecycle()
    val allInvoices by documentsViewModel.allInvoices.collectAsStateWithLifecycle()
    val allQuotations by documentsViewModel.allQuotations.collectAsStateWithLifecycle()

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isWorkspaceRoute = (mainTabs + mobileMoreTabs).any { tab ->
        currentDestination?.hierarchy?.any { it.route == tab.route } == true
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useDesktopNavigation = maxWidth >= 1024.dp
        val useNavigationRail = maxWidth >= 600.dp && !useDesktopNavigation

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                if (isWorkspaceRoute && !useNavigationRail && !useDesktopNavigation) {
                    Column {
                        TopAppBar(
                            title = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (BuildConfig.BIZFLOW_EDITION) {
                                        Image(
                                            painter = painterResource(id = R.drawable.bizflow_logo),
                                            contentDescription = "BizFlow ERP logo",
                                            modifier = Modifier.width(34.dp).height(34.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Work,
                                            contentDescription = "Alawala Aluminium",
                                            modifier = Modifier.width(34.dp).height(34.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Text(
                                        text = if (BuildConfig.BIZFLOW_EDITION) "BizFlow ERP" else "Alawala Aluminium",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(start = 10.dp)
                                    )
                                }
                            },
                            navigationIcon = {
                                IconButton(onClick = { showMobileMenu = true }) {
                                    Icon(Icons.Filled.Menu, contentDescription = "Open workspace modules")
                                }
                            }
                        )
                        if (showMobileMenu) {
                            ModalBottomSheet(onDismissRequest = { showMobileMenu = false }) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = localizedUiText("WORKSPACE MODULES"),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 12.dp, bottom = 8.dp)
                                    )
                                    (mainTabs + mobileMoreTabs.filter { it.route != Routes.SETTINGS }).forEach { tab ->
                                        val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                                        NavigationDrawerItem(
                                            selected = selected,
                                            onClick = {
                                                showMobileMenu = false
                                                navigateToTab(tab.route)
                                            },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = localizedUiText(tab.label),
                                                    tint = tabIconTint(tab.route)
                                                )
                                            },
                                            label = { Text(localizedUiText(tab.label), maxLines = 1) },
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp).testTag(tab.tag)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWorkspaceRoute && useDesktopNavigation) {
                    Column(
                        modifier = Modifier
                            .width(248.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 12.dp, vertical = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (BuildConfig.BIZFLOW_EDITION) {
                                Image(
                                    painter = painterResource(id = R.drawable.bizflow_logo),
                                    contentDescription = "BizFlow ERP logo",
                                    modifier = Modifier.width(44.dp).height(44.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Work,
                                    contentDescription = "Alawala Aluminium",
                                    modifier = Modifier.width(44.dp).height(44.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Column(modifier = Modifier.padding(start = 10.dp)) {
                                Text(
                                    text = if (BuildConfig.BIZFLOW_EDITION) "BizFlow ERP" else "Alawala Aluminium",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = localizedUiText("BUSINESS MANAGEMENT"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp))
                        val workspaceMenuTabs = mainTabs + mobileMoreTabs.filter { it.route != Routes.SETTINGS }
                        val menuSections = listOf(
                            "OVERVIEW" to listOf(Routes.DASHBOARD),
                            "SALES & CUSTOMERS" to listOf(Routes.DOCUMENTS, Routes.CUSTOMERS),
                            "FINANCE" to listOf(Routes.FINANCE, Routes.ACCOUNTS_MENU),
                            "PEOPLE & OPERATIONS" to listOf(Routes.PAYROLL, Routes.BUSINESS_OPERATIONS),
                            "ASSETS" to listOf(Routes.ASSET_REGISTER),
                            "INSIGHTS & BACKUPS" to listOf(Routes.REPORTS, Routes.FINANCIAL_STATEMENTS, Routes.BACKUP_RESTORE),
                            "ADMINISTRATION" to listOf(Routes.SETTINGS)
                        )
                        menuSections.forEach { (sectionTitle, sectionRoutes) ->
                            Text(
                                text = localizedUiText(sectionTitle),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 14.dp, top = 14.dp, bottom = 6.dp)
                            )
                            workspaceMenuTabs.filter { it.route in sectionRoutes }.forEach { tab ->
                                val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                                NavigationDrawerItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                            tint = tabIconTint(tab.route)
                                        )
                                    },
                                    label = { Text(tab.label, maxLines = 1) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp)
                                        .testTag(tab.tag)
                                )
                            }
                        }
                        androidx.compose.foundation.layout.Spacer(modifier = Modifier.weight(1f))
                        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                        Text(
                            text = profile.businessName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                } else if (isWorkspaceRoute && useNavigationRail) {
                    NavigationRail {
                        (mainTabs + mobileMoreTabs.filter { it.route != Routes.SETTINGS }).forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                        tint = tabIconTint(tab.route)
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                ) {
                    // Keep the correct app identity visible in the shared navigation shell.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = if (useDesktopNavigation) 24.dp else 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (BuildConfig.BIZFLOW_EDITION) {
                            Image(
                                painter = painterResource(id = R.drawable.bizflow_logo),
                                contentDescription = "BizFlow logo",
                                modifier = Modifier.width(34.dp).height(34.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Work,
                                contentDescription = "Alawala Aluminium",
                                modifier = Modifier.width(34.dp).height(34.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = if (BuildConfig.BIZFLOW_EDITION) "BizFlow ERP" else "Alawala Aluminium",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                            modifier = Modifier.padding(start = 9.dp)
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        if (useNavigationRail || useDesktopNavigation) {
                            Text(
                                text = profile.businessName,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                        contentAlignment = Alignment.TopCenter
                    ) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.DASHBOARD,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable(Routes.DASHBOARD) {
                            DashboardScreen(
                                profile = profile,
                                state = dashboardState,
                                onCreateInvoice = { navController.navigate(Routes.invoiceEditor()) },
                                onCreateQuotation = { navController.navigate(Routes.quotationEditor()) },
                                onAddCustomer = {
                                    openAddCustomerDialog = true
                                    navigateToTab(Routes.CUSTOMERS)
                                },
                                onAddEmployee = {
                                    if (premiumFeaturesEnabled) {
                                        openAddEmployeeDialog = true
                                        navigateToTab(Routes.PAYROLL)
                                    } else {
                                        navController.navigate(Routes.SETTINGS)
                                    }
                                },
                                onDailyAttendance = { navController.navigate(Routes.dailyAttendance()) },
                                onRecordAdvance = { if (premiumFeaturesEnabled) showQuickAdvanceDialog = true else navController.navigate(Routes.SETTINGS) },
                                onViewReports = { navController.navigate(Routes.REPORTS) },
                                onOpenDocuments = { navigateToTab(Routes.DOCUMENTS) },
                                onOpenInvoice = { id -> navController.navigate(Routes.invoicePreview(id)) },
                                onOpenQuotation = { id -> navController.navigate(Routes.quotationPreview(id)) },
                                onOpenPayroll = { navigateToTab(Routes.PAYROLL) }
                            )
                        }

                        composable(Routes.DOCUMENTS) {
                            val filteredInvoices by documentsViewModel.filteredInvoices.collectAsStateWithLifecycle()
                            val filteredQuotations by documentsViewModel.filteredQuotations.collectAsStateWithLifecycle()
                            val filter by documentsViewModel.filter.collectAsStateWithLifecycle()
                            DocumentsHistoryScreen(
                                invoices = filteredInvoices,
                                quotations = filteredQuotations,
                                filter = filter,
                                currencyCode = profile.currencyCode,
                                onQueryChange = documentsViewModel::updateQuery,
                                onTypeChange = documentsViewModel::updateTypeFilter,
                                onDateRangeChange = documentsViewModel::updateDateRange,
                                onClearDateRange = documentsViewModel::clearDateRange,
                                onCreateInvoice = { navController.navigate(Routes.invoiceEditor()) },
                                onCreateQuotation = { navController.navigate(Routes.quotationEditor()) },
                                onPreviewInvoice = { id -> navController.navigate(Routes.invoicePreview(id)) },
                                onEditInvoice = { id -> navController.navigate(Routes.invoiceEditor(invoiceId = id)) },
                                onDuplicateInvoice = { id -> navController.navigate(Routes.invoiceEditor(duplicateFromId = id)) },
                                onPreviewQuotation = { id -> navController.navigate(Routes.quotationPreview(id)) },
                                onEditQuotation = { id -> navController.navigate(Routes.quotationEditor(quoteId = id)) },
                                onDuplicateQuotation = { id -> navController.navigate(Routes.quotationEditor(duplicateFromId = id)) }
                            )
                        }

                        composable(Routes.CUSTOMERS) {
                            CustomersScreen(
                                customers = allCustomers,
                                openAddImmediately = openAddCustomerDialog,
                                onConsumeOpenAdd = { openAddCustomerDialog = false },
                                onSaveCustomer = { peopleFinanceViewModel.saveCustomer(it) },
                                onDeleteCustomer = { peopleFinanceViewModel.deleteCustomer(it) },
                                onOpenCustomerDetail = { id -> navController.navigate(Routes.customerDetail(id)) }
                            )
                        }

                        composable(Routes.PAYROLL) {
                            PayrollHubScreen(
                                employees = allEmployees,
                                recentAttendance = allAttendance,
                                currencyCode = profile.currencyCode,
                                openAddEmployeeImmediately = openAddEmployeeDialog,
                                onConsumeOpenAddEmployee = { openAddEmployeeDialog = false },
                                onSaveEmployee = { peopleFinanceViewModel.saveEmployee(it) },
                                onOpenEmployeeDetail = { id -> navController.navigate(Routes.employeeDetail(id)) },
                                onOpenDailyAttendance = { attId -> navController.navigate(Routes.dailyAttendance(attId)) },
                                onOpenMonthlyReport = { navController.navigate(Routes.MONTHLY_PAYROLL) },
                                onOpenQuickAdvance = { if (premiumFeaturesEnabled) showQuickAdvanceDialog = true else navController.navigate(Routes.SETTINGS) },
                                readOnly = !premiumFeaturesEnabled
                            )
                        }


                        composable(Routes.BUSINESS_OPERATIONS) {
                            BusinessOperationsScreen(
                                inventory = allInventoryItems,
                                projects = allProjects,
                                suppliers = allSuppliers,
                                purchases = allPurchases,
                                inventoryMovements = allInventoryMovements,
                                purchaseOrders = allPurchaseOrders,
                                purchaseOrderItems = allPurchaseOrderItems,
                                goodsReceipts = allGoodsReceipts,
                                goodsReceiptItems = allGoodsReceiptItems,
                                supplierReturns = allSupplierReturns,
                                supplierReturnItems = allSupplierReturnItems,
                                costs = allProjectCosts,
                                reminders = allBusinessReminders,
                                currencyCode = profile.currencyCode,
                                onSaveInventory = peopleFinanceViewModel::saveInventoryItem,
                                onDeleteInventory = peopleFinanceViewModel::deleteInventoryItem,
                                onRecordMovement = peopleFinanceViewModel::recordInventoryMovement,
                                onSaveProject = peopleFinanceViewModel::saveProject,
                                onDeleteProject = peopleFinanceViewModel::deleteProject,
                                onSaveSupplier = peopleFinanceViewModel::saveSupplier,
                                onDeleteSupplier = peopleFinanceViewModel::deleteSupplier,
                                onSavePurchase = peopleFinanceViewModel::savePurchase,
                                onSavePurchaseOrder = peopleFinanceViewModel::savePurchaseOrder,
                                onTransitionPurchaseOrder = peopleFinanceViewModel::transitionPurchaseOrder,
                                onGeneratePurchaseOrderPdf = documentsViewModel::generatePurchaseOrderPdf,
                                onGeneratePurchaseOrderJpg = documentsViewModel::generatePurchaseOrderJpg,
                                onPostGoodsReceipt = peopleFinanceViewModel::postGoodsReceipt,
                                onPostSupplierReturn = peopleFinanceViewModel::postSupplierReturn,
                                onRecordSupplierPayment = peopleFinanceViewModel::recordSupplierPayment,
                                onSaveCost = peopleFinanceViewModel::saveProjectCost,
                                onDeleteCost = peopleFinanceViewModel::deleteProjectCost,
                                onSaveReminder = peopleFinanceViewModel::saveBusinessReminder,
                                onDeleteReminder = peopleFinanceViewModel::deleteBusinessReminder,
                                onOpenAssets = { navController.navigate(Routes.ASSET_REGISTER) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(Routes.ASSET_REGISTER) {
                            AssetRegisterScreen(
                                assets = allAssets,
                                currencyCode = profile.currencyCode,
                                onSave = peopleFinanceViewModel::saveAsset,
                                onDelete = peopleFinanceViewModel::deleteAsset,
                                readOnly = !premiumFeaturesEnabled,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(Routes.FINANCE) {
                            FinanceScreen(
                                transactions = allFinance,
                                currencyCode = profile.currencyCode,
                                onSaveTransaction = { peopleFinanceViewModel.saveFinanceTransaction(it) },
                                onDeleteTransaction = { peopleFinanceViewModel.deleteFinanceTransaction(it) },
                                onOpenReports = { navController.navigate(Routes.REPORTS) },
                                onOpenAccounts = { navController.navigate(Routes.ACCOUNTS_MENU) }
                            )
                        }

                        composable(Routes.ACCOUNTS_MENU) {
                            AccountsMenuScreen(
                                onOpenCategory = { category -> navController.navigate(Routes.accountCategory(category)) },
                                onOpenBankLedger = { navController.navigate(Routes.BANK_LEDGER) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(Routes.BANK_LEDGER) {
                            BankLedgerScreen(
                                accounts = allBankAccounts,
                                transactions = allBankTransactions,
                                statementLines = allBankStatementLines,
                                reconciliations = allBankReconciliations,
                                onSaveAccount = { peopleFinanceViewModel.saveBankAccount(it) },
                                onRecordTransaction = { peopleFinanceViewModel.recordBankTransaction(it) },
                                onAddStatementLine = { id, line -> peopleFinanceViewModel.importBankStatementLines(id, listOf(line)) },
                                onImportStatementLines = { id, lines -> peopleFinanceViewModel.importBankStatementLines(id, lines) },
                                onMatchStatementLine = { lineId, transactionId -> peopleFinanceViewModel.matchBankStatementLine(lineId, transactionId) },
                                onUnmatchStatementLine = { lineId -> peopleFinanceViewModel.unmatchBankStatementLine(lineId) },
                                onReconcile = { id, endMillis, balance -> peopleFinanceViewModel.reconcileBankAccount(id, endMillis, balance) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(
                            route = Routes.ACCOUNT_CATEGORY,
                            arguments = listOf(navArgument("category") { type = NavType.StringType })
                        ) { entry ->
                            val category = entry.arguments?.getString("category").orEmpty()
                            FinancialPositionCategoryScreen(
                                category = category,
                                items = allFinancialPositionItems,
                                currencyCode = profile.currencyCode,
                                onSave = peopleFinanceViewModel::saveFinancialPositionItem,
                                onDelete = peopleFinanceViewModel::deleteFinancialPositionItem,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        if (BuildConfig.BIZFLOW_EDITION) {
                            composable(Routes.OWNER_ADMIN) {
                                OwnerAdminDashboardScreen(
                                    isOwnerAdmin = isOwnerAdmin,
                                    isBusy = isCloudBusy,
                                    overview = adminOverview,
                                    users = adminUsers,
                                    businesses = adminBusinesses,
                                    payments = adminPayments,
                                    auditEvents = adminAuditEvents,
                                    onRefresh = mainViewModel::loadOwnerAdminPanel,
                                    onBackToSettings = { if (!navController.popBackStack()) navController.navigate(Routes.SETTINGS) },
                                    onReviewPayment = mainViewModel::reviewCustomerPayment,
                                    onSetCustomerPremium = mainViewModel::setCustomerPremium,
                                    onResetTrial = mainViewModel::resetCustomerTrial,
                                    onRegeneratePremiumCode = mainViewModel::regenerateCustomerPremiumCode
                                )
                            }
                        }

                        composable(Routes.SETTINGS) {
                            SettingsScreen(
                                profile = profile,
                                businesses = businesses,
                                activeBusinessId = preferences.activeBusinessId,
                                onSwitchBusiness = mainViewModel::switchBusiness,
                                onCreateBusiness = mainViewModel::createBusiness,
                                onDeleteBusiness = mainViewModel::deleteBusiness,
                                preferences = preferences,
                                syncReport = syncReport,
                                isCheckingSync = isCheckingSync,
                                cloudConnected = cloudConnected,
                                isCloudBusy = isCloudBusy,
                                isOwnerAdmin = isOwnerAdmin,
                                customerPaymentRequests = customerPaymentRequests,
                                onRefreshCustomerPaymentRequests = mainViewModel::refreshCustomerPaymentRequests,
                                onSubmitPremiumPaymentRequest = mainViewModel::submitPremiumPaymentRequest,
                                onRequestEmailVerification = mainViewModel::requestCloudEmailVerification,
                                onVerifyEmail = mainViewModel::verifyCloudEmail,
                                onLoadAdminPanel = mainViewModel::loadOwnerAdminPanel,
                                onOpenOwnerAdminDashboard = { navController.navigate(Routes.OWNER_ADMIN) },
                                subscriptionSnapshot = subscriptionSnapshot,
                                isSubscriptionBusy = isSubscriptionBusy,
                                onRefreshSubscription = mainViewModel::refreshSubscription,
                                onStartPremiumTrial = mainViewModel::startPremiumTrial,
                                canCreateBusiness = premiumFeaturesEnabled,
                                onSaveProfile = mainViewModel::saveBusinessProfile,
                                onUploadLogo = mainViewModel::uploadLogo,
                                onRemoveLogo = mainViewModel::removeLogo,
                                onSetThemeMode = mainViewModel::setThemeMode,
                                onSaveDocumentDesign = mainViewModel::saveDocumentDesign,
                                onResetDocumentDesign = mainViewModel::resetDocumentDesign,
                                onSetAppLanguage = mainViewModel::setAppLanguage,
                                onSetAppPin = mainViewModel::setAppPin,
                                onDisableAppPin = mainViewModel::disableAppPin,
                                onSaveBackendUrl = mainViewModel::saveBackendUrl,
                                onCheckConnectivity = mainViewModel::checkBackendConnectivity,
                                onCloudLogin = mainViewModel::loginCloudAccount,
                                onCloudRegister = mainViewModel::registerCloudAccount,
                                onCloudUpload = mainViewModel::uploadCloudBackup,
                                onCloudRestore = { mainViewModel.prepareCloudRestore { navController.navigate(Routes.BACKUP_RESTORE) } },
                                onCloudEmailBackup = mainViewModel::sendCloudEmailBackup,
                                onCloudLogout = mainViewModel::logoutCloudAccount,
                                onDeleteCloudAccount = mainViewModel::deleteCloudAccount,
                                onOpenBackupRestore = { navController.navigate(Routes.BACKUP_RESTORE) }
                            )
                        }

                        // Secondary Screens
                        composable(
                            route = Routes.INVOICE_EDITOR,
                            arguments = listOf(
                                navArgument("invoiceId") { type = NavType.LongType; defaultValue = -1L },
                                navArgument("duplicateFromId") { type = NavType.LongType; defaultValue = -1L },
                                navArgument("fromQuoteId") { type = NavType.LongType; defaultValue = -1L },
                                navArgument("customerId") { type = NavType.LongType; defaultValue = -1L }
                            )
                        ) { entry ->
                            val invoiceId = entry.arguments?.getLong("invoiceId")?.takeIf { it > 0L }
                            val duplicateId = entry.arguments?.getLong("duplicateFromId")?.takeIf { it > 0L }
                            val fromQuoteId = entry.arguments?.getLong("fromQuoteId")?.takeIf { it > 0L }
                            val customerId = entry.arguments?.getLong("customerId")?.takeIf { it > 0L }
                            InvoiceEditorScreen(
                                editInvoiceId = invoiceId,
                                duplicateFromId = duplicateId,
                                fromQuoteId = fromQuoteId,
                                preselectedCustomerId = customerId,
                                customers = allCustomers,
                                inventoryItems = allInventoryItems,
                                currencyCode = profile.currencyCode,
                                businessName = profile.businessName,
                                loadInvoice = documentsViewModel::loadInvoice,
                                loadQuotation = documentsViewModel::loadQuotation,
                                onSaveInvoice = { invoice, items, onSaved ->
                                    documentsViewModel.saveInvoice(invoice, items, premiumFeaturesEnabled, onSaved)
                                },
                                onNavigateToPreview = { savedId ->
                                    navController.navigate(Routes.invoicePreview(savedId)) {
                                        popUpTo(Routes.INVOICE_EDITOR) { inclusive = true }
                                    }
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(
                            route = Routes.QUOTATION_EDITOR,
                            arguments = listOf(
                                navArgument("quoteId") { type = NavType.LongType; defaultValue = -1L },
                                navArgument("duplicateFromId") { type = NavType.LongType; defaultValue = -1L },
                                navArgument("customerId") { type = NavType.LongType; defaultValue = -1L }
                            )
                        ) { entry ->
                            val quoteId = entry.arguments?.getLong("quoteId")?.takeIf { it > 0L }
                            val duplicateId = entry.arguments?.getLong("duplicateFromId")?.takeIf { it > 0L }
                            val customerId = entry.arguments?.getLong("customerId")?.takeIf { it > 0L }
                            QuotationEditorScreen(
                                editQuoteId = quoteId,
                                duplicateFromId = duplicateId,
                                preselectedCustomerId = customerId,
                                customers = allCustomers,
                                inventoryItems = allInventoryItems,
                                currencyCode = profile.currencyCode,
                                businessName = profile.businessName,
                                loadQuotation = documentsViewModel::loadQuotation,
                                onSaveQuotation = { quotation, items, onSaved ->
                                    documentsViewModel.saveQuotation(quotation, items, premiumFeaturesEnabled, onSaved)
                                },
                                onNavigateToPreview = { savedId ->
                                    navController.navigate(Routes.quotationPreview(savedId)) {
                                        popUpTo(Routes.QUOTATION_EDITOR) { inclusive = true }
                                    }
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(
                            route = Routes.INVOICE_PREVIEW,
                            arguments = listOf(navArgument("invoiceId") { type = NavType.LongType })
                        ) { entry ->
                            val invoiceId = entry.arguments?.getLong("invoiceId") ?: 0L
                            val details by remember(invoiceId) { documentsViewModel.observeInvoice(invoiceId) }
                                .collectAsStateWithLifecycle(initialValue = null)
                            val isGen by documentsViewModel.isGeneratingFile.collectAsStateWithLifecycle()
                            InvoicePreviewScreen(
                                details = details,
                                profile = profile,
                                isGeneratingFile = isGen,
                                onBack = { navController.popBackStack() },
                                onEdit = { id -> navController.navigate(Routes.invoiceEditor(invoiceId = id)) },
                                onDuplicate = { id -> navController.navigate(Routes.invoiceEditor(duplicateFromId = id)) },
                                onDelete = { id ->
                                    documentsViewModel.deleteInvoice(id) {
                                        navController.popBackStack()
                                    }
                                },
                                onRecordPayment = documentsViewModel::recordPayment,
                                onDeletePayment = documentsViewModel::deletePayment,
                                onGenerateJpg = documentsViewModel::generateInvoiceJpg,
                                onGeneratePdf = documentsViewModel::generateInvoicePdf,
                                canUseWhatsAppShare = premiumFeaturesEnabled
                            )
                        }

                        composable(
                            route = Routes.QUOTATION_PREVIEW,
                            arguments = listOf(navArgument("quoteId") { type = NavType.LongType })
                        ) { entry ->
                            val quoteId = entry.arguments?.getLong("quoteId") ?: 0L
                            val details by remember(quoteId) { documentsViewModel.observeQuotation(quoteId) }
                                .collectAsStateWithLifecycle(initialValue = null)
                            val isGen by documentsViewModel.isGeneratingFile.collectAsStateWithLifecycle()
                            QuotationPreviewScreen(
                                details = details,
                                profile = profile,
                                isGeneratingFile = isGen,
                                onBack = { navController.popBackStack() },
                                onEdit = { id -> navController.navigate(Routes.quotationEditor(quoteId = id)) },
                                onDuplicate = { id -> navController.navigate(Routes.quotationEditor(duplicateFromId = id)) },
                                onConvertToInvoice = { id -> navController.navigate(Routes.invoiceEditor(fromQuoteId = id)) },
                                onDelete = { id ->
                                    documentsViewModel.deleteQuotation(id) {
                                        navController.popBackStack()
                                    }
                                },
                                onGenerateJpg = documentsViewModel::generateQuotationJpg,
                                onGeneratePdf = documentsViewModel::generateQuotationPdf,
                                canUseWhatsAppShare = premiumFeaturesEnabled
                            )
                        }

                        composable(
                            route = Routes.CUSTOMER_DETAIL,
                            arguments = listOf(navArgument("customerId") { type = NavType.LongType })
                        ) { entry ->
                            val customerId = entry.arguments?.getLong("customerId") ?: 0L
                            val customer by remember(customerId) { peopleFinanceViewModel.observeCustomer(customerId) }
                                .collectAsStateWithLifecycle(initialValue = null)
                            val custInvoices by remember(customerId) { peopleFinanceViewModel.observeCustomerInvoices(customerId) }
                                .collectAsStateWithLifecycle(initialValue = emptyList())
                            val custQuotes by remember(customerId) { peopleFinanceViewModel.observeCustomerQuotations(customerId) }
                                .collectAsStateWithLifecycle(initialValue = emptyList())
                            CustomerDetailScreen(
                                customer = customer,
                                invoices = custInvoices,
                                quotations = custQuotes,
                                currencyCode = profile.currencyCode,
                                onBack = { navController.popBackStack() },
                                onSaveCustomer = { peopleFinanceViewModel.saveCustomer(it) },
                                onDeleteCustomer = { id ->
                                    peopleFinanceViewModel.deleteCustomer(id) {
                                        navController.popBackStack()
                                    }
                                },
                                onCreateInvoiceForCustomer = { cid -> navController.navigate(Routes.invoiceEditor(customerId = cid)) },
                                onCreateQuotationForCustomer = { cid -> navController.navigate(Routes.quotationEditor(customerId = cid)) },
                                onOpenInvoice = { id -> navController.navigate(Routes.invoicePreview(id)) },
                                onOpenQuotation = { id -> navController.navigate(Routes.quotationPreview(id)) }
                            )
                        }

                        composable(
                            route = Routes.EMPLOYEE_DETAIL,
                            arguments = listOf(navArgument("employeeId") { type = NavType.LongType })
                        ) { entry ->
                            val employeeId = entry.arguments?.getLong("employeeId") ?: 0L
                            val employee by remember(employeeId) { peopleFinanceViewModel.observeEmployee(employeeId) }
                                .collectAsStateWithLifecycle(initialValue = null)
                            val attHistory by remember(employeeId) { peopleFinanceViewModel.observeEmployeeAttendance(employeeId) }
                                .collectAsStateWithLifecycle(initialValue = emptyList())
                            EmployeeDetailScreen(
                                employee = employee,
                                attendanceHistory = attHistory,
                                currencyCode = profile.currencyCode,
                                onBack = { navController.popBackStack() },
                                onSaveEmployee = { peopleFinanceViewModel.saveEmployee(it) },
                                onDeleteEmployee = { id ->
                                    peopleFinanceViewModel.deleteEmployee(id) {
                                        navController.popBackStack()
                                    }
                                },
                                onEditAttendance = { attId -> navController.navigate(Routes.dailyAttendance(attId)) },
                                onRecordAttendance = { navController.navigate(Routes.dailyAttendance()) },
                                 readOnly = !premiumFeaturesEnabled
                            )
                        }

                        composable(
                            route = Routes.DAILY_ATTENDANCE,
                            arguments = listOf(navArgument("attendanceId") { type = NavType.LongType; defaultValue = -1L })
                        ) { entry ->
                            val attId = entry.arguments?.getLong("attendanceId")?.takeIf { it > 0L }
                            if (premiumFeaturesEnabled) {
                                DailyAttendanceScreen(
                                    editAttendanceId = attId,
                                    employees = allEmployees,
                                    currencyCode = profile.currencyCode,
                                    loadAttendanceById = peopleFinanceViewModel::getAttendanceById,
                                    findExistingByDate = peopleFinanceViewModel::findExistingAttendance,
                                    onSaveAttendance = peopleFinanceViewModel::saveAttendance,
                                    onBack = { navController.popBackStack() }
                                )
                            } else {
                                PremiumAccessRequiredScreen(
                                    featureName = "Daily Attendance",
                                    onBack = { navController.popBackStack() }
                                )
                            }
                        }

                        composable(Routes.MONTHLY_PAYROLL) {
                            val year by peopleFinanceViewModel.selectedYear.collectAsStateWithLifecycle()
                            val month by peopleFinanceViewModel.selectedMonth.collectAsStateWithLifecycle()
                            val empId by peopleFinanceViewModel.selectedEmployeeId.collectAsStateWithLifecycle()
                            val entries by peopleFinanceViewModel.filteredMonthlyAttendance.collectAsStateWithLifecycle()
                            val summary by peopleFinanceViewModel.monthlyPayrollSummary.collectAsStateWithLifecycle()
                            val breakdown by peopleFinanceViewModel.employeeMonthlyBreakdown.collectAsStateWithLifecycle()
                            MonthlyPayrollReportScreen(
                                selectedYear = year,
                                selectedMonth = month,
                                selectedEmployeeId = empId,
                                employees = allEmployees,
                                entries = entries,
                                summary = summary,
                                employeeBreakdown = breakdown,
                                currencyCode = profile.currencyCode,
                                onMonthYearChange = peopleFinanceViewModel::setPayrollMonthYear,
                                onEmployeeFilterChange = peopleFinanceViewModel::setPayrollEmployeeFilter,
                                onEditAttendance = { attId -> navController.navigate(Routes.dailyAttendance(attId)) },
                                onDeleteAttendance = peopleFinanceViewModel::deleteAttendance,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(Routes.REPORTS) {
                            ReportsScreen(
                                profile = profile,
                                invoices = allInvoices,
                                quotations = allQuotations,
                                attendance = allAttendance,
                                financeTransactions = allFinance,
                                onExportPdf = peopleFinanceViewModel::exportReportPdf,
                                onExportJpg = peopleFinanceViewModel::exportReportJpg,
                                onExportCsv = peopleFinanceViewModel::exportReportCsv,
                                onOpenFinancialStatements = { navController.navigate(Routes.FINANCIAL_STATEMENTS) },
                                canExportAdvanced = premiumFeaturesEnabled,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(Routes.FINANCIAL_STATEMENTS) {
                            FinancialStatementsScreen(
                                profile = profile,
                                invoices = allInvoices,
                                attendance = allAttendance,
                                financeTransactions = allFinance,
                                financialPositionItems = allFinancialPositionItems,
                                onSavePositionItem = peopleFinanceViewModel::saveFinancialPositionItem,
                                onDeletePositionItem = peopleFinanceViewModel::deleteFinancialPositionItem,
                                onExportPdf = peopleFinanceViewModel::exportReportPdf,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(Routes.DOCUMENT_QR_VERIFY) {
                            DocumentQrVerificationScreen(
                                result = qrVerificationResult,
                                isVerifying = isVerifyingQr,
                                onVerify = documentsViewModel::verifyDocumentQr,
                                onClear = documentsViewModel::clearQrVerification,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(Routes.BACKUP_RESTORE) {
                            BackupRestoreScreen(
                                lastBackupMillis = preferences.lastBackupMillis,
                                pendingRestore = pendingRestore,
                                onExportBackupToUri = mainViewModel::exportBackupToUri,
                                onPrepareShareBackup = mainViewModel::prepareShareBackup,
                                onVerifyRestoreUri = mainViewModel::verifyBackupForRestore,
                                onConfirmRestore = mainViewModel::confirmRestoreBackup,
                                onCancelRestore = mainViewModel::cancelRestoreBackup,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                    }
                }
            }
        }
    }

    if (showQuickAdvanceDialog && premiumFeaturesEnabled) {
        QuickAdvanceDialog(
            employees = allEmployees,
            onDismiss = { showQuickAdvanceDialog = false },
            onSaveAdvance = { emp, dateMillis, amount, notes ->
                peopleFinanceViewModel.recordQuickAdvance(emp, dateMillis, amount, notes) {
                    showQuickAdvanceDialog = false
                }
            }
        )
    }
}
