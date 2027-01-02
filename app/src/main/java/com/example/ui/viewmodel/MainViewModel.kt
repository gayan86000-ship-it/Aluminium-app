package com.example.ui.viewmodel

import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.BuildConfig
import com.example.data.backup.BackupVerificationResult
import com.example.data.local.AppPreferencesState
import com.example.data.local.BusinessProfileEntity
import com.example.data.local.BusinessReminderEntity
import com.example.data.local.FinanceType
import com.example.documents.DocumentDesign
import com.example.documents.DocumentDesignType
import com.example.data.sync.SyncStatusReport
import com.example.data.sync.AdminOverview
import com.example.data.sync.AdminUser
import com.example.data.sync.AdminBusiness
import com.example.data.sync.AdminPayment
import com.example.data.sync.AdminAuditEvent
import com.example.data.sync.CustomerPaymentRequest
import com.example.data.sync.TrackerTask
import com.example.data.sync.TrackerSummary
import com.example.data.sync.isOfficialBizFlowApi
import com.example.data.sync.isOfficialAlawalaApi
import com.example.data.subscription.SubscriptionSnapshot
import com.example.data.subscription.SubscriptionEntitlements
import com.example.ui.theme.ThemeMode
import com.example.util.Formatters
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

sealed class RecentDocumentItem {
    abstract val id: Long
    abstract val docNumber: String
    abstract val customerName: String
    abstract val dateMillis: Long
    abstract val amount: Double
    abstract val updatedAt: Long

    data class InvoiceItem(
        override val id: Long,
        override val docNumber: String,
        override val customerName: String,
        override val dateMillis: Long,
        override val amount: Double,
        override val updatedAt: Long,
        val status: String,
        val remainingBalance: Double
    ) : RecentDocumentItem()

    data class QuotationItem(
        override val id: Long,
        override val docNumber: String,
        override val customerName: String,
        override val dateMillis: Long,
        override val amount: Double,
        override val updatedAt: Long,
        val convertedInvoiceId: Long?
    ) : RecentDocumentItem()
}

data class DashboardUiState(
    val totalInvoices: Int = 0,
    val totalQuotations: Int = 0,
    val pendingPayments: Double = 0.0,
    val totalRevenue: Double = 0.0,
    val monthlyIncome: Double = 0.0,
    val monthlyExpenses: Double = 0.0,
    val activeEmployeesCount: Int = 0,
    val monthlyPayrollEarned: Double = 0.0,
    val monthlyPayrollAdvances: Double = 0.0,
    val monthlyPayrollRemaining: Double = 0.0,
    val todayIncome: Double = 0.0,
    val todayExpenses: Double = 0.0,
    val todayInvoices: Int = 0,
    val todayQuotations: Int = 0,
    val upcomingReminders: List<BusinessReminderEntity> = emptyList(),
    val recentDocuments: List<RecentDocumentItem> = emptyList(),
    val currentMonthLabel: String = ""
)

class MainViewModel(private val container: AppContainer) : ViewModel() {
    private val repository = container.repository
    private val prefs = container.preferencesManager
    private val cloudSessionStore = container.cloudSessionStore

    val businessProfile: StateFlow<BusinessProfileEntity> = container.businessManagementRepository.observeActiveBusiness()
        .map { it ?: BusinessProfileEntity() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BusinessProfileEntity())

