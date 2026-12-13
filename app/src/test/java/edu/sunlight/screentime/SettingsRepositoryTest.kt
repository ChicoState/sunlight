package edu.sunlight.screentime

import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringSetPreferencesKey
import java.time.DayOfWeek
import java.time.LocalTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SettingsRepositoryTest {
  @Test
  fun `editing an existing daily schedule persists selected weekdays and keeps other times`() =
      runBlocking {
        val dailyKey = stringSetPreferencesKey("sunlight_times")
        val store = FakePreferencesDataStore(preferencesOf(dailyKey to setOf("420", "540")))
        val repository = SettingsRepository(store)
        val morning = LocalTime.of(7, 0)
        val friday = SunlightTime(morning, setOf(DayOfWeek.FRIDAY))
        val sunday = SunlightTime(morning, setOf(DayOfWeek.SUNDAY))
        val other = SunlightTime(LocalTime.of(9, 0))

        assertEquals(
            listOf(SunlightTime(morning), other),
            repository.settings.first().sunlightTimes,
        )

        repository.changeSunlightTime(morning, friday)
        repository.changeSunlightTime(null, sunday)
        assertEquals(
            listOf(friday.copy(days = friday.days + sunday.days), other),
            SettingsRepository(store).settings.first().sunlightTimes,
        )
        assertNull(store.data.first()[dailyKey])
      }

  @Test
  fun `empty store yields no wake-up time and the default duration`() = runBlocking {
    val settings = SettingsRepository(FakePreferencesDataStore()).settings.first()
    assertEquals(emptyList<SunlightTime>(), settings.sunlightTimes)
    assertEquals(DEFAULT_SUNLIGHT_MINUTES, settings.sunlightMinutes)
  }

  @Test
  fun `legacy wake-up time is migrated and survives reopening the repository`() = runBlocking {
    val hourKey = intPreferencesKey("release_hour")
    val minuteKey = intPreferencesKey("release_minute")
    val timesKey = stringSetPreferencesKey("weekly_sunlight_times")
    val store =
        FakePreferencesDataStore(
            preferencesOf(
                hourKey to 6,
                minuteKey to 45,
                intPreferencesKey("sunlight_minutes") to 30,
            )
        )
    val expected =
        RoutineSettings(
            sunlightTimes = listOf(SunlightTime(LocalTime.of(6, 45))),
            sunlightMinutes = 30,
        )

    assertEquals(expected, SettingsRepository(store).settings.first())
    val migrated = store.data.first()
    assertEquals(DayOfWeek.entries.map { "${it.value}:405" }.toSet(), migrated[timesKey])
    assertNull(migrated[hourKey])
    assertNull(migrated[minuteKey])
    assertEquals(expected, SettingsRepository(store).settings.first())
  }

  @Test
  fun `an explicitly empty schedule takes precedence over a legacy wake-up time`() = runBlocking {
    val store =
        FakePreferencesDataStore(
            preferencesOf(
                intPreferencesKey("release_hour") to 6,
                intPreferencesKey("release_minute") to 45,
                stringSetPreferencesKey("sunlight_times") to emptySet(),
            )
        )

    assertEquals(
        emptyList<SunlightTime>(),
        SettingsRepository(store).settings.first().sunlightTimes,
    )
  }

  @Test
  fun `corrupt saved values fall back instead of crashing`() = runBlocking {
    val store =
        FakePreferencesDataStore(
            preferencesOf(
                intPreferencesKey("release_hour") to 25,
                intPreferencesKey("release_minute") to 0,
                intPreferencesKey("sunlight_minutes") to 0,
            )
        )
    val settings = SettingsRepository(store).settings.first()
    assertEquals(emptyList<SunlightTime>(), settings.sunlightTimes)
    assertEquals(DEFAULT_SUNLIGHT_MINUTES, settings.sunlightMinutes)
  }

  @Test
  fun `saved values round trip under the new keys`() = runBlocking {
    val store = FakePreferencesDataStore()
    val repository = SettingsRepository(store)
    val afternoon = SunlightTime(LocalTime.of(13, 5), setOf(DayOfWeek.TUESDAY))
    repository.changeSunlightTime(null, afternoon)
    repository.saveSunlightMinutes(1)
    val settings = repository.settings.first()
    assertEquals(listOf(afternoon), settings.sunlightTimes)
    assertEquals(1, settings.sunlightMinutes)
    val raw = store.data.first()
    assertEquals(setOf("2:785"), raw[stringSetPreferencesKey("weekly_sunlight_times")])
    assertEquals(1, raw[intPreferencesKey("sunlight_minutes")])
  }

  @Test
  fun `multiple saved times are sorted, deduplicated, and can all be cleared`() = runBlocking {
    val store = FakePreferencesDataStore()
    val repository = SettingsRepository(store)
    val morning = SunlightTime(LocalTime.of(6, 30))
    val afternoon = SunlightTime(LocalTime.of(13, 5))

    repository.changeSunlightTime(null, afternoon)
    repository.changeSunlightTime(null, morning)
    repository.changeSunlightTime(null, morning)
    assertEquals(
        listOf(morning, afternoon),
        SettingsRepository(store).settings.first().sunlightTimes,
    )

    repository.changeSunlightTime(afternoon.time, null)
    repository.changeSunlightTime(morning.time, null)
    assertEquals(
        emptyList<SunlightTime>(),
        SettingsRepository(store).settings.first().sunlightTimes,
    )
    assertEquals(
        emptySet<String>(),
        store.data.first()[stringSetPreferencesKey("weekly_sunlight_times")],
    )
  }
}
