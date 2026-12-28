package app.flowtype

import android.app.Application
import app.flowtype.data.HistoryStore
import app.flowtype.data.SettingsStore

class FlowApp : Application() {
    val settings by lazy { SettingsStore(this) }
    val history by lazy { HistoryStore(this) }

    override fun onCreate() {
        super.onCreate()
        recoverDraft()
    }

    /** If the app was killed mid-dictation, the words heard so far go into history. */
    private fun recoverDraft() {
        val draft = settings.draft
        if (draft.isBlank()) return
        if (settings.saveHistory) history.add(draft, draft, null)
        settings.draft = ""
    }
}
