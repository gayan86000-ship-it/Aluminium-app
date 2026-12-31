package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BusinessProfileDao {
    @Query("SELECT * FROM business_profile ORDER BY id ASC")
    fun observeAllProfiles(): Flow<List<BusinessProfileEntity>>

    @Query("SELECT * FROM business_profile ORDER BY id ASC")
    suspend fun getAllProfiles(): List<BusinessProfileEntity>

    @Query("SELECT COALESCE(MAX(id), 0) + 1 FROM business_profile")
    suspend fun nextProfileId(): Int

    @Query("SELECT * FROM business_profile WHERE id = :businessId")
    suspend fun getProfileById(businessId: Int): BusinessProfileEntity?

    @Query("SELECT * FROM business_profile WHERE id = 1")
    fun observeProfile(): Flow<BusinessProfileEntity?>

    @Query("SELECT * FROM business_profile WHERE id = 1")
    suspend fun getProfile(): BusinessProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: BusinessProfileEntity)

    @Query("DELETE FROM business_profile")
    suspend fun deleteAllProfiles()
}

@Dao
interface CustomerDao {
    @Query("SELECT * FROM customers WHERE businessId = :businessId ORDER BY name COLLATE NOCASE ASC")
    fun observeCustomersForBusiness(businessId: Int): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers WHERE businessId = :businessId ORDER BY name COLLATE NOCASE ASC")
    suspend fun getCustomersForBusiness(businessId: Int): List<CustomerEntity>

    @Query("SELECT * FROM customers ORDER BY name COLLATE NOCASE ASC")
    fun observeAllCustomers(): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAllCustomers(): List<CustomerEntity>

    @Query("SELECT * FROM customers WHERE id = :id AND businessId = :businessId")
    fun observeCustomerByBusiness(id: Long, businessId: Int): Flow<CustomerEntity?>

    @Query("SELECT * FROM customers WHERE id = :id AND businessId = :businessId")
    suspend fun getCustomerByBusiness(id: Long, businessId: Int): CustomerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomer(customer: CustomerEntity): Long

    @Update
    suspend fun updateCustomer(customer: CustomerEntity)

    @Delete
    suspend fun deleteCustomer(customer: CustomerEntity)

    @Query("DELETE FROM customers WHERE id = :id")
    suspend fun deleteCustomerById(id: Long)

    @Query("DELETE FROM customers WHERE id = :id AND businessId = :businessId")
    suspend fun deleteCustomerForBusiness(id: Long, businessId: Int)

    @Query("DELETE FROM customers")
    suspend fun deleteAll()
}

@Dao
interface InvoiceDao {
    @Transaction
    @Query("SELECT * FROM invoices WHERE businessId = :businessId ORDER BY invoiceDateMillis DESC, id DESC")
    fun observeInvoicesForBusiness(businessId: Int): Flow<List<InvoiceWithDetails>>

    @Query("SELECT * FROM invoices WHERE businessId = :businessId ORDER BY invoiceDateMillis DESC, id DESC")
    suspend fun getInvoicesForBusiness(businessId: Int): List<InvoiceEntity>

    @Query("SELECT COUNT(*) FROM invoices WHERE businessId = :businessId AND createdAt >= :startMillis AND createdAt < :endMillis")
    suspend fun countCreatedInvoicesForBusiness(businessId: Int, startMillis: Long, endMillis: Long): Int

    @Transaction
    @Query("SELECT * FROM invoices ORDER BY invoiceDateMillis DESC, id DESC")
    fun observeAllInvoicesWithDetails(): Flow<List<InvoiceWithDetails>>

    @Transaction
    @Query("SELECT * FROM invoices WHERE id = :id AND businessId = :businessId")
    fun observeInvoiceForBusiness(id: Long, businessId: Int): Flow<InvoiceWithDetails?>

    @Transaction
    @Query("SELECT * FROM invoices WHERE id = :id AND businessId = :businessId")
    suspend fun getInvoiceForBusiness(id: Long, businessId: Int): InvoiceWithDetails?

    @Transaction
    @Query("SELECT * FROM invoices WHERE customerId = :customerId AND businessId = :businessId ORDER BY invoiceDateMillis DESC")
    fun observeInvoicesForCustomerAndBusiness(customerId: Long, businessId: Int): Flow<List<InvoiceWithDetails>>

