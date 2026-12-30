package com.example.ui.screens

import com.example.data.local.ProjectCostEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProjectProfitabilityTest {
    @Test
    fun `profitability totals only the supplied project costs and calculates margin`() {
        val costs = listOf(
            ProjectCostEntity(projectId = 7L, category = "Material", description = "Aluminium", amount = 25000.0),
            ProjectCostEntity(projectId = 7L, category = "Labour", description = "Installation", amount = 15000.0)
        )

        val result = calculateProjectProfitability(100000.0, costs)

        assertEquals(40000.0, result.totalCosts, 0.001)
        assertEquals(60000.0, result.estimatedProfit, 0.001)
        assertEquals(60.0, result.marginPercent!!, 0.001)
    }

    @Test
    fun `profitability can report a loss when recorded costs exceed the quote`() {
        val result = calculateProjectProfitability(
            50000.0,
            listOf(ProjectCostEntity(projectId = 8L, category = "Material", description = "Materials", amount = 65000.0))
        )

        assertEquals(-15000.0, result.estimatedProfit, 0.001)
        assertEquals(-30.0, result.marginPercent!!, 0.001)
    }

    @Test
    fun `margin is unavailable for zero value quote`() {
        val result = calculateProjectProfitability(0.0, emptyList())
        assertEquals(0.0, result.totalCosts, 0.001)
        assertNull(result.marginPercent)
    }
}
