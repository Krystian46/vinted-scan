package com.vinted.salescan.data

enum class CountdownUrgency {
    OK,
    SOON,
    OVERDUE
}

data class ShippingCountdown(
    val shipByEpochDay: Long,
    val businessDaysLeft: Int,
    val overdueDays: Int,
    val urgency: CountdownUrgency,
    val label: String
) {
    companion object {
        fun from(item: SaleItem, todayEpochDay: Long): ShippingCountdown? {
            if (item.itemStatus == ItemStatus.SENT) {
                return null
            }
            val left = BusinessDays.businessDaysLeft(todayEpochDay, item.shipByEpochDay)
            val overdue = BusinessDays.calendarDaysOverdue(todayEpochDay, item.shipByEpochDay)
            return when {
                overdue > 0 -> ShippingCountdown(
                    shipByEpochDay = item.shipByEpochDay,
                    businessDaysLeft = left,
                    overdueDays = overdue,
                    urgency = CountdownUrgency.OVERDUE,
                    label = "Overdue by $overdue d"
                )
                left <= 0 -> ShippingCountdown(
                    shipByEpochDay = item.shipByEpochDay,
                    businessDaysLeft = 0,
                    overdueDays = 0,
                    urgency = CountdownUrgency.SOON,
                    label = "Ship today"
                )
                left == 1 -> ShippingCountdown(
                    shipByEpochDay = item.shipByEpochDay,
                    businessDaysLeft = 1,
                    overdueDays = 0,
                    urgency = CountdownUrgency.SOON,
                    label = "1 business day left"
                )
                else -> ShippingCountdown(
                    shipByEpochDay = item.shipByEpochDay,
                    businessDaysLeft = left,
                    overdueDays = 0,
                    urgency = CountdownUrgency.OK,
                    label = "$left business days left"
                )
            }
        }

        fun isUrgentOrOverdue(item: SaleItem, todayEpochDay: Long): Boolean {
            val countdown = from(item, todayEpochDay) ?: return false
            return countdown.urgency != CountdownUrgency.OK
        }
    }
}
