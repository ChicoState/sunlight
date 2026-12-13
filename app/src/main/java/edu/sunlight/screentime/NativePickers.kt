package edu.sunlight.screentime

import android.app.AlertDialog
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.TimePicker
import androidx.activity.ComponentActivity
import java.time.DayOfWeek
import java.time.LocalTime

private const val DEFAULT_RELEASE_HOUR = 7

/** A native time spinner and weekly repeat controls for one Sunlight Time. */
internal fun ComponentActivity.showSunlightTimePicker(
    existing: SunlightTime?,
    nextTime: LocalTime?,
    onSelected: (SunlightTime) -> Unit,
) {
  val initial = existing?.time ?: nextTime ?: LocalTime.of(DEFAULT_RELEASE_HOUR, 0)
  val pickerView = layoutInflater.inflate(R.layout.release_time_picker, null)
  val picker = pickerView.findViewById<TimePicker>(R.id.release_time_picker)
  picker.setIs24HourView(false)
  picker.hour = initial.hour
  picker.minute = initial.minute
  val daysContainer = pickerView.findViewById<LinearLayout>(R.id.repeat_days)
  val everyDay = pickerView.findViewById<CheckBox>(R.id.repeat_every_day)
  val initialDays = existing?.days ?: EVERY_DAY
  val dayChecks =
      DayOfWeek.entries.associateWith { day ->
        CheckBox(daysContainer.context).apply {
          text = displayDay(day)
          isChecked = day in initialDays
          daysContainer.addView(this)
        }
      }
  val dialog =
      AlertDialog.Builder(this)
          .setTitle(
              if (existing == null) R.string.add_sunlight_time else R.string.edit_sunlight_time
          )
          .setView(pickerView)
          .setNegativeButton(android.R.string.cancel, null)
          .setPositiveButton(R.string.save_sunlight_time) { _, _ ->
            // Commit any keyboard edit before reading the native spinner's value.
            picker.clearFocus()
            val days = dayChecks.filterValues { it.isChecked }.keys
            onSelected(SunlightTime(LocalTime.of(picker.hour, picker.minute), days))
          }
          .show()
  val save = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
  everyDay.isChecked = initialDays == EVERY_DAY
  everyDay.setOnClickListener {
    val checked = everyDay.isChecked
    dayChecks.values.forEach { it.isChecked = checked }
    save.isEnabled = checked
  }
  dayChecks.values.forEach { checkbox ->
    checkbox.setOnClickListener {
      everyDay.isChecked = dayChecks.values.all { it.isChecked }
      save.isEnabled = dayChecks.values.any { it.isChecked }
    }
  }
}

/** Native NumberPicker dialog for the sunlight duration, bounded to 1–120 minutes. */
internal fun ComponentActivity.showDurationPicker(current: Int, onSelected: (Int) -> Unit) {
  val picker =
      NumberPicker(this).apply {
        minValue = 1
        maxValue = MAX_SUNLIGHT_MINUTES
        value = current
        wrapSelectorWheel = false
        contentDescription = "Sunlight duration in minutes"
      }
  AlertDialog.Builder(this)
      .setTitle("Sunlight duration")
      .setMessage("Choose 1–120 minutes.")
      .setView(picker)
      .setNegativeButton(android.R.string.cancel, null)
      .setPositiveButton("Save") { _, _ ->
        picker.clearFocus()
        onSelected(picker.value)
      }
      .show()
}
