package com.vinted.salescan.data

enum class StatsPeriod {
    ALL_TIME,
    THIS_MONTH,
    THIS_WEEK
}

data class FinanceStats(
    val earningsCents: Long,
    val itemCostCents: Long,
    val extraExpenseCents: Long,
    val expensesCents: Long,
    val netProfitCents: Long,
    val totalItems: Int,
    val sentCount: Int,
    val notSentCount: Int,
    val urgentOrOverdueCount: Int
)
