package com.tiktokauto.scheduler

import com.tiktokauto.scheduler.domain.AutoSlotCalculator
import com.tiktokauto.scheduler.domain.SlotMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.ZonedDateTime

class AutoSlotCalculatorTest {

    private val utc = ZoneOffset.UTC

    @Test
    fun dailySlots_skipsPastSlotsOnFirstDayAndRollsOverDays() {
        val day = LocalDate.of(2026, 12, 26)
        val now = ZonedDateTime.of(day, LocalTime.of(14, 0), utc).toInstant().toEpochMilli()

        val slots = AutoSlotCalculator.calculateSlots(
            count = 4,
            mode = SlotMode.DAILY_SLOTS,
            startDateEpochDay = day.toEpochDay(),
            startTimeMinutes = 12 * 60,
            dailyTimesMinutes = listOf(18 * 60, 12 * 60), // intentionally unsorted
            intervalHours = 6,
            zoneId = utc,
            nowMillis = now
        )

        val expected = listOf(
            ZonedDateTime.of(day, LocalTime.of(18, 0), utc),
            ZonedDateTime.of(day.plusDays(1), LocalTime.of(12, 0), utc),
            ZonedDateTime.of(day.plusDays(1), LocalTime.of(18, 0), utc),
            ZonedDateTime.of(day.plusDays(2), LocalTime.of(12, 0), utc)
        ).map { it.toInstant().toEpochMilli() }

        assertEquals(expected, slots)
    }

    @Test
    fun everyNHours_generatesExactIntervalSequence() {
        val day = LocalDate.of(2026, 12, 27)
        val now = ZonedDateTime.of(day, LocalTime.of(8, 0), utc).toInstant().toEpochMilli()

        val slots = AutoSlotCalculator.calculateSlots(
            count = 3,
            mode = SlotMode.EVERY_N_HOURS,
            startDateEpochDay = day.toEpochDay(),
            startTimeMinutes = 10 * 60,
            dailyTimesMinutes = emptyList(),
            intervalHours = 6,
            zoneId = utc,
            nowMillis = now
        )

        val expected = listOf(
            ZonedDateTime.of(day, LocalTime.of(10, 0), utc),
            ZonedDateTime.of(day, LocalTime.of(16, 0), utc),
            ZonedDateTime.of(day, LocalTime.of(22, 0), utc)
        ).map { it.toInstant().toEpochMilli() }

        assertEquals(expected, slots)
    }

    @Test
    fun zeroCount_returnsEmptyList() {
        val slots = AutoSlotCalculator.calculateSlots(
            count = 0,
            mode = SlotMode.DAILY_SLOTS,
            startDateEpochDay = LocalDate.of(2026, 12, 26).toEpochDay(),
            startTimeMinutes = 12 * 60,
            dailyTimesMinutes = listOf(18 * 60),
            intervalHours = 4,
            zoneId = utc,
            nowMillis = 0L
        )
        assertTrue(slots.isEmpty())
    }
}
