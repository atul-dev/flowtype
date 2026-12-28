package app.flowtype.insert

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.InputMethod
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.EditorInfo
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

    override fun onCreateInputMethod(): InputMethod = object : InputMethod(this) {
        override fun onStartInput(attribute: EditorInfo, restarting: Boolean) {
            super.onStartInput(attribute, restarting)
            setTyping(true)
        }

        override fun onFinishInput() {
            super.onFinishInput()
            setTyping(false)
        }
    }

    override fun onServiceConnected() {
        instance = this
    }

    override fun onDestroy() {
        instance = null
        setTyping(false)
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    /** Only while a field is open: the details of the last one linger otherwise. */
    private fun openField(): EditorInfo? =
        inputMethod?.takeIf { it.currentInputStarted }?.currentInputEditorInfo

    /** The app that owns the focused field, used to choose the tone. */
    fun targetPackage(): String? = openField()?.packageName ?: rootInActiveWindow?.packageName?.toString()

    fun isPasswordFocused(): Boolean = isPasswordField(openField()) || focusedNode()?.isPassword == true

    /**
     * Tries, in order: the input connection (as a keyboard would), setting the field's text,
     * and pasting. The caller copies to the clipboard when the answer is not [InsertResult.TYPED].
     */
    fun insert(text: String): InsertResult =
        viaInputConnection(text) ?: viaSetText(text) ?: viaPaste(text) ?: InsertResult.FAILED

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

    private fun focusedNode(): AccessibilityNodeInfo? = findFocus(AccessibilityNodeInfo.FOCUS_INPUT)

    private fun viaSetText(text: String): InsertResult? {
        val node = focusedNode()?.takeIf { it.isEditable && !it.isPassword } ?: return null
        val current = if (node.isShowingHintText) "" else node.text?.toString().orEmpty()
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
        val node = focusedNode() ?: return null
        copyText(text)
        return if (node.performAction(AccessibilityNodeInfo.ACTION_PASTE)) InsertResult.TYPED else null
    }

    companion object {
        private const val CHECK_LENGTH = 24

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
