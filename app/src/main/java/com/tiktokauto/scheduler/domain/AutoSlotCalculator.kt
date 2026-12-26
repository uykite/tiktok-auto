package com.tiktokauto.scheduler.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

enum class SlotMode {
    DAILY_SLOTS,
    EVERY_N_HOURS,
    MANUAL
}

object AutoSlotCalculator {

    private const val MIN_FUTURE_BUFFER_MILLIS = 60_000L

    fun calculateSlots(
        count: Int,
        mode: SlotMode,
        startDateEpochDay: Long,
        startTimeMinutes: Int,
        dailyTimesMinutes: List<Int>,
        intervalHours: Int,
        zoneId: ZoneId = ZoneId.systemDefault(),
        nowMillis: Long = System.currentTimeMillis()
    ): List<Long> {
        if (count <= 0) return emptyList()

        val startDate = LocalDate.ofEpochDay(startDateEpochDay)
        val clampedStartMinutes = startTimeMinutes.coerceIn(0, 23 * 60 + 59)
        val startTime = LocalTime.of(clampedStartMinutes / 60, clampedStartMinutes % 60)

        return when (mode) {
            SlotMode.DAILY_SLOTS -> {
                val sortedTimes = dailyTimesMinutes
                    .map { it.coerceIn(0, 23 * 60 + 59) }
                    .distinct()
                    .sorted()
                    .ifEmpty { listOf(18 * 60) }

                val minAllowedMillis = nowMillis + MIN_FUTURE_BUFFER_MILLIS
                val result = ArrayList<Long>(count)
                var dayOffset = 0L

                while (result.size < count) {
                    val date = startDate.plusDays(dayOffset)
                    for (minutes in sortedTimes) {
                        val time = LocalTime.of(minutes / 60, minutes % 60)
                        val millis = ZonedDateTime.of(date, time, zoneId).toInstant().toEpochMilli()
                        if (dayOffset == 0L && millis < minAllowedMillis) {
                            continue
                        }
                        result.add(millis)
                        if (result.size == count) break
                    }
                    dayOffset++
                }
                result
            }

            SlotMode.EVERY_N_HOURS -> {
                val stepHours = intervalHours.coerceAtLeast(1).toLong()
                val baseDateTime = ZonedDateTime.of(startDate, startTime, zoneId)
                (0 until count).map { idx ->
                    baseDateTime.plusHours(stepHours * idx).toInstant().toEpochMilli()
                }
            }

            SlotMode.MANUAL -> {
                val baseDateTime = ZonedDateTime.of(startDate, startTime, zoneId)
                val minStart = Instant.ofEpochMilli(nowMillis + 5 * 60_000L).atZone(zoneId)
                val effectiveBase = if (baseDateTime.isBefore(minStart)) minStart else baseDateTime
                (0 until count).map { idx ->
                    effectiveBase.plusHours(idx.toLong()).toInstant().toEpochMilli()
                }
            }
        }
    }

    fun formatMinutes(minutes: Int): String {
        val clamped = minutes.coerceIn(0, 23 * 60 + 59)
        return "%02d:%02d".format(clamped / 60, clamped % 60)
    }
}
