package app.flowtype.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.flowtype.core.Tone
import app.flowtype.core.ToneResolver
import app.flowtype.data.HistoryStore
import app.flowtype.data.SettingsStore

private val Tone.label get() = name.lowercase().replaceFirstChar { it.uppercase() }

/** The app's name, or its package name when Android does not let us look it up. */
private fun Context.appLabel(packageName: String): String = runCatching {
    packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
}.getOrDefault(packageName)

@Composable
fun AppsScreen(settings: SettingsStore, history: HistoryStore) {
    val context = LocalContext.current
    var fallback by remember { mutableStateOf(settings.defaultTone) }
    var overrides by remember { mutableStateOf(settings.toneOverrides) }
    // Apps you have dictated into first, then the ones with a built-in tone.
    val apps = remember {
        (history.recent().mapNotNull { it.app } + overrides.keys + ToneResolver.DEFAULTS.keys).distinct()
    }

    Page {
        Section("Everywhere else") {
            Hint("Formal expands slang. Casual drops the last full stop. Raw changes nothing.")
            ToneChips(fallback) {
                fallback = it
                settings.defaultTone = it
            }
        }
        val resolver = ToneResolver(overrides, fallback)
        apps.forEach { app ->
            Section(context.appLabel(app)) {
                ToneChips(resolver.resolve(app)) {
                    overrides = overrides + (app to it)
                    settings.toneOverrides = overrides
                }
            }
        }
    }
}

@Composable
private fun ToneChips(selected: Tone, onSelect: (Tone) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Tone.entries.forEach {
            FilterChip(selected = it == selected, onClick = { onSelect(it) }, label = { Text(it.label) })
        }
    }
}