    @Query("SELECT * FROM invoices ORDER BY id ASC")
    suspend fun getAllInvoices(): List<InvoiceEntity>

    @Query("SELECT * FROM invoice_items ORDER BY invoiceId ASC, sortOrder ASC")
    suspend fun getAllInvoiceItems(): List<InvoiceItemEntity>

    @Query("SELECT * FROM invoice_payments ORDER BY invoiceId ASC, paymentDateMillis DESC")
    suspend fun getAllInvoicePayments(): List<InvoicePaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInvoice(invoice: InvoiceEntity): Long

    @Update
    suspend fun updateInvoice(invoice: InvoiceEntity)

    @Query("DELETE FROM invoices WHERE id = :id")
    suspend fun deleteInvoiceById(id: Long)
    @Query("DELETE FROM invoices WHERE id = :id AND businessId = :businessId")
    suspend fun deleteInvoiceForBusiness(id: Long, businessId: Int)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<InvoiceItemEntity>)

    @Query("DELETE FROM invoice_items WHERE invoiceId = :invoiceId")
    suspend fun deleteItemsByInvoiceId(invoiceId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: InvoicePaymentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayments(payments: List<InvoicePaymentEntity>)

    @Query("SELECT * FROM invoice_payments WHERE invoiceId = :invoiceId ORDER BY paymentDateMillis DESC")
    suspend fun getPaymentsForInvoice(invoiceId: Long): List<InvoicePaymentEntity>

    @Query("DELETE FROM invoice_payments WHERE id = :paymentId")
    suspend fun deletePaymentById(paymentId: Long)

    @Query("SELECT * FROM invoice_payments WHERE invoiceId = :invoiceId AND businessId = :businessId ORDER BY paymentDateMillis DESC")
    suspend fun getPaymentsForInvoiceBusiness(invoiceId: Long, businessId: Int): List<InvoicePaymentEntity>
    @Query("DELETE FROM invoice_payments WHERE id = :paymentId AND businessId = :businessId")
    suspend fun deletePaymentForBusiness(paymentId: Long, businessId: Int)
    @Query("DELETE FROM invoice_items WHERE invoiceId = :invoiceId AND businessId = :businessId")
    suspend fun deleteItemsForInvoiceBusiness(invoiceId: Long, businessId: Int)

    @Query("DELETE FROM invoices")
    suspend fun deleteAllInvoices()
}

@Dao
interface QuotationDao {
    @Transaction
    @Query("SELECT * FROM quotations WHERE businessId = :businessId ORDER BY quotationDateMillis DESC, id DESC")
    fun observeQuotationsForBusiness(businessId: Int): Flow<List<QuotationWithDetails>>

    @Query("SELECT * FROM quotations WHERE businessId = :businessId ORDER BY quotationDateMillis DESC, id DESC")
    suspend fun getQuotationsForBusiness(businessId: Int): List<QuotationEntity>

    @Query("SELECT COUNT(*) FROM quotations WHERE businessId = :businessId AND createdAt >= :startMillis AND createdAt < :endMillis")
    suspend fun countCreatedQuotationsForBusiness(businessId: Int, startMillis: Long, endMillis: Long): Int

    @Transaction
    @Query("SELECT * FROM quotations ORDER BY quotationDateMillis DESC, id DESC")
    fun observeAllQuotationsWithDetails(): Flow<List<QuotationWithDetails>>

    @Transaction
    @Query("SELECT * FROM quotations WHERE id = :id AND businessId = :businessId")
    fun observeQuotationForBusiness(id: Long, businessId: Int): Flow<QuotationWithDetails?>

    @Transaction
    @Query("SELECT * FROM quotations WHERE id = :id AND businessId = :businessId")
    suspend fun getQuotationForBusiness(id: Long, businessId: Int): QuotationWithDetails?

    @Transaction
    @Query("SELECT * FROM quotations WHERE customerId = :customerId AND businessId = :businessId ORDER BY quotationDateMillis DESC")
    fun observeQuotationsForCustomerAndBusiness(customerId: Long, businessId: Int): Flow<List<QuotationWithDetails>>

    @Query("SELECT * FROM quotations ORDER BY id ASC")
    suspend fun getAllQuotations(): List<QuotationEntity>

