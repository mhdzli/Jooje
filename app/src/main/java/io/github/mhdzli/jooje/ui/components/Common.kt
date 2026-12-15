package io.github.mhdzli.jooje.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.text.format.DateFormat
import android.widget.LinearLayout
import android.widget.NumberPicker
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.mhdzli.jooje.R
import io.github.mhdzli.jooje.domain.DecimalInput
import io.github.mhdzli.jooje.domain.PersianCalendar
import io.github.mhdzli.jooje.domain.PersianDate
import io.github.mhdzli.jooje.ui.format.Fmt
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime

/** Current time, refreshed every [periodMillis] while the composable is shown. */
@Composable
fun rememberNow(periodMillis: Long = 1000): State<Long> {
    val now = remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(periodMillis) {
        while (true) {
            now.longValue = System.currentTimeMillis()
            delay(periodMillis - System.currentTimeMillis() % periodMillis)
        }
    }
    return now
}

/** A date picker in the calendar chosen in Settings. */
fun pickDate(context: Context, initial: LocalDate, onPicked: (LocalDate) -> Unit) {
    if (Fmt.persian) pickPersianDate(context, initial, onPicked) else pickGregorianDate(context, initial, onPicked)
}

/** The platform date picker dialog. */
private fun pickGregorianDate(context: Context, initial: LocalDate, onPicked: (LocalDate) -> Unit) {
    DatePickerDialog(
        context,
        { _, y, m, d -> onPicked(LocalDate.of(y, m + 1, d)) },
        initial.year,
        initial.monthValue - 1,
        initial.dayOfMonth,
    ).show()
}

/**
 * A Persian (Solar Hijri) date picker: day, month and year wheels. The platform
 * picker only knows the Gregorian calendar. The layout mirrors itself in
 * right-to-left languages, so the day is read first in both directions.
 */
private fun pickPersianDate(context: Context, initial: LocalDate, onPicked: (LocalDate) -> Unit) {
    val start = PersianDate.of(initial)
    val thisYear = PersianDate.of(LocalDate.now()).year
    val formatter = NumberPicker.Formatter { Fmt.integer(it) }
    fun wheel() = NumberPicker(context).apply {
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        descendantFocusability = NumberPicker.FOCUS_BLOCK_DESCENDANTS // wheels only, no keyboard
    }
    val year = wheel().apply {
        minValue = minOf(start.year, thisYear - 20)
        maxValue = maxOf(start.year, thisYear + 1)
        value = start.year
        wrapSelectorWheel = false
        setFormatter(formatter)
    }
    val month = wheel().apply {
        minValue = 1
        maxValue = 12
        displayedValues = Array(12) { Fmt.persianMonth(it + 1) }
        value = start.month
    }
    val day = wheel().apply {
        minValue = 1
        maxValue = PersianCalendar.monthLength(start.year, start.month)
        value = start.day
        setFormatter(formatter)
    }
    // Esfand has 29 or 30 days and the first six months have 31.
    val fixDays = NumberPicker.OnValueChangeListener { _, _, _ ->
        day.maxValue = PersianCalendar.monthLength(year.value, month.value)
    }
    year.setOnValueChangedListener(fixDays)
    month.setOnValueChangedListener(fixDays)

    val padding = (16 * context.resources.displayMetrics.density).toInt()
    val row = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(padding, padding, padding, 0)
        addView(day)
        addView(month)
        addView(year)
    }
    android.app.AlertDialog.Builder(context)
        .setView(row)
        .setPositiveButton(android.R.string.ok) { _, _ ->
            onPicked(LocalDate.ofEpochDay(PersianDate(year.value, month.value, day.value).toEpochDay()))
        }
        .setNegativeButton(android.R.string.cancel, null)
        .show()
}

/** The platform time picker dialog, honouring the phone's 12/24-hour setting. */
fun pickTime(context: Context, initial: LocalTime, onPicked: (LocalTime) -> Unit) {
    TimePickerDialog(
        context,
        { _, h, m -> onPicked(LocalTime.of(h, m)) },
        initial.hour,
        initial.minute,
        DateFormat.is24HourFormat(context),
    ).show()
}

/** A text field for numbers that accepts "3.5", "3,5" and "۳٫۵". */
@Composable
fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    decimal: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { text -> onValueChange(text.filter { it.isDigit() || DecimalInput.isSeparator(it) }) },
        label = { Text(label) },
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun <T> Segmented(options: List<T>, selected: T?, label: @Composable (T) -> String, onSelect: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { i, option ->
            SegmentedButton(
                selected = option == selected,
                onClick = { onSelect(option) },
                shape = SegmentedButtonDefaults.itemShape(i, options.size),
            ) { Text(label(option), maxLines = 1) }
        }
    }
}

@Composable
fun SectionCard(title: String?, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 8.dp))
            }
            content()
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = { onConfirm(); onDismiss() }) { Text(confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
