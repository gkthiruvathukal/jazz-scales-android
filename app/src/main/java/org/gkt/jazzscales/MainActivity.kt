package org.gkt.jazzscales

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
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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

    var key by remember { mutableStateOf("C") }
    var scale by remember { mutableStateOf(data.scales.first()) }
    var patternId by remember { mutableStateOf("steps") }
    var bpm by remember { mutableFloatStateOf(100f) }
    var playing by remember { mutableStateOf(false) }
    var playingIndex by remember { mutableIntStateOf(-1) }

    val chart = data.chart(key, scale)
    val seq = remember(chart, patternId) { chart?.let { sequenceForChart(it, patternId) } }

    fun stop() {
        player.stop()
        playing = false
        playingIndex = -1
    }

    Scaffold(
        topBar = { CenterAlignedTopAppBar(title = { Text("Jazz Scales") }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    if (playing) {
                        stop()
                    } else if (seq != null) {
                        playing = true
                        player.bpm = bpm.toInt()
                        player.play(
                            seq.notes.map { it.midi },
                            onNote = { playingIndex = it },
                            onFinished = { playing = false; playingIndex = -1 },
                        )
                    }
                },
                text = { Text(if (playing) "Stop" else "Play") },
                icon = {},
            )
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
                    if (seq != null) Staff(seq, playingIndex)
                    else Text("No chart for $key $scale")
                }
            }

            Column {
                Text("Tempo: ${bpm.toInt()} BPM", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = bpm,
                    onValueChange = { bpm = it; player.bpm = it.toInt() },
                    valueRange = 40f..200f,
                )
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
