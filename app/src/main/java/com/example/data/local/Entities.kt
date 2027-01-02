package com.example.data.local

import com.example.BuildConfig

import androidx.room.Embedded
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

object SyncStatus {
    const val LOCAL_PENDING = "LOCAL_PENDING"
    const val SYNCED = "SYNCED"
}

object PaymentStatus {
    const val UNPAID = "UNPAID"
    const val PARTIALLY_PAID = "PARTIALLY_PAID"
    const val PAID = "PAID"

    fun label(status: String): String = when (status) {
        PAID -> "Paid"
        PARTIALLY_PAID -> "Partially Paid"
        else -> "Unpaid"
    }
}

object AttendanceStatus {
    const val FULL_DAY = "FULL_DAY"
    const val HALF_DAY = "HALF_DAY"
    const val ABSENT = "ABSENT"

    fun label(status: String): String = when (status) {
        FULL_DAY -> "Full Day"
        HALF_DAY -> "Half Day"
        else -> "Absent"
    }
}

object FinanceType {
    const val INCOME = "INCOME"
    const val EXPENSE = "EXPENSE"
}

@Entity(tableName = "business_profile")
data class BusinessProfileEntity(
    @PrimaryKey val id: Int = 1,
    val businessName: String = if (BuildConfig.BIZFLOW_EDITION) "My Business" else "Alawala Aluminium",
    val phone: String = if (BuildConfig.BIZFLOW_EDITION) "" else "0776558451",
    val whatsapp: String = if (BuildConfig.BIZFLOW_EDITION) "" else "0776558451",
    val email: String = if (BuildConfig.BIZFLOW_EDITION) "" else "gayan75000@gmail.com",
    val registrationNumber: String = if (BuildConfig.BIZFLOW_EDITION) "" else "W/ATH/9663",
    val address: String = if (BuildConfig.BIZFLOW_EDITION) "" else "Sri Lanka",
    val services: String = if (BuildConfig.BIZFLOW_EDITION) "" else "Gypsum Ceiling, Pantry Cupboards, Aluminium Doors & Windows, Glass Work, i Panel Ceiling, Interior Design",
    val currencyCode: String = "LKR",
    val bankName: String = "",
    val accountName: String = "",
    val accountNumber: String = "",
    val bankBranch: String = "",
    val logoPath: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun serviceList(): List<String> =
        services.split(",").map { it.trim() }.filter { it.isNotEmpty() }
}

@Entity(tableName = "customers", indices = [Index("businessId")])
data class CustomerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "1") val businessId: Int = 1,
    val name: String,
    val phone: String = "",
    val whatsapp: String = "",
    val address: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = SyncStatus.LOCAL_PENDING
)

@Entity(tableName = "invoices", indices = [Index("businessId")])
data class InvoiceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "1") val businessId: Int = 1,
    val invoiceNumber: String,
    val invoiceDateMillis: Long,
    val customerId: Long? = null,
    val customerName: String,
    val customerContact: String = "",
    val customerAddress: String = "",
    val projectName: String = "",
    val projectLocation: String = "",
    val description: String = "",
    val subtotal: Double = 0.0,
    val discount: Double = 0.0,
    val advancePayment: Double = 0.0,
    val previousPayments: Double = 0.0,
    val remainingBalance: Double = 0.0,
    val paymentStatus: String = PaymentStatus.UNPAID,
    val notes: String = "",
    val customerSignature: String = "",
    val businessSignature: String = if (BuildConfig.BIZFLOW_EDITION) "" else "Alawala Aluminium",
    val sourceQuotationId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = SyncStatus.LOCAL_PENDING
) {
    val netTotal: Double
        get() = maxOf(0.0, subtotal - discount)
}

