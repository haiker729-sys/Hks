package com.example.core.utils

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class DateBounds(
    val startMillis: Long,
    val endMillis: Long
)

object IstDateUtils {
    val istTimeZone: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

    private fun istCalendar(millis: Long = System.currentTimeMillis()): Calendar =
        Calendar.getInstance(istTimeZone).apply { timeInMillis = millis }

    fun monthKey(date: Date = Date()): String {
        val sdf = SimpleDateFormat("yyyy-MM", Locale.US).apply { timeZone = istTimeZone }
        return sdf.format(date)
    }

    fun dayKey(date: Date = Date()): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = istTimeZone }
        return sdf.format(date)
    }

    fun formatDate(date: Date): String {
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.US).apply { timeZone = istTimeZone }
        return sdf.format(date)
    }

    fun formatDateTime(date: Date): String {
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).apply { timeZone = istTimeZone }
        return sdf.format(date)
    }

    fun istHour(date: Date): Int = istCalendar(date.time).get(Calendar.HOUR_OF_DAY)

    fun istDayOfMonth(date: Date): Int = istCalendar(date.time).get(Calendar.DAY_OF_MONTH)

    fun istMonthOneBased(date: Date): Int = istCalendar(date.time).get(Calendar.MONTH) + 1

    fun istDayMonthLabel(date: Date): String {
        val cal = istCalendar(date.time)
        return "${cal.get(Calendar.DAY_OF_MONTH)}/${cal.get(Calendar.MONTH) + 1}"
    }

    fun lastNIstMonthKeys(count: Int, anchorMillis: Long = System.currentTimeMillis()): List<String> {
        val cal = istCalendar(anchorMillis)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        val keys = mutableListOf<String>()
        for (i in (count - 1) downTo 0) {
            val c = cal.clone() as Calendar
            c.add(Calendar.MONTH, -i)
            keys.add(monthKey(c.time))
        }
        return keys
    }

    fun istDayBounds(anchorMillis: Long = System.currentTimeMillis()): DateBounds {
        val start = istCalendar(anchorMillis).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val end = istCalendar(anchorMillis).apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return DateBounds(start.timeInMillis, end.timeInMillis)
    }

    fun istWeekBounds(anchorMillis: Long = System.currentTimeMillis()): DateBounds {
        val end = istCalendar(anchorMillis).apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        val start = istCalendar(anchorMillis).apply {
            add(Calendar.DAY_OF_YEAR, -6)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return DateBounds(start.timeInMillis, end.timeInMillis)
    }

    fun istMonthBounds(anchorMillis: Long = System.currentTimeMillis()): DateBounds {
        val start = istCalendar(anchorMillis).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val end = (start.clone() as Calendar).apply {
            add(Calendar.MONTH, 1)
            add(Calendar.MILLISECOND, -1)
        }
        return DateBounds(start.timeInMillis, end.timeInMillis)
    }

    fun istYearBounds(anchorMillis: Long = System.currentTimeMillis()): DateBounds {
        val start = istCalendar(anchorMillis).apply {
            set(Calendar.MONTH, Calendar.JANUARY)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val end = istCalendar(anchorMillis).apply {
            set(Calendar.MONTH, Calendar.DECEMBER)
            set(Calendar.DAY_OF_MONTH, 31)
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return DateBounds(start.timeInMillis, end.timeInMillis)
    }
}