    @Query("SELECT * FROM quotation_items ORDER BY quotationId ASC, sortOrder ASC")
    suspend fun getAllQuotationItems(): List<QuotationItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuotation(quotation: QuotationEntity): Long

    @Update
    suspend fun updateQuotation(quotation: QuotationEntity)

    @Query("DELETE FROM quotations WHERE id = :id")
    suspend fun deleteQuotationById(id: Long)
    @Query("DELETE FROM quotations WHERE id = :id AND businessId = :businessId")
    suspend fun deleteQuotationForBusiness(id: Long, businessId: Int)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<QuotationItemEntity>)

    @Query("DELETE FROM quotation_items WHERE quotationId = :quotationId")
    suspend fun deleteItemsByQuotationId(quotationId: Long)

    @Query("DELETE FROM quotation_items WHERE quotationId = :quotationId AND businessId = :businessId")
    suspend fun deleteItemsForQuotationBusiness(quotationId: Long, businessId: Int)

    @Query("DELETE FROM quotations")
    suspend fun deleteAllQuotations()
}

@Dao
interface EmployeeDao {
    @Query("SELECT * FROM employees ORDER BY isActive DESC, name COLLATE NOCASE ASC")
    fun observeAllEmployees(): Flow<List<EmployeeEntity>>

    @Query("SELECT * FROM employees ORDER BY id ASC")
    suspend fun getAllEmployees(): List<EmployeeEntity>

    @Query("SELECT * FROM employees WHERE id = :id")
    fun observeEmployeeById(id: Long): Flow<EmployeeEntity?>

    @Query("SELECT * FROM employees WHERE id = :id")
    suspend fun getEmployeeById(id: Long): EmployeeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEmployee(employee: EmployeeEntity): Long

    @Update
    suspend fun updateEmployee(employee: EmployeeEntity)

    @Query("DELETE FROM employees WHERE id = :id")
    suspend fun deleteEmployeeById(id: Long)

    @Query("DELETE FROM employees")
    suspend fun deleteAll()

    @Query("SELECT * FROM employees WHERE businessId = :businessId ORDER BY isActive DESC, name COLLATE NOCASE ASC")
    fun observeEmployeesForBusiness(businessId: Int): Flow<List<EmployeeEntity>>
    @Query("SELECT * FROM employees WHERE id = :id AND businessId = :businessId")
    fun observeEmployeeForBusiness(id: Long, businessId: Int): Flow<EmployeeEntity?>
    @Query("SELECT * FROM employees WHERE id = :id AND businessId = :businessId")
    suspend fun getEmployeeForBusiness(id: Long, businessId: Int): EmployeeEntity?
    @Query("DELETE FROM employees WHERE id = :id AND businessId = :businessId")
    suspend fun deleteEmployeeForBusiness(id: Long, businessId: Int)
}

@Dao
interface AttendanceDao {
    @Query("SELECT * FROM attendance ORDER BY workDateMillis DESC, employeeNameSnapshot ASC")
    fun observeAllAttendance(): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance WHERE year = :year AND month = :month ORDER BY workDateMillis ASC, employeeNameSnapshot ASC")
    fun observeAttendanceByMonth(year: Int, month: Int): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance WHERE employeeId = :employeeId AND year = :year AND month = :month ORDER BY workDateMillis ASC")
    fun observeEmployeeMonthlyAttendance(employeeId: Long, year: Int, month: Int): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance WHERE employeeId = :employeeId ORDER BY workDateMillis DESC")
    fun observeAttendanceForEmployee(employeeId: Long): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance WHERE workDateIso = :workDateIso ORDER BY employeeNameSnapshot ASC")
    fun observeAttendanceByDate(workDateIso: String): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance WHERE employeeId = :employeeId AND workDateIso = :workDateIso LIMIT 1")
    suspend fun getAttendanceByEmployeeAndDate(employeeId: Long, workDateIso: String): AttendanceEntity?

    @Query("SELECT * FROM attendance WHERE id = :id")
    suspend fun getAttendanceById(id: Long): AttendanceEntity?

    @Query("SELECT * FROM attendance ORDER BY id ASC")
    suspend fun getAllAttendance(): List<AttendanceEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAttendance(attendance: AttendanceEntity): Long

    @Update
    suspend fun updateAttendance(attendance: AttendanceEntity)

