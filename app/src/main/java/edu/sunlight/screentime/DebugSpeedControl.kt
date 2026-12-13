package edu.sunlight.screentime

import android.content.res.ColorStateList
import android.widget.SeekBar
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.ViewCompat

@Suppress("FunctionNaming")
@Composable
internal fun DebugSpeedControl(speed: Int, onChange: (Int) -> Unit) {
  val currentOnChange by rememberUpdatedState(onChange)
  Column(Modifier.fillMaxWidth().testTag("debug-speed")) {
    RoutineLabel("Time speed: ${speed}×", SunlightPalette.nightAccent)
    AndroidView(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        factory = { context ->
          SeekBar(context).apply {
            min = REAL_TIME_SPEED
            max = MAX_DEBUG_SPEED
            keyProgressIncrement = 1
            contentDescription = "Debug time speed"
            progressTintList = ColorStateList.valueOf(SunlightPalette.nightAccent.toArgb())
            thumbTintList = progressTintList
            setOnSeekBarChangeListener(
                object : SeekBar.OnSeekBarChangeListener {
                  override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) currentOnChange(progress)
                  }

                  override fun onStartTrackingTouch(bar: SeekBar?) = Unit

                  override fun onStopTrackingTouch(bar: SeekBar?) = Unit
                }
            )
          }
        },
        update = { bar ->
          if (bar.progress != speed) bar.progress = speed
          ViewCompat.setStateDescription(bar, "${speed}×")
        },
    )
    RoutineLabel(
        "${REAL_TIME_SPEED}× real time  ·  ${MAX_DEBUG_SPEED}× fastest",
        SunlightPalette.nightSecondary,
    )
  }
}
