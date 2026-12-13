package edu.sunlight.screentime

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockRepositoryTest {
  private val store = FakePreferencesDataStore()
  private val repository = AppLockRepository(store) { ZoneId.of("UTC") }
  private val noon = Instant.parse("2026-10-07T12:00:00Z")
  private val lateNight = Instant.parse("2026-10-07T23:00:00Z")

  @Test
  fun `defaults to off with a ten pm lock time`() = runBlocking {
    val settings = repository.current()
    assertFalse(settings.enabled)
    assertEquals(LocalTime.of(22, 0), settings.lockTime)
    assertTrue(settings.packages.isEmpty())
    assertNull(settings.armedAt)
  }

  @Test
  fun `saves settings and arms from the edit time`() = runBlocking {
    assertTrue(repository.updatePackages(noon) { it + "com.example.video" })
    assertTrue(repository.setLockTime(LocalTime.of(21, 30), noon))
    assertTrue(repository.setEnabled(true, noon))
    val settings = repository.current()
    assertEquals(setOf("com.example.video"), settings.packages)
    assertEquals(LocalTime.of(21, 30), settings.lockTime)
    assertTrue(settings.enabled)
    assertEquals(noon, settings.armedAt)
  }

  @Test
  fun `queued selections use the latest saved packages`() = runBlocking {
    coroutineScope {
      launch { repository.updatePackages(noon) { it + "com.example.video" } }
      launch { repository.updatePackages(noon) { it + "com.example.chat" } }
    }
    repository.updatePackages(noon) { it - "com.example.video" }

    assertEquals(setOf("com.example.chat"), repository.current().packages)
  }

  @Test
  fun `refuses edits while locked so a lock cannot be loosened`() = runBlocking {
    repository.updatePackages(noon) { it + "com.example.video" }
    repository.setEnabled(true, noon)
    assertFalse(repository.setEnabled(false, lateNight))
    assertFalse(repository.updatePackages(lateNight) { emptySet() })
    assertFalse(repository.setLockTime(LocalTime.of(23, 30), lateNight))
    val settings = repository.current()
    assertTrue(settings.enabled)
    assertEquals(LocalTime.of(22, 0), settings.lockTime)
    assertEquals(setOf("com.example.video"), settings.packages)
  }

  @Test
  fun `drops malformed package names when saving and loading`() = runBlocking {
    repository.updatePackages(noon) { setOf("com.example.video", "not a package") }
    assertEquals(setOf("com.example.video"), repository.current().packages)
    store.edit {
      it[stringSetPreferencesKey("locked_packages")] = setOf("bad name", "com.example.ok")
      it[intPreferencesKey("lock_hour")] = 99
    }
    val loaded = repository.current()
    assertEquals(setOf("com.example.ok"), loaded.packages)
    assertEquals(LocalTime.of(22, 0), loaded.lockTime)
  }

  @Test
  fun `completed routine unlocks and emergency unlock is recorded separately`() = runBlocking {
    repository.updatePackages(noon) { it + "com.example.video" }
    repository.setEnabled(true, noon)
    val zone = ZoneId.of("UTC")
    assertTrue(repository.recordEmergencyUnlock(lateNight))
    val afterOverride = repository.current()
    assertEquals(lateNight, afterOverride.lastEmergencyUnlockAt)
    assertEquals(1, afterOverride.emergencyUnlockCount)
    assertNull(afterOverride.lastRoutineCompletedAt)
    assertFalse(AppLockPolicy.isLocked("com.example.video", afterOverride, lateNight, zone))

    val morning = Instant.parse("2026-10-08T22:30:00Z")
    repository.recordRoutineCompleted(morning)
    val afterPass = repository.current()
    assertEquals(morning, afterPass.lastRoutineCompletedAt)
    assertFalse(AppLockPolicy.isLocked("com.example.video", afterPass, morning, zone))
  }

  @Test
  fun `emergency unlock is ignored when nothing is locked`() = runBlocking {
    repository.updatePackages(noon) { it + "com.example.video" }
    repository.setEnabled(true, noon)
    assertFalse(repository.recordEmergencyUnlock(noon))
    assertNull(repository.current().lastEmergencyUnlockAt)
  }
}