    @Query("DELETE FROM attendance WHERE id = :id")
    suspend fun deleteAttendanceById(id: Long)

    @Query("DELETE FROM attendance")
    suspend fun deleteAll()

    @Query("SELECT * FROM attendance WHERE businessId = :businessId ORDER BY workDateMillis DESC, employeeNameSnapshot ASC")
    fun observeAttendanceForBusiness(businessId: Int): Flow<List<AttendanceEntity>>
    @Query("SELECT * FROM attendance WHERE businessId = :businessId AND workDateIso = :workDateIso ORDER BY employeeNameSnapshot ASC")
    fun observeAttendanceDateForBusiness(businessId: Int, workDateIso: String): Flow<List<AttendanceEntity>>
    @Query("SELECT * FROM attendance WHERE businessId = :businessId AND year = :year AND month = :month ORDER BY workDateMillis ASC, employeeNameSnapshot ASC")
    fun observeAttendanceMonthForBusiness(businessId: Int, year: Int, month: Int): Flow<List<AttendanceEntity>>
    @Query("SELECT * FROM attendance WHERE businessId = :businessId AND employeeId = :employeeId AND year = :year AND month = :month ORDER BY workDateMillis ASC")
    fun observeEmployeeMonthForBusiness(businessId: Int, employeeId: Long, year: Int, month: Int): Flow<List<AttendanceEntity>>
    @Query("SELECT * FROM attendance WHERE businessId = :businessId AND employeeId = :employeeId ORDER BY workDateMillis DESC")
    fun observeEmployeeAttendanceForBusiness(businessId: Int, employeeId: Long): Flow<List<AttendanceEntity>>
    @Query("SELECT * FROM attendance WHERE businessId = :businessId AND employeeId = :employeeId AND workDateIso = :workDateIso LIMIT 1")
    suspend fun getAttendanceForEmployeeDate(businessId: Int, employeeId: Long, workDateIso: String): AttendanceEntity?
    @Query("SELECT * FROM attendance WHERE id = :id AND businessId = :businessId")
    suspend fun getAttendanceForBusiness(id: Long, businessId: Int): AttendanceEntity?
    @Query("SELECT * FROM attendance WHERE businessId = :businessId ORDER BY id ASC")
    suspend fun getAttendanceForBusiness(businessId: Int): List<AttendanceEntity>
    @Query("DELETE FROM attendance WHERE id = :id AND businessId = :businessId")
    suspend fun deleteAttendanceForBusiness(id: Long, businessId: Int)
}

@Dao
interface FinanceDao {
    @Query("SELECT * FROM finance_transactions WHERE businessId = :businessId ORDER BY transactionDateMillis DESC, id DESC")
    fun observeTransactionsForBusiness(businessId: Int): Flow<List<FinanceTransactionEntity>>

    @Query("SELECT * FROM finance_transactions WHERE businessId = :businessId ORDER BY id ASC")
    suspend fun getTransactionsForBusiness(businessId: Int): List<FinanceTransactionEntity>

    @Query("SELECT * FROM finance_transactions ORDER BY transactionDateMillis DESC, id DESC")
    fun observeAllTransactions(): Flow<List<FinanceTransactionEntity>>

    @Query("SELECT * FROM finance_transactions ORDER BY id ASC")
    suspend fun getAllTransactions(): List<FinanceTransactionEntity>

    @Query("SELECT * FROM finance_transactions WHERE id = :id")
    suspend fun getTransactionById(id: Long): FinanceTransactionEntity?

    @Query("SELECT * FROM finance_transactions WHERE id = :id AND businessId = :businessId")
    suspend fun getTransactionForBusiness(id: Long, businessId: Int): FinanceTransactionEntity?

    @Query("SELECT * FROM finance_transactions WHERE linkedInvoiceId = :invoiceId AND linkedInvoicePaymentId IS NULL AND isAutoLinked = 1 LIMIT 1")
    suspend fun getLinkedInvoiceAdvanceTx(invoiceId: Long): FinanceTransactionEntity?

    @Query("SELECT * FROM finance_transactions WHERE linkedInvoicePaymentId = :paymentId LIMIT 1")
    suspend fun getLinkedInvoicePaymentTx(paymentId: Long): FinanceTransactionEntity?

