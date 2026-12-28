package app.flowtype.insert

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.InputMethod
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.EditorInfo
import androidx.annotation.RequiresApi
import app.flowtype.core.Insertion
import app.flowtype.util.copyText
import app.flowtype.util.isPasswordField

/**
 * Types finished dictations into the focused field. That is its only job: it subscribes to no
 * accessibility events and reads the field only at the moment of typing.
 *
 * The input connection (Android 13+) is tried first because it types at the cursor in the way
 * a keyboard does, without replacing the field's text or touching the clipboard.
 */
class FlowAccessibilityService : AccessibilityService() {

    /** Android 13 and later only; older versions never call this. */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    override fun onCreateInputMethod(): InputMethod = TypingWatcher(this, ::setTyping)

    override fun onServiceConnected() {
        instance = this
        onTypingChanged?.invoke()
    }

    override fun onDestroy() {
        instance = null
        setTyping(false)
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    /** Whether this phone tells the service when a text field opens and closes. */
    val knowsWhenTyping get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    override fun onInterrupt() = Unit

    /** Only while a field is open: the details of the last one linger otherwise. */
    private fun openField(): EditorInfo? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        return inputMethod?.takeIf { it.currentInputStarted }?.currentInputEditorInfo
    }

    /** The app that owns the focused field, used to choose the tone. */
    fun targetPackage(): String? = openField()?.packageName
        ?: focusedNode()?.packageName?.toString()
        ?: rootInActiveWindow?.packageName?.toString()

    fun isPasswordFocused(): Boolean = isPasswordField(openField()) || focusedNode()?.isPassword == true

    /**
     * On Android 13 and later: the input connection (as a keyboard would), then setting the
     * field's text, then pasting. Older Android has no input connection here, so it pastes
     * first, which keeps the field's formatting, and sets the text only if that is refused.
     * The caller copies to the clipboard when the answer is not [InsertResult.TYPED].
     */
    fun insert(text: String): InsertResult {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return viaInputConnection(text)?.also { log("input connection", it) }
                ?: viaSetText(text)?.also { log("set text", it) }
                ?: viaPaste(text)?.also { log("paste", it) }
                ?: InsertResult.FAILED
        }
        return viaPaste(text)?.also { log("paste", it) }
            ?: viaSetText(text)?.also { log("set text", it) }
            ?: InsertResult.FAILED.also {
                Log.i("FlowType", "no field: windows=${windows.size} root=${rootInActiveWindow != null}")
            }
    }

    /** Says which method typed, never what was typed. */
    private fun log(method: String, result: InsertResult) {
        Log.i("FlowType", "insert via $method: $result")
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun viaInputConnection(text: String): InsertResult? {
        val method = inputMethod ?: return null
        if (!method.currentInputStarted) return null
        val connection = method.currentInputConnection ?: return null

        val surrounding = connection.getSurroundingText(1, 0, 0)
        val before = surrounding?.let { it.text.subSequence(0, it.selectionStart.coerceIn(0, it.text.length)) }
        val typed = Insertion.spaced(before, text)
        connection.commitText(typed, 1, null)

        // commitText reports nothing, so read back what is now before the cursor.
        val after = connection.getSurroundingText(typed.length, 0, 0) ?: return InsertResult.UNVERIFIED
        val behind = after.text.subSequence(0, after.selectionStart.coerceIn(0, after.text.length))
        // Never try another method after committing: that could type the text twice.
        return if (behind.toString().endsWith(typed.takeLast(CHECK_LENGTH))) InsertResult.TYPED
        else InsertResult.UNVERIFIED
    }

    /**
     * The focused field, read afresh: with no events subscribed, the system's cached copy of a
     * field can be out of date. Some versions (seen on an Android 12L emulator) do not answer
     * the direct question, so the window is searched as well.
     */
    private fun focusedNode(): AccessibilityNodeInfo? =
        (findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: searchForFocus(rootInActiveWindow))?.apply { refresh() }

    private fun searchForFocus(root: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        val queue = ArrayDeque(listOfNotNull(root))
        var seen = 0
        while (queue.isNotEmpty() && seen++ < MAX_NODES) {
            val node = queue.removeFirst()
            if (node.isFocused && node.isEditable) return node
            for (i in 0 until node.childCount) node.getChild(i)?.let(queue::add)
        }
        return null
    }

    /** The field's own text. A placeholder hint is not text. */
    private fun AccessibilityNodeInfo.content(): String = if (isShowingHintText) "" else text?.toString().orEmpty()

    private fun viaSetText(text: String): InsertResult? {
        val node = focusedNode()?.takeIf { it.isEditable && !it.isPassword } ?: return null
        val current = node.content()
        val result = Insertion.splice(current, node.textSelectionStart, node.textSelectionEnd, text)
        val set = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, result.text)
        }
        if (!node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, set)) return null
        val cursor = Bundle().apply {
            putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, result.cursor)
            putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, result.cursor)
        }
        node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, cursor)
        return InsertResult.TYPED
    }

    private fun viaPaste(text: String): InsertResult? {
        val node = focusedNode()?.takeIf { it.isEditable } ?: return null
        val cursor = node.textSelectionStart.coerceIn(-1, node.content().length)
        val before = node.content().let { if (cursor < 0) it else it.substring(0, cursor) }
        copyText(Insertion.spaced(before, text))
        return if (node.performAction(AccessibilityNodeInfo.ACTION_PASTE)) InsertResult.TYPED else null
    }

    companion object {
        private const val CHECK_LENGTH = 24
        private const val MAX_NODES = 2000

        @Volatile
        var instance: FlowAccessibilityService? = null
            private set

        /** True while some app has a text field open. */
        var typing = false
            private set
        var onTypingChanged: (() -> Unit)? = null

        private fun setTyping(value: Boolean) {
            typing = value
            onTypingChanged?.invoke()
        }
    }
}

enum class InsertResult {
    TYPED,

    /** Sent to the field, but it could not be confirmed. */
    UNVERIFIED,
    FAILED,
}
