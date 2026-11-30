package com.gamescheck.app.util

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object DateUtils {
    private val displayFmt = DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.CHINA)

    fun todayKey(): String = LocalDate.now().toString()

    fun key(date: LocalDate): String = date.toString()

    fun parse(key: String): LocalDate = runCatching { LocalDate.parse(key) }.getOrElse { LocalDate.now() }

    fun displayToday(): String = LocalDate.now().format(displayFmt)

    fun displayKey(key: String): String = runCatching {
        LocalDate.parse(key).format(DateTimeFormatter.ofPattern("M月d日", Locale.CHINA))
    }.getOrDefault(key)

    fun parseTime(text: String): LocalTime? = runCatching {
        val parts = text.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toInt()
        val m = parts[1].toInt()
        if (h !in 0..23 || m !in 0..59) null else LocalTime.of(h, m)
    }.getOrNull()

    fun formatTime(t: LocalTime): String = String.format(Locale.US, "%02d:%02d", t.hour, t.minute)
}
