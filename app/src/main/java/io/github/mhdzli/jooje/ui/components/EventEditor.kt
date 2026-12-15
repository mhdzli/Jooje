package io.github.mhdzli.jooje.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.mhdzli.jooje.R
import io.github.mhdzli.jooje.data.DiaperKind
import io.github.mhdzli.jooje.data.Event
import io.github.mhdzli.jooje.data.EventType
import io.github.mhdzli.jooje.data.Side
import io.github.mhdzli.jooje.domain.DecimalInput
import io.github.mhdzli.jooje.ui.format.Fmt
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * Create or edit one log entry. For a new entry of a timed type the user can
 * either start a timer (end left open) or enter a duration.
 */
@Composable
fun EventEditor(
    initial: Event,
    onDismiss: () -> Unit,
    onSave: (Event) -> Unit,
    onDelete: (Event) -> Unit,
) {
    val context = LocalContext.current
    val res = LocalResources.current
    val zone = ZoneId.systemDefault()
    val isNew = initial.id == 0L
    val type = initial.type
    val running = !isNew && initial.isRunning

    var start by rememberSaveable { mutableLongStateOf(initial.startTime) }
    var duration by rememberSaveable {
        mutableStateOf(initial.endTime?.let { ((it - initial.startTime) / 60_000.0).roundToInt().let(Fmt::integer) } ?: "")
    }
    var amount by rememberSaveable { mutableStateOf(initial.amountMl?.let { Fmt.input(it, 1) } ?: "") }
    var value by rememberSaveable { mutableStateOf(initial.value?.let { Fmt.input(it, 1) } ?: "") }
    var side by rememberSaveable { mutableStateOf(initial.side ?: if (type == EventType.BREAST) Side.LEFT else null) }
    var diaper by rememberSaveable { mutableStateOf(initial.diaperKind ?: if (type == EventType.DIAPER) DiaperKind.WET else null) }
    var note by rememberSaveable { mutableStateOf(initial.note) }
    var showErrors by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    val startLdt = LocalDateTime.ofInstant(Instant.ofEpochMilli(start), zone)
    fun setStart(ldt: LocalDateTime) {
        start = ldt.atZone(zone).toInstant().toEpochMilli()
    }

    // Validation (null = valid or not applicable).
    val amountValue = DecimalInput.parse(amount)
    val amountError = when {
        !type.hasAmount -> null
        amount.isBlank() -> null
        amountValue == null -> res.getString(R.string.error_number)
        else -> null
    }
    val tempValue = DecimalInput.parse(value)
    val tempError = when {
        type != EventType.TEMPERATURE -> null
        value.isBlank() -> res.getString(R.string.error_required)
        tempValue == null -> res.getString(R.string.error_number)
        else -> null
    }
    val minutes = duration.trim().toLongOrNull()?.takeIf { it > 0 }
    val durationError = if (type.timed && !running && minutes == null) res.getString(R.string.error_duration) else null
    val noteError = if (type == EventType.NOTE && note.isBlank()) res.getString(R.string.error_required) else null

    fun build(endTime: Long?): Event = initial.copy(
        startTime = start,
        endTime = endTime,
        amountMl = if (type.hasAmount) amountValue else null,
        side = if (type == EventType.BREAST) side else null,
        diaperKind = if (type == EventType.DIAPER) diaper else null,
        value = if (type == EventType.TEMPERATURE) tempValue else null,
        note = note.trim(),
    )

    val baseValid = amountError == null && tempError == null && noteError == null

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(0.94f),
        ) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "${Fmt.emoji(type)}  " + stringResource(
                        if (isNew) R.string.new_entry else R.string.edit_entry,
                        Fmt.typeName(res, type),
                    ),
                    style = MaterialTheme.typography.headlineSmall,
                )

                // Date and time
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = { pickDate(context, startLdt.toLocalDate()) { setStart(startLdt.with(it)) } },
                        modifier = Modifier.weight(1f),
                    ) { Text(Fmt.dateOf(start), textAlign = TextAlign.Center) }
                    OutlinedButton(
                        onClick = { pickTime(context, startLdt.toLocalTime().withSecond(0)) { setStart(startLdt.with(it)) } },
                        modifier = Modifier.weight(1f),
                    ) { Text(Fmt.time(context, start)) }
                }

                if (running) {
                    Text(
                        stringResource(R.string.timer_running_since, Fmt.time(context, start)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else if (type.timed) {
                    NumberField(
                        duration,
                        { duration = it.filter(Char::isDigit) },
                        stringResource(R.string.duration_minutes),
                        error = if (showErrors) durationError else null,
                        decimal = false,
                    )
                }

                when (type) {
                    EventType.BREAST -> Segmented(Side.entries, side, { Fmt.side(res, it) }) { side = it }
                    EventType.DIAPER -> Segmented(DiaperKind.entries, diaper, { Fmt.diaper(res, it) }) { diaper = it }
                    EventType.BOTTLE, EventType.PUMP ->
                        NumberField(amount, { amount = it }, stringResource(R.string.amount_ml), error = amountError)
                    EventType.TEMPERATURE ->
                        NumberField(value, { value = it }, stringResource(R.string.temperature_c), error = if (showErrors || value.isNotBlank()) tempError else null)
                    else -> Unit
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = {
                        Text(
                            stringResource(
                                when (type) {
                                    EventType.MEDICINE -> R.string.medicine_hint
                                    EventType.SOLID -> R.string.food_hint
                                    else -> R.string.note
                                },
                            ),
                        )
                    },
                    isError = showErrors && noteError != null,
                    supportingText = if (showErrors && noteError != null) ({ Text(noteError) }) else null,
                    minLines = if (type == EventType.NOTE) 3 else 1,
                    modifier = Modifier.fillMaxWidth(),
                )

                // Buttons: one row that wraps on narrow screens.
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!isNew) {
                        TextButton(onClick = { confirmDelete = true }) {
                            Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                    if (type.timed && isNew) {
                        FilledTonalButton(onClick = {
                            if (baseValid) {
                                onSave(build(endTime = null)); onDismiss()
                            } else {
                                showErrors = true
                            }
                        }) { Text(stringResource(R.string.start_timer)) }
                    }
                    if (running) {
                        FilledTonalButton(onClick = {
                            if (baseValid) {
                                onSave(build(endTime = maxOf(System.currentTimeMillis(), start))); onDismiss()
                            } else {
                                showErrors = true
                            }
                        }) { Text(stringResource(R.string.stop)) }
                    }
                    Button(onClick = {
                        val ok = baseValid && (durationError == null)
                        if (!ok) {
                            showErrors = true
                        } else {
                            val end = when {
                                !type.timed -> null
                                running -> null
                                else -> start + minutes!! * 60_000L
                            }
                            onSave(build(end)); onDismiss()
                        }
                    }) { Text(stringResource(R.string.save)) }
                }
            }
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.delete_entry_title),
            text = stringResource(R.string.delete_entry_text),
            confirm = stringResource(R.string.delete),
            onConfirm = { onDelete(initial); onDismiss() },
            onDismiss = { confirmDelete = false },
        )
    }
}
