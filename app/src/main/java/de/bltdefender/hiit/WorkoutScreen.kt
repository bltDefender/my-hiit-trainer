package de.bltdefender.hiit

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun WorkoutScreen(core: TrainerCore) {
    val run = core.run
    val done = core.done
    var confirmEnd by remember { mutableStateOf(false) }

    // Bildschirm anlassen, solange der Trainingsbildschirm sichtbar ist.
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    BackHandler { if (run != null) confirmEnd = true else core.closeWorkout(done?.last == true) }

    val bg: Color
    val fg: Color
    when (run?.kind) {
        null -> { bg = MaterialTheme.colorScheme.background; fg = MaterialTheme.colorScheme.onBackground }
        Kind.WORK -> { bg = Orange; fg = Ink }
        Kind.REST -> { bg = RestBg; fg = RestFg }
        Kind.PREP -> { bg = Color(0xFF3A3D42); fg = RestFg }
    }

    Box(Modifier.fillMaxSize().background(bg).systemBarsPadding()) {
        if (run != null) RunPanel(core, run, fg, onEnd = { confirmEnd = true })
        else if (done != null) DonePanel(core, done, fg)
    }

    if (confirmEnd) {
        AlertDialog(
            onDismissRequest = { confirmEnd = false },
            title = { Text("Training beenden?") },
            text = { Text("Die laufende Runde wird abgebrochen und nicht im Verlauf gespeichert.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmEnd = false
                    core.closeWorkout(false)
                }) { Text("Beenden") }
            },
            dismissButton = { TextButton(onClick = { confirmEnd = false }) { Text("Weiter trainieren") } },
        )
    }
}

@Composable
private fun RunPanel(core: TrainerCore, run: RunUi, fg: Color, onEnd: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Runde ${run.round + 1}, ${run.phase}", color = fg, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text(run.count, color = fg, fontSize = 18.sp)
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val size = minOf(maxWidth.value * 0.55f, maxHeight.value * 0.9f).sp
            Text(
                Engine.fmtTime(core.secs),
                color = fg, fontSize = size, fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center, maxLines = 1,
            )
        }
        Text(run.title, color = fg, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        if (run.chip.isNotEmpty()) {
            Text(run.chip, color = fg, fontSize = 18.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        if (run.note.isNotEmpty()) {
            Text(run.note, color = fg, fontSize = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        if (run.images.isNotEmpty()) ImagePair(run.images, run.title)
        if (run.imageNote.isNotEmpty()) {
            Text(run.imageNote, color = fg, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val btn = ButtonDefaults.outlinedButtonColors(contentColor = fg)
            OutlinedButton(
                onClick = { core.pauseToggle() },
                colors = btn,
                modifier = Modifier.weight(1f).heightIn(min = 56.dp),
            ) { Text(if (core.paused) "Fortsetzen" else "Anhalten", fontSize = 16.sp) }
            OutlinedButton(
                onClick = { core.skip() },
                colors = btn,
                modifier = Modifier.weight(1f).heightIn(min = 56.dp),
            ) { Text("Weiter", fontSize = 16.sp) }
            OutlinedButton(
                onClick = onEnd,
                colors = btn,
                modifier = Modifier.weight(1f).heightIn(min = 56.dp),
            ) { Text("Ende", fontSize = 16.sp) }
        }
    }
}

@Composable
private fun DonePanel(core: TrainerCore, done: DoneUi, fg: Color) {
    val clip = LocalClipboardManager.current
    val app = core.app
    val last = app.hist.lastOrNull()
    val nextOk = !done.last && app.rounds.getOrNull(done.round + 1)?.ex?.isNotEmpty() == true
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(done.title, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = fg)
        Text(done.sub, color = fg, fontSize = 16.sp)

        Text("Belastung", color = fg, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Zu leicht", "Passend", "Zu hart").forEach { v ->
                FilterPill(v, last?.load == v) { core.setFeedback(true, v) }
            }
        }
        Text("Knie", color = fg, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Gut", "Spürbar", "Schmerz").forEach { v ->
                FilterPill(v, last?.knee == v) { core.setFeedback(false, v) }
            }
        }
        if (nextOk) {
            Button(
                onClick = { core.startRound(done.round + 1) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
            ) { Text("Runde ${done.round + 2} starten", fontSize = 20.sp) }
        }
        OutlinedButton(onClick = { clip.setText(AnnotatedString(core.sessionText())) }, modifier = Modifier.fillMaxWidth()) {
            Text("Feedback kopieren")
        }
        TextButton(onClick = { core.closeWorkout(done.last) }, modifier = Modifier.fillMaxWidth()) {
            Text("Schließen")
        }
    }
}
