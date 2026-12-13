package edu.sunlight.screentime

import java.time.Duration
import java.time.Instant

internal const val DEFAULT_SUNLIGHT_MINUTES = 15
internal const val MAX_SUNLIGHT_MINUTES = 120
internal const val REQUIRED_BRIGHT_SECONDS = 3L

internal enum class FocusPhase(private val active: Boolean) {
  SETUP(active = false),
  WAITING(active = true),
  SEEKING_SUNLIGHT(active = true),
  FINAL_COUNTDOWN(active = true),
  COMPLETE(active = false);

  fun isActive(): Boolean = active

  fun needsCamera(debugMode: Boolean): Boolean = this == SEEKING_SUNLIGHT && !debugMode
}

internal fun sunlightMinutesOrDefault(minutes: Int?): Int =
    minutes?.takeIf { it in 1..MAX_SUNLIGHT_MINUTES } ?: DEFAULT_SUNLIGHT_MINUTES

/**
 * Both camera frames and debug readings enter through [acceptLight].
 *
 * A non-null [countdownEndsAt] restores a routine whose light check already passed; the phase is
 * always derived from these values rather than stored separately.
 */
internal class MorningRoutine(
    var wakeAt: Instant,
    val sunlightMinutes: Int,
    countdownEndsAt: Instant? = null,
) {
  init {
    require(sunlightMinutes in 1..MAX_SUNLIGHT_MINUTES)
  }

  var countdownEndsAt: Instant? = countdownEndsAt
    private set

  var phase = if (countdownEndsAt == null) FocusPhase.WAITING else FocusPhase.FINAL_COUNTDOWN
    private set

  private var brightSince: Instant? = null

  fun advance(now: Instant) {
    if (phase == FocusPhase.WAITING && !now.isBefore(wakeAt)) {
      phase = FocusPhase.SEEKING_SUNLIGHT
    }
    if (phase == FocusPhase.FINAL_COUNTDOWN && !now.isBefore(countdownEndsAt)) {
      phase = FocusPhase.COMPLETE
    }
  }

  fun acceptLight(isBright: Boolean, now: Instant) {
    if (phase != FocusPhase.SEEKING_SUNLIGHT || now.isBefore(wakeAt)) return
    if (!isBright) {
      resetLightCheck()
      return
    }
    val since = brightSince ?: now.also { brightSince = it }
    if (Duration.between(since, now) >= REQUIRED_BRIGHT_DURATION) {
      countdownEndsAt = now.plus(Duration.ofMinutes(sunlightMinutes.toLong()))
      phase = FocusPhase.FINAL_COUNTDOWN
    }
  }

  fun resetLightCheck() {
    brightSince = null
  }

  fun reset(nextWakeAt: Instant) {
    wakeAt = nextWakeAt
    phase = FocusPhase.WAITING
    countdownEndsAt = null
    resetLightCheck()
  }

  private companion object {
    val REQUIRED_BRIGHT_DURATION: Duration = Duration.ofSeconds(REQUIRED_BRIGHT_SECONDS)
  }
}
