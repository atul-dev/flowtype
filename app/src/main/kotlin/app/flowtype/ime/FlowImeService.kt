package app.flowtype.ime

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import app.flowtype.DictationController
import app.flowtype.DictationState
import app.flowtype.TextSink
import app.flowtype.core.Insertion
import app.flowtype.insert.InsertResult
import app.flowtype.ui.MainActivity
import app.flowtype.util.isPasswordField

/**
 * A small voice keyboard. It needs no accessibility or overlay permission, so it also works
 * where those are blocked.
 */
class FlowImeService : InputMethodService() {

    private var controller: DictationController? = null
    private var status: TextView? = null
    private var mic: Button? = null

    private val sink = object : TextSink {
        override fun targetPackage() = currentInputEditorInfo?.packageName
        override fun isPasswordField() = isPasswordField(currentInputEditorInfo)

        override fun insert(text: String): InsertResult {
            val connection = currentInputConnection ?: return InsertResult.FAILED
            if (!currentInputStarted) return InsertResult.FAILED
            val spaced = Insertion.spaced(connection.getTextBeforeCursor(1, 0), text)
            return if (connection.commitText(spaced, 1)) InsertResult.TYPED else InsertResult.FAILED
        }
    }

    override fun onCreate() {
        super.onCreate()
        controller = DictationController(this, sink, ::showState) { status?.text = it.takeLast(120) }
    }

    override fun onDestroy() {
        controller?.cancel()
        super.onDestroy()
    }

    override fun onCreateInputView(): View {
        val night = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES
        val pad = (8 * resources.displayMetrics.density).toInt()
        status = TextView(this).apply {
            text = IDLE_TEXT
            gravity = Gravity.CENTER
            maxLines = 2
            setTextColor(if (night) Color.WHITE else Color.BLACK)
            setPadding(pad, pad, pad, pad)
        }
        mic = key("Speak") { onMic() }
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(if (night) Color.rgb(30, 30, 36) else Color.rgb(236, 236, 242))
            setPadding(pad, pad, pad, pad * 3)
            addView(status)
            addView(row(key("Keyboard") { switchKeyboard() } to 1f, mic!! to 2f, key("⌫") { backspace() } to 1f))
            addView(
                row(
                    key(",") { type(",") } to 1f,
                    key("Space") { type(" ") } to 3f,
                    key(".") { type(".") } to 1f,
                    key("Enter") { enter() } to 1.5f,
                ),
            )
        }
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        mic?.isEnabled = !isPasswordField(info)
        status?.text = if (isPasswordField(info)) "No dictation in password fields" else IDLE_TEXT
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        // Closing the keyboard ends the dictation. The words are kept.
        if (controller?.state == DictationState.LISTENING) controller?.toggle()
        super.onFinishInputView(finishingInput)
    }

    private fun onMic() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        controller?.toggle()
    }

    private fun showState(state: DictationState) {
        mic?.text = when (state) {
            DictationState.IDLE -> "Speak"
            DictationState.LISTENING -> "Stop"
            DictationState.PROCESSING -> "…"
        }
        status?.text = when (state) {
            DictationState.IDLE -> IDLE_TEXT
            DictationState.LISTENING -> "Listening…"
            DictationState.PROCESSING -> "Cleaning up…"
        }
    }

    private fun key(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        setOnClickListener { action() }
    }

    private fun row(vararg keys: Pair<View, Float>) = LinearLayout(this).apply {
        for ((view, weight) in keys) addView(view, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, weight))
    }

    private fun type(text: String) {
        currentInputConnection?.commitText(text, 1)
    }

    private fun backspace() = sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)

    private fun enter() {
        if (!sendDefaultEditorAction(true)) sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
    }

    private fun switchKeyboard() {
        // Going straight back to the last keyboard arrived with Android 9.
        val switched = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && switchToPreviousInputMethod()
        if (!switched) getSystemService(InputMethodManager::class.java).showInputMethodPicker()
    }

    private companion object {
        const val IDLE_TEXT = "Tap Speak and talk"
    }
}
