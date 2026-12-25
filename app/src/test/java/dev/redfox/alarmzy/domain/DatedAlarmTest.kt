package dev.redfox.alarmzy.domain

import dev.redfox.alarmzy.data.local.entity.AlarmEntity
import dev.redfox.alarmzy.data.repository.AlarmRepositoryImpl.Companion.isExpired
import dev.redfox.alarmzy.data.repository.AlarmRepositoryImpl.Companion.nextTrigger
import dev.redfox.alarmzy.data.repository.AlarmRepositoryImpl.Companion.repeatMode
import dev.redfox.alarmzy.domain.model.RepeatMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class DatedAlarmTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val now = ZonedDateTime.of(2026, 12, 25, 14, 0, 0, 0, zone)
    private fun alarm(date: String?, hour: Int = 6, minute: Int = 30) = AlarmEntity(hour = hour, minute = minute, date = date)
    private fun at(y: Int, mo: Int, d: Int, h: Int, mi: Int) =
        ZonedDateTime.of(y, mo, d, h, mi, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun `rings on its date, across the year end`() {
        assertEquals(at(2027, 1, 3, 6, 30), alarm("2027-01-03").nextTrigger(now))
        assertEquals(RepeatMode.OnDate(LocalDate.of(2027, 1, 3)), alarm("2027-01-03").repeatMode())
    }

    @Test
    fun `expires once its moment passes, not before`() {
        assertTrue(alarm("2026-12-25", 6).isExpired(now))
        assertTrue(alarm("2026-12-24", 23).isExpired(now))
        assertFalse(alarm("2026-12-25", 18).isExpired(now))
    }

    @Test
    fun `alarms without a date never expire and still roll to tomorrow`() {
        assertFalse(alarm(null).isExpired(now))
        assertEquals(at(2026, 12, 26, 6, 30), alarm(null).nextTrigger(now))
    }
}
