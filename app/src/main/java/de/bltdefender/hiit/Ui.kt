package de.bltdefender.hiit

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private object ImageCache {
    val map = LruCache<String, ImageBitmap>(48)
}

/** Lädt ein Bild aus den App-Assets. */
@Composable
fun AssetImage(path: String, description: String, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    // Der Zustand hängt am Pfad: Bei einem neuen Pfad verschwindet das alte Bild sofort.
    var bmp by remember(path) { mutableStateOf(ImageCache.map.get(path)) }
    LaunchedEffect(path) {
        if (bmp == null) {
            val loaded = withContext(Dispatchers.IO) {
                try {
                    // Große Fotos (ab 800 px Breite) halbiert laden, das spart Speicher.
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    ctx.assets.open(path).use { BitmapFactory.decodeStream(it, null, bounds) }
                    val opts = BitmapFactory.Options().apply { inSampleSize = if (bounds.outWidth >= 800) 2 else 1 }
                    ctx.assets.open(path).use { BitmapFactory.decodeStream(it, null, opts)?.asImageBitmap() }
                } catch (e: Exception) {
                    null
                }
            }
            if (loaded != null) ImageCache.map.put(path, loaded)
            bmp = loaded
        }
    }
    val b = bmp
    if (b != null) {
        Image(bitmap = b, contentDescription = description, modifier = modifier, contentScale = ContentScale.Crop)
    } else {
        Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant))
    }
}

/** Zwei Bilder (Start, Ende) nebeneinander. */
@Composable
fun ImagePair(images: List<String>, name: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        images.forEachIndexed { i, f ->
            AssetImage(
                path = f,
                description = name + if (i == 0) ", Startposition" else ", Endposition",
                modifier = Modifier
                    .weightedHalf(this)
                    .aspectRatio(1.5f)
                    .clip(RoundedCornerShape(10.dp)),
            )
        }
    }
}

private fun Modifier.weightedHalf(scope: androidx.compose.foundation.layout.RowScope): Modifier =
    with(scope) { this@weightedHalf.weight(1f) }

/** Auswahl-Chip zum Antippen. */
@Composable
fun FilterPill(text: String, selected: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selected) cs.primary else cs.surfaceVariant)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (selected) cs.onPrimary else cs.onSurface)
    }
}

