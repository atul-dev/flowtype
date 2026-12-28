# FlowType

Voice dictation for Android that types cleaned-up speech into any app. Free, no account, no
backend. Android 8.0 or later.

> **Status:** early version. Each release is first installed and tested on emulators running
> Android 8, 12, 12L, 13 and 16. It has not been tried with a real microphone. See
> [Not yet verified](#not-yet-verified).

## What it does

- Tap a floating bubble, or a key on the FlowType keyboard, speak, tap again.
- Removes "um" and "uh", applies self-corrections ("meet at 5, no, 6" becomes "Meet at 6."),
  understands "comma", "new line" and "scratch that", and fixes capitals and punctuation.
- Matches tone to the app: formal for email, casual for chat.
- Your words (custom spelling), snippets, and a searchable local history.
- Keeps audio on the phone unless you switch on online recognition.

## Get the APK

### From the cloud build

1. Each push to `main` that changes code runs the `build` workflow: tests, then the APK.
2. Open [Releases](../../releases) on your phone, pick the latest release and download the
   `.apk` file (about 43 MB). If Android says there is a problem parsing it, check that the
   download finished and that the phone has Android 8.0 or later.

### In GitHub Codespaces or on a computer

Needs JDK 17 or later and the Android SDK (platform 37.1, build tools 36). Installing the SDK
means accepting Google's SDK licence.

```bash
./gradlew :core:test            # unit tests, no Android SDK needed by the tests themselves
./gradlew :app:assembleDebug    # APK in app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Gradle configures both modules, so even the tests expect `ANDROID_HOME` or `local.properties` to
point at an SDK folder.

### Optional: one debug key for all builds

Without it, each cloud build is signed with a new key, and you must uninstall (losing history)
before installing a newer build.

```bash
keytool -genkeypair -keystore debug.keystore -storepass android -keypass android \
  -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug"
base64 -w0 debug.keystore   # save the output as the repository secret DEBUG_KEYSTORE_B64
```

## Set up on the phone

1. Install the APK and open FlowType.
2. If the Setup screen asks how speech should be recognized (common on Android 12 and older),
   download the offline model, or allow online recognition.
3. Follow the Setup screen: microphone, notification, display over other apps, text insertion.
4. On Android 13 or later, if a switch is greyed out ("Restricted setting"): App info, menu at top right,
   **Allow restricted settings**.
5. Set battery use to unrestricted. The screen shows the steps for Xiaomi, OPPO, OnePlus, vivo,
   Samsung and Huawei phones.
6. Press **Start bubble**.

Prefer no accessibility permission? Turn on the FlowType keyboard instead. It only needs the
microphone.

### Installing apps from outside Play

Google's developer verification starts its global rollout in January 2027 and reaches countries
over several months. Once it covers your phone, an unregistered app needs one of these: the
"advanced flow" on the phone, installing with `adb`, or a free limited distribution account for
the developer (no fee or government ID, up to 50 devices). See the
[Android Developers announcement](https://developer.android.com/blog/posts/android-developer-verification-2027).

## Components: free choice and paid alternative

| Part | Free choice here | Paid alternative |
| --- | --- | --- |
| Speech to text | Android `SpeechRecognizer` | Google Cloud STT, Deepgram, AssemblyAI |
| Offline speech to text | Vosk (Apache 2.0) | Picovoice commercial licence |
| Cleanup | Own rules | A cloud language model |
| AI polish (optional) | Your own Gemini or Groq free key, or a model on the phone | Paid API tiers |
| UI | Kotlin, Jetpack Compose | None needed |
| Storage | SQLite, SharedPreferences, Android Keystore | None needed |
| Backend and domain | None | None needed |
| Build | GitHub Actions | Extra Actions minutes |
| Distribution | GitHub Releases | Play Store, one-time 25 USD |

## Free-tier limits

Checked on 28 December 2026. Providers change these.

| Service | Limit |
| --- | --- |
| GitHub Actions, public repository | Standard runners are free |
| GitHub Actions, private repository (GitHub Free) | 2,000 Linux minutes a month, 500 MB artifact storage, 10 GB cache |
| GitHub Codespaces (GitHub Free) | 120 core-hours and 15 GB-months a month |
| Gemini API free tier | Your limits are shown in Google AI Studio. Google uses free-tier input to improve its products |
| Groq | Your limits are on the Groq console's limits page |
| Vosk models | No limit. About 36 to 42 MB per language |

Sources: [Actions billing](https://docs.github.com/en/billing/concepts/product-billing/github-actions),
[Codespaces billing](https://docs.github.com/en/billing/concepts/product-billing/github-codespaces),
[Gemini pricing](https://ai.google.dev/gemini-api/docs/pricing),
[Groq rate limits](https://console.groq.com/docs/rate-limits).

## Compared with other tools

From each maker's public pages, December 2026. "Not listed" means the pages read did not say.

| Feature | FlowType | Wispr Flow | Typeless | Gboard voice typing | Samsung voice input |
| --- | --- | --- | --- | --- | --- |
| How you start it | Bubble or keyboard | Bubble | Keyboard | Keyboard mic | Samsung Keyboard |
| Removes filler words | Yes, rules | Yes | Yes | With Rambler | Not listed |
| Self-corrections | Yes, simple cases | Yes | Yes | With Rambler | Not listed |
| Tone per app | Yes | Yes | Yes | Not listed | Not listed |
| Snippets | Yes | Yes | Not listed | Not listed | Not listed |
| Custom words | Yes | Yes | Yes | Not listed | Not listed |
| History | Yes, on phone | Yes, not synced | Yes, on phone | Not listed | Not listed |
| Mixed languages in one dictation | Android 14+, if the recognizer can | Advises one at a time | Yes | With Rambler | Not listed |
| Works offline | Yes | No | No (cloud processing) | Partly | With language packs |
| Voice editing, translation | No | On desktop | Yes | With Rambler | Not listed |
| Price | Free | Free tier, Pro 15 USD a month | Free tier, Pro 30 USD a month | Free | Free |

Rambler is Google's Gemini feature in Gboard, limited to Pixel 10 and 11 series phones (not the
10a). Yearly billing lowers the monthly price of both Pro plans to 12 USD. Wispr Flow's price and
snippets come from a third-party review, not its own page.

Sources: [Wispr Flow for Android](https://wisprflow.ai/android),
[Wispr Flow pricing review](https://www.eesel.ai/blog/wispr-flow-pricing),
[Typeless](https://typeless.com/), [Typeless pricing](https://www.typeless.com/pricing),
[Rambler](https://support.google.com/gboard/answer/17468539),
[Gboard voice typing](https://support.google.com/gboard/answer/2781851),
[Samsung keyboard](https://www.samsung.com/us/support/answer/ANS10001592).

## Could not be built for free

| Item | Why |
| --- | --- |
| Play Store listing | Google charges a one-time 25 USD developer fee |
| Rewriting quality and speed of Wispr Flow or Typeless | They run large models on their own servers. Free API tiers have limits |
| iOS version | Apple's developer programme costs 99 USD a year to distribute |

Not built in this version, though cost is not the reason: voice editing commands, translation,
automatic numbered lists, sync between devices, a Whisper.cpp engine.

## Not yet verified

- A real microphone and real speech. Emulator tests use a synthesized recording for the offline
  engine, and Android's own recognizer is not exercised.
- A whole dictation from the bubble or keyboard. Tests tap the bubble and open the keyboard, but
  nothing is spoken.
- Typing into popular apps (WhatsApp, Gmail and so on). Tests type into a plain text field.
- Battery screens of Xiaomi, OPPO, vivo, Samsung and Huawei phones.
- The Gemini and Groq calls.
- Cleanup rules are tested for English, with light checks for Hindi and German.

## Documentation

- [High-level design](docs/HLD.md)
- [Decision records](docs/adr/README.md)
