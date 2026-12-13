package edu.sunlight.screentime

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal val Context.focusDataStore by preferencesDataStore(name = "focus_settings")

// Existing key names; renaming them requires an explicit migration (see infrastructure_plan.md).
private val releaseHourKey = intPreferencesKey("release_hour")
private val releaseMinuteKey = intPreferencesKey("release_minute")
private val dailyTimesKey = stringSetPreferencesKey("sunlight_times")
private val weeklyTimesKey = stringSetPreferencesKey("weekly_sunlight_times")
private val sunlightMinutesKey = intPreferencesKey("sunlight_minutes")
private const val MAX_HOUR = 23
private const val MAX_MINUTE = 59

internal data class RoutineSettings(
    val sunlightTimes: List<SunlightTime> = emptyList(),
    val sunlightMinutes: Int = DEFAULT_SUNLIGHT_MINUTES,
)

/** Wraps the local DataStore keys and validates every value read from disk. */
internal class SettingsRepository(private val dataStore: DataStore<Preferences>) {
  val settings: Flow<RoutineSettings> =
      dataStore.data
          .map { stored ->
            val preferences =
                if (stored[weeklyTimesKey] == null && stored.hasLegacySchedule()) {
                  dataStore.edit { current ->
                    if (current[weeklyTimesKey] == null)
                        current.writeSchedule(current.readSchedule())
                  }
                } else stored
            RoutineSettings(
                sunlightTimes = preferences.readSchedule(),
                sunlightMinutes = sunlightMinutesOrDefault(preferences[sunlightMinutesKey]),
            )
          }
          .distinctUntilChanged()

  suspend fun changeSunlightTime(previous: LocalTime?, replacement: SunlightTime?) {
    dataStore.edit { preferences ->
      val schedule = preferences.readSchedule().associateBy { it.time }.toMutableMap()
      schedule.remove(previous)
      if (replacement != null) {
        val existingDays = schedule[replacement.time]?.days.orEmpty()
        schedule[replacement.time] = replacement.copy(days = existingDays + replacement.days)
      }
      preferences.writeSchedule(schedule.values.toList())
    }
  }

  suspend fun saveSunlightMinutes(minutes: Int) {
    dataStore.edit { it[sunlightMinutesKey] = minutes }
  }
}

private fun Preferences.hasLegacySchedule(): Boolean =
    dailyTimesKey in this || releaseHourKey in this || releaseMinuteKey in this

private fun Preferences.readSchedule(): List<SunlightTime> =
    this[weeklyTimesKey]?.let(::decodeSunlightSchedule)
        ?: this[dailyTimesKey]?.let(::decodeDailySunlightTimes)
        ?: listOfNotNull(releaseTimeOrNull(this[releaseHourKey], this[releaseMinuteKey])).map {
          SunlightTime(it)
        }

private fun androidx.datastore.preferences.core.MutablePreferences.writeSchedule(
    schedule: List<SunlightTime>
) {
  this[weeklyTimesKey] = encodeSunlightSchedule(schedule)
  remove(dailyTimesKey)
  remove(releaseHourKey)
  remove(releaseMinuteKey)
}

private fun releaseTimeOrNull(hour: Int?, minute: Int?): LocalTime? {
  val validHour = hour?.takeIf { it in 0..MAX_HOUR }
  val validMinute = minute?.takeIf { it in 0..MAX_MINUTE }
  return if (validHour == null || validMinute == null) null
  else LocalTime.of(validHour, validMinute)
}
