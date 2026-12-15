package io.github.mhdzli.jooje.ui.screens

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mhdzli.jooje.R
import io.github.mhdzli.jooje.data.CalendarChoice
import io.github.mhdzli.jooje.data.Baby
import io.github.mhdzli.jooje.domain.BackupFormatException
import io.github.mhdzli.jooje.domain.ReminderPlanner
import io.github.mhdzli.jooje.ui.AppViewModel
import io.github.mhdzli.jooje.ui.components.BabyDialog
import io.github.mhdzli.jooje.ui.components.ConfirmDialog
import io.github.mhdzli.jooje.ui.components.SectionCard
import io.github.mhdzli.jooje.ui.format.Fmt
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun SettingsScreen(vm: AppViewModel, snackbar: SnackbarHostState) {
    val context = LocalContext.current
    val res = LocalResources.current
    val scope = rememberCoroutineScope()
    val babies by vm.babies.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val calendar by vm.calendar.collectAsStateWithLifecycle()

    var editBaby by rememberSaveable { mutableStateOf<Long?>(null) } // 0 = new
    var deleteBaby by rememberSaveable { mutableStateOf<Long?>(null) }
    var confirmImport by rememberSaveable { mutableStateOf(false) }

    fun show(message: String) = scope.launch { snackbar.showSnackbar(message) }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.setReminders(true) else show(res.getString(R.string.reminder_permission_denied))
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            vm.exportBackup(uri)
                .onSuccess { show(res.getString(R.string.export_done, res.getQuantityString(R.plurals.n_entries, it, it))) }
                .onFailure { show(res.getString(R.string.backup_failed, it.message ?: it.javaClass.simpleName)) }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            vm.importBackup(uri)
                .onSuccess {
                    show(
                        res.getString(
                            R.string.import_done,
                            res.getQuantityString(R.plurals.n_babies, it.babies.size, it.babies.size),
                            res.getQuantityString(R.plurals.n_entries, it.events.size, it.events.size),
                        ),
                    )
                }
                .onFailure {
                    show(
                        if (it is BackupFormatException) res.getString(R.string.backup_invalid)
                        else res.getString(R.string.backup_failed, it.message ?: it.javaClass.simpleName),
                    )
                }
        }
    }

    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Babies
        SectionCard(stringResource(R.string.babies)) {
            babies.orEmpty().forEachIndexed { i, baby ->
                if (i > 0) HorizontalDivider()
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(baby.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(R.string.born, Fmt.date(baby.birthDate)) + " · " +
                                stringResource(if (baby.sex == io.github.mhdzli.jooje.data.Sex.MALE) R.string.sex_male else R.string.sex_female),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    IconButton(onClick = { editBaby = baby.id }) {
                        Icon(painterResource(R.drawable.ic_edit), contentDescription = stringResource(R.string.edit))
                    }
                    IconButton(onClick = { deleteBaby = baby.id }) {
                        Icon(painterResource(R.drawable.ic_delete), contentDescription = stringResource(R.string.delete))
                    }
                }
            }
            TextButton(onClick = { editBaby = 0L }) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.add_baby))
            }
        }

        // Reminders
        SectionCard(null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.reminders), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.reminders_text), style = MaterialTheme.typography.bodySmall)
                }
                Switch(
                    checked = reminders.enabled,
                    onCheckedChange = { on ->
                        val needsPermission = on && Build.VERSION.SDK_INT >= 33 &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                            PackageManager.PERMISSION_GRANTED
                        if (needsPermission) {
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            vm.setReminders(on)
                        }
                    },
                )
            }
            if (reminders.enabled) {
                Text(
                    stringResource(R.string.reminder_interval),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReminderPlanner.INTERVALS.forEach { minutes ->
                        FilterChip(
                            selected = reminders.intervalMinutes == minutes,
                            onClick = { vm.setReminders(true, minutes) },
                            label = { Text(Fmt.duration(res, minutes * 60_000L)) },
                        )
                    }
                }
            }
        }

        // Language: Android 13+ has a per-app language list, filled from the res/values-*
        // folders (generateLocaleConfig). Older versions follow the phone's language.
        if (Build.VERSION.SDK_INT >= 33) {
            SectionCard(stringResource(R.string.language)) {
                Text(stringResource(R.string.language_text), style = MaterialTheme.typography.bodySmall)
                OutlinedButton(
                    onClick = {
                        try {
                            context.startActivity(
                                Intent(Settings.ACTION_APP_LOCALE_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                            )
                        } catch (_: ActivityNotFoundException) {
                            // A few devices lack this screen; the phone's language still applies.
                        }
                    },
                    modifier = Modifier.padding(top = 8.dp),
                ) { Text(stringResource(R.string.language_change)) }
            }
        }

        // Calendar
        SectionCard(stringResource(R.string.calendar)) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    CalendarChoice.AUTO to R.string.calendar_auto,
                    CalendarChoice.GREGORIAN to R.string.calendar_gregorian,
                    CalendarChoice.PERSIAN to R.string.calendar_persian,
                ).forEach { (choice, label) ->
                    FilterChip(
                        selected = calendar == choice,
                        onClick = { vm.setCalendar(choice) },
                        label = { Text(stringResource(label)) },
                    )
                }
            }
            Text(
                stringResource(R.string.calendar_example, Fmt.date(LocalDate.now().toEpochDay())),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        // Backup
        SectionCard(stringResource(R.string.backup)) {
            Text(stringResource(R.string.backup_text), style = MaterialTheme.typography.bodySmall)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { exportLauncher.launch("jooje-backup-${LocalDate.now()}.json") }) {
                    Text(stringResource(R.string.export_backup))
                }
                OutlinedButton(onClick = { confirmImport = true }) { Text(stringResource(R.string.import_backup)) }
            }
        }

        // About
        SectionCard(stringResource(R.string.about)) {
            val version = runCatching {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName
            }.getOrNull().orEmpty()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.app_name) + " · " + stringResource(R.string.about_version, version), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.about_privacy), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.about_license), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.about_data), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.growth_disclaimer), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.about_icons), style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    editBaby?.let { id ->
        val existing: Baby? = babies?.firstOrNull { it.id == id }
        if (id == 0L || existing != null) {
            BabyDialog(initial = existing, onDismiss = { editBaby = null }, onSave = { vm.saveBaby(it) })
        }
    }
    deleteBaby?.let { id ->
        babies?.firstOrNull { it.id == id }?.let { baby ->
            ConfirmDialog(
                title = stringResource(R.string.delete_baby_title, baby.name),
                text = stringResource(R.string.delete_baby_text),
                confirm = stringResource(R.string.delete),
                onConfirm = { vm.deleteBaby(baby) },
                onDismiss = { deleteBaby = null },
            )
        }
    }
    if (confirmImport) {
        ConfirmDialog(
            title = stringResource(R.string.import_confirm_title),
            text = stringResource(R.string.import_confirm_text),
            confirm = stringResource(R.string.import_replace),
            onConfirm = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
            onDismiss = { confirmImport = false },
        )
    }
}
