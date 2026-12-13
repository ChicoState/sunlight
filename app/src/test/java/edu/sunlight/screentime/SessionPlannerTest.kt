package edu.sunlight.screentime

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionPlannerTest {
  @Test
  fun `weekly schedule skips unscheduled days and finds the next selected time`() {
    val schedule =
        listOf(
            SunlightTime(LocalTime.of(7, 0), setOf(DayOfWeek.FRIDAY)),
            SunlightTime(LocalTime.of(9, 0), setOf(DayOfWeek.SUNDAY)),
        )

    assertEquals(
        Instant.parse("2026-10-11T09:00:00Z"),
        SessionPlanner.nextSunlightTime(
            Instant.parse("2026-10-09T07:00:00Z"),
            schedule,
            ZoneId.of("UTC"),
        ),
    )
  }

  @Test
  fun `a single selected weekday recurs the following week in local time`() {
    val schedule = listOf(SunlightTime(LocalTime.of(7, 0), setOf(DayOfWeek.SUNDAY)))

    assertEquals(
        Instant.parse("2026-03-08T14:00:00Z"),
        SessionPlanner.nextSunlightTime(
            Instant.parse("2026-03-01T15:00:00Z"),
            schedule,
            ZoneId.of("America/Los_Angeles"),
        ),
    )
  }

  @Test
  fun `chooses tomorrow when the release time has passed`() {
    val zone = ZoneId.of("UTC")
    val result =
        SessionPlanner.nextSunlightTime(
            Instant.parse("2026-10-07T18:00:00Z"),
            listOf(SunlightTime(LocalTime.of(7, 0)), SunlightTime(LocalTime.of(13, 30))),
            zone,
        )

    assertEquals(Instant.parse("2026-10-08T07:00:00Z"), result)
  }

  @Test
  fun `chooses the next of several remaining times today`() {
    val zone = ZoneId.of("UTC")
    val result =
        SessionPlanner.nextSunlightTime(
            Instant.parse("2026-10-07T08:00:00Z"),
            listOf(
                SunlightTime(LocalTime.of(18, 0)),
                SunlightTime(LocalTime.of(7, 0)),
                SunlightTime(LocalTime.of(13, 30)),
            ),
            zone,
        )

    assertEquals(Instant.parse("2026-10-07T13:30:00Z"), result)
  }

  @Test
  fun `a release exactly at the current time is skipped for the next slot`() {
    val result =
        SessionPlanner.nextSunlightTime(
            Instant.parse("2026-10-07T07:00:00Z"),
            listOf(SunlightTime(LocalTime.of(7, 0)), SunlightTime(LocalTime.of(13, 30))),
            ZoneId.of("UTC"),
        )

    assertEquals(Instant.parse("2026-10-07T13:30:00Z"), result)
  }

  @Test
  fun `tomorrow's release uses the local clock after a daylight saving transition`() {
    val result =
        SessionPlanner.nextSunlightTime(
            Instant.parse("2026-03-08T04:00:00Z"),
            listOf(SunlightTime(LocalTime.of(7, 0))),
            ZoneId.of("America/Los_Angeles"),
        )

    assertEquals(Instant.parse("2026-03-08T14:00:00Z"), result)
  }

  @Test
  fun `returns null when no sunlight times exist`() {
    val result =
        SessionPlanner.nextSunlightTime(
            Instant.parse("2026-10-07T08:00:00Z"),
            emptyList(),
            ZoneId.of("UTC"),
        )

    assertNull(result)
  }
}
