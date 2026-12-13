package edu.sunlight.screentime

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

internal object SessionPlanner {
  fun nextSunlightTime(now: Instant, schedule: List<SunlightTime>, zone: ZoneId): Instant? {
    val today = now.atZone(zone).toLocalDate()
    return (0..DayOfWeek.entries.size)
        .asSequence()
        .flatMap { offset -> occurrencesOn(today.plusDays(offset.toLong()), schedule, zone) }
        .filter { it.isAfter(now) }
        .minOrNull()
  }

  fun latestSunlightTimeDue(
      wakeAt: Instant,
      now: Instant,
      schedule: List<SunlightTime>,
      zone: ZoneId,
  ): Instant? {
    if (!now.isAfter(wakeAt)) return null
    val today = now.atZone(zone).toLocalDate()
    return (0..DayOfWeek.entries.size)
        .asSequence()
        .flatMap { offset -> occurrencesOn(today.minusDays(offset.toLong()), schedule, zone) }
        .filter { it.isAfter(wakeAt) && !it.isAfter(now) }
        .maxOrNull()
  }

  private fun occurrencesOn(date: LocalDate, schedule: List<SunlightTime>, zone: ZoneId) =
      schedule
          .asSequence()
          .filter { date.dayOfWeek in it.days }
          .map { date.atTime(it.time).atZone(zone).toInstant() }

  fun nextRelease(now: Instant, releaseTimes: List<LocalTime>, zone: ZoneId): Instant? {
    if (releaseTimes.isEmpty()) return null
    val today = now.atZone(zone).toLocalDate()
    return releaseTimes
        .map { releaseTime ->
          val candidate = today.atTime(releaseTime).atZone(zone).toInstant()
          if (candidate.isAfter(now)) candidate
          else today.plusDays(1).atTime(releaseTime).atZone(zone).toInstant()
        }
        .minOrNull()
  }
}
