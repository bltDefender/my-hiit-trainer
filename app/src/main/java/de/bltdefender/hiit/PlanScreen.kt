package de.bltdefender.hiit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun <T> List<T>.swap(a: Int, b: Int): List<T> {
    if (a !in indices || b !in indices) return this
    val m = toMutableList()
    val t = m[a]; m[a] = m[b]; m[b] = t
    return m
}

private fun fmt(pattern: String, at: Long): String = SimpleDateFormat(pattern, Locale.GERMANY).format(Date(at))

@Composable
fun PlanScreen(core: TrainerCore, onCatalog: () -> Unit) {
    val cat = core.catalog
    val app = core.app
    val plan = app.plan
    var showAdd by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    fun setTimes(i: Int, f: (RoundTimes) -> RoundTimes) =
        core.editPlan { p -> p.copy(times = p.times.mapIndexed { k, t -> if (k == i) f(t) else t }) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Pläne", fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text(
                "Ein Plan gilt für einen Termin. Seine Übungen laufen in allen drei Runden, nur die Zeiten sind je Runde einstellbar.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(app.plans.sortedBy { it.at }, key = { it.id }) { p ->
            val active = p.id == plan.id
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable { core.selectPlan(p.id) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        (if (active) "● " else "") + p.name,
                        fontSize = 17.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        fmtAt(p.at) + ", ${p.ex.size} Übungen",
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { core.newPlan() }) { Text("Neuer Plan") }
                OutlinedButton(onClick = { core.copyPlan() }) { Text("Kopieren") }
                TextButton(onClick = { confirmDelete = true }, enabled = app.plans.size > 1) { Text("Löschen") }
            }
        }
        item { HorizontalDivider(Modifier.padding(vertical = 4.dp)) }
        item {
            Text("Aktiver Plan", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(
                value = plan.name,
                onValueChange = { v -> core.editPlan { it.copy(name = v) } },
                label = { Text("Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Stepper(
                    "Tag", fmt("EEE dd.MM.yy", plan.at),
                    onMinus = { core.editPlan { it.copy(at = Plans.shiftDays(it.at, -1)) } },
                    onPlus = { core.editPlan { it.copy(at = Plans.shiftDays(it.at, 1)) } },
                    modifier = Modifier.weight(1f),
                )
                Stepper(
                    "Uhrzeit", fmt("HH:mm", plan.at),
                    onMinus = { core.editPlan { it.copy(at = Plans.shiftMinutes(it.at, -15)) } },
                    onPlus = { core.editPlan { it.copy(at = Plans.shiftMinutes(it.at, 15)) } },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        items(plan.times.size) { i ->
            val t = plan.times[i]
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Runde ${i + 1}, " + Engine.fmtMin(Engine.estSeconds(RoundCfg(t.work, t.rest, plan.ex), app.set.prep)),
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Stepper(
                            "Übung", "${t.work} s",
                            onMinus = { setTimes(i) { it.copy(work = it.work - 5) } },
                            onPlus = { setTimes(i) { it.copy(work = it.work + 5) } },
                            modifier = Modifier.weight(1f),
                            minusEnabled = t.work > 5, plusEnabled = t.work < 300,
                        )
                        Stepper(
                            "Pause", "${t.rest} s",
                            onMinus = { setTimes(i) { it.copy(rest = it.rest - 5) } },
                            onPlus = { setTimes(i) { it.copy(rest = it.rest + 5) } },
                            modifier = Modifier.weight(1f),
                            minusEnabled = t.rest > 0, plusEnabled = t.rest < 300,
                        )
                    }
                }
            }
        }
        item {
            Text("Übungen (${plan.ex.size})", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onCatalog) { Text("Aus Katalog wählen") }
                OutlinedButton(onClick = { showAdd = true }) { Text("Hinzufügen") }
            }
            OutlinedButton(
                onClick = { core.editPlan { it.copy(ex = Engine.sortByPosition(it.ex, cat)) } },
                enabled = plan.ex.size > 1,
                modifier = Modifier.padding(top = 8.dp),
            ) { Text("Nach Position ordnen") }
        }
        items(plan.ex.size) { k ->
            val e = cat.byId[plan.ex[k]]
            if (e != null) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("${k + 1}. ${e.name}")
                        Text(
                            "${cat.pos(e).label}, ${cat.knee.getValue(e.knee).label}",
                            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    SmallBtn("▲", k > 0) { core.editPlan { it.copy(ex = it.ex.swap(k, k - 1)) } }
                    SmallBtn("▼", k < plan.ex.size - 1) { core.editPlan { it.copy(ex = it.ex.swap(k, k + 1)) } }
                    SmallBtn("✕", true) { core.editPlan { it.copy(ex = it.ex.filterIndexed { n, _ -> n != k }) } }
                }
                HorizontalDivider()
            }
        }
    }

    if (showAdd) AddExercisesDialog(core) { showAdd = false }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Plan \"${plan.name}\" löschen?") },
            text = { Text("Der Plan wird entfernt. Der Verlauf bleibt erhalten.") },
            confirmButton = {
                TextButton(onClick = {
                    core.deletePlan(plan.id)
                    confirmDelete = false
                }) { Text("Löschen") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Abbrechen") } },
        )
    }
}

@Composable
private fun SmallBtn(label: String, enabled: Boolean, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(44.dp),
        contentPadding = PaddingValues(0.dp),
    ) { Text(label, fontSize = 18.sp) }
}

/** Übungen direkt im aktiven Plan an- und abwählen. */
@Composable
private fun AddExercisesDialog(core: TrainerCore, onClose: () -> Unit) {
    val cat = core.catalog
    var q by remember { mutableStateOf("") }
    var group by remember { mutableStateOf("") }
    val inPlan = core.app.plan.ex
    val list = cat.exercises.filter {
        (group.isEmpty() || it.group == group) &&
            (q.isBlank() || it.name.contains(q.trim(), ignoreCase = true))
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Plan: ${inPlan.size} Übungen",
                        fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f),
                    )
                    Button(onClick = onClose) { Text("Fertig") }
                }
                OutlinedTextField(
                    value = q, onValueChange = { q = it }, singleLine = true,
                    label = { Text("Suchen") }, modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterPill("Alle", group.isEmpty()) { group = "" }
                    cat.groups.forEach { g -> FilterPill(g.short, group == g.id) { group = g.id } }
                }
                LazyColumn(Modifier.weight(1f)) {
                    items(list, key = { it.id }) { e ->
                        val checked = inPlan.contains(e.id)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clickable { core.togglePlanExercise(e.id, !checked) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = checked, onCheckedChange = { on -> core.togglePlanExercise(e.id, on) })
                            Column(Modifier.weight(1f)) {
                                Text(e.name)
                                Text(
                                    "${cat.groupName(e.group)}, ${cat.knee.getValue(e.knee).label}",
                                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}