    @Query("SELECT * FROM finance_transactions WHERE linkedAttendanceId = :attendanceId LIMIT 1")
    suspend fun getLinkedAttendanceTx(attendanceId: Long): FinanceTransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(tx: FinanceTransactionEntity): Long

    @Update
    suspend fun updateTransaction(tx: FinanceTransactionEntity)

    @Query("DELETE FROM finance_transactions WHERE id = :id")
    suspend fun deleteTransactionById(id: Long)

    @Query("DELETE FROM finance_transactions WHERE linkedInvoiceId = :invoiceId AND isAutoLinked = 1")
    suspend fun deleteAutoLinkedByInvoiceId(invoiceId: Long)

    @Query("DELETE FROM finance_transactions WHERE linkedInvoicePaymentId = :paymentId")
    suspend fun deleteAutoLinkedByPaymentId(paymentId: Long)

    @Query("DELETE FROM finance_transactions WHERE linkedAttendanceId = :attendanceId")
    suspend fun deleteAutoLinkedByAttendanceId(attendanceId: Long)

    @Query("DELETE FROM finance_transactions")
    suspend fun deleteAll()

    @Query("SELECT * FROM finance_transactions WHERE businessId = :businessId AND linkedInvoiceId = :invoiceId AND linkedInvoicePaymentId IS NULL AND isAutoLinked = 1 LIMIT 1")
    suspend fun getLinkedInvoiceAdvanceTxForBusiness(invoiceId: Long, businessId: Int): FinanceTransactionEntity?
    @Query("SELECT * FROM finance_transactions WHERE businessId = :businessId AND linkedInvoicePaymentId = :paymentId LIMIT 1")
    suspend fun getLinkedInvoicePaymentTxForBusiness(paymentId: Long, businessId: Int): FinanceTransactionEntity?
    @Query("SELECT * FROM finance_transactions WHERE businessId = :businessId AND linkedAttendanceId = :attendanceId LIMIT 1")
    suspend fun getLinkedAttendanceTxForBusiness(attendanceId: Long, businessId: Int): FinanceTransactionEntity?
    @Query("DELETE FROM finance_transactions WHERE id = :id AND businessId = :businessId")
    suspend fun deleteTransactionForBusiness(id: Long, businessId: Int)
    @Query("DELETE FROM finance_transactions WHERE businessId = :businessId AND linkedInvoiceId = :invoiceId AND isAutoLinked = 1")
    suspend fun deleteAutoLinkedInvoiceForBusiness(invoiceId: Long, businessId: Int)
    @Query("DELETE FROM finance_transactions WHERE businessId = :businessId AND linkedInvoicePaymentId = :paymentId")
    suspend fun deleteAutoLinkedPaymentForBusiness(paymentId: Long, businessId: Int)
    @Query("DELETE FROM finance_transactions WHERE businessId = :businessId AND linkedAttendanceId = :attendanceId")
    suspend fun deleteAutoLinkedAttendanceForBusiness(attendanceId: Long, businessId: Int)
}

@Dao
interface FinancialPositionDao {
    @Query("SELECT * FROM financial_position_items WHERE businessId = :businessId ORDER BY asOfDateMillis DESC, id DESC")
    fun observeForBusiness(businessId: Int): Flow<List<FinancialPositionItemEntity>>

    @Query("SELECT * FROM financial_position_items WHERE businessId = :businessId ORDER BY id ASC")
    suspend fun getForBusiness(businessId: Int): List<FinancialPositionItemEntity>

    @Query("SELECT * FROM financial_position_items WHERE id = :id AND businessId = :businessId")
    suspend fun getItemForBusiness(id: Long, businessId: Int): FinancialPositionItemEntity?

    @Query("SELECT * FROM financial_position_items ORDER BY asOfDateMillis DESC, id DESC")
    fun observeAll(): Flow<List<FinancialPositionItemEntity>>
    @Query("SELECT * FROM financial_position_items ORDER BY id ASC")
    suspend fun getAll(): List<FinancialPositionItemEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: FinancialPositionItemEntity): Long
    @Update
    suspend fun update(item: FinancialPositionItemEntity)
    @Query("DELETE FROM financial_position_items WHERE id = :id")
    suspend fun deleteById(id: Long)
    @Query("DELETE FROM financial_position_items")
    suspend fun deleteAll()
}


