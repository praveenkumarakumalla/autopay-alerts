package com.autopay.alerts.ui

import com.autopay.alerts.data.DateParser
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/** Privacy mode: when on, every amount on screen shows as ₹••••. */
object Privacy {
    var hidden by androidx.compose.runtime.mutableStateOf(false)
}

object Fmt {
    private val inr: NumberFormat = NumberFormat.getNumberInstance(Locale("en", "IN")).apply {
        maximumFractionDigits = 2
        minimumFractionDigits = 0
    }
    private val dt = DateTimeFormatter.ofPattern("dd MMM, hh:mm a", Locale.ENGLISH)
    private val d = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)
    private val dShort = DateTimeFormatter.ofPattern("EEE, dd MMM", Locale.ENGLISH)

    fun money(v: Double): String = if (Privacy.hidden) "₹••••" else "₹" + inr.format(v)

    fun moneyShort(v: Double): String = if (Privacy.hidden) "₹••••" else when {
        v >= 10_000_000 -> "₹" + String.format(Locale.US, "%.1fCr", v / 10_000_000)
        v >= 100_000 -> "₹" + String.format(Locale.US, "%.1fL", v / 100_000)
        v >= 10_000 -> "₹" + String.format(Locale.US, "%.1fK", v / 1_000)
        else -> "₹" + inr.format(Math.round(v))
    }

    private fun zdt(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
    fun dateTime(ms: Long): String = zdt(ms).format(dt)
    fun date(ms: Long): String = zdt(ms).format(d)
    fun dayShort(ms: Long): String = zdt(ms).format(dShort)

    fun dueLabel(ms: Long): String {
        val days = DateParser.daysBetween(System.currentTimeMillis(), ms)
        return when {
            days < 0 -> "Overdue"
            days == 0L -> "Today"
            days == 1L -> "Tomorrow"
            else -> "In $days days"
        }
    }

    fun initials(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return when {
            parts.isEmpty() -> "?"
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> (parts[0].take(1) + parts[1].take(1)).uppercase()
        }
    }
}
