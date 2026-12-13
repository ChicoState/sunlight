package edu.sunlight.screentime

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SunlightScreenTest {
  @get:Rule val compose = createComposeRule()

  @Test
  fun setupKeepsScheduleEditorAndStartAccessible() {
    var timeChoices = 0
    var starts = 0
    compose.setContent {
      SunlightScreen(screenState(FocusPhase.SETUP), { timeChoices++ }, { starts++ }, {})
    }
    compose.onNodeWithText("Add Sunlight Time").performScrollTo().performClick()
    compose.onNodeWithTag("tab-Home").performClick()
    compose.onNodeWithText("Try morning routine").performScrollTo().performClick()
    compose.runOnIdle {
      assertEquals(1, timeChoices)
      assertEquals(1, starts)
    }
  }

  @Test
  fun activeSessionRequiresHoldToEnd() {
    var ends = 0
    compose.setContent { SunlightScreen(screenState(FocusPhase.WAITING), {}, {}, { ends++ }) }
    val end = compose.onNodeWithText("Hold to exit early")
    end.performClick()
    compose.runOnIdle { assertEquals(0, ends) }
    end.performTouchInput { longClick() }
    compose.runOnIdle { assertEquals(1, ends) }
    compose.onNodeWithText("Try morning routine").assertDoesNotExist()
    compose.onNodeWithText("Change").assertDoesNotExist()
  }

  @Test
  fun sunlightCheckShowsCameraGuidance() {
    compose.setContent { SunlightScreen(screenState(FocusPhase.SEEKING_SUNLIGHT), {}, {}, {}) }
    compose.onNodeWithText("Find the morning light.").assertIsDisplayed()
    compose
        .onNodeWithText("Keep the front camera uncovered.", substring = true)
        .performScrollTo()
        .assertIsDisplayed()
  }

  @Test
  fun finalCountdownShowsRemainingTime() {
    compose.setContent { SunlightScreen(screenState(FocusPhase.FINAL_COUNTDOWN), {}, {}, {}) }
    compose.onNodeWithText("14:59").assertIsDisplayed()
    compose
        .onNodeWithText(
            "Preview: the camera is off during this timer. Repeated sunlight checks are not available yet."
        )
        .performScrollTo()
        .assertIsDisplayed()
  }

  @Test
  fun completedSessionCanStartAgain() {
    var starts = 0
    compose.setContent { SunlightScreen(screenState(FocusPhase.COMPLETE), {}, { starts++ }, {}) }
    compose.onNodeWithText("Morning routine complete.").assertIsDisplayed()
    compose.onNodeWithText("Try morning routine again").performScrollTo().performClick()
    compose.runOnIdle { assertEquals(1, starts) }
  }

  @Test
  fun homeShowsLabeledStreakCountThenIconBelowSubtitle() {
    compose.setContent {
      SunlightScreen(
          screenState(FocusPhase.SETUP).copy(streak = StreakState(3, 7, LocalDate.of(2026, 11, 2))),
          {},
          {},
          {},
      )
    }

    val subtitle = compose.onNodeWithText("A brighter start to your day.")
    val streak = compose.onNodeWithTag("streak-summary")
    val count = compose.onNodeWithText("Streak: 3")
    val icon = compose.onNodeWithTag("streak-icon")
    streak.assertIsDisplayed()
    count.assertIsDisplayed()
    icon.assertIsDisplayed()
    assertTrue(
        subtitle.fetchSemanticsNode().boundsInRoot.bottom <=
            streak.fetchSemanticsNode().boundsInRoot.top
    )
    assertTrue(
        count.fetchSemanticsNode().boundsInRoot.right <= icon.fetchSemanticsNode().boundsInRoot.left
    )
  }

  @Test
  fun homeStreakFlameKeepsDrawableColorsAcrossMilestones() {
    val current = mutableIntStateOf(0)
    compose.setContent {
      SunlightScreen(
          screenState(FocusPhase.SETUP).copy(streak = StreakState(current.intValue)),
          {},
          {},
          {},
      )
    }

    val milestones =
        mapOf(
            0..0 to setOf(Color(0xFF9299A4), Color(0xFFCBD0D7)),
            1..6 to setOf(Color(0xFFFF6723), Color(0xFFFFB02E)),
            7..29 to setOf(Color(0xFFE53935), Color(0xFFFF9E42)),
            30..99 to setOf(Color(0xFF2879EF), Color(0xFF75E5FF)),
            100..101 to setOf(Color(0xFF923FE6), Color(0xFFE9A0FF)),
        )
    for ((days, colors) in milestones) {
      for (day in setOf(days.first, days.last)) {
        compose.runOnIdle { current.intValue = day }
        val pixels = compose.onNodeWithTag("streak-icon").captureToImage().toPixelMap()
        val actualColors =
            List(pixels.height) { y -> List(pixels.width) { x -> pixels[x, y] } }.flatten().toSet()
        assertTrue(
            "Streak of $day days should render both drawable colors",
            actualColors.containsAll(colors),
        )
      }
    }
  }

  @Test
  fun bottomNavigationOpensSeparatePagesAndReturnsHome() {
    compose.setContent { SunlightScreen(screenState(FocusPhase.SETUP), {}, {}, {}) }
    compose.onNodeWithTag("tab-Settings").assertDoesNotExist()
    listOf("Blocked apps", "Alarms").forEach { page ->
      compose.onNodeWithTag("tab-$page").assertIsDisplayed().performClick().assertIsSelected()
      compose.onNodeWithTag("page-$page").assertIsDisplayed()
      compose.onNodeWithText("Try morning routine").assertDoesNotExist()
    }
    compose.onNodeWithTag("tab-Home").performClick().assertIsSelected()
    compose.onNodeWithText("Next Sunlight Time").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun homeAddActionOpensAlarmsAndAlarmsShowsEverySunlightTime() {
    var additions = 0
    compose.setContent {
      SunlightScreen(
          screenState(FocusPhase.SETUP),
          { additions++ },
          {},
          {},
      )
    }

    compose.onNodeWithText("Add Sunlight Time").performScrollTo().performClick()
    compose.onNodeWithTag("page-Alarms").assertIsDisplayed()
    compose.onNodeWithText("7:00 AM").assertIsDisplayed()
    compose.onNodeWithText("1:05 PM").assertIsDisplayed()
    compose.runOnIdle { assertEquals(1, additions) }
  }

  @Test
  fun alarmsTrashActionRemovesTheSelectedTime() {
    var removed: LocalTime? = null
    compose.setContent {
      SunlightScreen(
          screenState(FocusPhase.SETUP),
          {},
          {},
          {},
          onRemoveSunlightTime = { removed = it },
      )
    }

    compose.onNodeWithTag("tab-Alarms").performClick()
    compose.onNodeWithContentDescription("Remove 1:05 PM").performClick()
    compose.runOnIdle { assertEquals(LocalTime.of(13, 5), removed) }
  }

  @Test
  fun earlyExitRemainsAvailableAwayFromHome() {
    var ends = 0
    compose.setContent {
      SunlightScreen(screenState(FocusPhase.FINAL_COUNTDOWN), {}, {}, { ends++ })
    }
    compose.onNodeWithTag("tab-Alarms").performClick().assertIsSelected()
    compose.onNodeWithText("Hold to exit early").performTouchInput { longClick() }
    compose.runOnIdle { assertEquals(1, ends) }
  }

  @Test
  fun durationIsEditableAndNumberedStagesAreGone() {
    var edits = 0
    compose.setContent {
      SunlightScreen(
          screenState(FocusPhase.SETUP).copy(sunlightMinutes = 25),
          {},
          {},
          {},
          onChooseDuration = { edits++ },
      )
    }
    compose.onNodeWithTag("sunlight-duration").performScrollTo().performClick()
    compose.onNodeWithText("25 min").assertIsDisplayed()
    compose.onNodeWithText("1 Wake up").assertDoesNotExist()
    compose.onNodeWithText("2 Sunlight").assertDoesNotExist()
    compose.runOnIdle { assertEquals(1, edits) }
  }

  @Test
  fun debugActionIsExplicitAndAbsentFromReleaseUi() {
    compose.setContent { SunlightScreen(screenState(FocusPhase.SETUP), {}, {}, {}) }
    compose.onNodeWithText("Debug: simulate sunlight").assertDoesNotExist()
  }

  @Test
  fun debugButtonStartsTheInjectedLightTest() {
    var tests = 0
    compose.setContent {
      SunlightScreen(
          screenState(FocusPhase.SETUP).copy(debugAvailable = true),
          {},
          {},
          {},
          onDebugSunlight = { tests++ },
      )
    }
    compose.onNodeWithText("Debug: simulate sunlight").performScrollTo().performClick()
    compose.runOnIdle { assertEquals(1, tests) }
  }

  private fun screenState(phase: FocusPhase): SunlightScreenState {
    val now = Instant.parse("2026-10-21T06:00:00Z")
    return SunlightScreenState(
        nextSunlightTime = LocalTime.of(7, 0),
        phase = phase,
        statusMessage = "Session status",
        displayNow = now,
        countdownEndsAt = now.plusSeconds(899),
        sunlightTimes = listOf(SunlightTime(LocalTime.of(7, 0)), SunlightTime(LocalTime.of(13, 5))),
    )
  }
}
