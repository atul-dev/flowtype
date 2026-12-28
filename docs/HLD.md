# FlowType: high-level design

FlowType is an Android dictation tool that types cleaned-up speech into any app.

## Goals and non-goals

Goals: dictate into any text field, clean the text without any paid service, keep audio on the
phone unless the user opts in, never lose a transcript.

Not in v1: a backend, accounts, sync between devices, voice editing of existing text,
translation, iOS.

## Modules

| Module | What it is | Depends on Android |
| --- | --- | --- |
| `:core` | Cleaner, tone rules, vocabulary, snippets, text insertion arithmetic | No |
| `:app` | Speech engines, bubble, keyboard, insertion, storage, settings UI | Yes |

## Flow of one dictation

```mermaid
flowchart LR
    T[Tap bubble or keyboard mic] --> E{Speech engine}
    E -->|default| A[Android on-device recognizer]
    E -->|optional| V[Vosk offline model]
    A --> C[DictationController]
    V --> C
    C --> P[Vocabulary, then rule cleaner]
    P --> H[(History, SQLite)]
    P -->|only if switched on| L[Language model]
    L --> S[Snippets]
    P --> S
    S --> I{Type it}
    I --> I1[Input connection]
    I1 --> I2[Set text]
    I2 --> I3[Paste]
    I3 --> I4[Clipboard and toast]
```

The order matters:

1. Each finished phrase is saved as a draft, so a killed process loses nothing.
2. The cleaned text goes to history before the optional model call and before typing.
3. Snippets expand last, so their contents are never sent to a model.

## Components

| Component | File | Job |
| --- | --- | --- |
| `DictationController` | `app/.../DictationController.kt` | State machine: listen, clean, save, type |
| `AndroidSpeechEngine` | `app/.../stt/AndroidSpeechEngine.kt` | Restarts the recognizer at each pause until stopped |
| `VoskEngine`, `ModelManager` | `app/.../stt/` | Offline engine and model download |
| `TextCleaner` | `core/.../TextCleaner.kt` | Spoken commands, fillers, corrections, capitals, tone |
| `BubbleService` | `app/.../bubble/BubbleService.kt` | Microphone foreground service and overlay |
| `FlowImeService` | `app/.../ime/FlowImeService.kt` | Voice keyboard |
| `FlowAccessibilityService` | `app/.../insert/` | Types into the focused field |
| `LlmClient` | `app/.../llm/LlmClient.kt` | OpenAI-compatible chat call |
| `SettingsStore`, `HistoryStore` | `app/.../data/` | Preferences and history |

## Permissions

| Permission | Why | When asked |
| --- | --- | --- |
| Microphone | Hearing the user | Setup screen |
| Notifications | Foreground service notice with Stop | Setup screen |
| Display over other apps | The bubble | Setup screen |
| Accessibility service | Typing into other apps | Setup screen, after an in-app explanation |
| Internet | Model download, online recognition, AI cleanup | All three are off until the user acts |

The voice keyboard needs only the microphone.

## Privacy

- On-device recognizer only, unless "Allow online recognition" is switched on.
- No analytics, no crash reporting, no backend.
- History and settings are excluded from cloud backup and device transfer.
- The API key is encrypted with an Android Keystore key.
- Password fields: no dictation, no history, no model call.

## Failure handling

| Failure | What happens |
| --- | --- |
| Typing fails | Text is copied to the clipboard, with a toast |
| Typing cannot be confirmed | Copied too. No second attempt, to avoid typing twice |
| Cleaner throws | The raw transcript is used |
| Model slow or unreachable | Rule-cleaned text is used |
| Process killed while listening | The draft is moved to history at next start |
| No on-device recognizer | A message points to the offline model or the online opt-in |

## Android limits that shape the design

- A microphone foreground service can only be started while the app is on screen, so the bubble
  is started from the app and does not restart by itself.
- Sideloaded apps hit "restricted settings" for accessibility and overlays (Android 13+).
- Android 17 Advanced Protection blocks accessibility for apps that are not accessibility tools.
  The voice keyboard still works there.
- Developer verification: see the README.

## Testing

`:core` has unit tests for the cleaner, vocabulary, snippets, tone choice, the model output check
and the insertion arithmetic. The Android layer has no automated tests yet. It needs a device or
emulator pass (see "Not yet verified" in the README).
