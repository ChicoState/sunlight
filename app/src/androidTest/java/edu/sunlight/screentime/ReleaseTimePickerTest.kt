package edu.sunlight.screentime

import android.widget.TimePicker
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.assertion.ViewAssertions.doesNotExist
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom
import androidx.test.espresso.matcher.ViewMatchers.isChecked
import androidx.test.espresso.matcher.ViewMatchers.isEnabled
import androidx.test.espresso.matcher.ViewMatchers.withText
import java.time.DayOfWeek
import java.time.LocalTime
import org.hamcrest.Matchers.not
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

class ReleaseTimePickerTest {
  @get:Rule val compose = createAndroidComposeRule<SunlightActivity>()

  @Test
  fun nightlyLockPickerShowsOnlyTheDailyLockTimeControls() {
    var saved: LocalTime? = null
    compose.activityRule.scenario.onActivity { activity ->
      showLockTimePicker(activity, LocalTime.of(22, 0)) { saved = it }
    }

    onView(withText("Every day")).inRoot(isDialog()).check(doesNotExist())
    setPickerTime(21, 30)
    onView(withText("Set time")).inRoot(isDialog()).perform(click())
    compose.runOnIdle { assertEquals(LocalTime.of(21, 30), saved) }
  }

  @Test
  fun cancellingNightlyLockTimeEditKeepsTheDisplayedTime() {
    compose.onNodeWithTag("tab-Blocked apps").performClick()
    val lockTime = compose.onNodeWithTag("lock-time")
    compose.waitUntil(5_000) {
      compose.onAllNodesWithTag("lock-time").fetchSemanticsNodes().isNotEmpty()
    }
    lockTime.performScrollTo().performClick()
    var savedTime: LocalTime? = null
    onView(isAssignableFrom(TimePicker::class.java)).inRoot(isDialog()).check { view, error ->
      if (error != null) throw error
      val picker = view as TimePicker
      savedTime = LocalTime.of(picker.hour, picker.minute)
      picker.hour = (picker.hour + 1) % 24
    }
    onView(withText("Cancel")).inRoot(isDialog()).perform(click())

    lockTime.performClick()
    onView(isAssignableFrom(TimePicker::class.java)).inRoot(isDialog()).check { view, error ->
      if (error != null) throw error
      val picker = view as TimePicker
      assertEquals(savedTime, LocalTime.of(picker.hour, picker.minute))
    }
    onView(withText("Cancel")).inRoot(isDialog()).perform(click())
  }

  @Test
  fun selectedWeekdaySurvivesRecreationAndCancellingAnEdit() {
    val monday = displayDay(DayOfWeek.MONDAY)
    openAddPicker()
    onView(isAssignableFrom(TimePicker::class.java)).inRoot(isDialog()).check { view, error ->
      if (error != null) throw error
      val picker = view as TimePicker
      assertFalse(picker.is24HourView)
      picker.hour = 13
      picker.minute = 5
    }
    onView(withText("Every day")).inRoot(isDialog()).perform(scrollTo(), click())
    onView(withText("Save")).inRoot(isDialog()).check(matches(not(isEnabled())))
    onView(withText(monday)).inRoot(isDialog()).perform(scrollTo(), click())
    onView(withText("Save")).inRoot(isDialog()).perform(click())
    waitForTime("sunlight-time-13-5")
    compose.onNodeWithText("1:05 PM").performScrollTo().assertIsDisplayed()

    compose.activityRule.scenario.recreate()
    compose.onNodeWithTag("tab-Alarms").performClick()
    waitForTime("sunlight-time-13-5")

    compose.onNodeWithTag("sunlight-time-13-5").performClick()
    onView(isAssignableFrom(TimePicker::class.java)).inRoot(isDialog()).check { view, error ->
      if (error != null) throw error
      val picker = view as TimePicker
      assertEquals(13, picker.hour)
      assertEquals(5, picker.minute)
      picker.hour = 0
    }
    onView(withText(monday)).inRoot(isDialog()).check(matches(isChecked()))
    onView(withText(displayDay(DayOfWeek.TUESDAY)))
        .inRoot(isDialog())
        .check(matches(not(isChecked())))
    onView(withText("Cancel")).inRoot(isDialog()).perform(click())
    compose.onNodeWithText("1:05 PM").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun removingATimePersistsAfterRecreation() {
    openAddPicker()
    setPickerTime(14, 17)
    onView(withText("Save")).inRoot(isDialog()).perform(click())

    compose.onNodeWithText("Add Sunlight Time").performClick()
    setPickerTime(14, 18)
    onView(withText("Save")).inRoot(isDialog()).perform(click())
    waitForTime("sunlight-time-14-18")

    compose.onNodeWithContentDescription("Remove 2:17 PM").performClick()
    compose.waitUntil(5_000) {
      compose.onAllNodesWithTag("sunlight-time-14-17").fetchSemanticsNodes().isEmpty()
    }

    compose.activityRule.scenario.recreate()
    compose.onNodeWithTag("tab-Alarms").performClick()
    waitForTime("sunlight-time-14-18")
    compose.onNodeWithTag("sunlight-time-14-17").assertDoesNotExist()
  }

  private fun waitForTime(tag: String) {
    compose.waitUntil(5_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
  }

  private fun openAddPicker() {
    compose.onNodeWithText("Add Sunlight Time").performScrollTo().performClick()
  }

  private fun setPickerTime(hour: Int, minute: Int) {
    onView(isAssignableFrom(TimePicker::class.java)).inRoot(isDialog()).check { view, error ->
      if (error != null) throw error
      (view as TimePicker).apply {
        this.hour = hour
        this.minute = minute
      }
    }
  }
}
