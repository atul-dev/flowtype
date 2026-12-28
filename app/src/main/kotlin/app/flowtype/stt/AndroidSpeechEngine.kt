package app.flowtype.stt

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * Android's [SpeechRecognizer]. It ends a session at each pause, so a new one is started until
 * the user taps stop.
 *
 * Unless the user opted in to online recognition, only the on-device recognizer is created:
 * the default recognizer may send audio to a server. Android 12 and later have an on-device
 * one on some phones; older versions have none, so there the offline model is the private way.
 */
class AndroidSpeechEngine(
    private val context: Context,
    private val language: String,
    private val extraLanguages: List<String>,
    private val allowOnline: Boolean,
    private val biasWords: List<String>,
) : SpeechEngine {

    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var listener: SpeechEngine.Listener? = null
    private var stopping = false
    private var partial = ""
    private var emptyRounds = 0
    private var busyRetries = 0
    private var usingOnDevice = false
    private var triedOnline = false
    private val giveUp = Runnable { finish(null) }

    override fun start(listener: SpeechEngine.Listener) {
        this.listener = listener
        stopping = false
        emptyRounds = 0
        busyRetries = 0
        triedOnline = false
        recognizer = create() ?: run {
            finish(
                if (allowOnline) "This phone has no speech recognizer."
                else "This phone has no on-device recognizer. In FlowType, get the offline model or allow online recognition.",
            )
            return
        }
        recognizer?.setRecognitionListener(callbacks)
        listen()
    }

    private fun create(): SpeechRecognizer? {
        if (!triedOnline && hasOnDevice(context)) {
            usingOnDevice = true
            return onDevice()
        }
        usingOnDevice = false
        return if (allowOnline && SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else {
            null
        }
    }

    @SuppressLint("NewApi") // Only called after hasOnDevice, which checks the version.
    private fun onDevice() = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)

    /** If the on-device recognizer fails and the user allows it, try the online one once. */
    private fun fallBackOnline(): Boolean {
        if (!usingOnDevice || !allowOnline || stopping || triedOnline) return false
        triedOnline = true
        recognizer?.destroy()
        recognizer = create() ?: return false
        recognizer?.setRecognitionListener(callbacks)
        listen()
        return true
    }

    private fun intent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, !allowOnline)
        putExtra(RecognizerIntent.EXTRA_ENABLE_FORMATTING, RecognizerIntent.FORMATTING_OPTIMIZE_QUALITY)
        if (biasWords.isNotEmpty()) {
            putStringArrayListExtra(RecognizerIntent.EXTRA_BIASING_STRINGS, ArrayList(biasWords))
        }
        // Mixed-language dictation.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && extraLanguages.isNotEmpty()) {
            val all = ArrayList(listOf(language) + extraLanguages)
            putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_DETECTION, true)
            putStringArrayListExtra(RecognizerIntent.EXTRA_LANGUAGE_DETECTION_ALLOWED_LANGUAGES, all)
            putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_SWITCH, RecognizerIntent.LANGUAGE_SWITCH_BALANCED)
            putStringArrayListExtra(RecognizerIntent.EXTRA_LANGUAGE_SWITCH_ALLOWED_LANGUAGES, all)
        }
    }

    private fun listen() {
        partial = ""
        recognizer?.startListening(intent())
    }

    override fun stop() {
        if (recognizer == null) return
        stopping = true
        recognizer?.stopListening()
        // Some recognizers never answer after stopListening.
        handler.postDelayed(giveUp, STOP_TIMEOUT_MS)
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
        handler.removeCallbacks(giveUp)
        recognizer?.destroy()
        recognizer = null
    }

    private fun endOfPhrase() {
        if (stopping) finish(null) else listen()
    }

    private val callbacks = object : RecognitionListener {
        override fun onResults(results: Bundle) {
            if (listener == null) return
            val text = best(results).ifBlank { partial }
            partial = ""
            busyRetries = 0
            if (text.isNotBlank()) {
                emptyRounds = 0
                listener?.onSegment(text)
            }
            endOfPhrase()
        }

        override fun onPartialResults(results: Bundle) {
            val text = best(results)
            if (text.isNotBlank()) {
                partial = text
                listener?.onPartial(text)
            }
        }

        override fun onError(error: Int) {
            if (listener == null) return
            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    if (partial.isNotBlank()) listener?.onSegment(partial)
                    partial = ""
                    // Stop by itself after a long silence.
                    if (++emptyRounds >= MAX_EMPTY_ROUNDS) finish(null) else endOfPhrase()
                }
                // Some recognizers are not ready the instant the last session ends.
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                    if (!stopping && ++busyRetries <= MAX_BUSY_RETRIES) {
                        handler.postDelayed({ if (listener != null && !stopping) listen() }, BUSY_DELAY_MS)
                    } else {
                        finish(if (stopping) null else "The speech recognizer is busy.")
                    }
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> finish("Microphone permission is missing.")
                else -> if (!fallBackOnline()) finish(if (stopping) null else explain(error))
            }
        }

        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    // These error numbers only arrive on the versions that have them.
    @SuppressLint("InlinedApi")
    private fun explain(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                recognizer?.triggerModelDownload(intent())
                "Downloading the offline language. Try again in a minute."
            } else {
                "The offline language is not installed. Use FlowType's offline model in Settings."
            }
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ->
            "The recognizer does not support $language. Change it in Settings."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            "Speech recognition needs a network connection right now."
        else -> "Speech recognition stopped (error $error). The offline model in Settings avoids this."
    }

    private fun best(bundle: Bundle) =
        bundle.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()

    companion object {
        fun hasOnDevice(context: Context): Boolean =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)

        const val STOP_TIMEOUT_MS = 4_000L
        const val MAX_EMPTY_ROUNDS = 3
        const val MAX_BUSY_RETRIES = 3
        const val BUSY_DELAY_MS = 300L
    }
}
