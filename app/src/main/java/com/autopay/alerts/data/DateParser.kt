package com.autopay.alerts.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

object DateParser {

    private val zone: ZoneId get() = ZoneId.systemDefault()

    private val months = mapOf(
        "jan" to 1, "feb" to 2, "mar" to 3, "apr" to 4, "may" to 5, "jun" to 6,
        "jul" to 7, "aug" to 8, "sep" to 9, "oct" to 10, "nov" to 11, "dec" to 12,
    )

    private val ymd = Regex("""\b(20\d{2})[-/.](\d{1,2})[-/.](\d{1,2})\b""")
    private val dmy = Regex("""\b(\d{1,2})[-/.](\d{1,2})[-/.](\d{2,4})\b""")
    private val dMonY = Regex("""(?i)\b(\d{1,2})(?:st|nd|rd|th)?[\s\-/]*(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\.?(?:[\s\-/,']*(\d{4}|\d{2})\b)?""")
    private val monDY = Regex("""(?i)\b(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\.?\s+(\d{1,2})(?:st|nd|rd|th)?\b(?:,?\s*(\d{4}))?""")

    fun toLocal(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
    fun toMs(d: LocalDate): Long = d.atStartOfDay(zone).toInstant().toEpochMilli()
    fun startOfDay(ms: Long): Long = toMs(toLocal(ms))

    private fun build(y: Int?, m: Int, d: Int, ref: LocalDate): LocalDate? {
        if (m !in 1..12 || d !in 1..31) return null
        var year = when {
            y == null -> ref.year
            y < 100 -> 2000 + y
            else -> y
        }
        if (year !in 2000..2100) return null
        return try {
            var date = LocalDate.of(year, m, d)
            if (y == null && date.isBefore(ref.minusDays(30))) {
                year += 1
                date = LocalDate.of(year, m, d)
            }
            date
        } catch (e: Exception) {
            null
        }
    }

    /** Returns every date found in [text] (start-of-day millis), in order of appearance. */
    fun findDates(text: String, refMs: Long): List<Long> {
        val ref = toLocal(refMs)
        val found = ArrayList<Pair<Int, LocalDate>>()
        ymd.findAll(text).forEach { m ->
            build(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt(), ref)?.let { found += m.range.first to it }
        }
        dmy.findAll(text).forEach { m ->
            if (found.any { it.first == m.range.first }) return@forEach
            build(m.groupValues[3].toInt(), m.groupValues[2].toInt(), m.groupValues[1].toInt(), ref)?.let { found += m.range.first to it }
        }
        dMonY.findAll(text).forEach { m ->
            val mon = months[m.groupValues[2].lowercase().take(3)] ?: return@forEach
            val y = m.groupValues[3].takeIf { it.isNotEmpty() }?.toIntOrNull()
            build(y, mon, m.groupValues[1].toInt(), ref)?.let { found += m.range.first to it }
        }
        monDY.findAll(text).forEach { m ->
            val mon = months[m.groupValues[1].lowercase().take(3)] ?: return@forEach
            val y = m.groupValues[3].takeIf { it.isNotEmpty() }?.toIntOrNull()
            build(y, mon, m.groupValues[2].toInt(), ref)?.let { found += m.range.first to it }
        }
        val low = text.lowercase()
        Regex("""\btomorrow\b""").find(low)?.let { found += it.range.first to ref.plusDays(1) }
        Regex("""\btoday\b""").find(low)?.let { found += it.range.first to ref }
        return found.sortedBy { it.first }.map { toMs(it.second) }.distinct()
    }

    /** Best due date: first date that is today or later relative to the SMS date. */
    fun findDueDate(text: String, smsDate: Long): Long? {
        val sod = startOfDay(smsDate)
        return findDates(text, smsDate).firstOrNull { it >= sod }
    }

    fun daysBetween(fromMs: Long, toMs: Long): Long =
        java.time.temporal.ChronoUnit.DAYS.between(toLocal(fromMs), toLocal(toMs))
}