@Dao
interface BusinessOperationsDao {
    @Query("SELECT * FROM inventory_items ORDER BY name COLLATE NOCASE")
    fun observeInventory(): Flow<List<InventoryItemEntity>>
    @Query("SELECT * FROM inventory_items ORDER BY id")
    suspend fun getInventory(): List<InventoryItemEntity>
    @Query("SELECT * FROM inventory_items WHERE id = :id")
    suspend fun getInventoryItem(id: Long): InventoryItemEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInventoryItem(item: InventoryItemEntity): Long
    @Update
    suspend fun updateInventoryItem(item: InventoryItemEntity)
    @Query("DELETE FROM inventory_items WHERE id = :id")
    suspend fun deleteInventoryItem(id: Long)

    @Query("SELECT * FROM suppliers WHERE businessId = :businessId ORDER BY name COLLATE NOCASE")
    fun observeSuppliersForBusiness(businessId: Int): Flow<List<SupplierEntity>>
    @Query("SELECT * FROM suppliers WHERE businessId = :businessId ORDER BY name COLLATE NOCASE")
    suspend fun getSuppliersForBusiness(businessId: Int): List<SupplierEntity>

    @Query("SELECT * FROM suppliers WHERE id = :id AND businessId = :businessId")
    suspend fun getSupplierForBusiness(id: Long, businessId: Int): SupplierEntity?
    @Query("DELETE FROM suppliers WHERE id = :id AND businessId = :businessId")
    suspend fun deleteSupplierForBusiness(id: Long, businessId: Int)

    @Query("SELECT * FROM suppliers ORDER BY id")
    suspend fun getSuppliers(): List<SupplierEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSupplier(item: SupplierEntity): Long
    @Update
    suspend fun updateSupplier(item: SupplierEntity)
    @Query("DELETE FROM suppliers WHERE id = :id")
    suspend fun deleteSupplier(id: Long)

    @Query("SELECT * FROM projects ORDER BY updatedAt DESC, id DESC")
    fun observeProjects(): Flow<List<ProjectEntity>>
    @Query("SELECT * FROM projects ORDER BY id")
    suspend fun getProjects(): List<ProjectEntity>
    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun getProject(id: Long): ProjectEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(item: ProjectEntity): Long
    @Update
    suspend fun updateProject(item: ProjectEntity)
    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteProject(id: Long)

    @Query("SELECT * FROM project_costs ORDER BY costDateMillis DESC, id DESC")
    fun observeProjectCosts(): Flow<List<ProjectCostEntity>>
    @Query("SELECT * FROM project_costs ORDER BY id")
    suspend fun getProjectCosts(): List<ProjectCostEntity>
    @Query("SELECT * FROM project_costs WHERE projectId = :projectId ORDER BY costDateMillis DESC")
    fun observeCostsForProject(projectId: Long): Flow<List<ProjectCostEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProjectCost(item: ProjectCostEntity): Long
    @Update
    suspend fun updateProjectCost(item: ProjectCostEntity)
    @Query("DELETE FROM project_costs WHERE id = :id")
    suspend fun deleteProjectCost(id: Long)

    @Query("SELECT * FROM purchases ORDER BY purchaseDateMillis DESC, id DESC")
    fun observePurchases(): Flow<List<PurchaseEntity>>
    @Query("SELECT * FROM purchases ORDER BY id")
    suspend fun getPurchases(): List<PurchaseEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchase(item: PurchaseEntity): Long
    @Update
    suspend fun updatePurchase(item: PurchaseEntity)
    @Query("DELETE FROM purchases WHERE id = :id")
    suspend fun deletePurchase(id: Long)

    @Query("SELECT * FROM purchase_items ORDER BY purchaseId, id")
    suspend fun getPurchaseItems(): List<PurchaseItemEntity>
    @Query("SELECT * FROM purchase_items WHERE purchaseId = :purchaseId ORDER BY id")
    suspend fun getItemsForPurchase(purchaseId: Long): List<PurchaseItemEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchaseItems(items: List<PurchaseItemEntity>)
    @Query("DELETE FROM purchase_items WHERE purchaseId = :purchaseId")
    suspend fun deletePurchaseItems(purchaseId: Long)

