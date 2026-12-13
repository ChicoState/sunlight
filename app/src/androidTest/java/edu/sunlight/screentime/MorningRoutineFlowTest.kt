package edu.sunlight.screentime

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.content.IntentFilter
import android.provider.Settings
import android.widget.NumberPicker
import android.widget.TimePicker
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.platform.app.InstrumentationRegistry
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class MorningRoutineFlowTest {
  @get:Rule val compose = createAndroidComposeRule<SunlightActivity>()

  @Test
  fun homeShowsTheMorningRoutineWithoutDeveloperControls() {
    compose.onNodeWithText("Try morning routine").performScrollTo().assertIsDisplayed()
    compose.onNodeWithText("Debug: simulate sunlight").assertDoesNotExist()
    compose.onNodeWithTag("debug-speed").assertDoesNotExist()
  }

  @Test
  fun savedDurationSurvivesRecreation() {
    compose.onNodeWithTag("sunlight-duration").performScrollTo().performClick()
    onView(isAssignableFrom(NumberPicker::class.java)).inRoot(isDialog()).check { view, error ->
      if (error != null) throw error
      (view as NumberPicker).value = 1
    }
    onView(withText("Save")).inRoot(isDialog()).perform(click())
    compose.onNodeWithText("1 min").assertIsDisplayed()
    // Reopening verifies the value shown by the actual duration editor.
    compose.onNodeWithTag("sunlight-duration").performClick()
    onView(isAssignableFrom(NumberPicker::class.java)).inRoot(isDialog()).check { view, error ->
      if (error != null) throw error
      assertEquals(1, (view as NumberPicker).value)
      view.value = 40
    }
    onView(withText("Cancel")).inRoot(isDialog()).perform(click())
    compose.onNodeWithText("1 min").assertIsDisplayed()
    compose.activityRule.scenario.recreate()
    compose.waitUntil(5_000) {
      compose.onAllNodesWithText("1 min").fetchSemanticsNodes().isNotEmpty()
    }
    compose.onNodeWithText("1 min").assertIsDisplayed()
  }

  @Test
  fun startingBeforeWakeUpWaitsWithoutRequestingCamera() {
    val future = LocalTime.now().plusMinutes(10)
    compose.onNodeWithText("Add Sunlight Time").performScrollTo().performClick()
    onView(isAssignableFrom(TimePicker::class.java)).inRoot(isDialog()).check { view, error ->
      if (error != null) throw error
      (view as TimePicker).apply {
        hour = future.hour
        minute = future.minute
      }
    }
    onView(withText("Save")).inRoot(isDialog()).perform(click())
    compose.onNodeWithTag("tab-Home").performClick()

    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val overlaySettings =
        instrumentation.addMonitor(
            IntentFilter(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
              addDataScheme("package")
            },
            Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null),
            true,
        )
    try {
      val hasNightLightSettings =
          Intent(Settings.ACTION_NIGHT_DISPLAY_SETTINGS)
              .resolveActivity(compose.activity.packageManager) != null
      compose.onNodeWithText("Try morning routine").performScrollTo().performClick()
      if (hasNightLightSettings) {
        onView(withText("Not now")).inRoot(isDialog()).perform(click())
      }
      compose
          .onNodeWithText("Waiting for the next Sunlight Time.")
          .performScrollTo()
          .assertIsDisplayed()
      compose.onNodeWithText("Allow camera").assertDoesNotExist()
      compose.onNodeWithText("Debug: simulate sunlight").assertDoesNotExist()
      compose.onNodeWithTag("debug-speed").assertDoesNotExist()
      compose.onNodeWithText("Hold to exit early").performTouchInput { longClick() }
    } finally {
      instrumentation.removeMonitor(overlaySettings)
    }
  }
}
