package edu.sunlight.screentime

import java.time.DayOfWeek
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test

class SunlightScheduleTest {
  @Test
  fun `old daily values become times that repeat every day`() {
    val decoded = decodeDailySunlightTimes(setOf("810", "420", "0420", "bad", "-1", "1440"))
    assertEquals(
        listOf(SunlightTime(LocalTime.of(7, 0)), SunlightTime(LocalTime.of(13, 30))),
        decoded,
    )
  }

  @Test
  fun `weekly values round trip and corrupt values are ignored`() {
    val values = setOf("7:810", "1:420", "5:420")
    val decoded = decodeSunlightSchedule(values + setOf("0:420", "8:420", "1:1440", "2:-1", "420"))
    assertEquals(
        listOf(
            SunlightTime(LocalTime.of(7, 0), setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY)),
            SunlightTime(LocalTime.of(13, 30), setOf(DayOfWeek.SUNDAY)),
        ),
        decoded,
    )
    assertEquals(values, encodeSunlightSchedule(decoded))
  }
}