    @Query("SELECT * FROM inventory_movements ORDER BY movementDateMillis DESC, id DESC")
    fun observeInventoryMovements(): Flow<List<InventoryMovementEntity>>
    @Query("SELECT * FROM inventory_movements ORDER BY id")
    suspend fun getInventoryMovements(): List<InventoryMovementEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInventoryMovement(item: InventoryMovementEntity): Long
    @Query("DELETE FROM inventory_movements WHERE id = :id")
    suspend fun deleteInventoryMovement(id: Long)

    @Query("SELECT * FROM business_reminders ORDER BY isCompleted ASC, dueAtMillis ASC")
    fun observeReminders(): Flow<List<BusinessReminderEntity>>
    @Query("SELECT * FROM business_reminders ORDER BY id")
    suspend fun getReminders(): List<BusinessReminderEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminder(item: BusinessReminderEntity): Long
    @Update
    suspend fun updateReminder(item: BusinessReminderEntity)
    @Query("DELETE FROM business_reminders WHERE id = :id")
    suspend fun deleteReminder(id: Long)

    @Query("SELECT * FROM business_assets WHERE businessId = :businessId ORDER BY name COLLATE NOCASE, id")
    fun observeAssetsForBusiness(businessId: Int): Flow<List<AssetEntity>>
    @Query("SELECT * FROM business_assets ORDER BY id")
    suspend fun getAssets(): List<AssetEntity>
    @Query("SELECT * FROM business_assets WHERE id = :id AND businessId = :businessId")
    suspend fun getAssetForBusiness(id: Long, businessId: Int): AssetEntity?
    @Query("SELECT * FROM business_assets WHERE businessId = :businessId AND assetCode = :assetCode COLLATE NOCASE AND id != :excludeId LIMIT 1")
    suspend fun findAssetCodeConflict(assetCode: String, businessId: Int, excludeId: Long): AssetEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAsset(item: AssetEntity): Long
    @Update
    suspend fun updateAsset(item: AssetEntity)
    @Query("DELETE FROM business_assets WHERE id = :id AND businessId = :businessId")
    suspend fun deleteAssetForBusiness(id: Long, businessId: Int)
    @Query("DELETE FROM business_assets")
    suspend fun deleteAllAssets()

    @Query("DELETE FROM purchase_items")
    suspend fun deleteAllPurchaseItems()
    @Query("DELETE FROM inventory_movements")
    suspend fun deleteAllInventoryMovements()
    @Query("DELETE FROM project_costs")
    suspend fun deleteAllProjectCosts()
    @Query("DELETE FROM business_reminders")
    suspend fun deleteAllReminders()
    @Query("DELETE FROM purchases")
    suspend fun deleteAllPurchases()
    @Query("DELETE FROM projects")
    suspend fun deleteAllProjects()
    @Query("DELETE FROM inventory_items")
    suspend fun deleteAllInventoryItems()
    @Query("DELETE FROM suppliers")
    suspend fun deleteAllSuppliers()

    @Query("SELECT * FROM inventory_items WHERE businessId = :businessId ORDER BY name COLLATE NOCASE")
    fun observeInventoryForBusiness(businessId: Int): Flow<List<InventoryItemEntity>>
    @Query("SELECT * FROM inventory_items WHERE businessId = :businessId ORDER BY id")
    suspend fun getInventoryForBusiness(businessId: Int): List<InventoryItemEntity>
    @Query("SELECT * FROM inventory_items WHERE id = :id AND businessId = :businessId")
    suspend fun getInventoryItemForBusiness(id: Long, businessId: Int): InventoryItemEntity?
    @Query("SELECT * FROM inventory_items WHERE businessId = :businessId AND barcode = :barcode COLLATE NOCASE AND barcode != '' LIMIT 1")
    suspend fun getInventoryItemByBarcodeForBusiness(barcode: String, businessId: Int): InventoryItemEntity?
    @Query("DELETE FROM inventory_items WHERE id = :id AND businessId = :businessId")
    suspend fun deleteInventoryItemForBusiness(id: Long, businessId: Int)

    @Query("SELECT * FROM projects WHERE businessId = :businessId ORDER BY updatedAt DESC, id DESC")
    fun observeProjectsForBusiness(businessId: Int): Flow<List<ProjectEntity>>
    @Query("SELECT * FROM projects WHERE businessId = :businessId ORDER BY id")
    suspend fun getProjectsForBusiness(businessId: Int): List<ProjectEntity>
    @Query("SELECT * FROM projects WHERE id = :id AND businessId = :businessId")
    suspend fun getProjectForBusiness(id: Long, businessId: Int): ProjectEntity?
    @Query("DELETE FROM projects WHERE id = :id AND businessId = :businessId")
    suspend fun deleteProjectForBusiness(id: Long, businessId: Int)

