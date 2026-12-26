package de.bltdefender.hiit

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val TABS = listOf("Training", "Plan", "Katalog", "Setup")

@Composable
fun HiitApp(core: TrainerCore) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val inWorkout = core.run != null || core.done != null

    if (inWorkout) {
        WorkoutScreen(core)
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar {
                TABS.forEachIndexed { i, label ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        label = { Text(label) },
                        icon = {
                            Icon(
                                when (i) {
                                    0 -> Icons.Filled.PlayArrow
                                    1 -> Icons.Filled.Menu
                                    2 -> Icons.Filled.Search
                                    else -> Icons.Filled.Settings
                                },
                                contentDescription = null,
                            )
                        },
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            when (tab) {
                0 -> HomeScreen(core, onPlan = { tab = 1 })
                1 -> PlanScreen(core)
                2 -> CatalogScreen(core)
                else -> SetupScreen(core)
            }
        }
    }
}

@Composable
fun HomeScreen(core: TrainerCore, onPlan: () -> Unit) {
    val app = core.app
    val cat = core.catalog
    val anyReady = app.rounds.any { it.ex.isNotEmpty() }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("HIIT Trainer", fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text(
                "Drei Runden, je eigene Zeiten. Nach jeder Runde startest du die nächste selbst.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        itemsIndexedRounds(app.rounds) { i, r ->
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Runde ${i + 1}", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${r.work} s Übung, ${r.rest} s Pause, ${r.ex.size} Übungen, " +
                            Engine.fmtMin(Engine.estSeconds(r, app.set.prep)),
                    )
                    Text(
                        r.ex.mapNotNull { cat.byId[it]?.name }.joinToString(", ").ifEmpty { "Noch keine Übungen gewählt" },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                    )
                    Button(
                        onClick = { core.startRound(i) },
                        enabled = r.ex.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) { Text("Runde ${i + 1} starten", fontSize = 17.sp) }
                }
            }
        }
        if (!anyReady) {
            item {
                Button(onClick = onPlan, modifier = Modifier.fillMaxWidth()) { Text("Plan bearbeiten") }
            }
        }
        item {
            Text("Verlauf", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
            if (app.hist.isEmpty()) {
                Text("Noch keine Runde absolviert.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items(app.hist.takeLast(12).reversed()) { h ->
            val date = SimpleDateFormat("dd.MM. HH:mm", Locale.GERMANY).format(Date(h.d))
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text("$date, Runde ${h.r}: ${h.work}/${h.rest} s, ${h.ex.size} Übungen")
                val fb = listOfNotNull(h.load?.let { "Belastung: $it" }, h.knee?.let { "Knie: $it" })
                if (fb.isNotEmpty()) {
                    Text(fb.joinToString(", "), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.itemsIndexedRounds(
    l: List<RoundCfg>,
    content: @Composable (Int, RoundCfg) -> Unit,
) {
    items(l.size) { i -> content(i, l[i]) }
}
