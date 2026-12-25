package dev.redfox.alarmzy.presentation

import dev.redfox.alarmzy.domain.model.RepeatMode
import dev.redfox.alarmzy.presentation.alarmedit.AlarmEditUiState
import dev.redfox.alarmzy.presentation.common.timeUntil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class DatedAlarmEditTest {
    private val now = LocalDateTime.of(2026, 12, 25, 14, 0)
    private val zone = ZoneId.of("Asia/Kolkata")

    @Test
    fun `only a dated alarm can be in the past`() {
        val today = AlarmEditUiState(hour = 8, repeatMode = RepeatMode.OnDate(LocalDate.of(2026, 12, 25)))
        assertTrue(today.datePassed(now))
        assertFalse(today.copy(hour = 15).datePassed(now))
        assertFalse(today.copy(repeatMode = RepeatMode.OneTime).datePassed(now))
    }

    @Test
    fun `wait is told in its two largest units`() {
        assertEquals("8 days 16 h", timeUntil(now, LocalDateTime.of(2027, 1, 3, 6, 30), zone))
        assertEquals("1 day", timeUntil(now, now.plusDays(1), zone))
        assertEquals("3 h 20 min", timeUntil(now, now.plusMinutes(200), zone))
        assertEquals("5 min", timeUntil(now.plusSeconds(20), now.plusMinutes(5), zone))
    }
}
