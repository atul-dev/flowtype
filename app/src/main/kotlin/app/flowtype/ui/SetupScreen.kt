package app.flowtype.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.speech.SpeechRecognizer
import android.view.inputmethod.InputMethodManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import app.flowtype.bubble.BubbleService
import app.flowtype.data.Engine
import app.flowtype.data.SettingsStore
import app.flowtype.stt.AndroidSpeechEngine
import app.flowtype.stt.ModelManager
import app.flowtype.insert.FlowAccessibilityService
import app.flowtype.util.Battery
import app.flowtype.util.appDetailsIntent

private fun Context.granted(permission: String) =
    checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

private fun Context.accessibilityEnabled(): Boolean {
    val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
    return enabled.orEmpty().split(':').any {
        it.startsWith("$packageName/") && it.endsWith(FlowAccessibilityService::class.java.simpleName)
    }
}

@Composable
fun SetupScreen(settings: SettingsStore, resumes: Int, openSettings: () -> Unit) {
    val context = LocalContext.current
    var changes by remember { mutableIntStateOf(0) }
    var explain by remember { mutableStateOf(false) }
    var test by remember { mutableStateOf("") }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { changes++ }

    // Read on every resume and after every permission answer.
    val state = remember(resumes, changes) {
        SetupState(
            mic = context.granted(Manifest.permission.RECORD_AUDIO),
            // Before Android 13, notifications need no permission.
            notifications = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                context.granted(Manifest.permission.POST_NOTIFICATIONS),
            speech = speechReady(context, settings),
            overlay = Settings.canDrawOverlays(context),
            accessibility = context.accessibilityEnabled(),
            battery = Battery.isUnrestricted(context),
            running = BubbleService.running,
        )
    }

    Page {
        if (!state.speech) {
            Section("First: choose how speech is recognized") {
                Hint("This phone has no on-device recognizer that FlowType can use.")
                Button(onClick = {
                    settings.engine = Engine.VOSK
                    openSettings()
                }) { Text("Get the free offline model (private)") }
                OutlinedButton(onClick = {
                    settings.engine = Engine.SYSTEM
                    settings.allowOnlineRecognition = true
                    changes++
                }) { Text("Allow online recognition") }
                Hint("Online recognition may send your audio to the recognizer's servers.")
            }
        }
        Step("1. Microphone", "Needed to hear you.", state.mic, "Allow") {
            ask.launch(Manifest.permission.RECORD_AUDIO)
        }
        Step("2. Notification", "Shows while the bubble is on, with a Stop button.", state.notifications, "Allow") {
            ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        Step("3. Show over other apps", "Needed for the floating bubble.", state.overlay, "Open settings") {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")),
            )
        }
        Step(
            "4. Text insertion",
            "An accessibility service that types your dictation into other apps.",
            state.accessibility,
            "Set up",
        ) { explain = true }
        // Restricted settings arrived with Android 13.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && (!state.accessibility || !state.overlay)) {
            Section("Switch greyed out, or \"Restricted setting\"?") {
                Hint(
                    "Android blocks this for apps installed from a file. Open FlowType's app page, tap the " +
                        "menu at the top right, choose Allow restricted settings, then try again.",
                )
                OutlinedButton(onClick = { context.startActivity(context.appDetailsIntent()) }) { Text("Open app page") }
            }
        }
        Section(if (state.battery) "5. Battery: unrestricted" else "5. Battery") {
            Hint("Some phones stop background apps. Set FlowType to unrestricted so the bubble stays.")
            Battery.makerSteps()?.let { Hint(it) }
            OutlinedButton(onClick = { Battery.openSystemSettings(context) }) { Text("Battery optimisation list") }
            OutlinedButton(onClick = { Battery.openMakerSettings(context) }) { Text("Phone maker's settings") }
        }
        Section(if (state.running) "Bubble is on" else "Start the bubble") {
            Hint("Tap it, speak, tap again. Hold it to discard. Drag it anywhere.")
            Button(
                enabled = state.mic && state.overlay,
                onClick = {
                    if (state.running) BubbleService.stop(context) else BubbleService.start(context)
                    changes++
                },
            ) { Text(if (state.running) "Stop bubble" else "Start bubble") }
        }
        Section("Or use the voice keyboard") {
            Hint("Needs only the microphone. Turn it on, then switch to it in any text field.")
            OutlinedButton(onClick = { context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }) {
                Text("Turn on FlowType keyboard")
            }
            OutlinedButton(
                onClick = { context.getSystemService(InputMethodManager::class.java).showInputMethodPicker() },
            ) { Text("Choose keyboard") }
        }
        Section("Try it here") {
            OutlinedTextField(value = test, onValueChange = { test = it }, label = { Text("Tap, then dictate") }, modifier = Modifier)
        }
    }

    if (explain) {
        AlertDialog(
            onDismissRequest = { explain = false },
            title = { Text("About the accessibility permission") },
            text = {
                Text(
                    "FlowType uses Android's accessibility service only to type your dictation into the " +
                        "field you are using, and to see which app that field belongs to so it can set the " +
                        "tone. It checks the text next to the cursor to add spaces and confirm the typing " +
                        "worked. It is not told what happens on your screen, stores nothing it reads and " +
                        "sends nothing it reads anywhere. You can turn it off at any time.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    explain = false
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }) { Text("I agree, open settings") }
            },
            dismissButton = { TextButton(onClick = { explain = false }) { Text("Not now") } },
        )
    }
}

private data class SetupState(
    val mic: Boolean,
    val notifications: Boolean,
    val overlay: Boolean,
    val accessibility: Boolean,
    val battery: Boolean,
    val running: Boolean,
    val speech: Boolean,
)

private fun speechReady(context: Context, settings: SettingsStore): Boolean = when (settings.engine) {
    Engine.VOSK -> ModelManager(context).isInstalled(settings.voskModel)
    Engine.SYSTEM -> AndroidSpeechEngine.hasOnDevice(context) ||
        settings.allowOnlineRecognition && SpeechRecognizer.isRecognitionAvailable(context)
}

@Composable
private fun Step(title: String, why: String, done: Boolean, action: String, onClick: () -> Unit) {
    Section(if (done) "$title: done" else title) {
        Hint(why)
        if (!done) Button(onClick = onClick) { Text(action) }
    }
}
