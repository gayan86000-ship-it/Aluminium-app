package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.CustomerEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.InvoiceItemEntity
import com.example.data.local.InvoiceWithDetails
import com.example.data.local.QuotationEntity
import com.example.data.local.QuotationItemEntity
import com.example.data.local.QuotationWithDetails
import com.example.data.local.PurchaseOrderEntity
import com.example.data.local.PurchaseOrderItemEntity
import com.example.data.sync.VerifiedDocumentType
import com.example.data.sync.PublicDocumentVerification
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.security.MessageDigest

enum class DocumentFilterType {
    ALL, INVOICES, QUOTATIONS
}

data class DocumentHistoryFilter(
    val query: String = "",
    val type: DocumentFilterType = DocumentFilterType.ALL,
    val startDateMillis: Long? = null,
    val endDateMillis: Long? = null
)

class DocumentsViewModel(private val container: AppContainer) : ViewModel() {
    private val repository = container.repository

    val allInvoices: StateFlow<List<InvoiceWithDetails>> = repository.allInvoices
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allQuotations: StateFlow<List<QuotationWithDetails>> = repository.allQuotations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allCustomers: StateFlow<List<CustomerEntity>> = repository.allCustomers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _filter = MutableStateFlow(DocumentHistoryFilter())
    val filter: StateFlow<DocumentHistoryFilter> = _filter.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _isGeneratingFile = MutableStateFlow(false)
    val isGeneratingFile: StateFlow<Boolean> = _isGeneratingFile.asStateFlow()
    private val _verificationResult = MutableStateFlow<PublicDocumentVerification?>(null)
    val verificationResult: StateFlow<PublicDocumentVerification?> = _verificationResult.asStateFlow()
    private val _isVerifyingQr = MutableStateFlow(false)
    val isVerifyingQr: StateFlow<Boolean> = _isVerifyingQr.asStateFlow()

    fun verifyDocumentQr(value: String) {
        viewModelScope.launch {
            _isVerifyingQr.value = true
            _verificationResult.value = null
            runCatching {
                val baseUrl = container.preferencesManager.preferencesFlow.first().backendBaseUrl
                container.syncGateway.verifyDocumentQr(baseUrl, value.trim())
            }.onSuccess { _verificationResult.value = it }
                .onFailure { _verificationResult.value = PublicDocumentVerification(verified = false, error = it.message ?: "Could not verify this QR code.") }
            _isVerifyingQr.value = false
        }
    }

    fun clearQrVerification() {
        _verificationResult.value = null
    }

