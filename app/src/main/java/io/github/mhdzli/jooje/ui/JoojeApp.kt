package io.github.mhdzli.jooje.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mhdzli.jooje.R
import io.github.mhdzli.jooje.data.Baby
import io.github.mhdzli.jooje.data.Event
import io.github.mhdzli.jooje.data.EventType
import io.github.mhdzli.jooje.ui.components.BabyDialog
import io.github.mhdzli.jooje.ui.components.EventEditor
import io.github.mhdzli.jooje.ui.screens.GrowthScreen
import io.github.mhdzli.jooje.ui.screens.HistoryScreen
import io.github.mhdzli.jooje.ui.screens.SettingsScreen
import io.github.mhdzli.jooje.ui.screens.StatsScreen
import io.github.mhdzli.jooje.ui.screens.TodayScreen

enum class Tab(@StringRes val label: Int, @DrawableRes val icon: Int) {
    TODAY(R.string.nav_today, R.drawable.ic_today),
    HISTORY(R.string.nav_history, R.drawable.ic_history),
    STATS(R.string.nav_stats, R.drawable.ic_stats),
    GROWTH(R.string.nav_growth, R.drawable.ic_growth),
    SETTINGS(R.string.nav_settings, R.drawable.ic_settings),
}

/** Which entry the editor shows, saved across rotation as "TYPE:id" (id 0 = new entry). */
private fun editorKey(type: EventType, id: Long) = "${type.name}:$id"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JoojeApp(vm: AppViewModel) {
    val babies by vm.babies.collectAsStateWithLifecycle()
    val baby by vm.baby.collectAsStateWithLifecycle()
    val events by vm.events.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
    var editor by rememberSaveable { mutableStateOf<String?>(null) }
    var editorStart by rememberSaveable { mutableLongStateOf(0L) }
    var addBaby by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }

    val openEditor: (Event) -> Unit = { e -> editor = editorKey(e.type, e.id) }
    val newEntry: (EventType) -> Unit = { t ->
        editorStart = System.currentTimeMillis()
        editor = editorKey(t, 0)
    }

    Scaffold(
        topBar = {
            TopAppBar(title = {
                BabySwitcher(babies.orEmpty(), baby, onSelect = vm::selectBaby)
            })
        },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Icon(painterResource(t.icon), contentDescription = null) },
                        label = { Text(stringResource(t.label), maxLines = 1) },
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            val current = baby
            when {
                babies == null -> Unit // still loading
                current == null && tab != Tab.SETTINGS -> NoBaby(onAdd = { addBaby = true })
                else -> when (tab) {
                    Tab.TODAY -> TodayScreen(current!!, events, onNew = newEntry, onEdit = openEditor, onStop = { vm.stopTimer(it) })
                    Tab.HISTORY -> HistoryScreen(events, onEdit = openEditor)
                    Tab.STATS -> StatsScreen(events)
                    Tab.GROWTH -> GrowthScreen(vm, current!!)
                    Tab.SETTINGS -> SettingsScreen(vm, snackbar)
                }
            }
        }
    }

    editor?.let { key ->
        val (typeName, idText) = key.split(':')
        val id = idText.toLong()
        val current = baby
        val event = when {
            current == null -> null
            id == 0L -> Event(babyId = current.id, type = EventType.valueOf(typeName), startTime = editorStart)
            else -> events.firstOrNull { it.id == id }
        }
        // event is null for a moment after rotation, until the events have loaded again.
        if (event != null) {
            EventEditor(
                initial = event,
                onDismiss = { editor = null },
                onSave = { vm.saveEvent(it) },
                onDelete = { vm.deleteEvent(it) },
            )
        }
    }

    if (addBaby) {
        BabyDialog(initial = null, onDismiss = { addBaby = false }, onSave = { vm.saveBaby(it) })
    }
}

@Composable
private fun BabySwitcher(babies: List<Baby>, baby: Baby?, onSelect: (Long) -> Unit) {
    if (baby == null) {
        Text(stringResource(R.string.app_name))
        return
    }
    if (babies.size < 2) {
        Text(baby.name)
        return
    }
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(baby.name, style = MaterialTheme.typography.titleLarge)
                Icon(painterResource(R.drawable.ic_arrow_drop_down), contentDescription = stringResource(R.string.switch_baby))
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            babies.forEach { b ->
                DropdownMenuItem(text = { Text(b.name) }, onClick = { onSelect(b.id); open = false })
            }
        }
    }
}

@Composable
private fun NoBaby(onAdd: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("🐣", style = MaterialTheme.typography.displayMedium)
        Text(stringResource(R.string.no_baby_title), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.no_baby_text), textAlign = TextAlign.Center)
        Button(onClick = onAdd) { Text(stringResource(R.string.add_baby)) }
    }
}
