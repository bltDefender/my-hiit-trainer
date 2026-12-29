package de.bltdefender.hiit

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
private fun SwitchRow(label: String, hint: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 16.sp)
            if (hint.isNotEmpty()) Text(hint, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun SetupScreen(core: TrainerCore) {
    val s = core.app.set
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    var confirmReset by remember { mutableStateOf(false) }
    var openFailed by remember { mutableStateOf(false) }

    fun set(f: (Settings) -> Settings) = core.update { it.copy(set = f(it.set)) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Text("Setup", fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text("Signale", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
            SwitchRow("Signaltöne", "Countdown, Start, Pause (Alarm-Lautstärke)", s.tone) { v -> set { it.copy(tone = v) } }
            SwitchRow("Sprachansage", "Nächste Übung und Position", s.speech) { v -> set { it.copy(speech = v) } }
            SwitchRow("Vibration", "", s.vib) { v -> set { it.copy(vib = v) } }
            Stepper(
                "Vorbereitung vor der Runde", "${s.prep} s",
                onMinus = { set { it.copy(prep = (it.prep - 1).coerceIn(0, 30)) } },
                onPlus = { set { it.copy(prep = (it.prep + 1).coerceIn(0, 30)) } },
                minusEnabled = s.prep > 0, plusEnabled = s.prep < 30,
                modifier = Modifier.padding(vertical = 8.dp),
            )
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("Musik", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "Starte deine Playlist selbst in Spotify. Überblendung und Zufallswiedergabe stellst du dort ein. " +
                    "Diese App regelt nur die Lautstärke der Medien.",
                fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SwitchRow("Pausen leiser", "Medienlautstärke sinkt in der Pause und steigt wieder", s.duckEnabled) { v ->
                set { it.copy(duckEnabled = v) }
            }
            Stepper(
                "Lautstärke in der Pause", "${s.duck} %",
                onMinus = { set { it.copy(duck = (it.duck - 10).coerceIn(10, 100)) } },
                onPlus = { set { it.copy(duck = (it.duck + 10).coerceIn(10, 100)) } },
                minusEnabled = s.duck > 10, plusEnabled = s.duck < 100,
                modifier = Modifier.padding(vertical = 8.dp),
            )
            SwitchRow("Wiedergabe automatisch", "Play beim Start, Pause am Trainingsende", s.autoMusic) { v ->
                set { it.copy(autoMusic = v) }
            }
            OutlinedTextField(
                value = s.playlist, onValueChange = { v -> set { it.copy(playlist = v.trim()) } },
                label = { Text("Playlist-Link") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    enabled = s.playlist.startsWith("http") || s.playlist.startsWith("spotify:"),
                    onClick = {
                        try {
                            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(s.playlist)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        } catch (e: Exception) {
                            openFailed = true
                        }
                    },
                ) { Text("In Spotify öffnen") }
                OutlinedButton(onClick = { core.testDuck() }) { Text("Leiser testen") }
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            Text("Test und Verlauf", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { core.testSound() }) { Text("Signale testen") }
                OutlinedButton(onClick = { clip.setText(AnnotatedString(core.historyText())) }) { Text("Verlauf kopieren") }
            }
            TextButton(onClick = { confirmReset = true }, modifier = Modifier.padding(top = 8.dp)) {
                Text("Alles zurücksetzen")
            }
            val version = remember {
                try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "" } catch (e: Exception) { "" }
            }
            Text("Version $version", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    if (openFailed) {
        AlertDialog(
            onDismissRequest = { openFailed = false },
            title = { Text("Link nicht geöffnet") },
            text = { Text("Es wurde keine App gefunden, die den Link öffnen kann.") },
            confirmButton = { TextButton(onClick = { openFailed = false }) { Text("OK") } },
        )
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Alles zurücksetzen?") },
            text = { Text("Plan, Auswahl, Einstellungen und Verlauf werden gelöscht.") },
            confirmButton = {
                TextButton(onClick = {
                    core.update { AppState() }
                    confirmReset = false
                }) { Text("Zurücksetzen") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Abbrechen") } },
        )
    }
}