    val filteredInvoices: StateFlow<List<InvoiceWithDetails>> = combine(allInvoices, _filter) { list, f ->
        if (f.type == DocumentFilterType.QUOTATIONS) return@combine emptyList()
        val q = f.query.trim().lowercase()
        list.filter { item ->
            val inv = item.invoice
            val matchesQuery = q.isEmpty() ||
                inv.invoiceNumber.lowercase().contains(q) ||
                inv.customerName.lowercase().contains(q) ||
                inv.projectName.lowercase().contains(q)
            val matchesStart = f.startDateMillis == null || inv.invoiceDateMillis >= f.startDateMillis
            val matchesEnd = f.endDateMillis == null || inv.invoiceDateMillis <= f.endDateMillis + 86_399_999L
            matchesQuery && matchesStart && matchesEnd
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredQuotations: StateFlow<List<QuotationWithDetails>> = combine(allQuotations, _filter) { list, f ->
        if (f.type == DocumentFilterType.INVOICES) return@combine emptyList()
        val q = f.query.trim().lowercase()
        list.filter { item ->
            val qt = item.quotation
            val matchesQuery = q.isEmpty() ||
                qt.quotationNumber.lowercase().contains(q) ||
                qt.customerName.lowercase().contains(q) ||
                qt.projectName.lowercase().contains(q)
            val matchesStart = f.startDateMillis == null || qt.quotationDateMillis >= f.startDateMillis
            val matchesEnd = f.endDateMillis == null || qt.quotationDateMillis <= f.endDateMillis + 86_399_999L
            matchesQuery && matchesStart && matchesEnd
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun observeInvoice(id: Long): Flow<InvoiceWithDetails?> = repository.observeInvoice(id)

    fun observeQuotation(id: Long): Flow<QuotationWithDetails?> = repository.observeQuotation(id)

    suspend fun loadInvoice(id: Long): InvoiceWithDetails? = repository.getInvoice(id)

    suspend fun loadQuotation(id: Long): QuotationWithDetails? = repository.getQuotation(id)

    fun updateQuery(query: String) {
        _filter.value = _filter.value.copy(query = query)
    }

    fun updateTypeFilter(type: DocumentFilterType) {
        _filter.value = _filter.value.copy(type = type)
    }

    fun updateDateRange(startMillis: Long?, endMillis: Long?) {
        _filter.value = _filter.value.copy(startDateMillis = startMillis, endDateMillis = endMillis)
    }

    fun clearDateRange() {
        _filter.value = _filter.value.copy(startDateMillis = null, endDateMillis = null)
    }

    fun saveInvoice(
        invoice: InvoiceEntity,
        items: List<InvoiceItemEntity>,
        canCreateBeyondFreeLimit: Boolean,
        onSaved: (Long) -> Unit
    ) {
        viewModelScope.launch {
            runCatching { repository.saveInvoice(invoice, items, canCreateBeyondFreeLimit) }
                .onSuccess { id ->
                    _message.value = "Invoice #${invoice.invoiceNumber} saved."
                    onSaved(id)
                }
                .onFailure {
                    _message.value = "Failed to save invoice: ${it.message}"
                }
        }
    }

    fun deleteInvoice(invoiceId: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteInvoice(invoiceId)
            _message.value = "Invoice deleted."
            onDeleted()
        }
    }

    fun recordPayment(
        invoiceId: Long,
        amount: Double,
        dateMillis: Long,
        method: String,
        notes: String
    ) {
        viewModelScope.launch {
            repository.recordInvoicePayment(invoiceId, amount, dateMillis, method, notes)
                .onSuccess { _message.value = "Payment recorded." }
                .onFailure { _message.value = it.message ?: "Invalid payment." }
        }
    }

    fun deletePayment(invoiceId: Long, paymentId: Long) {
        viewModelScope.launch {
            repository.deleteInvoicePayment(invoiceId, paymentId)
            _message.value = "Payment entry removed."
        }
    }

    fun saveQuotation(
        quotation: QuotationEntity,
        items: List<QuotationItemEntity>,
        canCreateBeyondFreeLimit: Boolean,
        onSaved: (Long) -> Unit
    ) {
        viewModelScope.launch {
            runCatching { repository.saveQuotation(quotation, items, canCreateBeyondFreeLimit) }
                .onSuccess { id ->
                    _message.value = "Quotation #${quotation.quotationNumber} saved."
                    onSaved(id)
                }
                .onFailure {
                    _message.value = "Failed to save quotation: ${it.message}"
                }
        }
    }

    fun deleteQuotation(quotationId: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteQuotation(quotationId)
            _message.value = "Quotation deleted."
            onDeleted()
        }
    }

    private suspend fun ensureDocumentQr(
        businessId: Int,
        type: VerifiedDocumentType,
        documentId: Long,
        documentRevision: Long
    ): String? {
        val session = container.cloudSessionStore.readToken()
        if (session.isNullOrBlank()) {
            _message.value = "Document exported without a verification QR. Connect a BizFlow cloud account and sync to enable QR verification."
            return null
        }
        val accountScope = MessageDigest.getInstance("SHA-256")
            .digest(session.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val key = "${accountScope}_${businessId}_${type.apiValue}_${documentId}_${documentRevision}"
        container.cloudSessionStore.readDocumentQrUrl(key)?.let { return it }
        return runCatching {
            val baseUrl = container.preferencesManager.preferencesFlow.first().backendBaseUrl
            val apiHost = java.net.URI(baseUrl).host?.lowercase()
            require(apiHost == "bizflow-erp-staging-api.gayan86000.workers.dev") {
                "QR verification is disabled until BizFlow has its own production API. The configured Alawala Aluminium API must not receive BizFlow document backups."
            }
            val backupJson = container.backupManager.createBackupJsonString()
            container.syncGateway.uploadData(baseUrl, session, backupJson)
            val registration = container.syncGateway.issueDocumentVerification(baseUrl, session, businessId, type, documentId)
            container.cloudSessionStore.saveDocumentQrUrl(key, registration.verificationUrl, registration.expiresAtMillis)
            registration.verificationUrl
        }.onFailure {
            _message.value = "Document exported without QR because cloud verification is unavailable: ${it.message ?: "Please sync and try again."}"
        }.getOrNull()
    }

    fun generateInvoicePdf(details: InvoiceWithDetails, onReady: (File) -> Unit) {
        viewModelScope.launch {
            _isGeneratingFile.value = true
            runCatching {
                val profile = container.database.businessProfileDao().getProfileById(details.invoice.businessId) ?: container.repository.businessProfile.first()
                val design = container.preferencesManager.preferencesFlow.first().invoiceDesign
                container.pdfGenerator.generateInvoicePdf(details, profile, design, ensureDocumentQr(details.invoice.businessId, VerifiedDocumentType.INVOICE, details.invoice.id, details.invoice.updatedAt))
            }.onSuccess { file ->
                _isGeneratingFile.value = false
                onReady(file)
            }.onFailure {
                _isGeneratingFile.value = false
                _message.value = "Failed to generate PDF: ${it.message}"
            }
        }
    }

    fun generateInvoiceJpg(details: InvoiceWithDetails, onReady: (File) -> Unit) {
        viewModelScope.launch {
            _isGeneratingFile.value = true
            runCatching {
                val profile = container.repository.businessProfile.first()
                val design = container.preferencesManager.preferencesFlow.first().invoiceDesign
                container.imageGenerator.generateInvoiceJpg(details, profile, design, ensureDocumentQr(details.invoice.businessId, VerifiedDocumentType.INVOICE, details.invoice.id, details.invoice.updatedAt))
            }.onSuccess { file ->
                _isGeneratingFile.value = false
                onReady(file)
            }.onFailure {
                _isGeneratingFile.value = false
                _message.value = "Failed to generate JPG image: ${it.message}"
            }
        }
    }

    fun generateQuotationPdf(details: QuotationWithDetails, onReady: (File) -> Unit) {
        viewModelScope.launch {
            _isGeneratingFile.value = true
            runCatching {
                val profile = container.database.businessProfileDao().getProfileById(details.quotation.businessId) ?: container.repository.businessProfile.first()
                val design = container.preferencesManager.preferencesFlow.first().quotationDesign
                container.pdfGenerator.generateQuotationPdf(details, profile, design, ensureDocumentQr(details.quotation.businessId, VerifiedDocumentType.QUOTATION, details.quotation.id, details.quotation.updatedAt))
            }.onSuccess { file ->
                _isGeneratingFile.value = false
                onReady(file)
            }.onFailure {
                _isGeneratingFile.value = false
                _message.value = "Failed to generate PDF: ${it.message}"
            }
        }
    }

    fun generateQuotationJpg(details: QuotationWithDetails, onReady: (File) -> Unit) {
        viewModelScope.launch {
            _isGeneratingFile.value = true
            runCatching {
                val profile = container.repository.businessProfile.first()
                val design = container.preferencesManager.preferencesFlow.first().quotationDesign
                container.imageGenerator.generateQuotationJpg(details, profile, design, ensureDocumentQr(details.quotation.businessId, VerifiedDocumentType.QUOTATION, details.quotation.id, details.quotation.updatedAt))
            }.onSuccess { file ->
                _isGeneratingFile.value = false
                onReady(file)
            }.onFailure {
                _isGeneratingFile.value = false
                _message.value = "Failed to generate JPG image: ${it.message}"
            }
        }
    }

    fun generatePurchaseOrderPdf(order: PurchaseOrderEntity, items: List<PurchaseOrderItemEntity>, onReady: (File) -> Unit) {
        viewModelScope.launch {
            _isGeneratingFile.value = true
            runCatching {
                val profile = container.database.businessProfileDao().getProfileById(order.businessId)
                    ?: container.repository.businessProfile.first()
                val qr = ensureDocumentQr(order.businessId, VerifiedDocumentType.PURCHASE_ORDER, order.id, order.updatedAtMillis)
                container.pdfGenerator.generatePurchaseOrderPdf(order, items, profile, qr)
            }.onSuccess { _isGeneratingFile.value = false; onReady(it) }
                .onFailure { _isGeneratingFile.value = false; _message.value = "Purchase Order PDF failed: ${it.message}" }
        }
    }

    fun generatePurchaseOrderJpg(order: PurchaseOrderEntity, items: List<PurchaseOrderItemEntity>, onReady: (File) -> Unit) {
        viewModelScope.launch {
            _isGeneratingFile.value = true
            runCatching {
                val profile = container.database.businessProfileDao().getProfileById(order.businessId)
                    ?: container.repository.businessProfile.first()
                val qr = ensureDocumentQr(order.businessId, VerifiedDocumentType.PURCHASE_ORDER, order.id, order.updatedAtMillis)
                container.imageGenerator.generatePurchaseOrderJpg(order, items, profile, qr)
            }.onSuccess { _isGeneratingFile.value = false; onReady(it) }
                .onFailure { _isGeneratingFile.value = false; _message.value = "Purchase Order JPG failed: ${it.message}" }
        }
    }

    fun clearMessage() {
        _message.value = null
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = DocumentsViewModel(container) as T
    }
}
