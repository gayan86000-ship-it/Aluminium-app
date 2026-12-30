package com.example.ui.screens

import com.example.data.local.ProjectCostEntity
import com.example.util.Formatters

/** Quote-based project estimate using all costs recorded against the project. */
data class ProjectProfitabilitySummary(
    val quotedAmount: Double,
    val totalCosts: Double,
    val estimatedProfit: Double,
    val marginPercent: Double?
)

fun calculateProjectProfitability(
    quotedAmount: Double,
    projectCosts: List<ProjectCostEntity>
): ProjectProfitabilitySummary {
    val totalCosts = Formatters.roundCurrency(projectCosts.sumOf { it.amount })
    val profit = Formatters.roundCurrency(quotedAmount - totalCosts)
    val margin = if (quotedAmount > 0.0) profit / quotedAmount * 100.0 else null
    return ProjectProfitabilitySummary(
        quotedAmount = Formatters.roundCurrency(quotedAmount),
        totalCosts = totalCosts,
        estimatedProfit = profit,
        marginPercent = margin
    )
}
