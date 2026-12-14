package io.github.mhdzli.jooje.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import io.github.mhdzli.jooje.R
import io.github.mhdzli.jooje.data.Baby
import io.github.mhdzli.jooje.data.Sex
import io.github.mhdzli.jooje.ui.format.Fmt
import java.time.LocalDate

/** Add a baby ([initial] null) or edit one. */
@Composable
fun BabyDialog(initial: Baby?, onDismiss: () -> Unit, onSave: (Baby) -> Unit) {
    val context = LocalContext.current
    val today = LocalDate.now().toEpochDay()
    var name by rememberSaveable { mutableStateOf(initial?.name ?: "") }
    var birth by rememberSaveable { mutableLongStateOf(initial?.birthDate ?: today) }
    var sex by rememberSaveable { mutableStateOf(initial?.sex) }
    var due by rememberSaveable { mutableStateOf(initial?.dueDate) }
    var showErrors by rememberSaveable { mutableStateOf(false) }

    val valid = name.isNotBlank() && sex != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (initial == null) R.string.add_baby else R.string.edit_baby)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.name)) },
                    singleLine = true,
                    isError = showErrors && name.isBlank(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(stringResource(R.string.birth_date), style = MaterialTheme.typography.labelLarge)
                OutlinedButton(
                    onClick = { pickDate(context, LocalDate.ofEpochDay(birth)) { birth = it.toEpochDay() } },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(Fmt.date(birth)) }
                Text(
                    stringResource(R.string.sex),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (showErrors && sex == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )
                Segmented(Sex.entries, sex, {
                    stringResource(if (it == Sex.MALE) R.string.sex_male else R.string.sex_female)
                }) { sex = it }
                Text(stringResource(R.string.due_date), style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = {
                            pickDate(context, LocalDate.ofEpochDay(due ?: birth)) { due = it.toEpochDay() }
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text(due?.let { Fmt.date(it) } ?: stringResource(R.string.due_date_none)) }
                    if (due != null) {
                        TextButton(onClick = { due = null }) { Text(stringResource(R.string.clear)) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (!valid) {
                    showErrors = true
                } else {
                    val baby = (initial ?: Baby(name = "", birthDate = birth, sex = sex!!))
                        .copy(name = name.trim(), birthDate = birth, sex = sex!!, dueDate = due)
                    onSave(baby)
                    onDismiss()
                }
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
