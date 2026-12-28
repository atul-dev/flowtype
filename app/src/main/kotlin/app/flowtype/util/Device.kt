package app.flowtype.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.widget.Toast

fun Context.copyText(text: String) {
    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("FlowType", text))
}

fun Context.toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

fun isPasswordField(info: EditorInfo?): Boolean {
    val type = info?.inputType ?: return false
    val variation = type and InputType.TYPE_MASK_VARIATION
    return when (type and InputType.TYPE_MASK_CLASS) {
        InputType.TYPE_CLASS_TEXT -> variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
        InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
        else -> false
    }
}

fun Context.appDetailsIntent() =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))

/** Battery managers that stop background apps harder than stock Android does. */
object Battery {
    private class Maker(val names: List<String>, val steps: String, val screen: ComponentName?)

    private val makers = listOf(
        Maker(
            listOf("xiaomi", "redmi", "poco"),
            "Turn on Autostart for FlowType, then set its Battery saver to No restrictions.",
            ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
        ),
        Maker(
            listOf("oppo", "realme", "oneplus"),
            "Allow auto launch and background activity for FlowType in its Battery settings.",
            ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
        ),
        Maker(
            listOf("vivo", "iqoo"),
            "Allow background start and high background power use for FlowType.",
            ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
        ),
        Maker(
            listOf("samsung"),
            "In Settings > Battery > Background usage limits, add FlowType to Never sleeping apps.",
            null,
        ),
        Maker(
            listOf("huawei", "honor"),
            "In App launch, manage FlowType manually and allow all three switches.",
            ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
        ),
    )

    private fun maker() = makers.firstOrNull { Build.MANUFACTURER.lowercase() in it.names }

    fun isUnrestricted(context: Context) =
        context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)

    fun makerSteps(): String? = maker()?.steps

    fun openSystemSettings(context: Context) =
        open(context, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))

    fun openMakerSettings(context: Context) {
        val screen = maker()?.screen
        open(context, screen?.let { Intent().setComponent(it) } ?: context.appDetailsIntent())
    }

    private fun open(context: Context, intent: Intent) {
        // Maker screens move between versions, so fall back to the app's own page.
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { context.startActivity(context.appDetailsIntent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
