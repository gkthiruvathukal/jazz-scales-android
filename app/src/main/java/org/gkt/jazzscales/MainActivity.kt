package org.gkt.jazzscales

import android.content.Context
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.RadioButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = getSharedPreferences("settings", Context.MODE_PRIVATE)
        setContent {
            var themeMode by remember { mutableStateOf(ThemeMode.fromName(prefs.getString("theme", null))) }
            val dark = themeMode.isDark(isSystemInDarkTheme())
            // Status and navigation bar icons must follow the app's theme, not the device's.
            DisposableEffect(dark) {
                val bars = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
                onDispose {}
            }
            JazzScalesTheme(dark) {
                IntroGate {
                    JazzScalesApp(themeMode) {
                        themeMode = it
                        prefs.edit().putString("theme", it.name).apply()
                    }
                }
            }
        }
    }
}

@Composable
fun JazzScalesTheme(dark: Boolean, content: @Composable () -> Unit) {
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
fun JazzScalesApp(themeMode: ThemeMode, onThemeMode: (ThemeMode) -> Unit) {
    val context = LocalContext.current
    val data = remember { ScaleData.load(context) }
    val player = remember { SamplePlayer(context) }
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
    var bpm by remember { mutableFloatStateOf(prefs.getFloat("bpm", 96f).coerceIn(40f, 240f)) }
    var loop by remember { mutableStateOf(prefs.getBoolean("loop", true)) }
    var lines by remember { mutableIntStateOf(prefs.getInt("lines", 2).coerceIn(1, 2)) }
    var feelId by remember {
        mutableStateOf(prefs.getString("feel", null)?.takeIf { id -> SWING_FEELS.any { it.id == id } } ?: "straight")
    }
    var instrumentId by remember {
        mutableStateOf(prefs.getString("instrument", null)?.takeIf { id -> INSTRUMENTS.any { it.id == id } } ?: Instrument.PIANO_ID)
    }
    var octave by remember { mutableIntStateOf(prefs.getInt("octave", 0).coerceIn(-3, 3)) }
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

    LaunchedEffect(key, scale, patternId, bpm, loop, accidentals, lines, feelId, accent, downbeat, octave, instrumentId) {
        prefs.edit()
            .putString("key", key).putString("scale", scale).putString("pattern", patternId)
            .putFloat("bpm", bpm).putBoolean("loop", loop).putString("accidentals", accidentals.name).putInt("lines", lines)
            .putString("instrument", instrumentId).putInt("octave", octave).putString("feel", feelId).putInt("accent", accent.toInt()).putInt("downbeat", downbeat.toInt())
            .apply()
    }
    LaunchedEffect(loop) { player.loop = loop }
    LaunchedEffect(octave) { player.transpose = octave * 12 }
    val instrument = INSTRUMENTS.first { it.id == instrumentId }
    // Both reset when the instrument changes, so a superseded load can't update the new one.
    var loaded by remember(instrument) { mutableStateOf(false) }
    var loadProgress by remember(instrument) { mutableFloatStateOf(0f) }
    LaunchedEffect(instrument) {
        player.instrument = instrument
        withContext(Dispatchers.IO) { runCatching { player.prepare(instrument) { loadProgress = it } } }
        loaded = true
    }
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

    var showAbout by remember { mutableStateOf(false) }
    if (showAbout) AboutDialog { showAbout = false }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                navigationIcon = { ThemeMenu(themeMode, onThemeMode) },
                actions = { TextButton(onClick = { showAbout = true }) { Text("About") } },
                title = {
                    // The chord that matches the scale; the app name isn't needed on screen.
                    Text(chart?.let { prettyChord(it.chord) } ?: "Jazz Scales", style = MaterialTheme.typography.headlineMedium)
                },
            )
        },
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
                            !loaded -> {} // the button reads "Loading…"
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
                    text = { Text(if (playing) { if (paused) "Resume" else "Pause" } else if (loaded) "Play" else "Loading…") },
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
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Dropdown("Key", key, data.keys, Modifier.weight(1f)) { key = it; stop() }
                GroupedDropdown("Scale", scale, groupScales(data.scales), Modifier.weight(2.2f)) { scale = it; stop() }
            }

            val patternIndex = INTERVAL_PATTERNS.indexOfFirst { it.id == patternId }.coerceAtLeast(0)
            SliderRow("Intervals", INTERVAL_PATTERNS[patternIndex].label) { m ->
                Slider(
                    value = patternIndex.toFloat(),
                    onValueChange = {
                        val id = INTERVAL_PATTERNS[it.roundToInt()].id
                        if (id != patternId) { patternId = id; stop() }
                    },
                    valueRange = 0f..(INTERVAL_PATTERNS.size - 1).toFloat(),
                    steps = INTERVAL_PATTERNS.size - 2,
                    modifier = m,
                )
            }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    if (shown != null) Staff(shown, playingIndex, systems = lines)
                    else Text("No chart for $key $scale")
                }
            }

            // Always visible: the two things you change while playing.
            Row(verticalAlignment = Alignment.CenterVertically) {
                SliderRow("Tempo", "${bpm.toInt()} BPM", Modifier.weight(1f)) { m ->
                    Slider(
                        value = bpm,
                        onValueChange = { bpm = it; player.bpm = it.toInt() },
                        valueRange = 40f..240f,
                        modifier = m,
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Loop", style = MaterialTheme.typography.labelMedium)
                    Switch(checked = loop, onCheckedChange = { loop = it })
                }
            }

            // Everything below has a sensible default, so it lives in tabs rather than a settings screen.
            var tab by rememberSaveable { mutableIntStateOf(0) }
            TabRow(selectedTabIndex = tab) {
                listOf("Sound", "Feel", "Notation").forEachIndexed { i, title ->
                    Tab(selected = tab == i, onClick = { tab = i }, text = { Text(title) })
                }
            }
            when (tab) {
                0 -> {
                    InstrumentPicker(instrument, Modifier.fillMaxWidth()) { picked ->
                        stop()
                        instrumentId = picked.id
                        octave = picked.octave // a sensible register for the sound; adjust with the slider
                    }
                    if (!loaded) LinearProgressIndicator(progress = { loadProgress }, modifier = Modifier.fillMaxWidth())
                    SliderRow("Octave", if (octave > 0) "+$octave" else if (octave < 0) "\u2212${-octave}" else "0") { m ->
                        Slider(
                            value = octave.toFloat(),
                            onValueChange = { octave = it.roundToInt() },
                            valueRange = -3f..3f,
                            steps = 5,
                            modifier = m,
                        )
                    }
                }
                1 -> {
                    Dropdown("Feel", feel.label, SWING_FEELS.map { it.label }, Modifier.fillMaxWidth()) { label ->
                        feelId = SWING_FEELS.first { it.label == label }.id
                    }
                    SliderRow("Off-beat accent", accent.toInt().toString()) { m ->
                        Slider(value = accent, onValueChange = { accent = it }, valueRange = 0f..60f, enabled = swung, modifier = m)
                    }
                    SliderRow("Down-beat level", downbeat.toInt().toString()) { m ->
                        Slider(value = downbeat, onValueChange = { downbeat = it }, valueRange = 30f..120f, enabled = swung, modifier = m)
                    }
                }
                else -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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
            }

            // Leave room so the FAB never covers the last control.
            Spacer(Modifier.height(72.dp))
        }
    }
}

