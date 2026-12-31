package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "bank_accounts",
    indices = [Index("businessId"), Index(value = ["businessId", "bankName", "accountName"])]
)
data class BankAccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val businessId: Int = 1,
    val bankName: String,
    val accountName: String,
    val maskedAccountNumber: String = "",
    val branch: String = "",
    val currencyCode: String = "LKR",
    val openingBalance: Double = 0.0,
    val openingBalanceDateMillis: Long = System.currentTimeMillis(),
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

object BankLedgerDirection {
    const val CREDIT = "CREDIT"
    const val DEBIT = "DEBIT"
}

@Entity(
    tableName = "bank_ledger_transactions",
    indices = [Index("businessId"), Index("bankAccountId"), Index(value = ["businessId", "bankAccountId", "transactionDateMillis"])]
)
data class BankLedgerTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val businessId: Int = 1,
    val bankAccountId: Long,
    val transactionDateMillis: Long,
    val direction: String,
    val amount: Double,
    val reference: String = "",
    val description: String,
    val sourceType: String = "MANUAL",
    val sourceId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "bank_statement_lines",
    indices = [Index("businessId"), Index("bankAccountId"), Index(value = ["businessId", "bankAccountId", "externalLineKey"], unique = true)]
)
data class BankStatementLineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val businessId: Int = 1,
    val bankAccountId: Long,
    val transactionDateMillis: Long,
    val description: String,
    val reference: String = "",
    val debit: Double = 0.0,
    val credit: Double = 0.0,
    val externalLineKey: String,
    val matchedBankTransactionId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "bank_reconciliations",
    indices = [Index("businessId"), Index("bankAccountId"), Index(value = ["businessId", "bankAccountId", "statementEndMillis"], unique = true)]
)
data class BankReconciliationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val businessId: Int = 1,
    val bankAccountId: Long,
    val statementEndMillis: Long,
    val statementClosingBalance: Double,
    val bookBalance: Double,
    val difference: Double,
    val status: String = "OPEN",
    val completedAtMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Dao
interface BankLedgerDao {
    @Query("SELECT * FROM bank_accounts WHERE businessId = :businessId ORDER BY bankName COLLATE NOCASE, accountName COLLATE NOCASE")
    fun observeAccounts(businessId: Int): Flow<List<BankAccountEntity>>

    @Query("SELECT * FROM bank_accounts WHERE businessId = :businessId ORDER BY id")
    suspend fun getAccounts(businessId: Int): List<BankAccountEntity>

    @Query("SELECT * FROM bank_accounts WHERE id = :id AND businessId = :businessId")
    suspend fun getAccount(id: Long, businessId: Int): BankAccountEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAccount(account: BankAccountEntity): Long

    @Update
    suspend fun updateAccount(account: BankAccountEntity)

    @Query("SELECT * FROM bank_ledger_transactions WHERE businessId = :businessId AND bankAccountId = :accountId ORDER BY transactionDateMillis DESC, id DESC")
    fun observeTransactions(businessId: Int, accountId: Long): Flow<List<BankLedgerTransactionEntity>>

    @Query("SELECT * FROM bank_ledger_transactions WHERE businessId = :businessId ORDER BY transactionDateMillis DESC, id DESC")
    fun observeAllTransactions(businessId: Int): Flow<List<BankLedgerTransactionEntity>>

    @Query("SELECT * FROM bank_ledger_transactions WHERE businessId = :businessId ORDER BY transactionDateMillis DESC, id DESC")
    suspend fun getTransactions(businessId: Int): List<BankLedgerTransactionEntity>

    @Query("SELECT * FROM bank_ledger_transactions WHERE businessId = :businessId AND bankAccountId = :accountId AND transactionDateMillis <= :endMillis ORDER BY transactionDateMillis, id")
    suspend fun getTransactionsUntil(businessId: Int, accountId: Long, endMillis: Long): List<BankLedgerTransactionEntity>

