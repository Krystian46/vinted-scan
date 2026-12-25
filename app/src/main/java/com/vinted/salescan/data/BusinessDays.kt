package com.vinted.salescan.data

import java.util.Calendar
import java.util.TimeZone

/**
 * Weekday calendar helpers for the Vinted 5-business-day shipping deadline.
 * Saturday and Sunday are skipped. Public holidays are not treated specially.
 */
object BusinessDays {
    const val DEFAULT_SHIP_BUSINESS_DAYS = 5

    fun epochDay(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
        val local = Calendar.getInstance(timeZone)
        local.timeInMillis = millis
        return epochDay(
            local.get(Calendar.YEAR),
            local.get(Calendar.MONTH),
            local.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun epochDay(year: Int, monthZeroBased: Int, dayOfMonth: Int): Long {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        utc.clear()
        utc.set(year, monthZeroBased, dayOfMonth, 0, 0, 0)
        utc.set(Calendar.MILLISECOND, 0)
        return utc.timeInMillis / 86_400_000L
    }

    fun calendarForEpochDay(epochDay: Long): Calendar {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        utc.clear()
        utc.timeInMillis = epochDay * 86_400_000L
        return utc
    }

    fun formatEpochDay(epochDay: Long): String {
        val cal = calendarForEpochDay(epochDay)
        val year = cal.get(Calendar.YEAR)
        val month = (cal.get(Calendar.MONTH) + 1).toString().padStart(2, '0')
        val day = cal.get(Calendar.DAY_OF_MONTH).toString().padStart(2, '0')
        return "$year-$month-$day"
    }

    fun parseIsoDate(raw: String): Long? {
        val parts = raw.trim().split("-")
        if (parts.size != 3) {
            return null
        }
        return try {
            val year = parts[0].toInt()
            val month = parts[1].toInt()
            val day = parts[2].toInt()
            if (month !in 1..12 || day !in 1..31) {
                null
            } else {
                epochDay(year, month - 1, day)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun isBusinessDay(epochDay: Long): Boolean {
        val dow = calendarForEpochDay(epochDay).get(Calendar.DAY_OF_WEEK)
        return dow != Calendar.SATURDAY && dow != Calendar.SUNDAY
    }

    fun addBusinessDays(startEpochDay: Long, businessDays: Int): Long {
        var day = startEpochDay
        var remaining = businessDays
        while (remaining > 0) {
            day += 1
            if (isBusinessDay(day)) {
                remaining -= 1
            }
        }
        return day
    }

    fun defaultShipByEpochDay(createdAtMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
        return addBusinessDays(epochDay(createdAtMillis, timeZone), DEFAULT_SHIP_BUSINESS_DAYS)
    }

    /**
     * Business days remaining after today, not counting today.
     * 0 means the deadline is today. Negative means overdue; use [calendarDaysOverdue].
     */
    fun businessDaysLeft(todayEpochDay: Long, shipByEpochDay: Long): Int {
        if (shipByEpochDay <= todayEpochDay) {
            return (shipByEpochDay - todayEpochDay).toInt()
        }
        var day = todayEpochDay
        var count = 0
        while (day < shipByEpochDay) {
            day += 1
            if (isBusinessDay(day)) {
                count += 1
            }
        }
        return count
    }

    fun calendarDaysOverdue(todayEpochDay: Long, shipByEpochDay: Long): Int {
        val delta = (todayEpochDay - shipByEpochDay).toInt()
        return if (delta > 0) delta else 0
    }

    fun startOfWeekEpochDay(todayEpochDay: Long): Long {
        val cal = calendarForEpochDay(todayEpochDay)
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        val daysFromMonday = if (dow == Calendar.SUNDAY) 6 else dow - Calendar.MONDAY
        return todayEpochDay - daysFromMonday
    }

    fun startOfMonthEpochDay(todayEpochDay: Long): Long {
        val cal = calendarForEpochDay(todayEpochDay)
        return epochDay(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), 1)
    }

    fun millisAtStartOfDay(epochDay: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
        val utc = calendarForEpochDay(epochDay)
        val local = Calendar.getInstance(timeZone)
        local.clear()
        local.set(
            utc.get(Calendar.YEAR),
            utc.get(Calendar.MONTH),
            utc.get(Calendar.DAY_OF_MONTH),
            0,
            0,
            0
        )
        return local.timeInMillis
    }
}
