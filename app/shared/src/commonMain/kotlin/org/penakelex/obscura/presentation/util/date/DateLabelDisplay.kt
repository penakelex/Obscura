@file:Suppress("ktlint:standard:no-wildcard-imports")

package org.penakelex.obscura.presentation.util.date

import androidx.compose.runtime.Composable
import obscura.app.shared.generated.resources.*
import org.jetbrains.compose.resources.StringResource
import org.penakelex.obscura.presentation.util.text.TextSpec
import org.penakelex.obscura.presentation.util.text.resolve

@Composable
fun DateLabel.toDisplayString(): String = textSpec().resolve()

private fun DateLabel.textSpec(): TextSpec =
    when (this) {
        is DateLabel.Today -> TextSpec(Res.string.date_time_only, listOf(time))
        is DateLabel.Yesterday -> TextSpec(Res.string.date_yesterday_with_time, listOf(time))
        is DateLabel.ThisWeek ->
            TextSpec(
                Res.string.date_day_month_time,
                listOf(dayOfMonth, monthShortResource(monthNumber), time),
            )
        is DateLabel.ThisYear ->
            TextSpec(
                Res.string.date_day_month,
                listOf(dayOfMonth, monthShortResource(monthNumber)),
            )
        is DateLabel.Older ->
            TextSpec(
                Res.string.date_day_month_year,
                listOf(dayOfMonth, monthShortResource(monthNumber), year),
            )
        DateLabel.JustNow -> TextSpec(Res.string.date_just_now)
        is DateLabel.MinutesAgo -> TextSpec(Res.string.date_minutes_ago, listOf(minutes))
        is DateLabel.HoursAgo -> TextSpec(Res.string.date_hours_ago, listOf(hours))
        is DateLabel.DaysAgo -> TextSpec(Res.string.date_days_ago, listOf(days))
        is DateLabel.InMinutes -> TextSpec(Res.string.date_in_minutes, listOf(minutes))
        is DateLabel.InHours -> TextSpec(Res.string.date_in_hours, listOf(hours))
        is DateLabel.InDays -> TextSpec(Res.string.date_in_days, listOf(days))
    }

private fun monthShortResource(month: Int): StringResource =
    when (month) {
        1 -> Res.string.month_short_1
        2 -> Res.string.month_short_2
        3 -> Res.string.month_short_3
        4 -> Res.string.month_short_4
        5 -> Res.string.month_short_5
        6 -> Res.string.month_short_6
        7 -> Res.string.month_short_7
        8 -> Res.string.month_short_8
        9 -> Res.string.month_short_9
        10 -> Res.string.month_short_10
        11 -> Res.string.month_short_11
        12 -> Res.string.month_short_12
        else -> error("Month number out of range: $month")
    }
