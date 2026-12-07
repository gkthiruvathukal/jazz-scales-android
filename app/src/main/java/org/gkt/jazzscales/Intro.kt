package org.gkt.jazzscales

import android.content.Context
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

const val COPYRIGHT = "© 2026 George K. Thiruvathukal"
private const val REPOSITORY_URL = "https://github.com/gkthiruvathukal/jazz-scales-android"
private const val SPONSOR_URL = "https://github.com/sponsors/gkthiruvathukal"
private const val LOYOLA_URL = "https://loyolauniversitychicago3.my.site.com/ascendportal/s/give?dsgt=CSFUND&appeal=26Y02"
private const val TITLE = "Jazz Scales Practice ∀"
private const val TAGLINE = "See it. Hear it. In every key."

/** Bump when the acknowledgment wording changes materially, so everyone is asked again. */
private const val TERMS_VERSION = 1
private const val SPLASH_MILLIS = 2200L

private val SplashBackground = Color(0xFF16181D) // matches the logo's own background
private val SplashGold = Color(0xFFF2B53E)

private enum class Stage { Splash, Terms, App }

/** Splash, then (until accepted) the developer-preview acknowledgment, then [content]. */
@Composable
fun IntroGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("legal", Context.MODE_PRIVATE) }
    fun accepted() = prefs.getInt("accepted_terms", 0) >= TERMS_VERSION

    var stage by rememberSaveable { mutableStateOf(Stage.Splash) }
    when (stage) {
        Stage.Splash -> Splash(onDone = { stage = if (accepted()) Stage.App else Stage.Terms })
        Stage.Terms -> Terms(onAccept = {
            prefs.edit().putInt("accepted_terms", TERMS_VERSION).apply()
            stage = Stage.App
        })
        Stage.App -> content()
    }
}

@Composable
private fun Splash(onDone: () -> Unit) {
    LaunchedEffect(Unit) { delay(SPLASH_MILLIS); onDone() }
    Column(
        Modifier.fillMaxSize().background(SplashBackground).systemBarsPadding().clickable(onClick = onDone).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        Logo(160)
        Spacer(Modifier.height(24.dp))
        Text(TITLE, color = SplashGold, fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(TAGLINE, color = Color(0xFFD7D9DE), fontSize = 16.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(20.dp))
        PreviewBadge()
        Spacer(Modifier.weight(1f))
        Text("Created by George K. Thiruvathukal", color = Color(0xFFD7D9DE), fontSize = 14.sp)
        Text(COPYRIGHT, color = Color(0xFF9A9DA6), fontSize = 13.sp)
    }
}

@Composable
private fun Logo(size: Int) = Image(
    painterResource(R.drawable.logo),
    contentDescription = "Jazz Scales Practice logo: the chords Dm7, G7 and C major 7",
    modifier = Modifier.size(size.dp).clip(RoundedCornerShape((size * 0.2f).dp)),
)

@Composable
private fun PreviewBadge() {
    Text(
        "DEVELOPER PREVIEW",
        color = SplashBackground,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.5.sp,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(SplashGold).padding(horizontal = 14.dp, vertical = 5.dp),
    )
}

@Composable
private fun Terms(onAccept: () -> Unit) {
    val activity = LocalActivity.current
    var agreed by rememberSaveable { mutableStateOf(false) }
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.systemBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Logo(56)
                    Column {
                        Text("Developer preview", style = MaterialTheme.typography.headlineSmall)
                        Text(TITLE, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(20.dp))
                Text("Before you continue", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Bullet("This is an early, unfinished version made for testing. Expect bugs, including audio problems.")
                Bullet("You use it entirely at your own risk. It is provided \"as is\", without warranty of any kind.")
                Bullet("There is no guarantee of future support. It may change, stop working or be withdrawn at any time, without notice.")
                Bullet("It collects nothing and sends nothing: no accounts, no ads, no analytics, no network access. Your settings stay on this device.")
                Spacer(Modifier.height(12.dp))
                Text(COPYRIGHT + ". Released under the MIT License.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(Modifier.fillMaxWidth().clickable { agreed = !agreed }, verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = agreed, onCheckedChange = { agreed = it })
                Text("I understand, and I use this app at my own risk.", style = MaterialTheme.typography.bodyMedium)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { activity?.finish() }) { Text("Quit") }
                Spacer(Modifier.size(8.dp))
                Button(onClick = onAccept, enabled = agreed) { Text("Continue") }
            }
        }
    }
}

@Composable
private fun Bullet(text: String) {
    Row(Modifier.padding(vertical = 4.dp)) {
        Text("•", Modifier.padding(end = 10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Credits and copyright, opened from the top bar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutDialog(themeMode: ThemeMode, onThemeMode: (ThemeMode) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        icon = { Logo(72) },
        title = { Text(TITLE, textAlign = TextAlign.Center) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Developer preview $version", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(10.dp))
                Text("Appearance", style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    ThemeMode.entries.forEachIndexed { i, option ->
                        SegmentedButton(
                            selected = option == themeMode,
                            onClick = { onThemeMode(option) },
                            shape = SegmentedButtonDefaults.itemShape(i, ThemeMode.entries.size),
                        ) { Text(option.label, maxLines = 1) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Jazz Scales Practice is free for anyone: students, teachers and musicians at any institution, " +
                    "anywhere in the world. There is no cost, no account and no catch.", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                Text("If this app helps your practice, please consider acknowledging the work when you share or reference it, " +
                    "and tell other musicians who might benefit.", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                Text("We have no plans to monetize this project for profit. If you'd like to support its development " +
                    "and the research behind it, donations are warmly welcome.", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(10.dp))
                Text("Created by George K. Thiruvathukal", style = MaterialTheme.typography.bodyMedium)
                Text(COPYRIGHT, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                Text("Code released under the MIT License. Provided as is, with no warranty and no guarantee of future support.",
                    style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                Text("Bravura music font (SIL OFL 1.1); piano samples from the Splendid Grand Piano (public domain); " +
                    "other instruments from the FluidR3_GM soundfont (CC BY 3.0). Full credits are in NOTICE.md in the source repository.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(14.dp))
                Text("Links", style = MaterialTheme.typography.titleSmall)
                Link("Source code", REPOSITORY_URL)
                Link("Releases", "$REPOSITORY_URL/releases")
                Link("Software & Systems Laboratory", "https://ssl.cs.luc.edu")
                Spacer(Modifier.height(14.dp))
                Text("Support this work", style = MaterialTheme.typography.titleSmall)
                SupportCode("Sponsor on GitHub", SPONSOR_URL, R.drawable.qr_sponsor)
                SupportCode("Give to Loyola Computer Science", LOYOLA_URL, R.drawable.qr_loyola)
            }
        },
    )
}

/** Opens in the browser; the app itself has no network access. */
@Composable
private fun Link(label: String, url: String) {
    val uriHandler = LocalUriHandler.current
    TextButton(onClick = { runCatching { uriHandler.openUri(url) } }, contentPadding = PaddingValues(0.dp)) { Text(label) }
}

/** A link with its QR code below, for someone else to scan from this screen. */
@Composable
private fun SupportCode(label: String, url: String, code: Int) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Link(label, url)
        Image(painterResource(code), contentDescription = "QR code: $label", modifier = Modifier.size(140.dp))
    }
}
