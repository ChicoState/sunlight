package edu.sunlight.screentime

import java.time.Instant

internal const val REAL_TIME_SPEED = 1
internal const val MAX_DEBUG_SPEED = 100
internal val DEBUG_SPEED_RANGE = REAL_TIME_SPEED..MAX_DEBUG_SPEED

/** Anchors each rate change so elapsed time is never rescaled retroactively. */
internal class DebugClock(start: Instant, elapsedNanos: Long, speed: Int = REAL_TIME_SPEED) {
  init {
    require(speed in DEBUG_SPEED_RANGE)
  }

  var anchorTime = start
    private set

  var anchorElapsed = elapsedNanos
    private set

  var speed = speed
    private set

  fun now(elapsedNanos: Long): Instant =
      anchorTime.plusNanos((elapsedNanos - anchorElapsed).coerceAtLeast(0) * speed)

  fun setSpeed(newSpeed: Int, elapsedNanos: Long) {
    require(newSpeed in DEBUG_SPEED_RANGE)
    anchorTime = now(elapsedNanos)
    anchorElapsed = elapsedNanos
    speed = newSpeed
  }
}
