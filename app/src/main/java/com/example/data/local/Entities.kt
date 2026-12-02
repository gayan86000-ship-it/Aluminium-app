package com.example.data.local

import androidx.room.Embedded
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
    val businessName: String = "Alawala Aluminium",
    val phone: String = "0776558451",
    val whatsapp: String = "0776558451",
    val email: String = "gayan75000@gmail.com",
    val registrationNumber: String = "W/ATH/9663",
    val address: String = "Sri Lanka",
    val services: String = "Gypsum Ceiling, Pantry Cupboards, Aluminium Doors & Windows, Glass Work, i Panel Ceiling, Interior Design",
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

@Entity(tableName = "customers")
data class CustomerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String = "",
    val whatsapp: String = "",
    val address: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = SyncStatus.LOCAL_PENDING
)

@Entity(tableName = "invoices")
data class InvoiceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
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
    val businessSignature: String = "Alawala Aluminium",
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
    indices = [Index("invoiceId")]
)
data class InvoiceItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceId: Long,
    val locationLabel: String = "",
    val description: String,
    val quantity: Double = 1.0,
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
    indices = [Index("invoiceId")]
)
data class InvoicePaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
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

@Entity(tableName = "quotations")
data class QuotationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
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
    val signature: String = "Alawala Aluminium",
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
    indices = [Index("quotationId")]
)
data class QuotationItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val quotationId: Long,
    val locationLabel: String = "",
    val description: String,
    val quantity: Double = 1.0,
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

@Entity(tableName = "employees")
data class EmployeeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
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
        Index(value = ["employeeId", "workDateIso"], unique = true),
        Index(value = ["year", "month"])
    ]
)
data class AttendanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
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
        Index(value = ["transactionDateMillis"]),
        Index(value = ["linkedInvoiceId"]),
        Index(value = ["linkedInvoicePaymentId"]),
        Index(value = ["linkedAttendanceId"])
    ]
)
data class FinanceTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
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
@Entity(tableName = "financial_position_items", indices = [Index(value = ["type", "asOfDateMillis"])])
data class FinancialPositionItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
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
