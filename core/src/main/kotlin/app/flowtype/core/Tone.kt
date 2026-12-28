package app.flowtype.core

/** How the cleaned text should read in the app it is typed into. */
enum class Tone {
    /** Full punctuation, slang expanded. For email and documents. */
    FORMAL,

    /** Full punctuation, words kept as spoken. */
    NEUTRAL,

    /** No trailing period. For chat apps. */
    CASUAL,

    /** No cleanup at all. */
    RAW,
}

/** Picks a tone from the package name of the app being typed into. */
class ToneResolver(
    private val overrides: Map<String, Tone> = emptyMap(),
    private val fallback: Tone = Tone.NEUTRAL,
) {
    fun resolve(packageName: String?): Tone {
        if (packageName == null) return fallback
        return overrides[packageName] ?: DEFAULTS[packageName] ?: fallback
    }

    companion object {
        val DEFAULTS: Map<String, Tone> = mapOf(
            "com.google.android.gm" to Tone.FORMAL,
            "com.microsoft.office.outlook" to Tone.FORMAL,
            "ch.protonmail.android" to Tone.FORMAL,
            "com.samsung.android.email.provider" to Tone.FORMAL,
            "com.yahoo.mobile.client.android.mail" to Tone.FORMAL,
            "com.linkedin.android" to Tone.FORMAL,
            "com.google.android.apps.docs.editors.docs" to Tone.FORMAL,
            "com.whatsapp" to Tone.CASUAL,
            "com.whatsapp.w4b" to Tone.CASUAL,
            "org.telegram.messenger" to Tone.CASUAL,
            "org.thoughtcrime.securesms" to Tone.CASUAL,
            "com.google.android.apps.messaging" to Tone.CASUAL,
            "com.samsung.android.messaging" to Tone.CASUAL,
            "com.instagram.android" to Tone.CASUAL,
            "com.facebook.orca" to Tone.CASUAL,
            "com.snapchat.android" to Tone.CASUAL,
            "com.discord" to Tone.CASUAL,
            "com.Slack" to Tone.NEUTRAL,
            "com.microsoft.teams" to Tone.NEUTRAL,
        )
    }
}
