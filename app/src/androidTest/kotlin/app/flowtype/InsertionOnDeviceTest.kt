package app.flowtype

import android.app.UiAutomation
import android.os.ParcelFileDescriptor
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.flowtype.insert.FlowAccessibilityService
import app.flowtype.insert.InsertResult
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Types into a text field of another app through the real accessibility service. */
@RunWith(AndroidJUnit4::class)
class InsertionOnDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    // Without this flag, the test harness switches every accessibility service off.
    private val automation =
        instrumentation.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
    private val app = instrumentation.targetContext.packageName
    private val testApp = instrumentation.context.packageName

    @Before fun switchOnTheService() {
        shell("settings put secure enabled_accessibility_services $app/app.flowtype.insert.FlowAccessibilityService")
        shell("settings put secure accessibility_enabled 1")
        waitFor("the accessibility service") { FlowAccessibilityService.instance != null }
    }

    @After fun switchItOff() {
        shell("settings delete secure enabled_accessibility_services")
        shell("am force-stop $testApp")
    }

    @Test fun typesIntoAnotherAppsField() {
        open("FieldActivity")

        assertEquals(InsertResult.TYPED, insert("Hello from FlowType."))
        waitFor("the first sentence") { fieldText() == "Hello from FlowType." }

        assertEquals(InsertResult.TYPED, insert("Second one."))
        waitFor("the second sentence") { fieldText() == "Hello from FlowType. Second one." }
    }

    @Test fun recognisesAPasswordField() {
        open("PasswordActivity")
        var password = false
        instrumentation.runOnMainSync { password = FlowAccessibilityService.instance!!.isPasswordFocused() }
        assertTrue(password)
    }

    private fun open(activity: String) {
        shell("am start -W -n $testApp/app.flowtype.testfield.$activity")
        waitFor("a focused field") { focused() != null }
        Thread.sleep(1_500) // For the input connection to open.
    }

    private fun insert(text: String): InsertResult {
        var result = InsertResult.FAILED
        instrumentation.runOnMainSync { result = FlowAccessibilityService.instance!!.insert(text) }
        return result
    }

    private fun focused(): AccessibilityNodeInfo? =
        automation.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.apply { refresh() }

    private fun fieldText() = focused()?.text?.toString()

    private fun waitFor(what: String, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 20_000
        while (!condition()) {
            assertTrue("Timed out waiting for $what. Field: ${fieldText()}", System.currentTimeMillis() < deadline)
            Thread.sleep(250)
        }
    }

    private fun shell(command: String) {
        // Reading to the end waits for the command to finish.
        ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(command)).use { it.readBytes() }
    }
}
