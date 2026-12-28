package app.flowtype

import android.app.UiAutomation
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.flowtype.insert.FlowAccessibilityService
import app.flowtype.insert.InsertResult
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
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

    /** How many "ready" lines were in the log before the current screen was opened. */
    private var earlier = 0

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
        waitFor("the password field to be recognised") {
            var password = false
            instrumentation.runOnMainSync { password = FlowAccessibilityService.instance!!.isPasswordFocused() }
            password
        }
    }

    private fun open(activity: String) {
        shell("input keyevent KEYCODE_WAKEUP")
        shell("wm dismiss-keyguard")
        earlier = fieldLog().count { it == "ready" }
        val started = shell("am start -W -n $testApp/app.flowtype.testfield.$activity")
        waitFor("the field to have focus. $started") { fieldLog().count { it == "ready" } > earlier }
        Thread.sleep(2_000) // For the input connection to open.
    }

    private fun insert(text: String): InsertResult {
        var result = InsertResult.FAILED
        instrumentation.runOnMainSync { result = FlowAccessibilityService.instance!!.insert(text) }
        return result
    }

    private fun fieldLog(): List<String> =
        shell("logcat -d -v raw -s FlowTypeField:I").lines().map { it.trim() }

    private fun fieldText() = fieldLog().lastOrNull { it.startsWith("text=") }?.removePrefix("text=")

    private fun waitFor(what: String, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 20_000
        while (!condition()) {
            if (System.currentTimeMillis() >= deadline) {
                fail("Timed out waiting for $what. Field: ${fieldText()}. ${serviceView()}")
            }
            Thread.sleep(250)
        }
    }

    /** What the service itself can see, for the failure message. */
    private fun serviceView(): String {
        var view = "service not connected"
        instrumentation.runOnMainSync {
            FlowAccessibilityService.instance?.let {
                view = "Service sees window of ${it.rootInActiveWindow?.packageName}, app ${it.targetPackage()}"
            }
        }
        return view
    }

    /** Reading to the end waits for the command to finish. */
    private fun shell(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(command))
            .use { String(it.readBytes()) }
}
