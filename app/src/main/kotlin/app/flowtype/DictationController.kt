package app.flowtype

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import app.flowtype.core.Pipeline
import app.flowtype.core.RefinePrompt
import app.flowtype.core.Tone
import app.flowtype.core.ToneResolver
import app.flowtype.data.Engine
import app.flowtype.insert.InsertResult
import app.flowtype.llm.LlmClient
import app.flowtype.stt.AndroidSpeechEngine
import app.flowtype.stt.ModelManager
import app.flowtype.stt.SpeechEngine
import app.flowtype.stt.VoskEngine
import app.flowtype.util.copyText
import app.flowtype.util.toast
import java.util.concurrent.Executors

/** Where a finished dictation goes: the bubble and the keyboard each provide one. */
interface TextSink {
    fun targetPackage(): String?
    fun isPasswordField(): Boolean
    fun insert(text: String): InsertResult
}

enum class DictationState { IDLE, LISTENING, PROCESSING }

/** Runs one dictation: listen, clean, optionally refine, save, type. Main thread only. */
class DictationController(
    private val context: Context,
    private val sink: TextSink,
    private val onState: (DictationState) -> Unit,
    private val onPartial: (String) -> Unit,
) {
    private val app = context.applicationContext as FlowApp
    private val main = Handler(Looper.getMainLooper())
    private var engine: SpeechEngine? = null
    private val segments = mutableListOf<String>()

    /** Everything heard so far, including the phrase still being spoken. */
    private var heard = ""

    var state = DictationState.IDLE
        private set(value) {
            field = value
            onState(value)
        }

    fun toggle() {
        when (state) {
            DictationState.IDLE -> start()
            DictationState.LISTENING -> engine?.stop()
            DictationState.PROCESSING -> Unit
        }
    }

    /** Ends listening and throws nothing away: what was heard goes to history only. */
    fun cancel() {
        if (state != DictationState.LISTENING) return
        engine?.cancel()
        engine = null
        keepDraft()
        release()
    }

    private fun start() {
        if (busy) return context.toast("FlowType is already listening.")
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return context.toast("Open FlowType and allow the microphone first.")
        }
        if (sink.isPasswordField()) return context.toast("FlowType does not dictate into password fields.")
        val next = createEngine() ?: return
        busy = true
        segments.clear()
        engine = next
        state = DictationState.LISTENING
        next.start(listener)
    }

    private fun createEngine(): SpeechEngine? {
        val settings = app.settings
        return when (settings.engine) {
            Engine.SYSTEM -> AndroidSpeechEngine(
                context = context,
                language = settings.language,
                extraLanguages = settings.extraLanguages.split(',').map { it.trim() }.filter { it.isNotEmpty() },
                allowOnline = settings.allowOnlineRecognition,
                biasWords = settings.vocabulary.map { it.written },
            )
            Engine.VOSK -> {
                val models = ModelManager(context)
                if (!models.isInstalled(settings.voskModel)) {
                    context.toast("Download an offline model in FlowType Settings first.")
                    null
                } else {
                    VoskEngine(models.dir(settings.voskModel))
                }
            }
        }
    }

    private val listener = object : SpeechEngine.Listener {
        override fun onPartial(text: String) = remember((segments + text).joinToString(" "))

        override fun onSegment(text: String) {
            segments.add(text.trim())
            remember(segments.joinToString(" "))
        }

        override fun onFinished(error: String?) {
            engine = null
            error?.let { context.toast(it) }
            val raw = segments.joinToString(" ").trim()
            if (raw.isEmpty()) release() else process(raw)
        }
    }

    private fun remember(text: String) {
        heard = text
        app.settings.draft = text
        onPartial.invoke(text)
    }

    private fun process(raw: String) {
        state = DictationState.PROCESSING
        val settings = app.settings
        val password = sink.isPasswordField()
        val target = sink.targetPackage()
        val tone = ToneResolver(settings.toneOverrides, settings.defaultTone).resolve(target)
        val pipeline = Pipeline(settings.cleanerOptions(), settings.vocabulary, settings.snippets)
        // A bug in cleanup must never cost the user their words.
        val cleaned = runCatching { pipeline.clean(raw, tone) }.getOrDefault(raw)

        // Saved before anything else can fail.
        val historyId = if (settings.saveHistory && !password) {
            app.history.add(raw, pipeline.expand(cleaned), target)
        } else {
            null
        }

        fun deliver(body: String) {
            val text = pipeline.expand(body)
            historyId?.let { app.history.update(it, text) }
            if (text.isNotEmpty()) type(text)
            release()
        }

        if (!settings.llmEnabled || tone == Tone.RAW || password || cleaned.isEmpty()) {
            deliver(cleaned)
            return
        }
        val client = LlmClient(settings.llmBaseUrl, settings.llmApiKey, settings.llmModel)
        val prompt = RefinePrompt.system(tone, settings.language)
        worker.execute {
            val refined = RefinePrompt.accept(cleaned, client.complete(prompt, cleaned))
            main.post {
                if (refined == null) context.toast("AI cleanup did not answer. Used the built-in cleanup.")
                deliver(refined ?: cleaned)
            }
        }
    }

    private fun type(text: String) {
        val result = runCatching {
            if (sink.isPasswordField()) InsertResult.FAILED else sink.insert(text)
        }.getOrDefault(InsertResult.FAILED)
        if (result == InsertResult.TYPED) return
        context.copyText(text)
        context.toast(
            if (result == InsertResult.UNVERIFIED) "Also copied. Paste it if it did not appear."
            else "Could not type here. Copied, so paste it where you need it.",
        )
    }

    private fun keepDraft() {
        val raw = heard.trim()
        if (raw.isNotEmpty() && app.settings.saveHistory) app.history.add(raw, raw, sink.targetPackage())
    }

    private fun release() {
        app.settings.draft = ""
        segments.clear()
        heard = ""
        busy = false
        state = DictationState.IDLE
    }

    private companion object {
        /** The bubble and the keyboard share one microphone. */
        var busy = false
        val worker = Executors.newSingleThreadExecutor()
    }
}