/** The top-bar button for choosing the appearance. */
@Composable
private fun ThemeMenu(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }) { Text("Theme") }
        DropdownMenu(expanded, { expanded = false }) {
            ThemeMode.entries.forEach {
                DropdownMenuItem(
                    text = { Text(it.label) },
                    trailingIcon = { RadioButton(selected = it == selected, onClick = null) },
                    onClick = { onSelect(it); expanded = false },
                )
            }
        }
    }
}

/** The instrument dropdown, with a heading above each group of sounds. */
@Composable
private fun InstrumentPicker(selected: Instrument, modifier: Modifier, onSelect: (Instrument) -> Unit) {
    val groups = INSTRUMENTS.groupBy { it.group }.map { (group, items) -> group to items.map { it.label } }
    GroupedDropdown("Instrument", selected.label, groups, modifier) { label -> onSelect(INSTRUMENTS.first { it.label == label }) }
}

/** A dropdown whose options are listed under group headings. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GroupedDropdown(
    label: String,
    value: String,
    groups: List<Pair<String, List<String>>>,
    modifier: Modifier,
    onSelect: (String) -> Unit,
) {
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
            groups.forEach { (group, items) ->
                Text(
                    group,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
                items.forEach {
                    DropdownMenuItem(text = { Text(it) }, onClick = { onSelect(it); expanded = false })
                }
            }
        }
    }
}

/** A slider with its label and current value on the left, so each control takes one row. */
@Composable
private fun SliderRow(label: String, value: String, modifier: Modifier = Modifier, slider: @Composable (Modifier) -> Unit) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.width(104.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleSmall, maxLines = 1)
        }
        slider(Modifier.weight(1f))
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
