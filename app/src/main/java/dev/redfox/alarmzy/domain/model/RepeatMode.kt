package dev.redfox.alarmzy.domain.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

sealed interface RepeatMode {
    data object OneTime : RepeatMode
    data object Daily : RepeatMode
    data object Weekdays : RepeatMode
    data object Weekends : RepeatMode
    data class Custom(val days: Set<DayOfWeek>) : RepeatMode
    /** Rings once, on [date] only. */
    data class OnDate(val date: LocalDate) : RepeatMode

    fun toDays(): Set<DayOfWeek> = when (this) {
        is OneTime, is OnDate -> emptySet()
        is Daily -> DayOfWeek.entries.toSet()
        is Weekdays -> setOf(
            DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY, DayOfWeek.FRIDAY
        )
        is Weekends -> setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
        is Custom -> days
    }

    val displayName: String
        get() = when (this) {
            is OneTime -> "Once"
            is OnDate -> formatDate(date)
            is Daily -> "Every day"
            is Weekdays -> "Weekdays"
            is Weekends -> "Weekends"
            is Custom -> {
                if (days.size == 7) "Every day"
                else days.sortedBy { it.value }
                    .joinToString(", ") { it.name.take(3).lowercase().replaceFirstChar { c -> c.uppercase() } }
            }
        }

    companion object {
        /** "Sat, Jan 3", with the year when it isn't this one. */
        fun formatDate(date: LocalDate, today: LocalDate = LocalDate.now()): String =
            date.format(
                DateTimeFormatter.ofPattern(if (date.year == today.year) "EEE, MMM d" else "EEE, MMM d, yyyy", Locale.getDefault())
            )

        fun fromDays(days: Set<DayOfWeek>): RepeatMode = when {
            days.isEmpty() -> OneTime
            days.size == 7 -> Daily
            days == setOf(
                DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY, DayOfWeek.FRIDAY
            ) -> Weekdays
            days == setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY) -> Weekends
            else -> Custom(days)
        }
    }
}
