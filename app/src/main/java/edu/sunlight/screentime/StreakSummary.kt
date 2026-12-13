package edu.sunlight.screentime

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val WEEK_STREAK_DAYS = 7
private const val MONTH_STREAK_DAYS = 30
private const val HUNDRED_DAY_STREAK_DAYS = 100

/** Current morning-routine streak shown in the Home header. */
@Composable
@Suppress("FunctionNaming")
internal fun StreakSummary(currentStreak: Int, accent: Color, labelColor: Color) {
  val description = pluralStringResource(R.plurals.current_streak, currentStreak, currentStreak)
  val label = stringResource(R.string.streak_label)
  val icon =
      when {
        currentStreak >= HUNDRED_DAY_STREAK_DAYS -> R.drawable.streak_100_purple
        currentStreak >= MONTH_STREAK_DAYS -> R.drawable.streak_30_blue
        currentStreak >= WEEK_STREAK_DAYS -> R.drawable.streak_7_red
        currentStreak >= 1 -> R.drawable.streak_1_orange
        else -> R.drawable.streak_0_gray
      }
  Row(
      modifier = Modifier.testTag("streak-summary"),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      verticalAlignment = Alignment.CenterVertically,
  ) {
    BasicText(
        buildAnnotatedString {
          withStyle(
              SpanStyle(color = labelColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
          ) {
            append(label)
          }
          append(" ")
          append(currentStreak.toString())
        },
        modifier = Modifier.semantics { contentDescription = description },
        style = TextStyle(color = accent, fontSize = 20.sp, fontWeight = FontWeight.Medium),
    )
    Image(
        painter = painterResource(icon),
        contentDescription = null,
        modifier = Modifier.size(28.dp).testTag("streak-icon"),
    )
  }
}