@Entity(
    tableName = "invoice_items",
    foreignKeys = [
        ForeignKey(
            entity = InvoiceEntity::class,
            parentColumns = ["id"],
            childColumns = ["invoiceId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("invoiceId"), Index("businessId")]
)
data class InvoiceItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "1") val businessId: Int = 1,
    val invoiceId: Long,
    val locationLabel: String = "",
    val description: String,
    val quantity: Double = 1.0,
    @ColumnInfo(defaultValue = "''") val unit: String = "",
    val unitPrice: Double = 0.0,
    val lineTotal: Double = 0.0,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "invoice_payments",
    foreignKeys = [
        ForeignKey(
            entity = InvoiceEntity::class,
            parentColumns = ["id"],
            childColumns = ["invoiceId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("invoiceId"), Index("businessId")]
)
data class InvoicePaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "1") val businessId: Int = 1,
    val invoiceId: Long,
    val paymentDateMillis: Long,
    val amount: Double,
    val paymentMethod: String = "Cash",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class InvoiceWithDetails(
    @Embedded val invoice: InvoiceEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "invoiceId"
    )
    val items: List<InvoiceItemEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "invoiceId"
    )
    val payments: List<InvoicePaymentEntity>
)

@Entity(tableName = "quotations", indices = [Index("businessId")])
data class QuotationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "1") val businessId: Int = 1,
    val quotationNumber: String,
    val quotationDateMillis: Long,
    val customerId: Long? = null,
    val customerName: String,
    val customerContact: String = "",
    val customerAddress: String = "",
    val projectName: String = "",
    val projectLocation: String = "",
    val description: String = "",
    val subtotal: Double = 0.0,
    val discount: Double = 0.0,
    val grandTotal: Double = 0.0,
    val validityPeriod: String = "14 Days",
    val termsAndConditions: String = "50% advance payment upon confirmation. Balance upon completion.",
    val notes: String = "",
    val signature: String = if (BuildConfig.BIZFLOW_EDITION) "" else "Alawala Aluminium",
    val convertedInvoiceId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = SyncStatus.LOCAL_PENDING
)

@Entity(
    tableName = "quotation_items",
    foreignKeys = [
        ForeignKey(
            entity = QuotationEntity::class,
            parentColumns = ["id"],
            childColumns = ["quotationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("quotationId"), Index("businessId")]
)
data class QuotationItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "1") val businessId: Int = 1,
    val quotationId: Long,
    val locationLabel: String = "",
    val description: String,
    val quantity: Double = 1.0,
    @ColumnInfo(defaultValue = "''") val unit: String = "",
    val unitPrice: Double = 0.0,
    val lineTotal: Double = 0.0,
    val sortOrder: Int = 0
)

data class QuotationWithDetails(
    @Embedded val quotation: QuotationEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "quotationId"
    )
    val items: List<QuotationItemEntity>
)

@Entity(tableName = "employees", indices = [Index("businessId")])
data class EmployeeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "1") val businessId: Int = 1,
    val name: String,
    val phone: String = "",
    val address: String = "",
    val jobPosition: String = "Technician",
    val employmentType: String = "Daily Wage",
    val dailyWage: Double = 0.0,
    val monthlySalary: Double = 0.0,
    val joiningDateMillis: Long = System.currentTimeMillis(),
    val isActive: Boolean = true,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = SyncStatus.LOCAL_PENDING
)

@Entity(
    tableName = "attendance",
    foreignKeys = [
        ForeignKey(
            entity = EmployeeEntity::class,
            parentColumns = ["id"],
            childColumns = ["employeeId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("businessId"),
        Index(value = ["employeeId", "workDateIso"], unique = true),
        Index(value = ["year", "month"])
    ]
)
data class AttendanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "1") val businessId: Int = 1,
    val employeeId: Long,
    val employeeNameSnapshot: String,
    val workDateIso: String,
    val workDateMillis: Long,
    val year: Int,
    val month: Int,
    val dailyWage: Double,
    val status: String = AttendanceStatus.FULL_DAY,
    val earnedWage: Double = 0.0,
    val otAmount: Double = 0.0,
    val grossEarnings: Double = 0.0,
    val advanceAmount: Double = 0.0,
    val paymentAmount: Double = 0.0,
    val remainingBalance: Double = 0.0,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = SyncStatus.LOCAL_PENDING
)

@Entity(
    tableName = "finance_transactions",
    indices = [
        Index("businessId"),
        Index(value = ["transactionDateMillis"]),
        Index(value = ["linkedInvoiceId"]),
        Index(value = ["linkedInvoicePaymentId"]),
        Index(value = ["linkedAttendanceId"])
    ]
)
data class FinanceTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "1") val businessId: Int = 1,
    val type: String,
    val category: String,
    val transactionDateMillis: Long,
    val year: Int,
    val month: Int,
    val amount: Double,
    val description: String,
    val paymentMethod: String = "Cash",
    val notes: String = "",
    val linkedInvoiceId: Long? = null,
    val linkedInvoicePaymentId: Long? = null,
    val linkedAttendanceId: Long? = null,
    val isAutoLinked: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = SyncStatus.LOCAL_PENDING
)

/** Opening balances and balance-sheet position entries. */
@Entity(tableName = "financial_position_items", indices = [Index("businessId"), Index(value = ["type", "asOfDateMillis"])])
data class FinancialPositionItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "1") val businessId: Int = 1,
    val type: String,
    val name: String,
    val amount: Double,
    val asOfDateMillis: Long = System.currentTimeMillis(),
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

