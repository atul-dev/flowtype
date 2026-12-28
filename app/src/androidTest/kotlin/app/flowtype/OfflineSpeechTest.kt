package app.flowtype

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.flowtype.core.Pipeline
import app.flowtype.core.Tone
import app.flowtype.stt.ModelManager
import app.flowtype.stt.SpeechEngine
import app.flowtype.stt.VoskEngine
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.vosk.Model
import org.vosk.Recognizer
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * The offline engine end to end, without a microphone: download the model the way the app
 * does, then recognize a recording that the cloud build synthesizes.
 */
@RunWith(AndroidJUnit4::class)
class OfflineSpeechTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test fun downloadsAModelAndRecognizesSpeech() {
        val assets = instrumentation.context.assets
        assumeTrue("No sample recording in this build", "sample.wav" in assets.list("").orEmpty())
        val models = ModelManager(instrumentation.targetContext)
        val info = ModelManager.MODELS.first()
        models.download(info) {}

        val wav = assets.open("sample.wav").use { it.readBytes() }
        val rate = ByteBuffer.wrap(wav, 24, 4).order(ByteOrder.LITTLE_ENDIAN).int
        val heard = StringBuilder()
        Model(models.dir(info.id).path).use { model ->
            Recognizer(model, rate.toFloat()).use { recognizer ->
                var from = WAV_HEADER
                while (from < wav.size) {
                    val chunk = wav.copyOfRange(from, minOf(from + 4096, wav.size))
                    if (recognizer.acceptWaveForm(chunk, chunk.size)) heard.append(text(recognizer.result)).append(' ')
                    from += chunk.size
                }
                heard.append(text(recognizer.finalResult))
            }
        }
        val cleaned = Pipeline().clean(heard.toString().trim(), Tone.NEUTRAL)
        Log.i("FlowType", "test recording heard as: $cleaned")
        assertTrue("Heard: $cleaned", listOf("hello", "test", "microphone").any { it in cleaned.lowercase() })

        startAndStop(info.id)
    }

    /** Stopping the live engine must always report back, or the bubble would stay busy. */
    private fun startAndStop(modelId: String) {
        val finished = CountDownLatch(1)
        val engine = VoskEngine(ModelManager(instrumentation.targetContext).dir(modelId))
        instrumentation.runOnMainSync {
            engine.start(object : SpeechEngine.Listener {
                override fun onPartial(text: String) = Unit
                override fun onSegment(text: String) = Unit
                override fun onFinished(error: String?) {
                    Log.i("FlowType", "live engine finished: ${error ?: "ok"}")
                    finished.countDown()
                }
            })
        }
        Thread.sleep(5_000)
        instrumentation.runOnMainSync { engine.stop() }
        assertTrue("The engine never finished", finished.await(10, TimeUnit.SECONDS))
    }

    private fun text(json: String) = JSONObject(json).optString("text")

    private companion object {
        const val WAV_HEADER = 44
    }
}
