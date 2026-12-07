package edu.sunlight.screentime

import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val KEY_STATUS = "status"
private const val UPDATE_INTERVAL_MILLIS = 1_000L
private const val DEBUG_UPDATE_INTERVAL_MILLIS = 50L

/** Activity-reported camera conditions while a real routine checks for light. */
internal enum class CameraEvent {
  STARTED,
  STOPPED,
  PERMISSION_MISSING,
  PERMISSION_DENIED,
}

/**
 * Owns the morning routine session, its clock, and the single screen state. The session is mirrored
 * into [SavedStateHandle] after every change so it survives configuration changes and process
 * death; settings come from [SettingsRepository] as a flow.
 */
@Suppress("LongParameterList")
internal class SunlightViewModel(
    private val savedState: SavedStateHandle,
    private val settings: SettingsRepository,
    private val streaks: StreakRepository,
    private val debugAvailable: Boolean,
    private val wallClock: RoutineClock,
    private val elapsedNanos: () -> Long,
    scope: CoroutineScope,
) : ViewModel(scope) {
  private var session = RoutineSession.restore(savedState, wallClock, elapsedNanos)
  private var announcedPhase = session?.routine?.phase
  private var status: String = savedState[KEY_STATUS] ?: ""
  private var routineSettings = RoutineSettings()
  private var savedStreak = StreakState()
  private val mutableState =
      MutableStateFlow(SunlightScreenState(null, FocusPhase.SETUP, status, wallClock.now(), null))

  val state: StateFlow<SunlightScreenState> = mutableState.asStateFlow()

  init {
    update {}
    viewModelScope.launch { settings.settings.collect { update { routineSettings = it } } }
    viewModelScope.launch { streaks.streak.collect { update { savedStreak = it } } }
  }

  /**
   * Advances the routine until cancelled. Callers run this in a scope that is active only while the
   * UI is resumed, so time-driven transitions pause with the foreground preview.
   */
  suspend fun runClock() {
    while (true) {
      tick()
      val current = state.value
      delay(
          if (current.debugMode && current.phase.isActive()) DEBUG_UPDATE_INTERVAL_MILLIS
          else UPDATE_INTERVAL_MILLIS
      )
    }
  }

  fun tick() = update {
    val current = session
    if (current != null) {
      val now = current.now()
      if (!current.isDebug) {
        val nextDue =
            latestScheduledTimeDue(
                current.routine.wakeAt,
                now,
                routineSettings.sunlightTimes,
            )
        if (nextDue != null) {
          current.routine.reset(nextDue)
          status = "It is time for another sunlight check."
        }
      }
      current.advance()
    }
  }

  fun startRoutine(debug: Boolean) {
    if (session?.routine?.phase?.isActive() == true) return
    val now = wallClock.now()
    val times = routineSettings.sunlightTimes
    val wakeAt =
        if (debug) now.takeIf { debugAvailable }
        else SessionPlanner.nextRelease(now, times, ZoneId.systemDefault())
    update {
      if (wakeAt == null) {
        if (!debug) status = "Add at least one Sunlight Time first."
      } else {
        val debugClock =
            if (debug) DebugRoutineClock(DebugClock(now, elapsedNanos()), elapsedNanos) else null
        val routine = MorningRoutine(wakeAt, routineSettings.sunlightMinutes)
        session = RoutineSession(routine, debugClock, wallClock).also { it.advance() }
        val wakeTime = wakeAt.atZone(ZoneId.systemDefault()).toLocalTime()
        status =
            if (debug) "Debug test: simulated sunlight. Camera stays off."
            else
                "Sunlight checking starts at ${displayTime(wakeTime)}. " +
                    "Camera stays off until then."
      }
    }
  }

  fun endSession() = update {
    session = null
    status = "You exited the morning routine preview early."
  }

  fun saveReleaseTime(time: LocalTime) {
    saveSunlightTime(null, time)
  }

  fun saveSunlightTime(existingTime: LocalTime?, newTime: LocalTime) {
    if (session?.routine?.phase?.isActive() == true) return
    val currentTimes = routineSettings.sunlightTimes
    val updated =
        if (existingTime != null) currentTimes.filterNot { it == existingTime } + newTime
        else currentTimes + newTime
    val newTimes = normalizeSunlightTimes(updated)
    update {
      routineSettings = routineSettings.copy(sunlightTimes = newTimes)
      status = "Sunlight Time saved for ${displayTime(newTime)}."
    }
    viewModelScope.launch { settings.saveSunlightTimes(newTimes) }
  }

  fun removeSunlightTime(time: LocalTime) {
    if (session?.routine?.phase?.isActive() == true) return
    val newTimes = routineSettings.sunlightTimes.filterNot { it == time }
    update {
      routineSettings = routineSettings.copy(sunlightTimes = newTimes)
      status = "Removed the ${displayTime(time)} Sunlight Time."
    }
    viewModelScope.launch { settings.saveSunlightTimes(newTimes) }
  }

  /** Duration is frozen during a routine; each routine snapshots it when it starts. */
  fun saveSunlightMinutes(minutes: Int) {
    if (session?.routine?.phase?.isActive() == true || minutes !in 1..MAX_SUNLIGHT_MINUTES) return
    update { routineSettings = routineSettings.copy(sunlightMinutes = minutes) }
    viewModelScope.launch { settings.saveSunlightMinutes(minutes) }
  }

  fun changeDebugSpeed(speed: Int) {
    val current = session ?: return
    if (debugAvailable && current.setDebugSpeed(speed)) update { current.advance() }
  }

  /** Readings publish state only when the light status or routine phase changes. */
  fun onLightReading(reading: LightCheck) {
    val current = session?.takeIf { it.needsCamera } ?: return
    current.acceptCameraLight(reading == LightCheck.BRIGHT)
    if (current.routine.phase != announcedPhase || status != reading.status) {
      update { status = reading.status }
    }
  }

  /** Returns true when the Activity should show the system camera-permission prompt. */
  fun onCameraEvent(event: CameraEvent): Boolean {
    val current = session?.takeIf { event == CameraEvent.STOPPED || it.needsCamera } ?: return false
    val prompt = event == CameraEvent.PERMISSION_MISSING && !current.cameraRequested
    val alreadyReported =
        event == CameraEvent.PERMISSION_MISSING &&
            current.cameraRequested &&
            current.cameraPermissionNeeded
    if (!alreadyReported) {
      update {
        when (event) {
          CameraEvent.STOPPED -> current.routine.resetLightCheck()
          CameraEvent.STARTED -> {
            current.cameraPermissionNeeded = false
            status = "Waiting for the front camera…"
          }
          CameraEvent.PERMISSION_MISSING -> {
            current.cameraPermissionNeeded = true
            current.cameraRequested = true
          }
          CameraEvent.PERMISSION_DENIED -> {
            current.cameraPermissionNeeded = true
            status = "Camera access is off. Allow access to check sunlight."
          }
        }
      }
    }
    return prompt
  }

  /** Applies [change], announces phase transitions, saves the session, and publishes state. */
  private inline fun update(change: () -> Unit) {
    change()
    val current = session
    val phase = current?.routine?.phase
    val completedNormally =
        current != null &&
            phase == FocusPhase.COMPLETE &&
            announcedPhase != FocusPhase.COMPLETE &&
            !current.isDebug
    if (current != null && phase != announcedPhase) {
      phaseNotice(current)?.let { status = it }
    }
    announcedPhase = phase
    if (current == null) RoutineSession.clear(savedState) else current.saveTo(savedState)
    savedState[KEY_STATUS] = status
    val now = current?.now() ?: wallClock.now()
    val nextAt =
        if (current != null && !current.isDebug) {
          SessionPlanner.nextRelease(
              current.routine.wakeAt,
              routineSettings.sunlightTimes,
              ZoneId.systemDefault(),
          )
        } else {
          SessionPlanner.nextRelease(
              now,
              routineSettings.sunlightTimes,
              ZoneId.systemDefault(),
          )
        }
    val nextSunlightTime = nextAt?.atZone(ZoneId.systemDefault())?.toLocalTime()
    mutableState.value =
        SunlightScreenState(
            nextSunlightTime = nextSunlightTime,
            phase = phase ?: FocusPhase.SETUP,
            statusMessage = status,
            displayNow = now,
            countdownEndsAt = current?.routine?.countdownEndsAt,
            sunlightMinutes = routineSettings.sunlightMinutes,
            debugAvailable = debugAvailable,
            debugMode = current?.isDebug ?: false,
            cameraPermissionNeeded = current?.cameraPermissionNeeded ?: false,
            debugSpeed = current?.debugSpeed ?: 1,
            streak =
                savedStreak.copy(
                    currentStreak =
                        StreakCalculator.currentStreakForToday(savedStreak, LocalDate.now())
                ),
            sunlightTimes = routineSettings.sunlightTimes,
        )
    if (completedNormally) {
      viewModelScope.launch { streaks.recordCompletion(LocalDate.now()) }
    }
  }

  companion object {
    fun factory(context: Context, debugAvailable: Boolean): ViewModelProvider.Factory {
      val appContext = context.applicationContext
      return viewModelFactory {
        initializer {
          SunlightViewModel(
              savedState = createSavedStateHandle(),
              settings = SettingsRepository(appContext.focusDataStore),
              streaks = StreakRepository(appContext.focusDataStore),
              debugAvailable = debugAvailable,
              wallClock = { Instant.now() },
              elapsedNanos = SystemClock::elapsedRealtimeNanos,
              scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
          )
        }
      }
    }
  }
}

private fun phaseNotice(session: RoutineSession): String? =
    when (session.routine.phase) {
      FocusPhase.FINAL_COUNTDOWN ->
          "${if (session.isDebug) "Simulated sunlight" else "Bright light"} detected. " +
              "Your ${session.routine.sunlightMinutes}-minute timer has started."
      FocusPhase.COMPLETE -> "Your morning timer is complete."
      else -> null
    }

private fun latestScheduledTimeDue(
    wakeAt: Instant,
    now: Instant,
    times: List<LocalTime>,
): Instant? {
  var latestDue: Instant? = null
  var next = SessionPlanner.nextRelease(wakeAt, times, ZoneId.systemDefault())
  while (next != null && !now.isBefore(next)) {
    latestDue = next
    next = SessionPlanner.nextRelease(next, times, ZoneId.systemDefault())
  }
  return latestDue
}
