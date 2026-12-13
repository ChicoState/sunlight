package edu.sunlight.screentime

import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private const val SECONDS_PER_MINUTE = 60
private val timeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

internal data class SunlightScreenState(
    val nextSunlightTime: LocalTime?,
    val phase: FocusPhase,
    val statusMessage: String,
    val displayNow: Instant,
    val countdownEndsAt: Instant?,
    val sunlightMinutes: Int = DEFAULT_SUNLIGHT_MINUTES,
    val debugAvailable: Boolean = false,
    val debugMode: Boolean = false,
    val cameraPermissionNeeded: Boolean = false,
    val debugSpeed: Int = 1,
    val streak: StreakState = StreakState(),
    val sunlightTimes: List<SunlightTime> = emptyList(),
    val nextSunlightDay: DayOfWeek? = null,
) {
  /** A real routine that is checking for light needs camera access and frames. */
  val needsCamera: Boolean
    get() = phase == FocusPhase.SEEKING_SUNLIGHT && !debugMode
}

internal enum class FocusPhase(val title: String, val guidance: String) {
  SETUP(
      "Your morning routine.",
      "A little sunlight before you start scrolling.",
  ),
  WAITING(
      "Waiting for the next Sunlight Time.",
      "Keep Sunlight open for this preview. No alarm will ring. Locked apps stay locked until your timer finishes.",
  ),
  SEEKING_SUNLIGHT(
      "Find the morning light.",
      "Keep the front camera uncovered. Bright artificial light may also pass the check.",
  ),
  FINAL_COUNTDOWN(
      "Your morning timer.",
      "Preview: the camera is off during this timer. Repeated sunlight checks are not available yet.",
  ),
  COMPLETE(
      "Morning routine complete.",
      "The preview timer has finished. You're ready for the day.",
  ),
}

internal fun FocusPhase.isActive(): Boolean =
    this == FocusPhase.WAITING ||
        this == FocusPhase.SEEKING_SUNLIGHT ||
        this == FocusPhase.FINAL_COUNTDOWN

internal fun FocusPhase.shouldRunBlueLightFilter(
    overlayAuthorized: Boolean,
    appInBackground: Boolean,
): Boolean = isActive() && overlayAuthorized && appInBackground

internal fun currentClock(now: Instant): String =
    now.atZone(ZoneId.systemDefault()).toLocalTime().format(timeFormatter)

internal fun remainingCountdown(now: Instant, countdownEndsAt: Instant?): String {
  val seconds = countdownEndsAt?.let { Duration.between(now, it).seconds.coerceAtLeast(0) } ?: 0
  return String.format(
      Locale.ROOT,
      "%02d:%02d",
      seconds / SECONDS_PER_MINUTE,
      seconds % SECONDS_PER_MINUTE,
  )
}

internal fun displayTime(time: LocalTime): String = time.format(timeFormatter)

internal fun displayDay(day: DayOfWeek): String =
    day.getDisplayName(TextStyle.FULL, Locale.getDefault())
