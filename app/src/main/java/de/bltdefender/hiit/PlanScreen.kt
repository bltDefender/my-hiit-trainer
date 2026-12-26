package de.bltdefender.hiit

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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private fun <T> List<T>.swap(a: Int, b: Int): List<T> {
    if (a !in indices || b !in indices) return this
    val m = toMutableList()
    val t = m[a]; m[a] = m[b]; m[b] = t
    return m
}

@Composable
fun PlanScreen(core: TrainerCore) {
    val cat = core.catalog
    val app = core.app
    var addFor by remember { mutableStateOf(-1) }
    var confirmReset by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(-1) }

    fun setRound(i: Int, f: (RoundCfg) -> RoundCfg) =
        core.update { a -> a.copy(rounds = a.rounds.mapIndexed { k, r -> if (k == i) f(r) else r }) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Plan", fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text(
                "Zeiten und Übungen pro Runde. Hinzufügen geht aus dem ganzen Katalog.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(app.rounds.size) { i ->
            val r = app.rounds[i]
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Runde ${i + 1}", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Stepper(
                            "Übung", "${r.work} s",
                            onMinus = { setRound(i) { it.copy(work = (it.work - 5).coerceIn(5, 300)) } },
                            onPlus = { setRound(i) { it.copy(work = (it.work + 5).coerceIn(5, 300)) } },
                            modifier = Modifier.weight(1f),
                            minusEnabled = r.work > 5, plusEnabled = r.work < 300,
                        )
                        Stepper(
                            "Pause", "${r.rest} s",
                            onMinus = { setRound(i) { it.copy(rest = (it.rest - 5).coerceIn(0, 300)) } },
                            onPlus = { setRound(i) { it.copy(rest = (it.rest + 5).coerceIn(0, 300)) } },
                            modifier = Modifier.weight(1f),
                            minusEnabled = r.rest > 0, plusEnabled = r.rest < 300,
                        )
                    }
                    Text(
                        "${r.ex.size} Übungen, " + Engine.fmtMin(Engine.estSeconds(r, app.set.prep)),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    r.ex.forEachIndexed { k, id ->
                        val e = cat.byId[id] ?: return@forEachIndexed
                        HorizontalDivider()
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
                            SmallBtn("▲", "Nach oben", k > 0) { setRound(i) { it.copy(ex = it.ex.swap(k, k - 1)) } }
                            SmallBtn("▼", "Nach unten", k < r.ex.size - 1) { setRound(i) { it.copy(ex = it.ex.swap(k, k + 1)) } }
                            SmallBtn("✕", "Entfernen", true) {
                                setRound(i) { it.copy(ex = it.ex.filterIndexed { n, _ -> n != k }) }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { addFor = i }) { Text("Übungen hinzufügen") }
                        OutlinedButton(
                            onClick = { setRound(i) { it.copy(ex = Engine.sortByPosition(it.ex, cat)) } },
                            enabled = r.ex.size > 1,
                        ) { Text("Nach Position ordnen") }
                    }
                    if (r.ex.isNotEmpty()) {
                        TextButton(onClick = { confirmClear = i }) { Text("Runde leeren") }
                    }
                }
            }
        }
        item {
            OutlinedButton(onClick = { confirmReset = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Vorschlag laden")
            }
        }
    }

    if (addFor >= 0) AddExercisesDialog(core, addFor) { addFor = -1 }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Vorschlag laden?") },
            text = { Text("Der aktuelle Plan wird durch drei Einstiegsrunden ersetzt.") },
            confirmButton = {
                TextButton(onClick = {
                    core.update { it.copy(rounds = Presets.rounds) }
                    confirmReset = false
                }) { Text("Laden") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Abbrechen") } },
        )
    }
    if (confirmClear >= 0) {
        val ci = confirmClear
        AlertDialog(
            onDismissRequest = { confirmClear = -1 },
            title = { Text("Runde ${ci + 1} leeren?") },
            confirmButton = {
                TextButton(onClick = {
                    setRound(ci) { it.copy(ex = emptyList()) }
                    confirmClear = -1
                }) { Text("Leeren") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = -1 }) { Text("Abbrechen") } },
        )
    }
}

@Composable
private fun SmallBtn(label: String, desc: String, enabled: Boolean, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(44.dp),
        contentPadding = PaddingValues(0.dp),
    ) { Text(label, fontSize = 18.sp) }
}

@Composable
private fun AddExercisesDialog(core: TrainerCore, round: Int, onClose: () -> Unit) {
    val cat = core.catalog
    var q by remember { mutableStateOf("") }
    var group by remember { mutableStateOf("") }
    val inRound = core.app.rounds[round].ex
    val list = cat.exercises.filter {
        (group.isEmpty() || it.group == group) &&
            (q.isBlank() || it.name.contains(q.trim(), ignoreCase = true))
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        androidx.compose.material3.Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Runde ${round + 1}: Übungen", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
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
                        val n = inRound.count { it == e.id }
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 56.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(e.name)
                                Text(
                                    "${cat.groupName(e.group)}, ${cat.knee.getValue(e.knee).label}" +
                                        (if (core.app.sel.contains(e.id)) ", im Katalog gewählt" else ""),
                                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (n > 0) Text("×$n  ", color = MaterialTheme.colorScheme.primary)
                            OutlinedButton(onClick = {
                                core.update { a ->
                                    a.copy(rounds = a.rounds.mapIndexed { k, r -> if (k == round) r.copy(ex = r.ex + e.id) else r })
                                }
                            }) { Text("+") }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}
