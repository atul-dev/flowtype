package app.flowtype.stt

/** A speech-to-text engine. All callbacks arrive on the main thread. */
interface SpeechEngine {
    interface Listener {
        /** Words heard in the current phrase. They may still change. */
        fun onPartial(text: String)

        /** A finished phrase. */
        fun onSegment(text: String)

        /** Listening is over. [error] explains an early end, or is null after [stop]. */
        fun onFinished(error: String?)
    }

    fun start(listener: Listener)

    /** Stops the microphone and delivers what is left, then [Listener.onFinished]. */
    fun stop()

    /** Stops without delivering anything more. */
    fun cancel()
}