/** Kleines Etikett. */
@Composable
fun Tag(text: String, accent: Boolean = false) {
    val cs = MaterialTheme.colorScheme
    Text(
        text,
        fontSize = 13.sp,
        color = cs.onSurface,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (accent) secondaryMuscleColor() else cs.surfaceVariant)
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

@Composable
fun Stepper(
    label: String,
    value: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier,
    minusEnabled: Boolean = true,
    plusEnabled: Boolean = true,
) {
    Column(modifier) {
        Text(label, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(
                onClick = onMinus,
                enabled = minusEnabled,
                modifier = Modifier.size(48.dp),
                contentPadding = PaddingValues(0.dp),
            ) { Text("−", fontSize = 22.sp) }
            Text(
                value,
                modifier = Modifier
                    .weightedRow(this)
                    .padding(horizontal = 4.dp),
                textAlign = TextAlign.Center,
                fontSize = 22.sp,
                fontWeight = FontWeight.Medium,
            )
            OutlinedButton(
                onClick = onPlus,
                enabled = plusEnabled,
                modifier = Modifier.size(48.dp),
                contentPadding = PaddingValues(0.dp),
            ) { Text("+", fontSize = 22.sp) }
        }
    }
}

private fun Modifier.weightedRow(scope: androidx.compose.foundation.layout.RowScope): Modifier =
    with(scope) { this@weightedRow.weight(1f) }

// ---------- Muskelkarte ----------

private class Shp(
    val key: String,
    val rect: Boolean,
    val a: Float,
    val b: Float,
    val c: Float,
    val d: Float,
    val r: Float = 0f,
)

private fun ell(k: String, cx: Float, cy: Float, rx: Float, ry: Float) = Shp(k, false, cx, cy, rx, ry)
private fun rct(k: String, x: Float, y: Float, w: Float, h: Float, r: Float) = Shp(k, true, x, y, w, h, r)

private fun bodyBase(cx: Float): List<Shp> {
    val l = ArrayList<Shp>()
    l.add(ell("", cx, 10f, 7f, 7f))
    l.add(rct("", cx - 17f, 20f, 34f, 58f, 12f))
    for (s in listOf(-1f, 1f)) {
        l.add(ell("", cx + s * 23f, 44f, 5f, 12f))
        l.add(ell("", cx + s * 26f, 66f, 3.8f, 10f))
        l.add(ell("", cx + s * 9f, 130f, 4.6f, 15f))
        l.add(ell("", cx + s * 10f, 102f, 7.5f, 19f))
    }
    return l
}

private fun bodyFront(cx: Float): List<Shp> = bodyBase(cx) + listOf(
    ell("schultern", cx - 18f, 26f, 7f, 6f), ell("schultern", cx + 18f, 26f, 7f, 6f),
    ell("brust", cx - 8f, 35f, 9f, 7f), ell("brust", cx + 8f, 35f, 9f, 7f),
    ell("bizeps", cx - 23f, 44f, 4.6f, 10f), ell("bizeps", cx + 23f, 44f, 4.6f, 10f),
    rct("bauch", cx - 9f, 46f, 18f, 27f, 5f),
    ell("hueftbeuger", cx - 10f, 78f, 5f, 5f), ell("hueftbeuger", cx + 10f, 78f, 5f, 5f),
    ell("quadrizeps", cx - 10f, 102f, 7.5f, 19f), ell("quadrizeps", cx + 10f, 102f, 7.5f, 19f),
    ell("adduktoren", cx - 3.2f, 100f, 3f, 14f), ell("adduktoren", cx + 3.2f, 100f, 3f, 14f),
)

private fun bodyBack(cx: Float): List<Shp> = bodyBase(cx) + listOf(
    ell("ruecken_oben", cx, 35f, 17f, 11f),
    ell("schultern", cx - 18f, 26f, 7f, 6f), ell("schultern", cx + 18f, 26f, 7f, 6f),
    ell("trizeps", cx - 23f, 44f, 4.6f, 10f), ell("trizeps", cx + 23f, 44f, 4.6f, 10f),
    rct("ruecken_unten", cx - 8f, 50f, 16f, 18f, 4f),
    ell("gesaess", cx - 8f, 79f, 8f, 8f), ell("gesaess", cx + 8f, 79f, 8f, 8f),
    ell("abduktoren", cx - 17f, 80f, 3.5f, 6f), ell("abduktoren", cx + 17f, 80f, 3.5f, 6f),
    ell("hamstrings", cx - 10f, 104f, 7f, 18f), ell("hamstrings", cx + 10f, 104f, 7f, 18f),
    ell("waden", cx - 9f, 130f, 5.5f, 12f), ell("waden", cx + 9f, 130f, 5.5f, 12f),
)

private val BODY_SHAPES: List<Shp> = bodyFront(30f) + bodyBack(90f)

/** Vorder- und Rückansicht; Hauptmuskeln orange, Nebenmuskeln hell. */
@Composable
fun BodyMap(primary: Set<String>, secondary: Set<String>, modifier: Modifier = Modifier) {
    val neutral = MaterialTheme.colorScheme.surfaceVariant
    val soft = secondaryMuscleColor()
    Canvas(modifier.aspectRatio(120f / 158f)) {
        val sc = size.width / 120f
        for (s in BODY_SHAPES) {
            val col = when {
                primary.contains(s.key) -> Orange
                secondary.contains(s.key) -> soft
                else -> neutral
            }
            if (s.rect) {
                drawRoundRect(col, Offset(s.a * sc, s.b * sc), Size(s.c * sc, s.d * sc), CornerRadius(s.r * sc))
            } else {
                drawOval(col, Offset((s.a - s.c) * sc, (s.b - s.d) * sc), Size(2f * s.c * sc, 2f * s.d * sc))
            }
        }
    }
}
