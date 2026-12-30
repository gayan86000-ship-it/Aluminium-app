package com.example.ui.screens

import com.example.data.local.FinanceTransactionEntity
import com.example.data.local.FinanceType
import org.junit.Assert.assertEquals
import org.junit.Test

class ProfitLossReportTest {
    @Test
    fun `profit and loss totals include only selected period income and expenses`() {
        val transactions = listOf(
            FinanceTransactionEntity(
                type = FinanceType.INCOME,
                category = "Project Income",
                transactionDateMillis = 100L,
                year = 2026,
                month = 12,
                amount = 125000.00,
                description = "Invoice receipt"
            ),
            FinanceTransactionEntity(
                type = FinanceType.EXPENSE,
                category = "Materials",
                transactionDateMillis = 200L,
                year = 2026,
                month = 12,
                amount = 45000.00,
                description = "Aluminium and glass"
            ),
            FinanceTransactionEntity(
                type = FinanceType.INCOME,
                category = "Other Income",
                transactionDateMillis = 300L,
                year = 2026,
                month = 12,
                amount = 5000.00,
                description = "Outside selected period"
            )
        )

        val summary = calculateProfitLossSummary(transactions, 100L, 200L)

        assertEquals(125000.00, summary.totalIncome, 0.001)
        assertEquals(45000.00, summary.totalExpenses, 0.001)
        assertEquals(80000.00, summary.netProfit, 0.001)
    }

    @Test
    fun `profit and loss reports negative result when expenses exceed income`() {
        val transactions = listOf(
            FinanceTransactionEntity(
                type = FinanceType.INCOME,
                category = "Project Income",
                transactionDateMillis = 100L,
                year = 2026,
                month = 12,
                amount = 10000.00,
                description = "Income"
            ),
            FinanceTransactionEntity(
                type = FinanceType.EXPENSE,
                category = "Materials",
                transactionDateMillis = 100L,
                year = 2026,
                month = 12,
                amount = 15000.00,
                description = "Expense"
            )
        )

        val summary = calculateProfitLossSummary(transactions, 100L, 100L)

        assertEquals(-5000.00, summary.netProfit, 0.001)
    }
}
