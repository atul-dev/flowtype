package app.flowtype.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import app.flowtype.FlowApp

private val TABS = listOf("Setup", "History", "Dictionary", "Apps", "Settings")

class MainActivity : ComponentActivity() {

    /** Bumped on every resume, so that permission states are read again. */
    private val resumes = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as FlowApp
        setContent {
            val context = LocalContext.current
            val colors = if (isSystemInDarkTheme()) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            MaterialTheme(colorScheme = colors) {
                var tab by rememberSaveable { mutableStateOf(0) }
                Scaffold { insets ->
                    Column(Modifier.fillMaxSize().padding(insets).imePadding()) {
                        PrimaryScrollableTabRow(selectedTabIndex = tab, edgePadding = SPACE) {
                            TABS.forEachIndexed { index, title ->
                                Tab(selected = tab == index, onClick = { tab = index }, text = { Text(title) })
                            }
                        }
                        Box(Modifier.fillMaxSize()) {
                            when (tab) {
                                0 -> SetupScreen(app.settings, resumes.intValue)
                                1 -> HistoryScreen(app.history, resumes.intValue)
                                2 -> DictionaryScreen(app.settings)
                                3 -> AppsScreen(app.settings, app.history)
                                else -> SettingsScreen(app.settings)
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumes.intValue++
    }
}
