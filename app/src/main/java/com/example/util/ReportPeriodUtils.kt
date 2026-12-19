package com.example.util

import com.example.data.local.ExpenseEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.SaleEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class DateGroupedSales(
    val dateKey: String,
    val dateLabel: String,
    val dayTotalSale: Double,
    val bills: List<SaleEntity>
)

object ReportPeriodUtils {

    fun startOfDayMillis(millis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun endOfDayMillis(millis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return cal.timeInMillis
    }

    fun currentMonthRange(referenceMillis: Long = System.currentTimeMillis()): Pair<Long, Long> {
        val startCal = Calendar.getInstance().apply {
            timeInMillis = referenceMillis
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val endCal = (startCal.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
        }
        return startOfDayMillis(startCal.timeInMillis) to endOfDayMillis(endCal.timeInMillis)
    }

    fun shiftDay(dayMillis: Long, deltaDays: Int): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = startOfDayMillis(dayMillis)
            add(Calendar.DAY_OF_YEAR, deltaDays)
        }
        return startOfDayMillis(cal.timeInMillis)
    }

    fun shiftFullMonthRange(fromMillis: Long, deltaMonths: Int): Pair<Long, Long> {
        val startCal = Calendar.getInstance().apply {
            timeInMillis = startOfDayMillis(fromMillis)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, deltaMonths)
        }
        val endCal = (startCal.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
        }
        return startOfDayMillis(startCal.timeInMillis) to endOfDayMillis(endCal.timeInMillis)
    }

    /**
     * Converts Material 3 DatePicker UTC midnight millis into local start-of-day millis
     * without timezone off-by-one shifts.
     */
    fun utcDatePickerMillisToLocalDay(utcMillis: Long): Long {
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcMillis
        }
        val localCal = Calendar.getInstance().apply {
            set(
                utcCal.get(Calendar.YEAR),
                utcCal.get(Calendar.MONTH),
                utcCal.get(Calendar.DAY_OF_MONTH),
                0,
                0,
                0
            )
            set(Calendar.MILLISECOND, 0)
        }
        return localCal.timeInMillis
    }

    fun localDayToUtcDatePickerMillis(localMillis: Long): Long {
        val localCal = Calendar.getInstance().apply { timeInMillis = localMillis }
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(
                localCal.get(Calendar.YEAR),
                localCal.get(Calendar.MONTH),
                localCal.get(Calendar.DAY_OF_MONTH),
                0,
                0,
                0
            )
            set(Calendar.MILLISECOND, 0)
        }
        return utcCal.timeInMillis
    }

    fun formatCompactDate(millis: Long): String =
        SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(millis))

    fun filterSalesForDaily(sales: List<SaleEntity>, dayMillis: Long): List<SaleEntity> {
        val key = formatDateKey(dayMillis)
        return sales.filter { formatDateKey(it.saleDateMillis) == key }
            .sortedBy { it.saleDateMillis }
    }

    fun filterSalesForRange(sales: List<SaleEntity>, fromMillis: Long, toMillis: Long): List<SaleEntity> {
        val start = startOfDayMillis(minOf(fromMillis, toMillis))
        val end = endOfDayMillis(maxOf(fromMillis, toMillis))
        return sales.filter { it.saleDateMillis in start..end }
            .sortedBy { it.saleDateMillis }
    }

    fun filterReceivedForDaily(payments: List<PaymentEntity>, dayMillis: Long): List<PaymentEntity> {
        val key = formatDateKey(dayMillis)
        return payments.filter { it.type == "RECEIVED" && formatDateKey(it.dateMillis) == key }
            .sortedBy { it.dateMillis }
    }

    fun filterReceivedForRange(payments: List<PaymentEntity>, fromMillis: Long, toMillis: Long): List<PaymentEntity> {
        val start = startOfDayMillis(minOf(fromMillis, toMillis))
        val end = endOfDayMillis(maxOf(fromMillis, toMillis))
        return payments.filter { it.type == "RECEIVED" && it.dateMillis in start..end }
            .sortedBy { it.dateMillis }
    }

    fun filterExpensesForDaily(expenses: List<ExpenseEntity>, dayMillis: Long): List<ExpenseEntity> {
        val key = formatDateKey(dayMillis)
        return expenses.filter { formatDateKey(it.dateMillis) == key }
            .sortedBy { it.dateMillis }
    }

    fun filterExpensesForRange(expenses: List<ExpenseEntity>, fromMillis: Long, toMillis: Long): List<ExpenseEntity> {
        val start = startOfDayMillis(minOf(fromMillis, toMillis))
        val end = endOfDayMillis(maxOf(fromMillis, toMillis))
        return expenses.filter { it.dateMillis in start..end }
            .sortedBy { it.dateMillis }
    }

    fun groupSalesByDate(sales: List<SaleEntity>): List<DateGroupedSales> {
        return sales
            .sortedBy { it.saleDateMillis }
            .groupBy { formatDateKey(it.saleDateMillis) }
            .entries
            .sortedBy { it.key }
            .map { (key, list) ->
                val sampleMillis = list.first().saleDateMillis
                DateGroupedSales(
                    dateKey = key,
                    dateLabel = formatDate(sampleMillis),
                    dayTotalSale = list.sumOf { it.totalAmount },
                    bills = list
                )
            }
    }
}