object FinancialPositionType {
    const val CASH = "CASH"
    const val BANK = "BANK"
    const val ASSET = "ASSET"
    const val LIABILITY = "LIABILITY"
    const val EQUITY = "EQUITY"
}


// --- Business operations: inventory, projects, purchasing and reminders ---
object PurchaseOrderStatus {
    const val DRAFT = "DRAFT"
    const val APPROVED = "APPROVED"
    const val SENT = "SENT"
    const val PARTIALLY_RECEIVED = "PARTIALLY_RECEIVED"
    const val RECEIVED = "RECEIVED"
    const val CANCELLED = "CANCELLED"
}

object GoodsReceiptStatus {
    const val DRAFT = "DRAFT"
    const val POSTED = "POSTED"
}

object SupplierReturnStatus {
    const val DRAFT = "DRAFT"
    const val POSTED = "POSTED"
}

object InventoryMovementType {
    const val OPENING = "OPENING"
    const val PURCHASE = "PURCHASE"
    const val USED = "USED"
    const val ADJUSTMENT = "ADJUSTMENT"
    const val SUPPLIER_RETURN = "SUPPLIER_RETURN"
}

@Entity(tableName = "suppliers", indices = [Index("businessId")])
data class SupplierEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "1") val businessId: Int = 1,
    val name: String,
    val phone: String = "",
    val whatsapp: String = "",
    val address: String = "",
    val email: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "inventory_items", indices = [Index("businessId"), Index("sku"), Index(value = ["businessId", "barcode"])])
data class InventoryItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "1") val businessId: Int = 1,
    val sku: String = "",
    val barcode: String = "",
    val name: String,
    val category: String = "General",
    val unit: String = "pcs",
    val quantityOnHand: Double = 0.0,
    val reorderLevel: Double = 0.0,
    val averageCost: Double = 0.0,
    val salePrice: Double = 0.0,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "projects",
    indices = [Index("businessId"), Index("customerId"), Index("status"), Index("dueDateMillis")]
)
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "1") val businessId: Int = 1,
    val projectCode: String = "",
    val name: String,
    val customerId: Long? = null,
    val customerName: String = "",
    val location: String = "",
    val startDateMillis: Long = System.currentTimeMillis(),
    val dueDateMillis: Long? = null,
    val completedDateMillis: Long? = null,
    val status: String = "PENDING",
    val quotedAmount: Double = 0.0,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "project_costs",
    foreignKeys = [ForeignKey(entity = ProjectEntity::class, parentColumns = ["id"], childColumns = ["projectId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("businessId"), Index("projectId"), Index("costDateMillis")]
)
data class ProjectCostEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "1") val businessId: Int = 1,
    val projectId: Long,
    val category: String = "Other",
    val description: String,
    val amount: Double,
    val quantity: Double = 1.0,
    val unit: String = "",
    val costDateMillis: Long = System.currentTimeMillis(),
    val inventoryItemId: Long? = null,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "purchases", indices = [Index("businessId"), Index("supplierId"), Index("purchaseDateMillis")])
data class PurchaseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "1") val businessId: Int = 1,
    val supplierId: Long? = null,
    val supplierName: String = "",
    val referenceNumber: String = "",
    val purchaseDateMillis: Long = System.currentTimeMillis(),
    val subtotal: Double = 0.0,
    val discount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val paymentStatus: String = "UNPAID",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "purchase_items",
    foreignKeys = [ForeignKey(entity = PurchaseEntity::class, parentColumns = ["id"], childColumns = ["purchaseId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("businessId"), Index("purchaseId"), Index("inventoryItemId")]
)
data class PurchaseItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "1") val businessId: Int = 1,
    val purchaseId: Long,
    val inventoryItemId: Long? = null,
    val description: String,
    val quantity: Double = 1.0,
    val unitCost: Double = 0.0,
    val lineTotal: Double = 0.0
)

@Entity(
    tableName = "purchase_orders",
    indices = [Index("businessId"), Index("supplierId"), Index(value = ["businessId", "orderNumber"], unique = true), Index("status"), Index("orderDateMillis")]
)
data class PurchaseOrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "1") val businessId: Int = 1,
    val orderNumber: String,
    val supplierId: Long? = null,
    val supplierName: String = "",
    val supplierPhone: String = "",
    val orderDateMillis: Long = System.currentTimeMillis(),
    val expectedDateMillis: Long? = null,
    val status: String = "DRAFT",
    val currencyCode: String = "LKR",
    val subtotal: Double = 0.0,
    val discount: Double = 0.0,
    val tax: Double = 0.0,
    val totalAmount: Double = 0.0,
    val notes: String = "",
    val approvedAtMillis: Long? = null,
    val sentAtMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "purchase_order_items",
    foreignKeys = [ForeignKey(entity = PurchaseOrderEntity::class, parentColumns = ["id"], childColumns = ["purchaseOrderId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("businessId"), Index("purchaseOrderId"), Index("inventoryItemId")]
)
data class PurchaseOrderItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "1") val businessId: Int = 1,
    val purchaseOrderId: Long,
    val inventoryItemId: Long? = null,
    val description: String,
    val unit: String = "",
    val quantity: Double,
    val unitCost: Double,
    val lineTotal: Double
)