    @Query("SELECT * FROM bank_ledger_transactions WHERE id = :id AND businessId = :businessId AND bankAccountId = :accountId")
    suspend fun getTransaction(id: Long, businessId: Int, accountId: Long): BankLedgerTransactionEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTransaction(transaction: BankLedgerTransactionEntity): Long

    @Query("SELECT * FROM bank_statement_lines WHERE businessId = :businessId ORDER BY transactionDateMillis DESC, id DESC")
    fun observeAllStatementLines(businessId: Int): Flow<List<BankStatementLineEntity>>

    @Query("SELECT * FROM bank_statement_lines WHERE businessId = :businessId AND bankAccountId = :accountId ORDER BY transactionDateMillis, id")
    suspend fun getStatementLines(businessId: Int, accountId: Long): List<BankStatementLineEntity>

    @Query("SELECT * FROM bank_statement_lines WHERE id = :id AND businessId = :businessId")
    suspend fun getStatementLine(id: Long, businessId: Int): BankStatementLineEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertStatementLines(lines: List<BankStatementLineEntity>): List<Long>

    @Update
    suspend fun updateStatementLine(line: BankStatementLineEntity)

    @Query("UPDATE bank_statement_lines SET matchedBankTransactionId = NULL WHERE id = :lineId AND businessId = :businessId AND matchedBankTransactionId = :transactionId")
    suspend fun unmatchStatementLine(lineId: Long, businessId: Int, transactionId: Long): Int

    @Query("SELECT * FROM bank_reconciliations WHERE businessId = :businessId ORDER BY statementEndMillis DESC")
    fun observeAllReconciliations(businessId: Int): Flow<List<BankReconciliationEntity>>

    @Query("SELECT * FROM bank_reconciliations WHERE businessId = :businessId AND bankAccountId = :accountId ORDER BY statementEndMillis DESC")
    fun observeReconciliations(businessId: Int, accountId: Long): Flow<List<BankReconciliationEntity>>

    @Query("SELECT * FROM bank_reconciliations WHERE businessId = :businessId ORDER BY statementEndMillis DESC")
    suspend fun getReconciliations(businessId: Int): List<BankReconciliationEntity>

    @Query("SELECT * FROM bank_reconciliations WHERE businessId = :businessId AND bankAccountId = :accountId AND statementEndMillis = :endMillis LIMIT 1")
    suspend fun getReconciliation(businessId: Int, accountId: Long, endMillis: Long): BankReconciliationEntity?

    @Update
    suspend fun updateReconciliation(reconciliation: BankReconciliationEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertReconciliation(reconciliation: BankReconciliationEntity): Long

    @Query("DELETE FROM bank_accounts WHERE id = :id AND businessId = :businessId")
    suspend fun deleteAccount(id: Long, businessId: Int)

    @Query("SELECT * FROM bank_accounts ORDER BY id")
    suspend fun getAllAccountsForBackup(): List<BankAccountEntity>

    @Query("SELECT * FROM bank_ledger_transactions ORDER BY id")
    suspend fun getAllTransactionsForBackup(): List<BankLedgerTransactionEntity>

    @Query("SELECT * FROM bank_statement_lines ORDER BY id")
    suspend fun getAllStatementLinesForBackup(): List<BankStatementLineEntity>

    @Query("SELECT * FROM bank_reconciliations ORDER BY id")
    suspend fun getAllReconciliationsForBackup(): List<BankReconciliationEntity>

    @Query("DELETE FROM bank_reconciliations")
    suspend fun deleteAllReconciliations()

    @Query("DELETE FROM bank_statement_lines")
    suspend fun deleteAllStatementLines()

    @Query("DELETE FROM bank_ledger_transactions")
    suspend fun deleteAllTransactions()

    @Query("DELETE FROM bank_accounts")
    suspend fun deleteAllAccounts()

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAccounts(items: List<BankAccountEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTransactions(items: List<BankLedgerTransactionEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertReconciliations(items: List<BankReconciliationEntity>)
}
