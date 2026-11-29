package org.gkt.jazzscales

import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { JazzScalesTheme { JazzScalesApp() } }
    }
}

@Composable
fun JazzScalesTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val colors = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = colors, content = content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JazzScalesApp() {
    val context = LocalContext.current
    val data = remember { ScaleData.load(context) }
    val player = remember { PianoPlayer(context) }
    DisposableEffect(Unit) { onDispose { player.stop() } }

    // Last-used settings, validated against the data in case it changed.
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    var key by remember { mutableStateOf(prefs.getString("key", null)?.takeIf { it in data.keys } ?: "C") }
    var scale by remember {
        mutableStateOf(prefs.getString("scale", null)?.takeIf { it in data.scales } ?: data.scales.first())
    }
    var patternId by remember {
        mutableStateOf(prefs.getString("pattern", null)?.takeIf { id -> INTERVAL_PATTERNS.any { it.id == id } } ?: "steps")
    }
    var bpm by remember { mutableFloatStateOf(prefs.getFloat("bpm", 100f).coerceIn(40f, 200f)) }
    var loop by remember { mutableStateOf(prefs.getBoolean("loop", true)) }
    var lines by remember { mutableIntStateOf(prefs.getInt("lines", 2).coerceIn(1, 2)) }
    var feelId by remember {
        mutableStateOf(prefs.getString("feel", null)?.takeIf { id -> SWING_FEELS.any { it.id == id } } ?: "straight")
    }
    var accent by remember { mutableFloatStateOf(prefs.getInt("accent", 20).coerceIn(0, 60).toFloat()) }
    var downbeat by remember { mutableFloatStateOf(prefs.getInt("downbeat", 100).coerceIn(30, 120).toFloat()) }
    var accidentals by remember { mutableStateOf(Accidentals.fromName(prefs.getString("accidentals", null))) }
    var playing by remember { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }
    var playingIndex by remember { mutableIntStateOf(-1) }

    val chart = data.chart(key, scale)
    val seq = remember(chart, patternId) { chart?.let { sequenceForChart(it, patternId) } }
    // Same notes and pitches; only the displayed spelling of black keys changes.
    val shown = remember(seq, accidentals) { seq?.let { s -> s.copy(notes = s.notes.map { it.spelled(accidentals) }) } }

    LaunchedEffect(key, scale, patternId, bpm, loop, accidentals, lines, feelId, accent, downbeat) {
        prefs.edit()
            .putString("key", key).putString("scale", scale).putString("pattern", patternId)
            .putFloat("bpm", bpm).putBoolean("loop", loop).putString("accidentals", accidentals.name).putInt("lines", lines)
            .putString("feel", feelId).putInt("accent", accent.toInt()).putInt("downbeat", downbeat.toInt())
            .apply()
    }
    LaunchedEffect(loop) { player.loop = loop }
    val feel = SWING_FEELS.first { it.id == feelId }
    val swung = feel.ratio > 1.0
    LaunchedEffect(feel, accent, downbeat) {
        player.swingRatio = feel.ratio
        player.accent = accent.toInt()
        player.downbeat = downbeat.toInt()
    }

    fun stop() {
        player.stop()
        playing = false
        paused = false
        playingIndex = -1
    }

    Scaffold(
        topBar = { CenterAlignedTopAppBar(title = { Text("Jazz Scales") }) },
        floatingActionButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (playing) {
                    SmallFloatingActionButton(onClick = { stop() }) { Text("Stop") }
                }
                ExtendedFloatingActionButton(
                    onClick = {
                        when {
                            playing && paused -> { player.resume(); paused = false }
                            playing -> { player.pause(); paused = true }
                            seq != null -> {
                                playing = true
                                player.bpm = bpm.toInt()
                                player.loop = loop
                                player.play(
                                    seq.notes.map { it.midi },
                                    onNote = { playingIndex = it },
                                    onFinished = { playing = false; paused = false; playingIndex = -1 },
                                )
                            }
                        }
                    },
                    text = { Text(if (!playing) "Play" else if (paused) "Resume" else "Pause") },
                    icon = {},
                )
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (chart != null) {
                Text(
                    prettyChord(chart.chord),
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Dropdown("Key", key, data.keys, Modifier.weight(1f)) { key = it; stop() }
                Dropdown("Scale", scale, data.scales, Modifier.weight(2.2f)) { scale = it; stop() }
            }

            val patternIndex = INTERVAL_PATTERNS.indexOfFirst { it.id == patternId }.coerceAtLeast(0)
            Column {
                Text(
                    "Intervals: ${INTERVAL_PATTERNS[patternIndex].label}",
                    style = MaterialTheme.typography.labelLarge,
                )
                Slider(
                    value = patternIndex.toFloat(),
                    onValueChange = {
                        val id = INTERVAL_PATTERNS[it.roundToInt()].id
                        if (id != patternId) { patternId = id; stop() }
                    },
                    valueRange = 0f..(INTERVAL_PATTERNS.size - 1).toFloat(),
                    steps = INTERVAL_PATTERNS.size - 2,
                )
            }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    if (shown != null) Staff(shown, playingIndex, systems = lines)
                    else Text("No chart for $key $scale")
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Loop", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Switch(checked = loop, onCheckedChange = { loop = it })
            }

            Column {
                Text("Tempo: ${bpm.toInt()} BPM", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = bpm,
                    onValueChange = { bpm = it; player.bpm = it.toInt() },
                    valueRange = 40f..200f,
                )
            }

            Dropdown("Feel", feel.label, SWING_FEELS.map { it.label }, Modifier.fillMaxWidth()) { label ->
                feelId = SWING_FEELS.first { it.label == label }.id
            }
            Column {
                Text("Off-beat accent: ${accent.toInt()}", style = MaterialTheme.typography.labelLarge)
                Slider(value = accent, onValueChange = { accent = it }, valueRange = 0f..60f, enabled = swung)
                Text("Down-beat level: ${downbeat.toInt()}", style = MaterialTheme.typography.labelLarge)
                Slider(value = downbeat, onValueChange = { downbeat = it }, valueRange = 30f..120f, enabled = swung)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(3f)) {
                    Text("Accidentals", style = MaterialTheme.typography.labelLarge)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        Accidentals.entries.forEachIndexed { i, option ->
                            SegmentedButton(
                                selected = option == accidentals,
                                onClick = { accidentals = option },
                                shape = SegmentedButtonDefaults.itemShape(i, Accidentals.entries.size),
                            ) { Text(option.label, maxLines = 1) }
                        }
                    }
                }
                Column(Modifier.weight(2f)) {
                    Text("Staff lines", style = MaterialTheme.typography.labelLarge)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        listOf(1, 2).forEachIndexed { i, option ->
                            SegmentedButton(
                                selected = option == lines,
                                onClick = { lines = option },
                                shape = SegmentedButtonDefaults.itemShape(i, 2),
                            ) { Text(option.toString()) }
                        }
                    }
                }
            }

            // Leave room so the FAB never covers the slider.
            Row(Modifier.padding(bottom = 72.dp)) {}
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Dropdown(label: String, value: String, options: List<String>, modifier: Modifier, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded, { expanded = it }, modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded, { expanded = false }) {
            options.forEach {
                DropdownMenuItem(text = { Text(it) }, onClick = { onSelect(it); expanded = false })
            }
        }
    }
}