@Entity(
    tableName = "goods_receipts",
    indices = [Index("businessId"), Index("purchaseOrderId"), Index("supplierId"), Index(value = ["businessId", "receiptNumber"], unique = true), Index("receivedAtMillis")]
)
data class GoodsReceiptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "1") val businessId: Int = 1,
    val receiptNumber: String,
    val purchaseOrderId: Long,
    val supplierId: Long? = null,
    val receivedAtMillis: Long = System.currentTimeMillis(),
    val status: String = "DRAFT",
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val postedAtMillis: Long? = null
)

@Entity(
    tableName = "goods_receipt_items",
    foreignKeys = [ForeignKey(entity = GoodsReceiptEntity::class, parentColumns = ["id"], childColumns = ["goodsReceiptId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("businessId"), Index("goodsReceiptId"), Index("purchaseOrderItemId"), Index("inventoryItemId")]
)
data class GoodsReceiptItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "1") val businessId: Int = 1,
    val goodsReceiptId: Long,
    val purchaseOrderItemId: Long,
    val inventoryItemId: Long? = null,
    val acceptedQuantity: Double,
    val rejectedQuantity: Double = 0.0,
    val unitCost: Double,
    val rejectionReason: String = ""
)

@Entity(
    tableName = "supplier_returns",
    indices = [Index("businessId"), Index("supplierId"), Index("purchaseOrderId"), Index("goodsReceiptId"), Index("returnDateMillis")]
)
data class SupplierReturnEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "1") val businessId: Int = 1,
    val returnNumber: String,
    val supplierId: Long? = null,
    val supplierName: String = "",
    val purchaseOrderId: Long? = null,
    val goodsReceiptId: Long? = null,
    val returnDateMillis: Long = System.currentTimeMillis(),
    val status: String = "DRAFT",
    val totalAmount: Double = 0.0,
    val reason: String = "",
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val postedAtMillis: Long? = null
)

@Entity(
    tableName = "supplier_return_items",
    foreignKeys = [ForeignKey(entity = SupplierReturnEntity::class, parentColumns = ["id"], childColumns = ["supplierReturnId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("businessId"), Index("supplierReturnId"), Index("inventoryItemId")]
)
data class SupplierReturnItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "1") val businessId: Int = 1,
    val supplierReturnId: Long,
    val inventoryItemId: Long? = null,
    val description: String,
    val unit: String = "",
    val quantity: Double,
    val unitCost: Double,
    val lineTotal: Double
)

@Entity(
    tableName = "inventory_movements",
    indices = [Index("businessId"), Index("inventoryItemId"), Index("projectId"), Index("purchaseId"), Index("movementDateMillis")]
)
data class InventoryMovementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "1") val businessId: Int = 1,
    val inventoryItemId: Long,
    val movementType: String,
    val quantityChange: Double,
    val unitCost: Double = 0.0,
    val movementDateMillis: Long = System.currentTimeMillis(),
    val projectId: Long? = null,
    val purchaseId: Long? = null,
    val notes: String = ""
)

@Entity(
    tableName = "business_reminders",
    indices = [Index("businessId"), Index("dueAtMillis"), Index("isCompleted"), Index("relatedProjectId")]
)
data class BusinessReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "1") val businessId: Int = 1,
    val title: String,
    val description: String = "",
    val reminderType: String = "GENERAL",
    val dueAtMillis: Long,
    val relatedProjectId: Long? = null,
    val relatedCustomerId: Long? = null,
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/** Fixed business assets such as furniture, tools and equipment. Values are stored in the business currency. */
@Entity(tableName = "business_assets", indices = [Index("businessId"), Index("assetCode"), Index("category")])
data class AssetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "1") val businessId: Int = 1,
    val assetCode: String = "",
    val name: String,
    val category: String = "Equipment",
    val location: String = "",
    val quantity: Int = 1,
    val condition: String = "GOOD",
    val acquisitionDateMillis: Long = System.currentTimeMillis(),
    val purchasePrice: Double = 0.0,
    val currentValue: Double = 0.0,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
