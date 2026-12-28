package app.flowtype.stt

import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import java.io.File
import java.util.concurrent.Executors

/**
 * Fully offline recognition with a Vosk model that the user chose to download.
 *
 * Vosk was picked over Whisper.cpp for the first version because it ships a ready Android
 * library with live partial results and ~40 MB models. Whisper.cpp would need a native build
 * in this repo and transcribes in chunks. Whisper is usually more accurate and punctuates.
 */
class VoskEngine(private val modelDir: File) : SpeechEngine {

    private val main = Handler(Looper.getMainLooper())
    private var listener: SpeechEngine.Listener? = null
    private var service: SpeechService? = null
    private var recognizer: Recognizer? = null
    private var partial = ""

    override fun start(listener: SpeechEngine.Listener) {
        this.listener = listener
        // Loading a model takes a second or two, so it happens off the main thread.
        loader.execute {
            val model = runCatching { load(modelDir) }
            main.post {
                if (this.listener == null) return@post
                model.mapCatching { begin(it) }
                    .onFailure { finish("The offline model could not start: ${it.message}") }
            }
        }
    }

    private fun begin(model: Model) {
        val rec = Recognizer(model, SAMPLE_RATE)
        recognizer = rec
        service = SpeechService(rec, SAMPLE_RATE).also { it.startListening(callbacks) }
    }

    override fun stop() {
        val active = service
        if (active == null) {
            finish(null)
            return
        }
        // Joins the recording thread, which then posts the last words to onFinalResult.
        // Reading the recognizer here as well would get nothing: the thread already took them.
        if (!active.stop()) finish(null)
    }

    override fun cancel() {
        listener = null
        release()
    }

    private fun finish(error: String?) {
        val target = listener ?: return
        listener = null
        if (partial.isNotBlank()) target.onSegment(partial)
        partial = ""
        release()
        target.onFinished(error)
    }

    private fun release() {
        service?.let {
            it.stop()
            it.shutdown()
        }
        service = null
        recognizer?.close()
        recognizer = null
    }

    private fun emit(json: String) {
        val text = field(json, "text")
        if (text.isNotBlank()) {
            partial = ""
            listener?.onSegment(text)
        }
    }

    private fun field(json: String, name: String) = JSONObject(json).optString(name)

    private val callbacks = object : RecognitionListener {
        override fun onPartialResult(hypothesis: String) {
            val text = field(hypothesis, "partial")
            if (text.isNotBlank()) {
                partial = text
                listener?.onPartial(text)
            }
        }

        override fun onResult(hypothesis: String) = emit(hypothesis)

        override fun onFinalResult(hypothesis: String) {
            emit(hypothesis)
            finish(null)
        }

        override fun onError(exception: Exception) = finish("Offline recognition failed: ${exception.message}")

        override fun onTimeout() = finish(null)
    }

    private companion object {
        const val SAMPLE_RATE = 16000f
        val loader = Executors.newSingleThreadExecutor()
        var cached: Pair<String, Model>? = null

        /** Keeps one model in memory between dictations. Only called on [loader]. */
        fun load(dir: File): Model {
            cached?.let { (path, model) -> if (path == dir.path) return model }
            cached?.second?.close()
            cached = null
            return Model(dir.path).also { cached = dir.path to it }
        }
    }
}