    val businesses: StateFlow<List<BusinessProfileEntity>> = container.businessManagementRepository.observeBusinesses()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val preferences: StateFlow<AppPreferencesState> = prefs.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppPreferencesState())

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _pinError = MutableStateFlow<String?>(null)
    val pinError: StateFlow<String?> = _pinError.asStateFlow()

    private val _syncReport = MutableStateFlow<SyncStatusReport?>(null)
    val syncReport: StateFlow<SyncStatusReport?> = _syncReport.asStateFlow()

    private val _isCheckingSync = MutableStateFlow(false)
    val isCheckingSync: StateFlow<Boolean> = _isCheckingSync.asStateFlow()

    private val _cloudConnected = MutableStateFlow(false)
    val cloudConnected: StateFlow<Boolean> = _cloudConnected.asStateFlow()
    private val _cloudSessionReady = MutableStateFlow(false)
    val cloudSessionReady: StateFlow<Boolean> = _cloudSessionReady.asStateFlow()

    private val _subscriptionSnapshot = MutableStateFlow<SubscriptionSnapshot?>(null)
    val subscriptionSnapshot: StateFlow<SubscriptionSnapshot?> = _subscriptionSnapshot.asStateFlow()
    private var subscriptionServerTimeAtVerification: Long? = null
    private var subscriptionVerifiedAtElapsedRealtime: Long? = null

    private val _isSubscriptionBusy = MutableStateFlow(false)
    val isSubscriptionBusy: StateFlow<Boolean> = _isSubscriptionBusy.asStateFlow()

    private val _isCloudBusy = MutableStateFlow(false)
    val isCloudBusy: StateFlow<Boolean> = _isCloudBusy.asStateFlow()

    private val _isOwnerAdmin = MutableStateFlow(false)
    val isOwnerAdmin: StateFlow<Boolean> = _isOwnerAdmin.asStateFlow()
    private val _adminOverview = MutableStateFlow<AdminOverview?>(null)
    val adminOverview: StateFlow<AdminOverview?> = _adminOverview.asStateFlow()
    private val _adminUsers = MutableStateFlow<List<AdminUser>>(emptyList())
    val adminUsers: StateFlow<List<AdminUser>> = _adminUsers.asStateFlow()
    private val _adminBusinesses = MutableStateFlow<List<AdminBusiness>>(emptyList())
    val adminBusinesses: StateFlow<List<AdminBusiness>> = _adminBusinesses.asStateFlow()
    private val _adminPayments = MutableStateFlow<List<AdminPayment>>(emptyList())
    val adminPayments: StateFlow<List<AdminPayment>> = _adminPayments.asStateFlow()
    private val _adminAuditEvents = MutableStateFlow<List<AdminAuditEvent>>(emptyList())
    val adminAuditEvents: StateFlow<List<AdminAuditEvent>> = _adminAuditEvents.asStateFlow()
    private val _customerPaymentRequests = MutableStateFlow<List<CustomerPaymentRequest>>(emptyList())
    val customerPaymentRequests: StateFlow<List<CustomerPaymentRequest>> = _customerPaymentRequests.asStateFlow()
    private val _trackerTasks = MutableStateFlow<List<TrackerTask>>(emptyList())
    val trackerTasks: StateFlow<List<TrackerTask>> = _trackerTasks.asStateFlow()
    private val _trackerSummary = MutableStateFlow<TrackerSummary?>(null)
    val trackerSummary: StateFlow<TrackerSummary?> = _trackerSummary.asStateFlow()
    private val _trackerMcpToken = MutableStateFlow<String?>(null)
    val trackerMcpToken: StateFlow<String?> = _trackerMcpToken.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _pendingRestoreJson = MutableStateFlow<Pair<String, BackupVerificationResult>?>(null)
    val pendingRestoreJson: StateFlow<Pair<String, BackupVerificationResult>?> = _pendingRestoreJson.asStateFlow()

    init {
        viewModelScope.launch {
            val currentPrefs = prefs.preferencesFlow.first()
            if (!currentPrefs.pinEnabled) {
                _isUnlocked.value = true
            }
            val token = cloudSessionStore.readToken()
            _cloudConnected.value = !token.isNullOrBlank()
            if (BuildConfig.BIZFLOW_EDITION && !token.isNullOrBlank()) {
                runCatching {
                    container.syncGateway.fetchSubscription(currentPrefs.backendBaseUrl, token)
                }.onSuccess { acceptSubscriptionSnapshot(it) }
                    .onFailure { error ->
                        // Keep a valid session available for offline use when the server
                        // cannot be reached, but clear credentials rejected by the server.
                        val message = error.message.orEmpty()
                        val sessionRejected = message.contains("login required", ignoreCase = true) ||
                            message.contains("session expired", ignoreCase = true) ||
                            message.contains("unauthorized", ignoreCase = true)
                        if (sessionRejected) {
                            cloudSessionStore.clearToken()
                            prefs.setCloudUsername("")
                            _cloudConnected.value = false
                            _subscriptionSnapshot.value = null
                            subscriptionServerTimeAtVerification = null
                            subscriptionVerifiedAtElapsedRealtime = null
                            _statusMessage.value = "Your cloud session has expired. Please log in again."
                        }
                    }
            }
            _cloudSessionReady.value = true
        }
        viewModelScope.launch {
            while (true) {
                val snapshot = _subscriptionSnapshot.value
                val serverTime = subscriptionServerTimeAtVerification
                val verifiedAt = subscriptionVerifiedAtElapsedRealtime
                if (snapshot != null && serverTime != null && verifiedAt != null) {
                    val elapsed = (SystemClock.elapsedRealtime() - verifiedAt).coerceAtLeast(0L)
                    _subscriptionSnapshot.value = snapshot.copy(serverTimeMillis = serverTime + elapsed)
                }
                delay(30_000L)
            }
        }
    }

    val dashboardState: StateFlow<DashboardUiState> = combine(
        repository.allInvoices,
        repository.allQuotations,
        repository.allFinanceTransactions,
        repository.allEmployees,
        repository.allAttendance
    ) { invoices, quotations, financeTxs, employees, attendance ->
        val today = LocalDate.now()
        val year = today.year
        val month = today.monthValue
        val todayStartMillis = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val tomorrowStartMillis = today.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val todayFinance = financeTxs.filter { it.transactionDateMillis >= todayStartMillis && it.transactionDateMillis < tomorrowStartMillis }
        val todayIncome = Formatters.roundCurrency(todayFinance.filter { it.type == FinanceType.INCOME }.sumOf { it.amount })
        val todayExpenses = Formatters.roundCurrency(todayFinance.filter { it.type == FinanceType.EXPENSE }.sumOf { it.amount })
        val pendingPayments = Formatters.roundCurrency(
            invoices.sumOf { maxOf(0.0, it.invoice.remainingBalance) }
        )

        // Total revenue from recorded invoice inflows + manual income transactions
        val totalRevenueFromFinance = financeTxs
            .filter { it.type == FinanceType.INCOME }
            .sumOf { it.amount }
        val totalRevenue = Formatters.roundCurrency(totalRevenueFromFinance)

        val monthlyIncome = Formatters.roundCurrency(
            financeTxs.filter { it.type == FinanceType.INCOME && it.year == year && it.month == month }
                .sumOf { it.amount }
        )
        val monthlyExpenses = Formatters.roundCurrency(
            financeTxs.filter { it.type == FinanceType.EXPENSE && it.year == year && it.month == month }
                .sumOf { it.amount }
        )

        val monthAttendance = attendance.filter { it.year == year && it.month == month }
        val payrollEarned = Formatters.roundCurrency(monthAttendance.sumOf { it.grossEarnings })
        val payrollAdvances = Formatters.roundCurrency(monthAttendance.sumOf { it.advanceAmount })
        val payrollRemaining = Formatters.roundCurrency(monthAttendance.sumOf { it.remainingBalance })

        val recentInvoices = invoices.map {
            RecentDocumentItem.InvoiceItem(
                id = it.invoice.id,
                docNumber = it.invoice.invoiceNumber,
                customerName = it.invoice.customerName,
                dateMillis = it.invoice.invoiceDateMillis,
                amount = it.invoice.netTotal,
                updatedAt = it.invoice.updatedAt,
                status = it.invoice.paymentStatus,
                remainingBalance = it.invoice.remainingBalance
            )
        }
        val recentQuotes = quotations.map {
            RecentDocumentItem.QuotationItem(
                id = it.quotation.id,
                docNumber = it.quotation.quotationNumber,
                customerName = it.quotation.customerName,
                dateMillis = it.quotation.quotationDateMillis,
                amount = it.quotation.grandTotal,
                updatedAt = it.quotation.updatedAt,
                convertedInvoiceId = it.quotation.convertedInvoiceId
            )
        }
        val combinedRecent = (recentInvoices + recentQuotes)
            .sortedByDescending { it.dateMillis }
            .take(8)

        DashboardUiState(
            totalInvoices = invoices.size,
            totalQuotations = quotations.size,
            pendingPayments = pendingPayments,
            totalRevenue = totalRevenue,
            monthlyIncome = monthlyIncome,
            monthlyExpenses = monthlyExpenses,
            activeEmployeesCount = employees.count { it.isActive },
            monthlyPayrollEarned = payrollEarned,
            monthlyPayrollAdvances = payrollAdvances,
            monthlyPayrollRemaining = payrollRemaining,
            todayIncome = todayIncome,
            todayExpenses = todayExpenses,
            todayInvoices = invoices.count { it.invoice.invoiceDateMillis >= todayStartMillis && it.invoice.invoiceDateMillis < tomorrowStartMillis },
            todayQuotations = quotations.count { it.quotation.quotationDateMillis >= todayStartMillis && it.quotation.quotationDateMillis < tomorrowStartMillis },
            recentDocuments = combinedRecent,
            currentMonthLabel = Formatters.formatMonthYear(year, month)
        )
    }.combine(repository.allBusinessReminders) { state, reminders ->
        val startOfToday = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        state.copy(
            upcomingReminders = reminders
                .filter { !it.isCompleted && it.dueAtMillis >= startOfToday }
                .sortedBy { it.dueAtMillis }
                .take(4)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardUiState())

    fun unlockWithPin(pin: String) {
        viewModelScope.launch {
            if (prefs.verifyPin(pin)) {
                _pinError.value = null
                _isUnlocked.value = true
            } else {
                _pinError.value = "Incorrect PIN. Please try again."
            }
        }
    }

    fun clearPinError() {
        _pinError.value = null
    }

    fun setAppLanguage(language: String) {
        viewModelScope.launch { prefs.setAppLanguage(language) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun saveDocumentDesign(type: DocumentDesignType, design: DocumentDesign) {
        viewModelScope.launch {
            runCatching { prefs.saveDocumentDesign(preferences.value.activeBusinessId, type, design) }
                .onFailure { _statusMessage.value = "Could not save document design: " + (it.message ?: "Please try again.") }
                .onSuccess { _statusMessage.value = "Document design saved for this business." }
        }
    }

    fun resetDocumentDesign(type: DocumentDesignType) {
        viewModelScope.launch {
            runCatching { prefs.resetDocumentDesign(preferences.value.activeBusinessId, type) }
                .onFailure { _statusMessage.value = "Could not reset document design: " + (it.message ?: "Please try again.") }
                .onSuccess { _statusMessage.value = "Document design reset to default." }
        }
    }

    fun setAppPin(pin: String) {
        viewModelScope.launch {
            if (pin.length < 4) {
                _statusMessage.value = "PIN must be at least 4 digits."
                return@launch
            }
            prefs.enablePin(pin)
            _isUnlocked.value = true
            _statusMessage.value = "Application PIN lock enabled."
        }
    }

    fun disableAppPin() {
        viewModelScope.launch {
            prefs.disablePin()
            _statusMessage.value = "Application PIN lock disabled."
        }
    }

    fun saveBusinessProfile(profile: BusinessProfileEntity) {
        viewModelScope.launch {
            runCatching { container.businessManagementRepository.updateBusiness(profile) }
                .onSuccess { _statusMessage.value = "Business profile saved." }
                .onFailure { _statusMessage.value = "Could not save business: ${it.message}" }
        }
    }

    fun createBusiness(name: String, phone: String, whatsapp: String, email: String, address: String) {
        viewModelScope.launch {
            if (!SubscriptionEntitlements.premiumFeaturesEnabledForClient(
                    preferences.value.backendBaseUrl,
                    _subscriptionSnapshot.value
                )) {
                _statusMessage.value = "Creating additional businesses is a Premium feature. Existing business data is unchanged."
                return@launch
            }
            runCatching {
                val created = container.businessManagementRepository.createBusiness(name, phone, whatsapp, email, address)
                container.businessManagementRepository.switchBusiness(created.id)
            }.onSuccess {
                _statusMessage.value = "New business created and selected."
            }.onFailure {
                _statusMessage.value = "Could not create business: ${it.message}"
            }
        }
    }

    fun switchBusiness(businessId: Int) {
        viewModelScope.launch {
            runCatching { container.businessManagementRepository.switchBusiness(businessId) }
                .onSuccess { _statusMessage.value = "Business changed." }
                .onFailure { _statusMessage.value = "Could not change business: ${it.message}" }
        }
    }

    fun deleteBusiness(businessId: Int) {
        viewModelScope.launch {
            runCatching { container.businessManagementRepository.deleteBusiness(businessId) }
                .onSuccess { _statusMessage.value = "Business deleted. Other business records were kept unchanged." }
                .onFailure { _statusMessage.value = "Could not delete business: ${it.message}" }
        }
    }

    fun uploadLogo(uri: Uri) {
        viewModelScope.launch {
            repository.saveLogoFromUri(uri)
                .onSuccess { _statusMessage.value = "Business logo updated." }
                .onFailure { _statusMessage.value = "Could not load selected logo." }
        }
    }

    fun removeLogo() {
        viewModelScope.launch {
            repository.removeBusinessLogo()
            _statusMessage.value = "Business logo reset to default."
        }
    }

    fun saveBackendUrl(url: String) {
        viewModelScope.launch {
            val previousUrl = preferences.value.backendBaseUrl.trimEnd('/')
            val nextUrl = url.trim().trimEnd('/')
            if (nextUrl.isNotBlank()) {
                val allowed = if (BuildConfig.BIZFLOW_EDITION) isOfficialBizFlowApi(nextUrl) else isOfficialAlawalaApi(nextUrl)
                if (!allowed) {
                    _statusMessage.value = if (BuildConfig.BIZFLOW_EDITION) {
                        "BizFlow accounts must use the isolated BizFlow API."
                    } else {
                        "Alawala Aluminium accounts must use the isolated Alawala API."
                    }
                    return@launch
                }
            }
            if (nextUrl.isNotBlank() && nextUrl != previousUrl) {
                val token = cloudSessionStore.readToken()
                if (!token.isNullOrBlank()) {
                    runCatching { container.syncGateway.logout(previousUrl, token) }
                }
                cloudSessionStore.clearToken()
                prefs.setCloudUsername("")
                _cloudConnected.value = false
                clearOwnerAdminState()
                _subscriptionSnapshot.value = null
                subscriptionServerTimeAtVerification = null
                subscriptionVerifiedAtElapsedRealtime = null
            }
            prefs.setBackendUrl(nextUrl)
            _statusMessage.value = if (nextUrl != previousUrl) {
                "Cloud API URL updated. Connect again to the selected server."
            } else {
                "Sync URL updated."
            }
        }
    }

    fun checkBackendConnectivity() {
        viewModelScope.launch {
            _isCheckingSync.value = true
            val url = preferences.value.backendBaseUrl
            val report = container.syncGateway.checkConnectivityReadOnly(url)
            _syncReport.value = report
            prefs.updateLastSyncCheck(System.currentTimeMillis())
            _isCheckingSync.value = false
        }
    }


    private fun clearOwnerAdminState() {
        _isOwnerAdmin.value = false
        _adminOverview.value = null
        _adminUsers.value = emptyList()
        _adminBusinesses.value = emptyList()
        _adminPayments.value = emptyList()
        _adminAuditEvents.value = emptyList()
        _trackerTasks.value = emptyList()
        _trackerSummary.value = null
        _trackerMcpToken.value = null
    }

    fun loginCloudAccount(username: String, password: String) {
        clearOwnerAdminState()
        viewModelScope.launch {
            _isCloudBusy.value = true
            runCatching {
                if (BuildConfig.BIZFLOW_EDITION) require(isOfficialBizFlowApi(preferences.value.backendBaseUrl)) {
                    "BizFlow login is not connected to its isolated API."
                }
                val result = container.syncGateway.login(preferences.value.backendBaseUrl, username, password)
                cloudSessionStore.saveToken(result.token)
                prefs.setCloudUsername(result.username)
                _cloudConnected.value = true
            }.onSuccess {
                _statusMessage.value = "Cloud account connected successfully."
                refreshSubscription()
            }.onFailure {
                _statusMessage.value = "Cloud login failed: " + (it.message ?: "Please check your username and password.")
            }
            _isCloudBusy.value = false
        }
    }

    fun requestCloudPasswordRecovery(username: String) {
        viewModelScope.launch {
            _isCloudBusy.value = true
            runCatching {
                container.syncGateway.requestPasswordRecovery(preferences.value.backendBaseUrl, username)
            }.onSuccess {
                _statusMessage.value = it
            }.onFailure {
                _statusMessage.value = "Password recovery failed: " + (it.message ?: "Please try again.")
            }
            _isCloudBusy.value = false
        }
    }

    fun confirmCloudPasswordRecovery(username: String, code: String, newPassword: String) {
        viewModelScope.launch {
            _isCloudBusy.value = true
            runCatching {
                val result = container.syncGateway.confirmPasswordRecovery(
                    preferences.value.backendBaseUrl, username, code, newPassword
                )
                cloudSessionStore.saveToken(result.token)
                prefs.setCloudUsername(result.username)
                _cloudConnected.value = true
            }.onSuccess {
                _statusMessage.value = "Password reset successfully. You are now signed in."
                refreshSubscription()
            }.onFailure {
                _statusMessage.value = "Password reset failed: " + (it.message ?: "Check the code and try again.")
            }
            _isCloudBusy.value = false
        }
    }

    fun deleteCloudAccount(password: String) {
        if (!BuildConfig.BIZFLOW_EDITION) {
            _statusMessage.value = "Cloud account deletion is available only in BizFlow ERP."
            return
        }
        viewModelScope.launch {
            _isCloudBusy.value = true
            val token = cloudSessionStore.readToken()
            runCatching {
                require(!token.isNullOrBlank()) { "Connect your cloud account first." }
                container.syncGateway.deleteCloudAccount(preferences.value.backendBaseUrl, token, password)
            }.onSuccess { message ->
                cloudSessionStore.clearToken()
                prefs.setCloudUsername("")
                _cloudConnected.value = false
                _subscriptionSnapshot.value = null
                subscriptionServerTimeAtVerification = null
                subscriptionVerifiedAtElapsedRealtime = null
                _statusMessage.value = message + " Local offline data on this device was kept."
            }.onFailure {
                _statusMessage.value = "Account deletion failed: " + (it.message ?: "Please try again.")
            }
            _isCloudBusy.value = false
        }
    }

    fun registerCloudAccount(username: String, password: String) {
        clearOwnerAdminState()
        viewModelScope.launch {
            _isCloudBusy.value = true
            runCatching {
                val result = container.syncGateway.register(preferences.value.backendBaseUrl, username, password)
                cloudSessionStore.saveToken(result.token)
                prefs.setCloudUsername(result.username)
                _cloudConnected.value = true
            }.onSuccess {
                _statusMessage.value = "BizFlow account created and connected successfully."
                refreshSubscription()
            }.onFailure {
                _statusMessage.value = "Account registration failed: " + (it.message ?: "Please check the details and try again.")
            }
            _isCloudBusy.value = false
        }
    }

    fun registerStagingCloudAccount(username: String, password: String) {
        clearOwnerAdminState()
        viewModelScope.launch {
            _isCloudBusy.value = true
            runCatching {
                val baseUrl = preferences.value.backendBaseUrl
                require(baseUrl.contains("bizflow-erp-staging-api.gayan86000.workers.dev")) {
                    "New account registration is available only on the isolated BizFlow staging API."
                }
                val result = container.syncGateway.register(baseUrl, username, password)
                cloudSessionStore.saveToken(result.token)
                prefs.setCloudUsername(result.username)
                _cloudConnected.value = true
            }.onSuccess {
                _statusMessage.value = "Staging cloud account created successfully."
                refreshSubscription()
            }.onFailure {
                _statusMessage.value = "Account creation failed: " + (it.message ?: "Please check the details and try again.")
            }
            _isCloudBusy.value = false
        }
    }

    private fun acceptSubscriptionSnapshot(snapshot: SubscriptionSnapshot) {
        _subscriptionSnapshot.value = snapshot
        subscriptionServerTimeAtVerification = snapshot.serverTimeMillis
        subscriptionVerifiedAtElapsedRealtime = SystemClock.elapsedRealtime()
    }

    fun refreshSubscription() {
        if (!BuildConfig.BIZFLOW_EDITION) {
            _subscriptionSnapshot.value = null
            subscriptionServerTimeAtVerification = null
            subscriptionVerifiedAtElapsedRealtime = null
            return
        }
        viewModelScope.launch {
            val token = cloudSessionStore.readToken()
            if (token.isNullOrBlank()) {
                _cloudConnected.value = false
                _subscriptionSnapshot.value = null
                subscriptionServerTimeAtVerification = null
                subscriptionVerifiedAtElapsedRealtime = null
                _statusMessage.value = "Connect your cloud account before checking the subscription."
                return@launch
            }
            _isSubscriptionBusy.value = true
            runCatching {
                container.syncGateway.fetchSubscription(preferences.value.backendBaseUrl, token)
            }.onSuccess {
                acceptSubscriptionSnapshot(it)
                _statusMessage.value = "Subscription status refreshed from the server."
            }.onFailure {
                if (it.message?.contains("Login required", ignoreCase = true) == true ||
                    it.message?.contains("Session expired", ignoreCase = true) == true) {
                    cloudSessionStore.clearToken()
                    prefs.setCloudUsername("")
                    _cloudConnected.value = false
                    _subscriptionSnapshot.value = null
                    subscriptionServerTimeAtVerification = null
                    subscriptionVerifiedAtElapsedRealtime = null
                }
                _statusMessage.value = "Could not check subscription: " + (it.message ?: "Please try again.")
            }
            _isSubscriptionBusy.value = false
        }
    }

    fun refreshCustomerPaymentRequests() {
        if (!BuildConfig.BIZFLOW_EDITION) {
            _customerPaymentRequests.value = emptyList()
            return
        }
        viewModelScope.launch {
            val token = cloudSessionStore.readToken()
            if (token.isNullOrBlank() || SubscriptionEntitlements.isLegacyCompatibilityMode(preferences.value.backendBaseUrl, subscriptionSnapshot.value)) {
                _customerPaymentRequests.value = emptyList()
                return@launch
            }
            runCatching { container.syncGateway.fetchMyPaymentRequests(preferences.value.backendBaseUrl, token) }
                .onSuccess { _customerPaymentRequests.value = it }
                .onFailure { _statusMessage.value = "Could not load payment requests: " + (it.message ?: "Please try again.") }
        }
    }

    fun submitPremiumPaymentRequest(billingPeriod: String, payerName: String, reference: String, paymentDate: String) {
        if (!BuildConfig.BIZFLOW_EDITION) {
            _statusMessage.value = "Premium payments are available only in BizFlow ERP."
            return
        }
        viewModelScope.launch {
            val token = cloudSessionStore.readToken()
            if (token.isNullOrBlank()) { _statusMessage.value = "Connect your cloud account before submitting a payment."; return@launch }
            _isSubscriptionBusy.value = true
            runCatching {
                container.syncGateway.submitPremiumPaymentRequest(
                    preferences.value.backendBaseUrl, token, billingPeriod, payerName, reference, paymentDate
                )
            }.onSuccess {
                _statusMessage.value = "Bank transfer request submitted: LKR ${it.amountLkr}. It will remain pending until the owner verifies the transfer."
                refreshCustomerPaymentRequests()
            }.onFailure {
                _statusMessage.value = "Could not submit payment request: " + (it.message ?: "Please check the details.")
            }
            _isSubscriptionBusy.value = false
        }
    }

    fun startPremiumTrial() {
        if (!BuildConfig.BIZFLOW_EDITION) {
            _statusMessage.value = "Premium trials are available only in BizFlow ERP."
            return
        }
        viewModelScope.launch {
            val token = cloudSessionStore.readToken()
            if (token.isNullOrBlank()) {
                _cloudConnected.value = false
                _subscriptionSnapshot.value = null
                subscriptionServerTimeAtVerification = null
                subscriptionVerifiedAtElapsedRealtime = null
                _statusMessage.value = "Connect your cloud account before starting the Premium trial."
                return@launch
            }
            _isSubscriptionBusy.value = true
            runCatching {
                container.syncGateway.startPremiumTrial(preferences.value.backendBaseUrl, token)
            }.onSuccess {
                acceptSubscriptionSnapshot(it)
                _statusMessage.value = "Your 7-day Premium trial has started."
            }.onFailure {
                _statusMessage.value = "Could not start Premium trial: " + (it.message ?: "Please try again.")
            }
            _isSubscriptionBusy.value = false
        }
    }

    fun uploadCloudBackup() {
        viewModelScope.launch {
            val token = cloudSessionStore.readToken()
            if (token.isNullOrBlank()) {
                _cloudConnected.value = false
                _statusMessage.value = "Please connect your cloud account first."
                return@launch
            }
            _isCloudBusy.value = true
            runCatching {
                val json = container.backupManager.createBackupJsonString()
                container.syncGateway.uploadData(preferences.value.backendBaseUrl, token, json)
            }.onSuccess {
                prefs.updateLastSyncCheck(System.currentTimeMillis())
                _statusMessage.value = "All app data uploaded to your cloud account."
            }.onFailure {
                if (it.message?.contains("Session expired", ignoreCase = true) == true ||
                    it.message?.contains("Login required", ignoreCase = true) == true) {
                    cloudSessionStore.clearToken()
                    prefs.setCloudUsername("")
                    _cloudConnected.value = false
                    _subscriptionSnapshot.value = null
                    subscriptionServerTimeAtVerification = null
                    subscriptionVerifiedAtElapsedRealtime = null
                }
                _statusMessage.value = "Cloud upload failed: " + (it.message ?: "Please try again.")
            }
            _isCloudBusy.value = false
        }
    }

    fun prepareCloudRestore(onReady: () -> Unit = {}) {
        viewModelScope.launch {
            val token = cloudSessionStore.readToken()
            if (token.isNullOrBlank()) {
                _cloudConnected.value = false
                _statusMessage.value = "Please connect your cloud account first."
                return@launch
            }
            _isCloudBusy.value = true
            runCatching {
                val json = container.syncGateway.downloadData(preferences.value.backendBaseUrl, token)
                val verification = container.backupManager.verifyBackupJson(json)
                require(verification.isValid) { verification.errorMessage ?: "Cloud backup is invalid." }
                json to verification
            }.onSuccess { verified ->
                _pendingRestoreJson.value = verified
                _statusMessage.value = "Cloud backup is ready. Review the record counts and confirm Restore."
                onReady()
            }.onFailure {
                if (it.message?.contains("Session expired", ignoreCase = true) == true) {
                    cloudSessionStore.clearToken()
                    _cloudConnected.value = false
                }
                _statusMessage.value = "Could not download cloud backup: " + (it.message ?: "Please try again.")
            }
            _isCloudBusy.value = false
        }
    }

    fun sendCloudEmailBackup() {
        viewModelScope.launch {
            val token = cloudSessionStore.readToken()
            if (token.isNullOrBlank()) {
                _cloudConnected.value = false
                _statusMessage.value = "Please connect your cloud account first."
                return@launch
            }
            _isCloudBusy.value = true
            runCatching {
                container.syncGateway.sendEmailBackup(preferences.value.backendBaseUrl, token)
            }.onSuccess { message ->
                prefs.updateLastBackup(System.currentTimeMillis())
                _statusMessage.value = message
            }.onFailure {
                _statusMessage.value = "Email backup failed: " + (it.message ?: "Please try again.")
            }
            _isCloudBusy.value = false
        }
    }

    fun requestCloudEmailVerification(email: String) {
        if (!BuildConfig.BIZFLOW_EDITION) return
        clearOwnerAdminState()
        viewModelScope.launch {
            val token = cloudSessionStore.readToken()
            if (token.isNullOrBlank()) { _statusMessage.value = "Connect your cloud account first."; return@launch }
            _isCloudBusy.value = true
            runCatching { container.syncGateway.requestEmailVerification(preferences.value.backendBaseUrl, token, email) }
                .onSuccess { _statusMessage.value = it }
                .onFailure { _statusMessage.value = "Could not send verification code: " + (it.message ?: "Please try again.") }
            _isCloudBusy.value = false
        }
    }

    fun verifyCloudEmail(code: String) {
        if (!BuildConfig.BIZFLOW_EDITION) return
        viewModelScope.launch {
            val token = cloudSessionStore.readToken()
            if (token.isNullOrBlank()) { _statusMessage.value = "Connect your cloud account first."; return@launch }
            _isCloudBusy.value = true
            runCatching { container.syncGateway.verifyAccountEmail(preferences.value.backendBaseUrl, token, code) }
                .onSuccess {
                    _statusMessage.value = if (it) "Email verified. Owner access can now be checked." else "Email verification was not completed."
                    if (it) loadOwnerAdminPanel()
                }
                .onFailure { _statusMessage.value = "Email verification failed: " + (it.message ?: "Please try again.") }
            _isCloudBusy.value = false
        }
    }

    fun loadOwnerAdminPanel() {
        if (!BuildConfig.BIZFLOW_EDITION) {
            clearOwnerAdminState()
            return
        }
        viewModelScope.launch {
            val token = cloudSessionStore.readToken()
            if (token.isNullOrBlank()) { _isOwnerAdmin.value = false; return@launch }
            _isCloudBusy.value = true
            runCatching {
                val baseUrl = preferences.value.backendBaseUrl
                val overview = container.syncGateway.fetchAdminOverview(baseUrl, token)
                val users = container.syncGateway.fetchAdminUsers(baseUrl, token)
                val businesses = runCatching { container.syncGateway.fetchAdminBusinesses(baseUrl, token) }.getOrDefault(emptyList())
                val payments = container.syncGateway.fetchAdminPayments(baseUrl, token)
                // Tracker and audit panels are optional extensions. Their endpoint or
                // migration failures must never block the core Owner Admin dashboard.
                val tasks = runCatching { container.syncGateway.fetchTrackerTasks(baseUrl, token) }
                    .getOrDefault(emptyList())
                val summary = runCatching { container.syncGateway.fetchTrackerSummary(baseUrl, token) }
                    .getOrNull()
                val audit = runCatching { container.syncGateway.fetchAdminAuditEvents(baseUrl, token) }
                    .getOrDefault(emptyList())
                listOf(overview, users, businesses, payments, tasks, summary, audit)
            }.onSuccess {
                _adminOverview.value = it[0] as AdminOverview
                _adminUsers.value = it[1] as List<AdminUser>
                _adminBusinesses.value = it[2] as List<AdminBusiness>
                _adminPayments.value = it[3] as List<AdminPayment>
                _trackerTasks.value = it[4] as List<TrackerTask>
                _trackerSummary.value = it[5] as? TrackerSummary
                _adminAuditEvents.value = it[6] as List<AdminAuditEvent>
                _isOwnerAdmin.value = true
                _statusMessage.value = "Owner Admin Panel loaded securely."
            }.onFailure {
                _adminOverview.value = null
                _adminUsers.value = emptyList()
                _adminBusinesses.value = emptyList()
                _adminPayments.value = emptyList()
                _adminAuditEvents.value = emptyList()
                _trackerTasks.value = emptyList()
                _trackerSummary.value = null
                _isOwnerAdmin.value = false
                if (it.message?.contains("Verified owner administrator", ignoreCase = true) == true) {
                    _statusMessage.value = "Admin access was denied. Verify your cloud account email first, and make sure it is the approved owner email gayan86000@gmail.com. Then try Admin Access again."
                } else _statusMessage.value = "Admin access check failed: " + (it.message ?: "Please try again.")
            }
            _isCloudBusy.value = false
        }
    }

    fun refreshDevelopmentTracker() {
        if (!BuildConfig.BIZFLOW_EDITION) {
            _trackerTasks.value = emptyList()
            _trackerSummary.value = null
            return
        }
        viewModelScope.launch {
            val token = cloudSessionStore.readToken()
            if (token.isNullOrBlank() || !_isOwnerAdmin.value) return@launch
            _isCloudBusy.value = true
            runCatching {
                val baseUrl = preferences.value.backendBaseUrl
                Pair(container.syncGateway.fetchTrackerTasks(baseUrl, token), container.syncGateway.fetchTrackerSummary(baseUrl, token))
            }.onSuccess {
                _trackerTasks.value = it.first
                _trackerSummary.value = it.second
                _statusMessage.value = "Development Tracker refreshed."
            }.onFailure { _statusMessage.value = "Tracker refresh failed: " + (it.message ?: "Please try again.") }
            _isCloudBusy.value = false
        }
    }

    fun createDevelopmentTrackerMcpToken() {
        if (!BuildConfig.BIZFLOW_EDITION) return
        viewModelScope.launch {
            val token = cloudSessionStore.readToken()
            if (token.isNullOrBlank() || !_isOwnerAdmin.value) return@launch
            _isCloudBusy.value = true
            runCatching { container.syncGateway.createTrackerMcpToken(preferences.value.backendBaseUrl, token) }
                .onSuccess { _trackerMcpToken.value = it; _statusMessage.value = "One-time ChatGPT Tracker token created. Copy it now; it will not be shown again." }
                .onFailure { _statusMessage.value = "Could not create Tracker token: " + (it.message ?: "Please try again.") }
            _isCloudBusy.value = false
        }
    }

    fun revokeDevelopmentTrackerMcpToken() {
        if (!BuildConfig.BIZFLOW_EDITION) return
        viewModelScope.launch {
            val token = cloudSessionStore.readToken()
            if (token.isNullOrBlank() || !_isOwnerAdmin.value) return@launch
            _isCloudBusy.value = true
            runCatching { container.syncGateway.revokeTrackerMcpToken(preferences.value.backendBaseUrl, token) }
                .onSuccess { _trackerMcpToken.value = null; _statusMessage.value = "All active ChatGPT Tracker tokens for this owner were revoked." }
                .onFailure { _statusMessage.value = "Could not revoke Tracker token: " + (it.message ?: "Please try again.") }
            _isCloudBusy.value = false
        }
    }

    fun startDevelopmentTrackerTask(taskId: String) {
        if (!BuildConfig.BIZFLOW_EDITION) return
        viewModelScope.launch {
            val token = cloudSessionStore.readToken()
            if (token.isNullOrBlank() || !_isOwnerAdmin.value) return@launch
            _isCloudBusy.value = true
            runCatching {
                container.syncGateway.startTrackerTask(preferences.value.backendBaseUrl, token, taskId)
                container.syncGateway.fetchTrackerTasks(preferences.value.backendBaseUrl, token)
            }.onSuccess { _trackerTasks.value = it; _statusMessage.value = "Task moved to In Progress." }
                .onFailure { _statusMessage.value = "Could not start task: " + (it.message ?: "Please try again.") }
            _isCloudBusy.value = false
        }
    }

    fun updateDevelopmentTrackerTask(taskId: String, status: String, note: String) {
        if (!BuildConfig.BIZFLOW_EDITION) return
        viewModelScope.launch {
            val token = cloudSessionStore.readToken()
            if (token.isNullOrBlank() || !_isOwnerAdmin.value) return@launch
            if (note.isBlank()) { _statusMessage.value = "Add a note before changing a task status."; return@launch }
            _isCloudBusy.value = true
            runCatching {
                container.syncGateway.updateTrackerTaskStatus(preferences.value.backendBaseUrl, token, taskId, status, note)
                container.syncGateway.fetchTrackerTasks(preferences.value.backendBaseUrl, token)
            }.onSuccess { _trackerTasks.value = it; _statusMessage.value = "Tracker task status updated." }
                .onFailure { _statusMessage.value = "Could not update task: " + (it.message ?: "Please try again.") }
            _isCloudBusy.value = false
        }
    }

    fun reviewCustomerPayment(paymentId: String, approve: Boolean) {
        if (!BuildConfig.BIZFLOW_EDITION) return
        viewModelScope.launch {
            val token = cloudSessionStore.readToken()
            if (token.isNullOrBlank() || !_isOwnerAdmin.value) return@launch
            _isCloudBusy.value = true
            runCatching { container.syncGateway.reviewAdminPayment(preferences.value.backendBaseUrl, token, paymentId, approve) }
                .onSuccess { _statusMessage.value = if (approve) "Payment approved; Premium activated." else "Payment request rejected."; loadOwnerAdminPanel() }
                .onFailure { _statusMessage.value = "Could not review payment: " + (it.message ?: "Please try again.") }
            _isCloudBusy.value = false
        }
    }

    fun setCustomerPremium(userId: String, active: Boolean) {
        if (!BuildConfig.BIZFLOW_EDITION) return
        viewModelScope.launch {
            val token = cloudSessionStore.readToken()
            if (token.isNullOrBlank() || !_isOwnerAdmin.value) return@launch
            _isCloudBusy.value = true
            runCatching { container.syncGateway.setAdminPremium(preferences.value.backendBaseUrl, token, userId, active) }
                .onSuccess { _statusMessage.value = if (active) "Premium activated for selected account." else "Premium deactivated for selected account."; loadOwnerAdminPanel() }
                .onFailure { _statusMessage.value = "Could not update Premium: " + (it.message ?: "Please try again.") }
            _isCloudBusy.value = false
        }
    }

    fun regenerateCustomerPremiumCode(userId: String) {
        if (!BuildConfig.BIZFLOW_EDITION) return
        viewModelScope.launch {
            val token = cloudSessionStore.readToken()
            if (token.isNullOrBlank() || !_isOwnerAdmin.value) return@launch
            _isCloudBusy.value = true
            runCatching { container.syncGateway.regenerateAdminPremiumCode(preferences.value.backendBaseUrl, token, userId) }
                .onSuccess { code ->
                    _statusMessage.value = "New Premium code generated: " + code
                    loadOwnerAdminPanel()
                }
                .onFailure { _statusMessage.value = "Could not generate Premium code: " + (it.message ?: "Please try again.") }
            _isCloudBusy.value = false
        }
    }

    fun resetCustomerTrial(userId: String) {
        if (!BuildConfig.BIZFLOW_EDITION) return
        viewModelScope.launch {
            val token = cloudSessionStore.readToken()
            if (token.isNullOrBlank() || !_isOwnerAdmin.value) return@launch
            _isCloudBusy.value = true
            runCatching { container.syncGateway.resetAdminTrial(preferences.value.backendBaseUrl, token, userId) }
                .onSuccess { _statusMessage.value = "Trial eligibility reset for selected account."; loadOwnerAdminPanel() }
                .onFailure { _statusMessage.value = "Could not reset trial: " + (it.message ?: "Please try again.") }
            _isCloudBusy.value = false
        }
    }

    fun logoutCloudAccount() {
        clearOwnerAdminState()
        viewModelScope.launch {
            // Read the credential, then clear local authentication before making a network
            // request so Logout also works promptly when the phone is offline.
            val token = runCatching { cloudSessionStore.readToken() }.getOrNull()
            runCatching { cloudSessionStore.clearToken() }
            runCatching { cloudSessionStore.clearRefreshToken() }
            runCatching { prefs.setCloudUsername("") }
            _cloudConnected.value = false
            _subscriptionSnapshot.value = null
            subscriptionServerTimeAtVerification = null
            subscriptionVerifiedAtElapsedRealtime = null
            _statusMessage.value = "Cloud account disconnected. Local app data is unchanged."

            if (!token.isNullOrBlank()) {
                runCatching { container.syncGateway.logout(preferences.value.backendBaseUrl, token) }
            }
        }
    }

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            container.backupManager.exportBackupToUri(uri)
                .onSuccess {
                    prefs.updateLastBackup(System.currentTimeMillis())
                    _statusMessage.value = "Backup saved successfully."
                }
                .onFailure {
                    _statusMessage.value = "Backup failed: ${it.message}"
                }
        }
    }

    fun prepareShareBackup(onReady: (File, String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                val file = container.backupManager.exportBackupToCacheFile()
                prefs.updateLastBackup(System.currentTimeMillis())
                file
            }.onSuccess { file ->
                onReady(file, businessProfile.value.businessName)
            }.onFailure {
                _statusMessage.value = "Unable to prepare backup file: ${it.message}"
            }
        }
    }

    fun verifyBackupForRestore(uri: Uri) {
        viewModelScope.launch {
            val (json, result) = container.backupManager.readAndVerifyBackup(uri)
            if (result.isValid && json != null) {
                _pendingRestoreJson.value = json to result
            } else {
                _statusMessage.value = result.errorMessage ?: "Invalid backup file."
            }
        }
    }

    fun confirmRestoreBackup() {
        val pending = _pendingRestoreJson.value ?: return
        viewModelScope.launch {
            container.backupManager.restoreFromBackupJson(pending.first)
                .onSuccess { res ->
                    _pendingRestoreJson.value = null
                    _statusMessage.value =
                        "Restored ${res.invoiceCount} invoices, ${res.quotationCount} quotations, ${res.customerCount} customers, and ${res.employeeCount} employees."
                }
                .onFailure {
                    _pendingRestoreJson.value = null
                    _statusMessage.value = "Restore failed: ${it.message}"
                }
        }
    }

    fun cancelRestoreBackup() {
        _pendingRestoreJson.value = null
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = MainViewModel(container) as T
    }
}
