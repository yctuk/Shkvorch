package com.shkvorch.app.ui

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val RU: Locale = Locale("ru")
private val dayMonthFormatter = DateTimeFormatter.ofPattern("d MMMM", RU)

fun greetingForNow(): String {
    val hour = LocalTime.now().hour
    return when {
        hour in 5..11 -> "Доброе утро"
        hour in 12..17 -> "Добрый день"
        hour in 18..22 -> "Добрый вечер"
        else -> "Доброй ночи"
    }
}

fun todayEyebrow(): String {
    val today = LocalDate.now()
    val weekday = today.dayOfWeek.getDisplayName(TextStyle.FULL, RU)
        .replaceFirstChar { it.titlecase(RU) }
    return "Сегодня · $weekday, ${today.format(dayMonthFormatter)}"
}