    @Query("SELECT * FROM project_costs WHERE businessId = :businessId ORDER BY costDateMillis DESC, id DESC")
    fun observeProjectCostsForBusiness(businessId: Int): Flow<List<ProjectCostEntity>>
    @Query("SELECT * FROM project_costs WHERE businessId = :businessId AND projectId = :projectId ORDER BY costDateMillis DESC")
    fun observeCostsForProjectBusiness(businessId: Int, projectId: Long): Flow<List<ProjectCostEntity>>
    @Query("SELECT * FROM project_costs WHERE id = :id AND businessId = :businessId")
    suspend fun getProjectCostForBusiness(id: Long, businessId: Int): ProjectCostEntity?
    @Query("DELETE FROM project_costs WHERE id = :id AND businessId = :businessId")
    suspend fun deleteProjectCostForBusiness(id: Long, businessId: Int)

    @Query("SELECT * FROM purchases WHERE businessId = :businessId ORDER BY purchaseDateMillis DESC, id DESC")
    fun observePurchasesForBusiness(businessId: Int): Flow<List<PurchaseEntity>>
    @Query("SELECT * FROM purchases WHERE businessId = :businessId ORDER BY id")
    suspend fun getPurchasesForBusiness(businessId: Int): List<PurchaseEntity>
    @Query("SELECT * FROM purchases WHERE id = :id AND businessId = :businessId")
    suspend fun getPurchaseForBusiness(id: Long, businessId: Int): PurchaseEntity?
    @Query("DELETE FROM purchases WHERE id = :id AND businessId = :businessId")
    suspend fun deletePurchaseForBusiness(id: Long, businessId: Int)
    @Query("SELECT * FROM purchase_items WHERE businessId = :businessId ORDER BY purchaseId, id")
    suspend fun getPurchaseItemsForBusiness(businessId: Int): List<PurchaseItemEntity>
    @Query("SELECT * FROM purchase_items WHERE purchaseId = :purchaseId AND businessId = :businessId ORDER BY id")
    suspend fun getItemsForPurchaseBusiness(purchaseId: Long, businessId: Int): List<PurchaseItemEntity>
    @Query("DELETE FROM purchase_items WHERE purchaseId = :purchaseId AND businessId = :businessId")
    suspend fun deletePurchaseItemsForBusiness(purchaseId: Long, businessId: Int)

    @Query("SELECT * FROM inventory_movements WHERE businessId = :businessId ORDER BY movementDateMillis DESC, id DESC")
    fun observeInventoryMovementsForBusiness(businessId: Int): Flow<List<InventoryMovementEntity>>
    @Query("SELECT * FROM inventory_movements WHERE businessId = :businessId ORDER BY id")
    suspend fun getInventoryMovementsForBusiness(businessId: Int): List<InventoryMovementEntity>

    @Query("SELECT * FROM business_reminders WHERE businessId = :businessId ORDER BY isCompleted ASC, dueAtMillis ASC")
    fun observeRemindersForBusiness(businessId: Int): Flow<List<BusinessReminderEntity>>
    @Query("SELECT * FROM business_reminders WHERE businessId = :businessId ORDER BY id")
    suspend fun getRemindersForBusiness(businessId: Int): List<BusinessReminderEntity>
    @Query("SELECT * FROM business_reminders WHERE id = :id AND businessId = :businessId")
    suspend fun getReminderForBusiness(id: Long, businessId: Int): BusinessReminderEntity?
    @Query("DELETE FROM business_reminders WHERE id = :id AND businessId = :businessId")
    suspend fun deleteReminderForBusiness(id: Long, businessId: Int)

    @Transaction
    suspend fun deleteAllBusinessOperations() {
        deleteAllPurchaseItems()
        deleteAllInventoryMovements()
        deleteAllProjectCosts()
        deleteAllReminders()
        deleteAllPurchases()
        deleteAllProjects()
        deleteAllInventoryItems()
        deleteAllSuppliers()
    }

}
