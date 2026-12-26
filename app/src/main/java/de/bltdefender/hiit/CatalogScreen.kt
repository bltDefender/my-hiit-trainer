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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun CatalogScreen(core: TrainerCore) {
    val cat = core.catalog
    val app = core.app
    var q by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("alle") }
    var open by rememberSaveable { mutableStateOf("") }
    val clip = LocalClipboardManager.current

    val list = cat.exercises.filter { e ->
        val f = when (filter) {
            "alle" -> true
            "einstieg" -> e.level == 1
            "gewaehlt" -> app.sel.contains(e.id)
            else -> e.group == filter
        }
        f && (q.isBlank() || e.name.contains(q.trim(), ignoreCase = true))
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text("Katalog", fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text(
                "Plan: ${app.plan.name}, ${fmtAt(app.plan.at)}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "${app.sel.size} von ${cat.exercises.size} gewählt" +
                    if (Plans.pending(app)) ", noch nicht im Plan" else ", entspricht dem Plan",
                color = if (Plans.pending(app)) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { core.applySel() }, enabled = Plans.pending(app)) { Text("In Plan übernehmen") }
                OutlinedButton(onClick = { core.resetSel() }, enabled = Plans.pending(app)) { Text("Zurücksetzen") }
            }
            OutlinedTextField(
                value = q, onValueChange = { q = it }, singleLine = true,
                label = { Text("Suchen") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterPill("Alle", filter == "alle") { filter = "alle" }
                FilterPill("Einstieg", filter == "einstieg") { filter = "einstieg" }
                cat.groups.forEach { g -> FilterPill(g.short, filter == g.id) { filter = g.id } }
                FilterPill("Gewählt", filter == "gewaehlt") { filter = "gewaehlt" }
            }
            OutlinedButton(onClick = { clip.setText(AnnotatedString(core.selectionText())) }) {
                Text("Auswahl kopieren")
            }
        }
        items(list, key = { it.id }) { e ->
            val checked = app.sel.contains(e.id)
            val expanded = open == e.id
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { on -> core.toggleSel(e.id, on) },
                        )
                        Column(
                            Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clickable { open = if (expanded) "" else e.id },
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(e.name, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                            Text(
                                "${cat.levels[e.level] ?: ""}, ${cat.groupName(e.group)}",
                                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Tag(cat.knee.getValue(e.knee).label, accent = e.knee != "frei")
                        Tag(cat.pos(e).label)
                        if (app.plan.ex.contains(e.id)) Tag("im Plan", accent = true)
                    }
                    if (expanded) {
                        ImagePair(e.images, e.name)
                        if (e.imageNote.isNotEmpty()) {
                            Text(e.imageNote, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            BodyMap(e.primary.toSet(), e.secondary.toSet(), Modifier.weight(1f))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Hauptmuskeln", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text(e.primary.joinToString(", ") { cat.muscles[it] ?: it }, fontSize = 14.sp)
                                if (e.secondary.isNotEmpty()) {
                                    Text("Nebenmuskeln", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    Text(e.secondary.joinToString(", ") { cat.muscles[it] ?: it }, fontSize = 14.sp)
                                }
                            }
                        }
                        Text("Knie: ${cat.knee.getValue(e.knee).text}", fontSize = 14.sp)
                        if (e.kneeNote.isNotEmpty()) Text(e.kneeNote, fontSize = 14.sp)
                        if (e.how.isNotEmpty()) Text("Ausführung: ${e.how}", fontSize = 14.sp)
                        if (e.easier.isNotEmpty()) Text("Leichter: ${e.easier}", fontSize = 14.sp)
                        if (e.harder.isNotEmpty()) Text("Schwerer: ${e.harder}", fontSize = 14.sp)
                    }
                }
            }
        }
    }
}
