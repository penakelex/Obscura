package org.penakelex.obscura.presentation.util.date

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.math.abs
import kotlin.time.Clock
import kotlin.time.Instant

object DateFormatter {
    fun formatListLabel(instant: Instant): DateLabel {
        val now = Clock.System.now()
        val timeZone = TimeZone.currentSystemDefault()

        val nowLocal = now.toLocalDateTime(timeZone)
        val targetLocal = instant.toLocalDateTime(timeZone)

        val nowDate = LocalDate(nowLocal.year, nowLocal.month, nowLocal.day)
        val targetDate = LocalDate(targetLocal.year, targetLocal.month, targetLocal.day)
        val daysDiff = abs(nowDate.daysUntil(targetDate))

        val time = formatTime(targetLocal.hour, targetLocal.minute)

        return when {
            daysDiff == 0 -> DateLabel.Today(time)
            daysDiff == 1 -> DateLabel.Yesterday(time)
            daysDiff < 7L ->
                DateLabel.ThisWeek(
                    dayOfMonth = targetLocal.day,
                    monthNumber = targetLocal.month.number,
                    time = time,
                )
            targetLocal.year == nowLocal.year ->
                DateLabel.ThisYear(
                    dayOfMonth = targetLocal.day,
                    monthNumber = targetLocal.month.number,
                )
            else ->
                DateLabel.Older(
                    dayOfMonth = targetLocal.day,
                    monthNumber = targetLocal.month.number,
                    year = targetLocal.year,
                )
        }
    }

    fun formatRelative(instant: Instant): DateLabel {
        val diffMillis = (instant - Clock.System.now()).inWholeMilliseconds
        val isFuture = diffMillis > 0
        val absDiffMillis = abs(diffMillis)

        val diffSeconds = absDiffMillis / 1000
        val diffMinutes = diffSeconds / 60
        val diffHours = diffMinutes / 60
        val diffDays = diffHours / 24

        return when {
            diffSeconds < 60 -> DateLabel.JustNow
            diffMinutes < 60 ->
                pastOrFuture(
                    isFuture,
                    past = { DateLabel.MinutesAgo(diffMinutes.toInt()) },
                    future = { DateLabel.InMinutes(diffMinutes.toInt()) },
                )
            diffHours < 24 ->
                pastOrFuture(
                    isFuture,
                    past = { DateLabel.HoursAgo(diffHours.toInt()) },
                    future = { DateLabel.InHours(diffHours.toInt()) },
                )
            diffDays < 7 ->
                pastOrFuture(
                    isFuture,
                    past = { DateLabel.DaysAgo(diffDays.toInt()) },
                    future = { DateLabel.InDays(diffDays.toInt()) },
                )
            else -> formatListLabel(instant)
        }
    }

    private fun pastOrFuture(
        isFuture: Boolean,
        past: () -> DateLabel,
        future: () -> DateLabel,
    ): DateLabel = if (isFuture) future() else past()

    private fun formatTime(
        hour: Int,
        minute: Int,
    ): String = "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"
}
