package app.flowtype.data

import android.content.Context
import android.content.SharedPreferences
import app.flowtype.core.CleanerOptions
import app.flowtype.core.Snippet
import app.flowtype.core.Tone
import app.flowtype.core.VocabularyEntry
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

enum class Engine(val label: String) {
    SYSTEM("Android speech recognition"),
    VOSK("Offline model (Vosk)"),
}

enum class LlmPreset(val label: String, val baseUrl: String, val model: String) {
    GEMINI("Gemini free tier", "https://generativelanguage.googleapis.com/v1beta/openai", "gemini-3.1-flash-lite"),
    GROQ("Groq free tier", "https://api.groq.com/openai/v1", "llama-3.1-8b-instant"),
    LOCAL("Model on this phone", "http://127.0.0.1:11434/v1", "qwen2.5:1.5b"),
    CUSTOM("Custom", "", ""),
}

/** All settings. Everything that could send data off the phone starts switched off. */
class SettingsStore(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var engine: Engine
        get() = enumOr(prefs.getString("engine", null), Engine.SYSTEM)
        set(value) = put("engine", value.name)

    /** Opt-in. When false only the on-device recognizer is used and audio stays on the phone. */
    var allowOnlineRecognition: Boolean
        get() = prefs.getBoolean("allowOnline", false)
        set(value) = put("allowOnline", value)

    var language: String
        get() = prefs.getString("language", null) ?: Locale.getDefault().toLanguageTag()
        set(value) = put("language", value)

    /** Other languages to switch between, comma separated. Android 14 and later. */
    var extraLanguages: String
        get() = prefs.getString("extraLanguages", "").orEmpty()
        set(value) = put("extraLanguages", value)

    var voskModel: String
        get() = prefs.getString("voskModel", "").orEmpty()
        set(value) = put("voskModel", value)

    var removeFillers: Boolean
        get() = prefs.getBoolean("fillers", true)
        set(value) = put("fillers", value)

    var selfCorrections: Boolean
        get() = prefs.getBoolean("corrections", true)
        set(value) = put("corrections", value)

    var spokenPunctuation: Boolean
        get() = prefs.getBoolean("punctuation", true)
        set(value) = put("punctuation", value)

    var defaultTone: Tone
        get() = enumOr(prefs.getString("defaultTone", null), Tone.NEUTRAL)
        set(value) = put("defaultTone", value.name)

    var saveHistory: Boolean
        get() = prefs.getBoolean("saveHistory", true)
        set(value) = put("saveHistory", value)

    var bubbleOnlyWhileTyping: Boolean
        get() = prefs.getBoolean("bubbleOnlyTyping", false)
        set(value) = put("bubbleOnlyTyping", value)

    var bubbleX: Int
        get() = prefs.getInt("bubbleX", 0)
        set(value) = put("bubbleX", value)

    var bubbleY: Int
        get() = prefs.getInt("bubbleY", 600)
        set(value) = put("bubbleY", value)

    var llmEnabled: Boolean
        get() = prefs.getBoolean("llmEnabled", false)
        set(value) = put("llmEnabled", value)

    var llmPreset: LlmPreset
        get() = enumOr(prefs.getString("llmPreset", null), LlmPreset.GEMINI)
        set(value) = put("llmPreset", value.name)

    var llmBaseUrl: String
        get() = prefs.getString("llmBaseUrl", null) ?: llmPreset.baseUrl
        set(value) = put("llmBaseUrl", value)

    var llmModel: String
        get() = prefs.getString("llmModel", null) ?: llmPreset.model
        set(value) = put("llmModel", value)

    var llmApiKey: String
        get() = Secrets.decrypt(prefs.getString("llmKey", "").orEmpty())
        set(value) = put("llmKey", Secrets.encrypt(value))

    /** Words heard so far in the current dictation, kept in case the app is killed. */
    var draft: String
        get() = prefs.getString("draft", "").orEmpty()
        set(value) = put("draft", value)

    var vocabulary: List<VocabularyEntry>
        get() = readPairs("vocabulary").map { VocabularyEntry(it.first, it.second) }
        set(value) = writePairs("vocabulary", value.map { it.spoken to it.written })

    var snippets: List<Snippet>
        get() = readPairs("snippets").map { Snippet(it.first, it.second) }
        set(value) = writePairs("snippets", value.map { it.trigger to it.expansion })

    var toneOverrides: Map<String, Tone>
        get() {
            val json = JSONObject(prefs.getString("tones", "{}").orEmpty())
            return json.keys().asSequence().associateWith { enumOr(json.getString(it), Tone.NEUTRAL) }
        }
        set(value) = put("tones", JSONObject(value.mapValues { it.value.name }).toString())

    fun cleanerOptions() = CleanerOptions(removeFillers, selfCorrections, spokenPunctuation, language)

    private fun readPairs(key: String): List<Pair<String, String>> {
        val array = JSONArray(prefs.getString(key, "[]"))
        return (0 until array.length()).map {
            val item = array.getJSONArray(it)
            item.getString(0) to item.getString(1)
        }
    }

    private fun writePairs(key: String, pairs: List<Pair<String, String>>) =
        put(key, JSONArray(pairs.map { JSONArray(listOf(it.first, it.second)) }).toString())

    private inline fun <reified T : Enum<T>> enumOr(name: String?, fallback: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: fallback

    private fun put(key: String, value: String) = prefs.edit().putString(key, value).apply()
    private fun put(key: String, value: Boolean) = prefs.edit().putBoolean(key, value).apply()
    private fun put(key: String, value: Int) = prefs.edit().putInt(key, value).apply()
}
