package io.github.mhdzli.jooje.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import io.github.mhdzli.jooje.R
import io.github.mhdzli.jooje.data.Growth
import io.github.mhdzli.jooje.domain.DecimalInput
import io.github.mhdzli.jooje.ui.format.Fmt
import java.time.LocalDate

private const val MAX_NOTE = 80

/** Add or edit a growth measurement. At least one of the three values is required. */
@Composable
fun GrowthDialog(initial: Growth, onDismiss: () -> Unit, onSave: (Growth) -> Unit, onDelete: (Growth) -> Unit) {
    val context = LocalContext.current
    val isNew = initial.id == 0L
    var date by rememberSaveable { mutableLongStateOf(initial.date) }
    var weight by rememberSaveable { mutableStateOf(initial.weightKg?.let { Fmt.number(it, 3) } ?: "") }
    var height by rememberSaveable { mutableStateOf(initial.heightCm?.let { Fmt.number(it, 1) } ?: "") }
    var head by rememberSaveable { mutableStateOf(initial.headCm?.let { Fmt.number(it, 1) } ?: "") }
    var note by rememberSaveable { mutableStateOf(initial.note) }
    var showErrors by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    val numberError = stringResource(R.string.error_number)
    fun err(text: String) = if (text.isNotBlank() && (DecimalInput.parse(text) ?: 0.0) <= 0.0) numberError else null
    val errors = listOf(err(weight), err(height), err(head))
    val empty = weight.isBlank() && height.isBlank() && head.isBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (isNew) R.string.add_measurement else R.string.edit_measurement)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { pickDate(context, LocalDate.ofEpochDay(date)) { date = it.toEpochDay() } },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(Fmt.date(date)) }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(MAX_NOTE) },
                    label = { Text(stringResource(R.string.measurement_note)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                NumberField(weight, { weight = it }, stringResource(R.string.weight_kg), error = errors[0])
                NumberField(height, { height = it }, stringResource(R.string.length_cm), error = errors[1])
                NumberField(head, { head = it }, stringResource(R.string.head_cm), error = errors[2])
                if (showErrors && empty) {
                    Text(stringResource(R.string.error_one_value), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Row {
                if (!isNew) {
                    TextButton(onClick = { confirmDelete = true }) {
                        Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                    }
                    Spacer(Modifier.weight(1f))
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                TextButton(onClick = {
                    if (empty || errors.any { it != null }) {
                        showErrors = true
                    } else {
                        onSave(
                            initial.copy(
                                date = date,
                                weightKg = DecimalInput.parse(weight),
                                heightCm = DecimalInput.parse(height),
                                headCm = DecimalInput.parse(head),
                                note = note.trim(),
                            ),
                        )
                        onDismiss()
                    }
                }) { Text(stringResource(R.string.save)) }
            }
        },
    )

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
