package edu.sunlight.screentime

import java.time.Instant
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test

class TimeDisplayTest {
  @Test
  fun `midnight displays as 12 AM`() {
    assertEquals("12:00 AM", displayTime(LocalTime.MIDNIGHT))
  }

  @Test
  fun `noon displays as 12 PM`() {
    assertEquals("12:00 PM", displayTime(LocalTime.NOON))
  }

  @Test
  fun `afternoon uses 12 hour time with minutes`() {
    assertEquals("1:05 PM", displayTime(LocalTime.of(13, 5)))
  }

  @Test
  fun `remaining countdown pads minutes and seconds`() {
    val now = Instant.parse("2026-10-22T05:00:00Z")
    assertEquals("02:05", remainingCountdown(now, now.plusSeconds(125)))
  }

  @Test
  fun `missing or expired countdown displays zero`() {
    val now = Instant.parse("2026-10-22T05:00:00Z")
    assertEquals("00:00", remainingCountdown(now, null))
    assertEquals("00:00", remainingCountdown(now, now.minusSeconds(1)))
  }
}
