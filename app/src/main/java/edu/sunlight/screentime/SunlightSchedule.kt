package edu.sunlight.screentime

import java.time.DayOfWeek
import java.time.LocalTime

private const val MINUTES_PER_DAY = 24 * 60
private const val MINUTES_PER_HOUR = 60

internal val EVERY_DAY: Set<DayOfWeek> = DayOfWeek.entries.toSet()

internal data class SunlightTime(val time: LocalTime, val days: Set<DayOfWeek> = EVERY_DAY) {
  init {
    require(days.isNotEmpty())
  }
}

internal fun encodeSunlightSchedule(schedule: List<SunlightTime>): Set<String> =
    schedule
        .flatMap { (time, days) ->
          val minutes = time.hour * MINUTES_PER_HOUR + time.minute
          days.map { day -> "${day.value}:$minutes" }
        }
        .toSet()

internal fun decodeSunlightSchedule(values: Set<String>): List<SunlightTime> =
    values
        .mapNotNull { value ->
          val day = value.substringBefore(':').toIntOrNull()
          val time = decodeMinuteOfDay(value.substringAfter(':', ""))
          if (day != null && day in 1..DayOfWeek.entries.size && time != null) {
            time to DayOfWeek.of(day)
          } else null
        }
        .groupBy({ it.first }, { it.second })
        .toSortedMap()
        .map { (time, days) -> SunlightTime(time, days.toSet()) }

internal fun decodeDailySunlightTimes(values: Set<String>): List<SunlightTime> =
    values.mapNotNull(::decodeMinuteOfDay).distinct().sorted().map { SunlightTime(it) }

private fun decodeMinuteOfDay(value: String): LocalTime? =
    value
        .toIntOrNull()
        ?.takeIf { it in 0 until MINUTES_PER_DAY }
        ?.let { LocalTime.of(it / MINUTES_PER_HOUR, it % MINUTES_PER_HOUR) }
