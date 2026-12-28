package app.flowtype.ui

import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import app.flowtype.data.Engine
import app.flowtype.data.LlmPreset
import app.flowtype.data.SettingsStore
import app.flowtype.stt.ModelManager
import app.flowtype.stt.VoskModelInfo
import app.flowtype.util.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(settings: SettingsStore) {
    Page {
        SpeechSection(settings)
        CleanupSection(settings)
        AiSection(settings)
    }
}

/** A setting held in Compose state and written through on change. */
@Composable
private fun <T> setting(read: () -> T, write: (T) -> Unit): Pair<T, (T) -> Unit> {
    var value by remember { mutableStateOf(read()) }
    return value to { next: T ->
        value = next
        write(next)
    }
}

@Composable
private fun SpeechSection(settings: SettingsStore) {
    val (engine, setEngine) = setting({ settings.engine }) { settings.engine = it }
    val (online, setOnline) = setting({ settings.allowOnlineRecognition }) { settings.allowOnlineRecognition = it }
    val (language, setLanguage) = setting({ settings.language }) { settings.language = it.trim() }
    val (extra, setExtra) = setting({ settings.extraLanguages }) { settings.extraLanguages = it }

    Section("Speech to text") {
        Engine.entries.forEach { RadioRow(it.label, it == engine) { setEngine(it) } }
        if (engine == Engine.SYSTEM) {
            SwitchRow("Allow online recognition", online, setOnline)
            Hint(
                if (online) "Your audio may be sent to the recognizer's servers if the phone cannot do it itself."
                else "On-device only. Your audio stays on this phone.",
            )
            OutlinedTextField(language, setLanguage, label = { Text("Language, such as en-IN or hi-IN") })
            OutlinedTextField(extra, setExtra, label = { Text("Also switch to, such as hi-IN") })
            Hint("Mixing languages needs Android 14 or later and a recognizer that supports it.")
        }
    }
    if (engine == Engine.VOSK) ModelSection(settings)
}

@Composable
private fun ModelSection(settings: SettingsStore) {
    val context = LocalContext.current
    val models = remember { ModelManager(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf(settings.voskModel) }
    var downloading by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableIntStateOf(0) }
    var changes by remember { mutableIntStateOf(0) }

    fun select(info: VoskModelInfo) {
        selected = info.id
        settings.voskModel = info.id
        // The keyboard and bubble use the model's language for cleanup.
        settings.language = if ("-hi-" in info.id) "hi-IN" else if ("en-in" in info.id) "en-IN" else "en-US"
    }

    Section("Offline models") {
        Hint("Downloaded from alphacephei.com when you tap. Apache 2.0 licensed. Audio never leaves the phone.")
        ModelManager.MODELS.forEach { info ->
            val installed = remember(downloading, changes) { models.isInstalled(info.id) }
            if (installed) {
                RadioRow("${info.label}, installed", selected == info.id) { select(info) }
                TextButton(onClick = {
                    models.delete(info.id)
                    changes++
                    if (selected == info.id) {
                        selected = ""
                        settings.voskModel = ""
                    }
                }) { Text("Delete ${info.label}") }
            } else {
                Button(
                    enabled = downloading == null,
                    onClick = {
                        downloading = info.id
                        progress = 0
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching { models.download(info) { progress = it } }
                            }
                            downloading = null
                            result.onSuccess { select(info) }
                                .onFailure { context.toast("Download failed: ${it.message}") }
                        }
                    },
                ) { Text("Download ${info.label}, ${info.sizeMb} MB") }
            }
            if (downloading == info.id) LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier)
        }
    }
}

@Composable
private fun CleanupSection(settings: SettingsStore) {
    val (fillers, setFillers) = setting({ settings.removeFillers }) { settings.removeFillers = it }
    val (corrections, setCorrections) = setting({ settings.selfCorrections }) { settings.selfCorrections = it }
    val (punctuation, setPunctuation) = setting({ settings.spokenPunctuation }) { settings.spokenPunctuation = it }
    val (history, setHistory) = setting({ settings.saveHistory }) { settings.saveHistory = it }
    val (typing, setTyping) = setting({ settings.bubbleOnlyWhileTyping }) { settings.bubbleOnlyWhileTyping = it }

    Section("Built-in cleanup") {
        SwitchRow("Remove um and uh", fillers, setFillers)
        SwitchRow("Apply self-corrections and \"scratch that\"", corrections, setCorrections)
        SwitchRow("Spoken punctuation, such as \"comma\"", punctuation, setPunctuation)
    }
    Section("Behaviour") {
        SwitchRow("Keep dictation history", history, setHistory)
        SwitchRow("Show bubble only while typing", typing, setTyping)
        Hint("Needs text insertion to be on. Restart the bubble after changing it.")
    }
}

@Composable
private fun AiSection(settings: SettingsStore) {
    val (enabled, setEnabled) = setting({ settings.llmEnabled }) { settings.llmEnabled = it }
    var preset by remember { mutableStateOf(settings.llmPreset) }
    var url by remember { mutableStateOf(settings.llmBaseUrl) }
    var model by remember { mutableStateOf(settings.llmModel) }
    var key by remember { mutableStateOf(settings.llmApiKey) }

    fun choose(next: LlmPreset) {
        preset = next
        url = next.baseUrl
        model = next.model
        key = ""
        settings.llmPreset = next
        settings.llmBaseUrl = url
        settings.llmModel = model
        // A key belongs to one provider. Never send it to another.
        settings.llmApiKey = ""
    }

    Section("AI cleanup (optional, off by default)") {
        SwitchRow("Polish text with a language model", enabled, setEnabled)
        if (!enabled) return@Section
        Hint("Your dictated text is sent to the service below. Audio and snippets are not.")
        LlmPreset.entries.forEach { RadioRow(it.label, it == preset) { choose(it) } }
        Hint(
            when (preset) {
                LlmPreset.GEMINI -> "Get your own free key from Google AI Studio. On the free tier Google uses what you send to improve its products."
                LlmPreset.GROQ -> "Get your own key from the Groq console, and check its limits page."
                LlmPreset.LOCAL -> "Run a server such as Ollama on this phone. Nothing leaves the device."
                LlmPreset.CUSTOM -> "Any OpenAI-compatible HTTPS endpoint."
            },
        )
        OutlinedTextField(url, {
            url = it
            settings.llmBaseUrl = it.trim()
        }, label = { Text("Address") })
        OutlinedTextField(model, {
            model = it
            settings.llmModel = it.trim()
        }, label = { Text("Model") })
        OutlinedTextField(
            key,
            {
                key = it
                settings.llmApiKey = it.trim()
            },
            label = { Text("API key") },
            visualTransformation = PasswordVisualTransformation(),
        )
    }
}
