package app.flowtype.insert

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.InputMethod
import android.view.inputmethod.EditorInfo
import androidx.annotation.RequiresApi

/**
 * Notes when a text field opens and closes. In its own file so that Android versions without
 * [InputMethod] never load it.
 */
@RequiresApi(33)
internal class TypingWatcher(service: AccessibilityService, private val onTyping: (Boolean) -> Unit) :
    InputMethod(service) {

    override fun onStartInput(attribute: EditorInfo, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        onTyping(true)
    }

    override fun onFinishInput() {
        super.onFinishInput()
        onTyping(false)
    }
}
